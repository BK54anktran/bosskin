package com.bosskin.service.attendance;

import com.bosskin.dto.attendance.AttendanceDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.account.User;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.service.attendance.AttendancePunchService.ShiftTarget;
import com.bosskin.service.attendance.AttendancePunchService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

/** Sửa tay bảng công: giờ sửa, tạo dòng công, xoá, chấm vào / ra hộ. */
@Service
@RequiredArgsConstructor
public class AttendanceEditService {

    private final AttendanceRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final java.time.Clock clock;
    private final com.bosskin.service.attendance.PeriodLockService periodLockService;
    private final AttendancePunchService punch;
    private final AttendanceAccess access;
    private final AttendanceAuditLog auditLog;
    @Transactional
    public void override(Long attendanceId, User user, AttendanceDTO.OverrideRequest req) {
        Attendance att = attendanceRepository.findByIdAndCompanyId(attendanceId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.attendance.not_found"));
        access.requireViewScope(user, att.getEmployee().getDepartment().getId());
        access.requireNotOwnAttendance(user, att.getEmployee());
        periodLockService.requireOpen(user.getCompany().getId(), att.getDate());
        if (att.isManualPresent())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.manual_present_locked");
        var before = com.bosskin.audit.AuditService.map(
            "checkIn", att.getOverrideCheckIn(), "checkOut", att.getOverrideCheckOut(),
            "breakMinutes", att.getOverrideBreakMinutes(), "otDayMinutes", att.getOverrideOtDayMinutes(),
            "otNightMinutes", att.getOverrideOtNightMinutes(), "note", att.getOverrideNote(),
            "approved", att.isApproved());

        // Giờ nhận vào là HH:mm; backend chọn ngày (giờ ra nhỏ hơn giờ vào → +1 ngày) và lưu ngày giờ đầy đủ
        applyShiftHint(att);
        att.setOverrideTimes(req.getOverrideCheckIn(), req.getOverrideCheckOut());
        if (!att.overrideSpanValid()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.override_range_invalid");
        }
        att.setOverrideBreakMinutes(req.getOverrideBreakMinutes());
        att.setOverrideOtDayMinutes(req.getOverrideOtDayMinutes());
        att.setOverrideOtNightMinutes(req.getOverrideOtNightMinutes());
        att.setOverrideNote(req.getOverrideNote());
        // Reset approve snapshot so it recalculates
        att.setApproved(false);
        att.setSnapActualHours(null);
        att.setSnapDayHours(null);
        att.setSnapDayOt(null);
        att.setSnapNightHours(null);
        att.setSnapNightOt(null);
        att.setWorkFlags(null);
        attendanceRepository.save(att);
        auditLog.log("ATTENDANCE_OVERRIDE", att, com.bosskin.audit.AuditService.map(
            "employeeId", att.getEmployee().getId(), "date", att.getDate(), "before", before,
            "after", com.bosskin.audit.AuditService.map(
                "checkIn", req.getOverrideCheckIn(), "checkOut", req.getOverrideCheckOut(),
                "breakMinutes", req.getOverrideBreakMinutes(), "otDayMinutes", req.getOverrideOtDayMinutes(),
                "otNightMinutes", req.getOverrideOtNightMinutes(), "note", req.getOverrideNote())));
    }

    @Transactional
    public Map<String, Long> createOverride(User user, Map<String, Object> body) {
        Long employeeId = body.get("employeeId") instanceof Number n ? n.longValue() : null;
        String dateStr  = body.get("date") instanceof String s ? s : null;
        if (employeeId == null || dateStr == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.missing_fields");

        Employee employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        access.requireViewScope(user, employee.getDepartment().getId());
        access.requireNotOwnAttendance(user, employee);
        periodLockService.requireOpen(user.getCompany().getId(), LocalDate.parse(dateStr));

        LocalDate date = LocalDate.parse(dateStr);
        // Find or create attendance record for this employee + date
        List<Attendance> existing = attendanceRepository.findByEmployeeIdAndDate(employeeId, date);
        Attendance att = existing.isEmpty()
            ? attendanceRepository.save(Attendance.builder()
                .employee(employee)
                .date(date)
                .status(Attendance.Status.ABSENT)
                .build())
            : existing.get(0);
        return Map.of("attendanceId", att.getId());
    }

    /**
     * V120: đánh dấu có mặt — tạo dòng công không ca, không giờ vào / ra, đã duyệt, trạng thái PRESENT, giờ công 0
     * (tính 1 ngày công ở lương / tổng hợp). Cần công tắc công ty; mỗi ngày một dấu; ngày đã có công có mặt thì từ chối.
     */
    @Transactional
    public Map<String, Long> markPresent(User user, Map<String, Object> body) {
        var company = access.getSelfCompany(user);
        if (!com.bosskin.core.HrmCompany.of(company).isManualPresentEnabled())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.manual_present_disabled");
        Long employeeId = body.get("employeeId") instanceof Number n ? n.longValue() : null;
        LocalDate date;
        try {
            date = LocalDate.parse(String.valueOf(body.get("date")));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.missing_fields");
        }
        if (employeeId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.missing_fields");
        Employee employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        access.requireViewScope(user, employee.getDepartment().getId());
        access.requireNotOwnAttendance(user, employee);
        periodLockService.requireOpen(user.getCompany().getId(), date);
        if (date.isAfter(LocalDate.now(clock)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.manual_present_future");
        List<Attendance> existing = attendanceRepository.findByEmployeeIdAndDate(employeeId, date);
        boolean counted = existing.stream().filter(a -> !a.isDeleted()).anyMatch(a ->
            a.isApproved() ? (a.getStatus() == Attendance.Status.PRESENT || a.getStatus() == Attendance.Status.LATE)
                : (a.getCheckIn() != null || a.getOverrideCheckInAt() != null));
        if (counted)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.attendance.manual_present_exists");
        int nextPunch = (int) existing.stream().filter(a -> a.getShiftAssignment() == null && !a.isDeleted()).count();
        Attendance att = attendanceRepository.save(Attendance.builder()
            .employee(employee)
            .date(date)
            .status(Attendance.Status.PRESENT)
            .manualPresent(true)
            .approved(true)
            .approvedAt(LocalDateTime.now(clock))
            .approvedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(user))
            .snapActualHours(0.0).snapDayHours(0.0).snapDayOt(0.0).snapNightHours(0.0).snapNightOt(0.0)
            .punchNo(nextPunch)
            .build());
        auditLog.log("ATTENDANCE_MARK_PRESENT", att, com.bosskin.audit.AuditService.map(
            "employeeId", employee.getId(), "date", date));
        return Map.of("attendanceId", att.getId());
    }

    @Transactional
    public void delete(User user, Long id) {
        var att = attendanceRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.attendance.not_found"));
        access.requireViewScope(user, att.getEmployee().getDepartment() != null ? att.getEmployee().getDepartment().getId() : 0L);
        periodLockService.requireOpen(user.getCompany().getId(), att.getDate());
        if (att.isApproved() && !att.isManualPresent())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.already_approved");
        if (att.isDeleted())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.already_deleted");
        att.setDeleted(true);
        att.setDeletedAt(java.time.LocalDateTime.now(clock));
        att.setDeletedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(user));
        attendanceRepository.save(att);
        auditLog.log("ATTENDANCE_DELETE", att, null);
    }

    public AttendanceDTO.Response checkIn(User user, Map<String, Long> body) {
        Long employeeId = body.get("employeeId");
        LocalDate today = LocalDate.now(clock);

        var employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        access.requireViewScope(user, employee.getDepartment().getId());

        LocalDateTime now = LocalDateTime.now(clock);
        ShiftTarget target = punch.requireCheckInTarget(employee, access.getSelfCompany(user), now);
        periodLockService.requireOpen(user.getCompany().getId(), target.attendance().getDate());
        target.attendance().setCheckIn(now);
        target.attendance().setStatus(punch.checkInStatus(employee, target, now));
        Attendance savedIn = attendanceRepository.save(target.attendance());
        auditLog.log("ATTENDANCE_MANUAL_CHECK_IN", savedIn, com.bosskin.audit.AuditService.map(
            "employeeId", employee.getId(), "date", savedIn.getDate(), "checkIn", savedIn.getCheckIn()));
        return AttendanceDTO.Response.from(savedIn);
    }

    public AttendanceDTO.Response checkOut(User user, Map<String, Long> body) {
        Long employeeId = body.get("employeeId");
        LocalDate today = LocalDate.now(clock);

        var employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        access.requireViewScope(user, employee.getDepartment().getId());

        LocalDateTime now = LocalDateTime.now(clock);
        ShiftTarget target = punch.requireCheckOutTarget(employee, access.getSelfCompany(user), now);
        periodLockService.requireOpen(user.getCompany().getId(), target.attendance().getDate());
        target.attendance().setCheckOut(now);
        Attendance savedOut = attendanceRepository.save(target.attendance());
        auditLog.log("ATTENDANCE_MANUAL_CHECK_OUT", savedOut, com.bosskin.audit.AuditService.map(
            "employeeId", employee.getId(), "date", savedOut.getDate(), "checkOut", savedOut.getCheckOut()));
        return AttendanceDTO.Response.from(savedOut);
    }

    /** Bản ghi chưa gắn ca mà ngày đó nhân viên có đúng một ca → dùng ca đó để chọn ngày cho giờ sửa tay. */
    public void applyShiftHint(Attendance att) {
        if (att.getShiftAssignment() != null) return;
        List<ShiftAssignment> day = shiftAssignmentRepository.findByEmployeeIdAndWorkDate(att.getEmployee().getId(), att.getDate())
            .stream().filter(x -> !x.isDeleted()).toList();
        if (day.size() == 1) att.setShiftHint(day.get(0).effectiveStartTime(), day.get(0).effectiveEndTime());
    }

}
