package com.bosskin.controller.report;

import com.bosskin.entity.account.User;
import com.bosskin.service.report.HrReportService;
import com.bosskin.service.report.AttendanceReportService;
import com.bosskin.service.report.PayrollReportService;
import com.bosskin.service.report.YearlyReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Locale;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.location.WorkLocationService;

/**
 * REST endpoints for HRM analytics reports.
 * All reports are exported to Excel. Permission required: report.view
 */
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final HrReportService hr;
    private final AttendanceReportService attendanceReport;
    private final PayrollReportService payrollReport;
    private final YearlyReportService yearlyReport;
    private final com.bosskin.service.company.DeptScopeService deptScopeService;
    private final com.bosskin.service.location.WorkLocationService workLocationService;

    private void checkPermission(User user) {
        if (!user.can("REPORT_VIEW")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    /**
     * Báo cáo xuất dữ liệu của module → cần thêm quyền xem module đó và tôn trọng phạm vi phòng ban
     * (trước đây chỉ kiểm REPORT_VIEW: người có quyền báo cáo tải được lương toàn công ty).
     * Phạm vi giới hạn → bắt buộc chọn một phòng ban trong phạm vi; chỉ-bản-thân → không xuất báo cáo.
     */
    private void checkModule(User user, String modulePerm, Long deptId) {
        checkPermission(user);
        if (user.getCompanyId() == null || !user.can(modulePerm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        java.util.Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), modulePerm);
        if (scope.isEmpty()) return; // toàn công ty
        if (deptId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.report.department_required");
        }
        if (!scope.contains(deptId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
        }
    }

    /** Employee headcount — all or filtered by department */
    @GetMapping("/employee-headcount")
    public ResponseEntity<byte[]> employeeHeadcount(
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "EMPLOYEE_VIEW", deptId);
        return hr.reportEmployeeHeadcount(user.getCompanyId(), user.getId(), deptId, locale);
    }

    /** New hires in a date range */
    @GetMapping("/new-hires")
    public ResponseEntity<byte[]> newHires(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "EMPLOYEE_VIEW", deptId);
        return hr.reportNewHires(user.getCompanyId(), user.getId(),
                parseDate(from), parseDate(to), deptId, locale);
    }

    /** Resigned employees in a date range */
    @GetMapping("/resigned")
    public ResponseEntity<byte[]> resigned(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "EMPLOYEE_VIEW", deptId);
        return hr.reportResigned(user.getCompanyId(), user.getId(),
                parseDate(from), parseDate(to), deptId, locale);
    }

    /** Tổng hợp chấm công: theo khoảng ngày {@code from}–{@code to}, hoặc (cũ) cả một tháng {@code year}+{@code month}. */
    @GetMapping("/attendance-summary")
    public ResponseEntity<byte[]> attendanceSummary(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "ATTENDANCE_VIEW", deptId);
        java.time.LocalDate[] r = reportRange(from, to, year, month);
        return attendanceReport.reportAttendanceSummary(user.getCompanyId(), user.getId(), r[0], r[1], deptId, locale);
    }

    /** Khoảng ngày của báo cáo: {@code from}+{@code to} (tối đa 92 ngày) hoặc {@code year}+{@code month}; thiếu / sai thì 400. */
    private java.time.LocalDate[] reportRange(String from, String to, Integer year, Integer month) {
        if (from != null || to != null) {
            if (from == null || to == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
            java.time.LocalDate f = parseDate(from), t = parseDate(to);
            if (t.isBefore(f) || java.time.temporal.ChronoUnit.DAYS.between(f, t) > 92) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
            }
            return new java.time.LocalDate[]{f, t};
        }
        if (year == null || month == null || month < 1 || month > 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        java.time.LocalDate f = java.time.LocalDate.of(year, month, 1);
        return new java.time.LocalDate[]{f, f.withDayOfMonth(f.lengthOfMonth())};
    }

    /** V35: phân ca theo địa điểm làm việc trong khoảng ngày (cần SHIFT_VIEW + WORK_LOCATION_VIEW, theo phạm vi phòng ban của ca). */
    @GetMapping("/work-locations")
    public ResponseEntity<byte[]> workLocations(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Long locationId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "SHIFT_VIEW", deptId);
        if (!user.can("WORK_LOCATION_VIEW") && !user.can("WORK_LOCATION_ASSIGN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        workLocationService.requireShiftEnabled(user);
        java.time.LocalDate f = parseDate(from), t = parseDate(to);
        if (t.isBefore(f) || java.time.temporal.ChronoUnit.DAYS.between(f, t) > 92) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        return attendanceReport.reportWorkLocations(user.getCompanyId(), user.getId(), f, t, deptId, locationId, locale);
    }

    /** Tổng hợp tăng ca: theo khoảng ngày {@code from}–{@code to}, hoặc (cũ) cả một tháng {@code year}+{@code month}. */
    @GetMapping("/overtime-summary")
    public ResponseEntity<byte[]> overtimeSummary(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "ATTENDANCE_VIEW", deptId);
        java.time.LocalDate[] r = reportRange(from, to, year, month);
        return attendanceReport.reportOvertimeSummary(user.getCompanyId(), user.getId(), r[0], r[1], deptId, locale);
    }

    /** Bước M: nhân viên tham gia bảo hiểm (MST / CCCD / sổ BHXH che nếu thiếu EMPLOYEE_SENSITIVE_VIEW) */
    @GetMapping("/insured-employees")
    public ResponseEntity<byte[]> insuredEmployees(
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "EMPLOYEE_VIEW", deptId);
        return payrollReport.reportInsuredEmployees(user.getCompanyId(), user.getId(), deptId, locale);
    }

    /** Bước M: người phụ thuộc giảm trừ gia cảnh */
    @GetMapping("/dependents")
    public ResponseEntity<byte[]> dependents(
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "EMPLOYEE_VIEW", deptId);
        return hr.reportDependents(user.getCompanyId(), user.getId(), deptId, locale);
    }

    /** Monthly payroll cost summary */
    @GetMapping("/payroll-summary")
    public ResponseEntity<byte[]> payrollSummary(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "PAYROLL_VIEW", deptId);
        return payrollReport.reportPayrollSummary(user.getCompanyId(), user.getId(),
                year, month, deptId, locale);
    }

    /** Yearly overview — all modules, with charts */
    @GetMapping("/yearly-overview")
    public ResponseEntity<byte[]> yearlyOverview(
            @RequestParam int year,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        // File gồm cả số liệu nhân sự và nghỉ phép nên cần đủ quyền xem của cả ba module
        checkModule(user, "PAYROLL_VIEW", deptId);
        checkModule(user, "EMPLOYEE_VIEW", deptId);
        checkModule(user, "LEAVE_VIEW", deptId);
        return yearlyReport.reportYearlyOverview(user.getCompanyId(), user.getId(),
                year, deptId, locale);
    }

    /** Leave balance summary per employee */
    @GetMapping("/leave-balance")
    public ResponseEntity<byte[]> leaveBalance(
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "LEAVE_VIEW", deptId);
        return attendanceReport.reportLeaveBalance(user.getCompanyId(), user.getId(), deptId, locale);
    }

    /** Leave usage in a date range */
    @GetMapping("/leave-usage")
    public ResponseEntity<byte[]> leaveUsage(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(required = false) Long deptId,
            @AuthenticationPrincipal User user,
            Locale locale) {
        checkModule(user, "LEAVE_VIEW", deptId);
        return attendanceReport.reportLeaveUsage(user.getCompanyId(), user.getId(),
                parseDate(from), parseDate(to), deptId, locale);
    }

    private LocalDate parseDate(String s) {
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            throw new ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST,
                "error.date.invalid_format");
        }
    }
}
