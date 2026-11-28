package com.bosskin.controller.attendance;

import com.bosskin.dto.attendance.AttendanceDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.attendance.AttendanceApprovalService;
import com.bosskin.service.attendance.AttendanceEditService;
import com.bosskin.service.attendance.AttendanceExcelService;
import com.bosskin.service.attendance.AttendanceTimesheetImporter;
import com.bosskin.service.attendance.AttendanceSelfService;
import com.bosskin.service.attendance.AttendanceViewService;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * API Chấm công. Controller chỉ kiểm quyền chức năng rồi chuyển cho service
 * ({@link AttendanceViewService} đọc / xuất, {@link AttendanceApprovalService} duyệt,
 * {@link AttendanceEditService} sửa tay, {@link AttendanceSelfService} tự chấm công).
 */
@RestController
@RequestMapping("/api/v1/attendances")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceViewService view;
    private final AttendanceApprovalService approval;
    private final AttendanceEditService edit;
    private final AttendanceSelfService self;
    private final com.bosskin.service.attendance.AttendanceNoteHandlingService noteHandling;
    private final AttendanceExcelService attendanceExcelService;
    private final AttendanceTimesheetImporter timesheetImport;
    private final com.bosskin.audit.AuditService audit;

    @GetMapping
    public ResponseEntity<Page<AttendanceDTO.Response>> getByMonth(@AuthenticationPrincipal User user,
        @RequestParam int year,
        @RequestParam int month,
        @RequestParam(required = false) Long employeeId,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.getByMonth(user, year, month, employeeId, departmentId, page, size));
    }

    @GetMapping("/timesheet")
    public ResponseEntity<List<AttendanceDTO.TimesheetRow>> getTimesheet(@AuthenticationPrincipal User user,
        @RequestParam Long employeeId,
        @RequestParam int year,
        @RequestParam int month) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.getTimesheet(user, employeeId, year, month));
    }

    @GetMapping("/timesheet-range")
    public ResponseEntity<List<AttendanceDTO.TimesheetRow>> getTimesheetRange(@AuthenticationPrincipal User user,
        @RequestParam Long employeeId,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.getTimesheetRange(user, employeeId, from, to));
    }

    /**
     * Danh sách ghi chú lúc chấm (tab "Ghi chú" ở Chấm công): lọc theo khoảng ngày và tên / mã nhân viên, theo phạm vi ATTENDANCE_VIEW.
     * Phân trang theo dòng công (một dòng công có thể cho 2 ghi chú: vào và ra).
     */
    @GetMapping("/notes")
    public ResponseEntity<Page<AttendanceDTO.NoteRow>> getPunchNotes(@AuthenticationPrincipal User user,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.getPunchNotes(user, from, to, keyword, status, page, size));
    }

    /** V101: đánh dấu một ghi chú chấm công (kind = CHECK_IN | CHECK_OUT) là đã xử lý, kèm ghi chú xử lý. */
    @PostMapping("/{id}/notes/{kind}/handle")
    public ResponseEntity<Void> handleNote(@AuthenticationPrincipal User user, @PathVariable Long id,
        @PathVariable com.bosskin.entity.attendance.AttendanceNoteHandling.Kind kind,
        @RequestBody(required = false) @jakarta.validation.Valid AttendanceDTO.NoteHandleRequest body) {
        requirePermission(user, "ATTENDANCE_VIEW");
        requirePermission(user, "ATTENDANCE_NOTE_HANDLE");
        noteHandling.handle(user, id, kind, body != null ? body.getNote() : null);
        return ResponseEntity.noContent().build();
    }

    /** V101: bỏ đánh dấu đã xử lý (về lại "Chưa xử lý"). */
    @DeleteMapping("/{id}/notes/{kind}/handle")
    public ResponseEntity<Void> unhandleNote(@AuthenticationPrincipal User user, @PathVariable Long id,
        @PathVariable com.bosskin.entity.attendance.AttendanceNoteHandling.Kind kind) {
        requirePermission(user, "ATTENDANCE_VIEW");
        requirePermission(user, "ATTENDANCE_NOTE_HANDLE");
        noteHandling.unhandle(user, id, kind);
        return ResponseEntity.noContent().build();
    }

    /** Danh sách nhân viên để chọn ở bảng công (theo phạm vi ATTENDANCE_VIEW, không cần quyền xem nhân viên). */
    @GetMapping("/employees")
    public ResponseEntity<List<com.bosskin.dto.employee.EmployeeDTO.Response>> getPickerEmployees(@AuthenticationPrincipal User user) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.getPickerEmployees(user));
    }

    @GetMapping("/day-view")
    public ResponseEntity<List<AttendanceDTO.DayViewRow>> getDayView(@AuthenticationPrincipal User user,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) Long departmentId) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.getDayView(user, date, departmentId));
    }

    @PostMapping("/approve")
    public ResponseEntity<Void> approve(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body) {
        requirePermission(user, "ATTENDANCE_APPROVE");
        approval.approve(user, body);
        return ResponseEntity.ok().build();
    }

    /**
     * Duyệt hàng loạt cả phòng (hoặc cả công ty trong phạm vi) cho một khoảng ngày (≤ 62 ngày).
     * Mỗi dòng chạy trong transaction riêng: dòng lỗi không làm hỏng cả lô. Bỏ qua dòng đã duyệt,
     * ngày thuộc kỳ đã khoá, công của chính mình và ngày không có ca lẫn dữ liệu.
     * Chỉ duyệt các ngày đã qua (trước hôm nay): ngày hôm nay/tương lai còn đang làm → {@code notEnded}.
     * Dòng chấm thiếu (có giờ vào mà không có giờ ra, hoặc ngược lại) để quản lý xem từng dòng → {@code incomplete}.
     * Body: { "from": "2026-09-01", "to": "2026-09-30", "departmentId": 4 (tuỳ chọn) }.
     */
    @PostMapping("/approve-bulk")
    public ResponseEntity<Map<String, Object>> approveBulk(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body) {
        requirePermission(user, "ATTENDANCE_APPROVE");
        return ResponseEntity.ok(approval.approveBulk(user, body));
    }

    /**
     * V95: bù ô giờ ({@code snap_hour_minutes}) cho công ĐÃ DUYỆT trước khi có cột này. KHÔNG duyệt lại: không đổi giờ đã chốt, người duyệt,
     * trạng thái; kỳ đã khoá vẫn bù được (chỉ thêm dữ liệu). Chạy lại an toàn (bỏ dòng đã có). {@code dryRun=true} chỉ đếm.
     * Cần ATTENDANCE_APPROVE. Body: { "from", "to" (tối đa 366 ngày), "departmentId"?, "dryRun"? }.
     */
    @PostMapping("/backfill-hour-minutes")
    public ResponseEntity<Map<String, Object>> backfillHourMinutes(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body) {
        requirePermission(user, "ATTENDANCE_APPROVE");
        return ResponseEntity.ok(approval.backfillHourMinutes(user, body));
    }

    @PatchMapping("/{attendanceId}/override")
    public ResponseEntity<Void> override(@PathVariable Long attendanceId,
        @AuthenticationPrincipal User user,
        @RequestBody AttendanceDTO.OverrideRequest req) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        edit.override(attendanceId, user, req);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/override")
    public ResponseEntity<Map<String, Long>> createOverride(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        return ResponseEntity.ok(edit.createOverride(user, body));
    }

    /** V120: đánh dấu có mặt (không ca, không giờ); cần công tắc công ty "manualPresentEnabled". Body: { employeeId, date }. */
    @PostMapping("/mark-present")
    public ResponseEntity<Map<String, Long>> markPresent(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        return ResponseEntity.ok(edit.markPresent(user, body));
    }

    @PostMapping("/unapprove")
    public ResponseEntity<Void> unapprove(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body) {
        requirePermission(user, "ATTENDANCE_APPROVE");
        approval.unapprove(user, body);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user,
        @PathVariable Long id) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        edit.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/check-in")
    public ResponseEntity<AttendanceDTO.Response> checkIn(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Long> body) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        return ResponseEntity.status(HttpStatus.CREATED).body(edit.checkIn(user, body));
    }

    @GetMapping("/self/today")
    public ResponseEntity<AttendanceDTO.SelfTodayResponse> getSelfToday(@AuthenticationPrincipal User user,
        Locale locale,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        requirePermission(user, "ATTENDANCE_SELF");
        return ResponseEntity.ok(self.getSelfToday(user, locale, date));
    }

    /** IP mạng của chính máy đang gọi, để quản trị điền nhanh vào danh sách IP được phép. Không ghi gì. */
    @GetMapping("/my-ip")
    public Map<String, Object> myIp(@AuthenticationPrincipal User user) {
        if (!user.can("COMPANY_SETTING_MANAGE") && !user.can("DEPARTMENT_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("ip", com.bosskin.util.ClientIp.current());
        return out;
    }

    /**
     * Vị trí hiện tại so với các địa điểm đã lưu (V81): trả tên / mã địa điểm đang đứng trong bán kính (gần nhất nếu chồng vòng),
     * không khớp hoặc công ty tắt chức năng địa điểm → name = null. Chỉ để hiển thị ở màn Check-in, không ghi gì.
     */
    @GetMapping("/self/place")
    public Map<String, Object> selfPlace(@AuthenticationPrincipal User user,
        @RequestParam double latitude,
        @RequestParam double longitude) {
        requirePermission(user, "ATTENDANCE_SELF");
        return self.selfPlace(user, latitude, longitude);
    }

    @GetMapping("/self/history")
    public ResponseEntity<List<AttendanceDTO.Response>> getSelfHistory(@AuthenticationPrincipal User user,
        @RequestParam int year,
        @RequestParam int month) {
        requirePermission(user, "ATTENDANCE_SELF");
        return ResponseEntity.ok(self.getSelfHistory(user, year, month));
    }

    @PatchMapping("/self/setting")
    public ResponseEntity<AttendanceDTO.SelfTodayResponse> updateSelfAttendanceSetting(@AuthenticationPrincipal User user,
        Locale locale,
        @RequestBody Map<String, Boolean> body) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        return ResponseEntity.ok(self.updateSelfAttendanceSetting(user, locale, body));
    }

    @PostMapping("/self/check-in")
    public ResponseEntity<AttendanceDTO.SelfTodayResponse> selfCheckIn(@AuthenticationPrincipal User user,
        @RequestBody(required = false) Map<String, Object> body,
        @RequestHeader(value = "X-Device-ID", required = false) String deviceId,
        Locale locale) {
        requirePermission(user, "ATTENDANCE_SELF");
        return ResponseEntity.status(HttpStatus.CREATED).body(self.selfCheckIn(user, body, deviceId, locale));
    }

    @PostMapping("/self/check-out")
    public ResponseEntity<AttendanceDTO.SelfTodayResponse> selfCheckOut(@AuthenticationPrincipal User user,
        @RequestBody(required = false) Map<String, Object> body,
        @RequestHeader(value = "X-Device-ID", required = false) String deviceId,
        Locale locale) {
        requirePermission(user, "ATTENDANCE_SELF");
        return ResponseEntity.ok(self.selfCheckOut(user, body, deviceId, locale));
    }

    @PostMapping("/check-out")
    public ResponseEntity<AttendanceDTO.Response> checkOut(@AuthenticationPrincipal User user,
        @RequestBody Map<String, Long> body) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        return ResponseEntity.ok(edit.checkOut(user, body));
    }

    @GetMapping("/export-timesheet")
    public ResponseEntity<byte[]> exportTimesheetExcel(@AuthenticationPrincipal User user,
        @RequestParam Long employeeId,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return view.exportTimesheet(user, employeeId, from, to);
    }

    /** Bảng công một nhân viên dạng PDF (quyền xem công + phạm vi phòng ban, như xuất Excel bảng công). */
    @GetMapping("/timesheet-pdf")
    public ResponseEntity<byte[]> timesheetPdf(@AuthenticationPrincipal User user,
        @RequestParam Long employeeId,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return view.timesheetPdf(user, employeeId, from, to);
    }

    /** Nhân viên tải bảng công CỦA MÌNH dạng PDF. */
    @GetMapping("/self/timesheet-pdf")
    public ResponseEntity<byte[]> selfTimesheetPdf(@AuthenticationPrincipal User user,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to) {
        requirePermission(user, "ATTENDANCE_SELF");
        return view.selfTimesheetPdf(user, from, to);
    }

    /** Link tải bảng công PDF từ kho tệp (đệm theo nội dung): quyền + phạm vi như {@link #timesheetPdf}. */
    @GetMapping("/timesheet-pdf-link")
    public ResponseEntity<com.bosskin.dto.storage.StorageLinkDTO> timesheetPdfLink(@AuthenticationPrincipal User user,
        @RequestParam Long employeeId,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(view.timesheetPdfLink(user, employeeId, from, to));
    }

    /** Link tải bảng công PDF CỦA MÌNH từ kho tệp. */
    @GetMapping("/self/timesheet-pdf-link")
    public ResponseEntity<com.bosskin.dto.storage.StorageLinkDTO> selfTimesheetPdfLink(@AuthenticationPrincipal User user,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate to) {
        requirePermission(user, "ATTENDANCE_SELF");
        return ResponseEntity.ok(view.selfTimesheetPdfLink(user, from, to));
    }

    @GetMapping("/export-day-view")
    public ResponseEntity<byte[]> exportDayView(@AuthenticationPrincipal User user,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) Long departmentId) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return view.exportDayView(user, date, departmentId);
    }

    @PostMapping("/preview-import-timesheet")
    public ResponseEntity<List<AttendanceExcelService.AttendanceDiff>> previewImportTimesheet(@RequestParam("file") MultipartFile file,
        @AuthenticationPrincipal User user) {
        requirePermission(user, "ATTENDANCE_VIEW");
        return ResponseEntity.ok(
            timesheetImport.previewImportTimesheet(user.getCompany().getId(), user.getId(), file, view::timesheetRowsFor));
    }

    @PostMapping("/import-timesheet")
    public ResponseEntity<Map<String, Integer>> importTimesheet(@RequestParam("file") MultipartFile file,
        @AuthenticationPrincipal User user) {
        requirePermission(user, "ATTENDANCE_MANAGE");
        requirePermission(user, "ATTENDANCE_APPROVE"); // import bảng công ghi luôn trạng thái đã duyệt
        return ResponseEntity.ok(approval.importTimesheet(file, user));
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }
}
