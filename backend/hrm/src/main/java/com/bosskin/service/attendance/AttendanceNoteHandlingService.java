package com.bosskin.service.attendance;

import com.bosskin.audit.AuditService;
import com.bosskin.core.HrmCompany;
import com.bosskin.entity.account.User;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.attendance.AttendanceNoteHandling;
import com.bosskin.repository.attendance.AttendanceNoteHandlingRepository;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/**
 * V101: đánh dấu ghi chú lúc chấm công là "đã xử lý" (kèm ghi chú xử lý) và bỏ đánh dấu.
 * Chỉ khi system admin bật tính năng ATT_NOTE_HANDLE cho công ty và công ty còn cho ghi chú; người dùng cần quyền
 * ATTENDANCE_NOTE_HANDLE (kiểm ở controller), nhân viên nằm trong phạm vi xem chấm công và không phải ghi chú của chính mình.
 */
@Service
@RequiredArgsConstructor
public class AttendanceNoteHandlingService {

    private final AttendanceRepository attendanceRepository;
    private final AttendanceNoteHandlingRepository handlingRepository;
    private final AttendanceAccess access;
    private final AttendanceAuditLog auditLog;
    private final EmployeeRepository employeeRepository;
    private final java.time.Clock clock;

    @Transactional
    public void handle(User user, Long attendanceId, AttendanceNoteHandling.Kind kind, String handleNote) {
        Attendance att = load(user, attendanceId);
        String note = noteOf(att, kind);
        if (note == null || note.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.punch_note.not_found");
        }
        String text = handleNote == null || handleNote.isBlank() ? null : handleNote.trim();
        var h = handlingRepository.findByAttendanceIdAndKind(attendanceId, kind).orElseGet(() ->
            AttendanceNoteHandling.builder().companyId(user.getCompany().getId()).attendanceId(attendanceId).kind(kind).build());
        h.setNoteSnapshot(note);
        h.setHandledByUserId(user.getId());
        h.setHandledByName(displayName(user));
        h.setHandledAt(LocalDateTime.now(clock));
        h.setHandleNote(text);
        handlingRepository.save(h);
        auditLog.log("ATT_NOTE_HANDLE", att, AuditService.map("kind", kind, "note", note, "handleNote", text));
    }

    @Transactional
    public void unhandle(User user, Long attendanceId, AttendanceNoteHandling.Kind kind) {
        Attendance att = load(user, attendanceId);
        var h = handlingRepository.findByAttendanceIdAndKind(attendanceId, kind).orElse(null);
        if (h == null) return;
        handlingRepository.delete(h);
        auditLog.log("ATT_NOTE_UNHANDLE", att, AuditService.map("kind", kind, "note", h.getNoteSnapshot(),
            "handleNote", h.getHandleNote(), "handledBy", h.getHandledByName()));
    }

    private Attendance load(User user, Long attendanceId) {
        var company = access.getSelfCompany(user);
        if (!HrmCompany.punchNoteHandlingActive(company)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.punch_note_handling.disabled");
        }
        Attendance att = attendanceRepository.findById(attendanceId)
            .filter(a -> !a.isDeleted() && a.getEmployee() != null
                && a.getEmployee().getCompany().getId().equals(company.getId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.attendance.not_found"));
        access.requireViewScope(user, att.getEmployee().getDepartment().getId());
        if (user.getEmployeeId() != null && user.getEmployeeId().equals(att.getEmployee().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.punch_note_handling.cannot_handle_own");
        }
        return att;
    }

    private static String noteOf(Attendance att, AttendanceNoteHandling.Kind kind) {
        return kind == AttendanceNoteHandling.Kind.CHECK_IN ? att.getCheckInNote() : att.getCheckOutNote();
    }

    /** Tên hiển thị người xử lý: tên nhân viên gắn với tài khoản, không có (admin công ty) thì email. */
    private String displayName(User user) {
        if (user.getEmployeeId() != null) {
            var name = employeeRepository.findById(user.getEmployeeId()).map(e -> e.getFullName()).orElse(null);
            if (name != null && !name.isBlank()) return name;
        }
        return user.getEmail();
    }
}
