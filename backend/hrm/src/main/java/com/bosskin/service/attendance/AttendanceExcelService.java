package com.bosskin.service.attendance;

import com.bosskin.dto.attendance.AttendanceDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.excel.ExcelHistory.HistoryType;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.util.ExcelI18n;
import com.bosskin.util.ExcelUtils;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.Arrays;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.employee.EmployeeScopeGuard;
import com.bosskin.service.excel.UniversalExcelService;

@Service
@RequiredArgsConstructor
public class AttendanceExcelService {

    private final AttendanceRepository attendanceRepo;
    private final PeriodLockService periodLockService;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository deptRepo;
    private final DeptScopeService deptScopeService;
    private final com.bosskin.repository.account.UserRepository userRepo;
    private final ShiftAssignmentRepository shiftAssignmentRepo;

    static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    static final DateTimeFormatter SHEET_DATE_FMT = DateTimeFormatter.ofPattern("MM-yyyy");
    static final String[] WEEKDAY_VI = {"CN", "T2", "T3", "T4", "T5", "T6", "T7"};

    static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // ── Universal Export (for UniversalExcelService) ─────────────────────────

    @Transactional(readOnly = true)
    public List<AttendanceDTO.ImportRow> loadAllForExport(Long companyId, Long userId,
                                                           Map<String, String> filters) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "ATTENDANCE_VIEW");

        String deptCodesRaw = filters.getOrDefault("departmentCodes", "");
        if (!deptCodesRaw.isBlank()) {
            Set<Long> pickedIds = Arrays.stream(deptCodesRaw.split(","))
                .map(String::trim).filter(c -> !c.isEmpty())
                .map(code -> deptRepo.findByCodeAndCompanyId(code, companyId))
                .filter(Optional::isPresent).map(opt -> opt.get().getId())
                .collect(Collectors.toSet());
            if (pickedIds.isEmpty()) return List.of();
            final Set<Long> scope = scopeIds;
            scopeIds = scope.isEmpty() ? pickedIds
                : pickedIds.stream().filter(scope::contains).collect(Collectors.toSet());
            if (scopeIds.isEmpty()) return List.of();
        }

        // Date range: default current month
        LocalDate from;
        LocalDate to;
        String yearStr  = filters.getOrDefault("year",  "");
        String monthStr = filters.getOrDefault("month", "");
        if (!yearStr.isBlank() && !monthStr.isBlank()) {
            try {
                int y = Integer.parseInt(yearStr.trim());
                int m = Integer.parseInt(monthStr.trim());
                from = LocalDate.of(y, m, 1);
                to   = from.withDayOfMonth(from.lengthOfMonth());
            } catch (Exception e) {
                from = com.bosskin.core.CompanyZone.today().withDayOfMonth(1);
                to   = from.withDayOfMonth(from.lengthOfMonth());
            }
        } else {
            from = com.bosskin.core.CompanyZone.today().withDayOfMonth(1);
            to   = from.withDayOfMonth(from.lengthOfMonth());
        }

        final Set<Long> finalScopeIds = scopeIds;
        Long deptId = null;
        if (finalScopeIds.size() == 1) deptId = finalScopeIds.iterator().next();

        List<Attendance> list;
        if (!finalScopeIds.isEmpty() && deptId == null) {
            list = attendanceRepo.findByCompanyAndDateRange(companyId, from, to)
                .stream()
                .filter(a -> a.getEmployee() != null
                    && a.getEmployee().getDepartment() != null
                    && finalScopeIds.contains(a.getEmployee().getDepartment().getId()))
                .collect(Collectors.toList());
        } else {
            list = attendanceRepo.findByCompanyAndDateRangeAndDept(companyId, from, to, deptId);
        }

        String statusFilter = filters.getOrDefault("status", "");
        if (!statusFilter.isBlank() && !statusFilter.equals("ALL")) {
            Attendance.Status s;
            try { s = Attendance.Status.valueOf(statusFilter.trim()); } catch (Exception e) { s = null; }
            final Attendance.Status fs = s;
            if (fs != null) list = list.stream().filter(a -> fs.equals(a.getStatus())).collect(Collectors.toList());
        }

        String empCode = filters.getOrDefault("employeeCode", "").trim();
        if (!empCode.isBlank()) {
            list = list.stream()
                .filter(a -> a.getEmployee() != null && empCode.equalsIgnoreCase(a.getEmployee().getEmployeeCode()))
                .collect(Collectors.toList());
        }

        // Filter: search (comma-separated employee codes từ pick)
        String searchRaw = filters.getOrDefault("search", "").trim();
        if (!searchRaw.isBlank()) {
            Set<String> codes = Arrays.stream(searchRaw.split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
            list = list.stream()
                .filter(a -> a.getEmployee() != null && codes.contains(a.getEmployee().getEmployeeCode()))
                .collect(Collectors.toList());
        }

        return list.stream().map(this::toUniversalRow).collect(Collectors.toList());
    }

    private AttendanceDTO.ImportRow toUniversalRow(Attendance a) {
        Employee emp = a.getEmployee();
        var row = new AttendanceDTO.ImportRow();
        row.setDate(a.getDate() != null ? a.getDate().format(DATE_FMT) : "");
        row.setEmployeeCode(emp != null ? nvlStr(emp.getEmployeeCode()) : "");
        row.setEmployeeName(emp != null ? nvlStr(emp.getFullName()) : "");
        row.setDepartmentName(emp != null && emp.getDepartment() != null
            ? nvlStr(emp.getDepartment().getName()) : "");
        row.setStatus(a.getStatus() != null ? a.getStatus().name() : "");
        row.setCheckIn(a.getCheckIn() != null ? a.getCheckIn().toLocalTime().format(TIME_FMT) : "");
        row.setCheckOut(a.getCheckOut() != null ? a.getCheckOut().toLocalTime().format(TIME_FMT) : "");
        row.setNote(nvlStr(a.getNote()));
        row.setOverrideCheckIn(a.getOverrideCheckIn() != null ? a.getOverrideCheckIn().format(TIME_FMT) : "");
        row.setOverrideCheckOut(a.getOverrideCheckOut() != null ? a.getOverrideCheckOut().format(TIME_FMT) : "");
        row.setOverrideBreakMinutes(a.getOverrideBreakMinutes() != null ? String.valueOf(a.getOverrideBreakMinutes()) : "");
        row.setOverrideOtDayMinutes(a.getOverrideOtDayMinutes() != null ? String.valueOf(a.getOverrideOtDayMinutes()) : "");
        row.setOverrideOtNightMinutes(a.getOverrideOtNightMinutes() != null ? String.valueOf(a.getOverrideOtNightMinutes()) : "");
        row.setSnapActualHours(a.getSnapActualHours() != null ? String.format("%.2f", a.getSnapActualHours()) : "");
        row.setSnapDayOt(a.getSnapDayOt() != null ? String.format("%.2f", a.getSnapDayOt()) : "");
        row.setSnapNightOt(a.getSnapNightOt() != null ? String.format("%.2f", a.getSnapNightOt()) : "");
        row.setApproved(a.isApproved() ? "true" : "false");
        return row;
    }

    // ── Universal Import (for UniversalExcelService) ─────────────────────────

    @Transactional
    public SheetImportResult.RowResult previewUniversalRow(Long companyId, Long userId,
                                                            AttendanceDTO.ImportRow row,
                                                            ImportCommand cmd) {
        try {
            validateUniversalRow(row);
            Employee emp = resolveEmployee(companyId, row.getEmployeeCode());
            LocalDate date = parseDateStr(row.getDate());
            Optional<Attendance> existing = attendanceRepo.findByEmployeeIdAndDate(emp.getId(), date)
                .stream().findFirst();
            return switch (cmd) {
                case CREATE -> existing.isPresent()
                    ? SheetImportResult.RowResult.warn(0, "warning.attendance.already_exists")
                    : SheetImportResult.RowResult.ok(0);
                case UPDATE -> existing.isEmpty()
                    ? SheetImportResult.RowResult.warn(0, "warning.attendance.not_found")
                    : SheetImportResult.RowResult.ok(0);
                case MERGE  -> existing.isEmpty()
                    ? SheetImportResult.RowResult.ok(0)
                    : attendanceNoChange(existing.get(), row)
                        ? SheetImportResult.RowResult.of(0, "OK", "preview.noChange")
                        : SheetImportResult.RowResult.ok(0);
                case DELETE -> existing.isEmpty()
                    ? SheetImportResult.RowResult.warn(0, "warning.attendance.not_found")
                    : SheetImportResult.RowResult.ok(0);
            };
        } catch (Exception e) {
            return SheetImportResult.RowResult.error(0, e.getMessage());
        }
    }

    @Transactional
    public boolean importUniversalRow(Long companyId, Long userId, AttendanceDTO.ImportRow row,
                                       ImportCommand cmd, Set<String> presentColumns) {
        validateUniversalRow(row);
        Employee emp  = resolveEmployee(companyId, row.getEmployeeCode());
        LocalDate date = parseDateStr(row.getDate());
        periodLockService.requireOpen(companyId, date);
        Optional<Attendance> existing = attendanceRepo.findByEmployeeIdAndDate(emp.getId(), date)
            .stream().findFirst();
        requireImportAccess(userId, emp);

        if (cmd == ImportCommand.DELETE) {
            // Giống DELETE /attendances: dòng đã duyệt không xoá được
            if (existing.isPresent() && existing.get().isApproved()) {
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "error.attendance.already_approved");
            }
            existing.ifPresent(a -> { a.setDeleted(true); attendanceRepo.save(a); });
            return existing.isPresent();
        }
        if (cmd == ImportCommand.CREATE && existing.isPresent()) return false;

        Attendance a = existing.orElseGet(() -> Attendance.builder().employee(emp).date(date).build());

        if (hasCol(presentColumns, "excel.col.attendance.status") && notBlank(row.getStatus()))
            try { a.setStatus(Attendance.Status.valueOf(row.getStatus().trim().toUpperCase())); } catch (Exception ignored) {}
        if (hasCol(presentColumns, "excel.col.attendance.checkIn") && notBlank(row.getCheckIn()))
            a.setCheckIn(date.atTime(parseTimeStr(row.getCheckIn())));
        if (hasCol(presentColumns, "excel.col.attendance.checkOut") && notBlank(row.getCheckOut()))
            a.setCheckOut(date.atTime(parseTimeStr(row.getCheckOut())));
        if (hasCol(presentColumns, "excel.col.attendance.note") && row.getNote() != null)
            a.setNote(row.getNote());
        applyShiftHint(a);
        if (hasCol(presentColumns, "excel.col.attendance.overrideCheckIn") && notBlank(row.getOverrideCheckIn()))
            a.setOverrideCheckIn(parseTimeStr(row.getOverrideCheckIn()));
        if (hasCol(presentColumns, "excel.col.attendance.overrideCheckOut") && notBlank(row.getOverrideCheckOut()))
            a.setOverrideCheckOut(parseTimeStr(row.getOverrideCheckOut()));
        if (hasCol(presentColumns, "excel.col.attendance.overrideBreakMinutes") && notBlank(row.getOverrideBreakMinutes()))
            try { a.setOverrideBreakMinutes(Integer.parseInt(row.getOverrideBreakMinutes().trim())); } catch (Exception ignored) {}
        if (hasCol(presentColumns, "excel.col.attendance.overrideOtDayMinutes") && notBlank(row.getOverrideOtDayMinutes()))
            try { a.setOverrideOtDayMinutes(Integer.parseInt(row.getOverrideOtDayMinutes().trim())); } catch (Exception ignored) {}
        if (hasCol(presentColumns, "excel.col.attendance.overrideOtNightMinutes") && notBlank(row.getOverrideOtNightMinutes()))
            try { a.setOverrideOtNightMinutes(Integer.parseInt(row.getOverrideOtNightMinutes().trim())); } catch (Exception ignored) {}

        attendanceRepo.save(a);
        return true;
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    /** Nhập Excel cũng phải nằm trong phạm vi ATTENDANCE_VIEW và không được sửa công của chính mình (như các API sửa / xoá công). */
    private void requireImportAccess(Long userId, Employee target) {
        if (userId == null) return; // system admin impersonate
        com.bosskin.entity.account.User caller = userRepo.findById(userId).orElseThrow(() ->
            new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied"));
        Long selfEmployeeId = caller.getEmployeeId();
        if (selfEmployeeId != null && selfEmployeeId.equals(target.getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.attendance.cannot_approve_own");
        }
        if (!EmployeeScopeGuard.inScope(deptScopeService.resolvedScopes(userId, "ATTENDANCE_VIEW"), target, selfEmployeeId)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.department_scope");
        }
    }

    private void validateUniversalRow(AttendanceDTO.ImportRow row) {
        if (row.getDate() == null || row.getDate().isBlank())
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.attendance.date_required");
        if (row.getEmployeeCode() == null || row.getEmployeeCode().isBlank())
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.employee.code_required");
        parseDateStr(row.getDate());
    }

    private Employee resolveEmployee(Long companyId, String code) {
        return employeeRepo.findByEmployeeCodeAndCompanyId(code.trim(), companyId)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "error.employee.not_found|" + code));
    }

    LocalDate parseDateStr(String s) {
        try { return LocalDate.parse(s.trim(), DATE_FMT); }
        catch (java.time.format.DateTimeParseException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.attendance.invalid_date|" + s);
        }
    }

    LocalTime parseTimeStr(String s) {
        try { return LocalTime.parse(com.bosskin.util.TimeText.normalize(s).trim(), TIME_FMT); }
        catch (java.time.format.DateTimeParseException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.attendance.invalid_time|" + s);
        }
    }

    private static boolean hasCol(Set<String> cols, String key) {
        return cols == null || cols.isEmpty() || cols.contains(key);
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private static String nvlStr(String s) { return s != null ? s : ""; }

    private boolean attendanceNoChange(Attendance a, AttendanceDTO.ImportRow row) {
        String rowStatus = row.getStatus() != null ? row.getStatus().trim() : "";
        String curStatus = a.getStatus() != null ? a.getStatus().name() : "";
        if (!rowStatus.isEmpty() && !rowStatus.equalsIgnoreCase(curStatus)) return false;
        if (!nvlStr(row.getNote()).equals(nvlStr(a.getNote()))) return false;
        if (!eqOverrideTime(row.getOverrideCheckIn(),  a.getOverrideCheckIn()))  return false;
        if (!eqOverrideTime(row.getOverrideCheckOut(), a.getOverrideCheckOut())) return false;
        if (!eqOverrideInt(row.getOverrideBreakMinutes(),    a.getOverrideBreakMinutes()))    return false;
        if (!eqOverrideInt(row.getOverrideOtDayMinutes(),    a.getOverrideOtDayMinutes()))    return false;
        if (!eqOverrideInt(row.getOverrideOtNightMinutes(),  a.getOverrideOtNightMinutes()))  return false;
        return true;
    }

    private boolean eqOverrideTime(String rowVal, java.time.LocalTime curVal) {
        if (rowVal == null || rowVal.isBlank()) return curVal == null;
        try { return parseTimeStr(rowVal).equals(curVal); } catch (Exception e) { return false; }
    }

    private boolean eqOverrideInt(String rowVal, Integer curVal) {
        if (rowVal == null || rowVal.isBlank()) return curVal == null;
        try { return Integer.parseInt(rowVal.trim()) == (curVal != null ? curVal : 0); } catch (Exception e) { return false; }
    }

    // ── Export ──────────────────────────────────────────────────────────────

    String formatCellValue(Attendance att) {
        if (att == null) return "";
        if (att.getStatus() == Attendance.Status.LEAVE) return "LEAVE";
        if (att.getStatus() == Attendance.Status.ABSENT) return "ABSENT";

        // Prefer override check-in/out, fall back to actual
        LocalTime ci = att.getOverrideCheckIn();
        LocalTime co = att.getOverrideCheckOut();
        if (ci == null && att.getCheckIn() != null)  ci = att.getCheckIn().toLocalTime();
        if (co == null && att.getCheckOut() != null) co = att.getCheckOut().toLocalTime();

        if (ci != null && co != null) return ci.format(TIME_FMT) + "~" + co.format(TIME_FMT);
        if (ci != null) return ci.format(TIME_FMT) + "~";
        return att.getStatus() != null ? att.getStatus().name() : "";
    }

    // ── Export Timesheet (ngày × cột — giống màn hình Theo tháng) ────────────

    // ── Export Day View (1 sheet — nhiều NV × 1 ngày, giống màn hình Theo ngày) ─

    static void setCell(Row row, int col, String val, CellStyle cs) {
        Cell cell = row.createCell(col);
        if (val != null && !val.isEmpty()) cell.setCellValue(val);
        cell.setCellStyle(cs);
    }

    static String formatHours(double h) {
        int total = (int) Math.round(h * 60);
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    static String formatMins(int mins) {
        return String.format("%02d:%02d", mins / 60, mins % 60);
    }

    // ── Preview Import ──────────────────────────────────────────────────────

    /** Kết quả nhập bảng công: số liệu + danh sách dòng công cần duyệt tiếp (người gọi duyệt từng dòng trong giao dịch riêng). */
    public record TimesheetImportResult(Map<String, Integer> counts, List<Long> approveAttendanceIds) {}

    @Data @Builder
    public static class AttendanceDiff {
        private String action; // CREATE | UPDATE | NO_CHANGE
        private String code;   // employee code
        private String name;   // display label
        private List<FieldChange> changes;
        private List<String> warnings;
    }

    @Data @AllArgsConstructor
    public static class FieldChange {
        private String field;
        private String oldValue;
        private String newValue;
    }

    // ── Import ──────────────────────────────────────────────────────────────

    // ── Internal helpers ────────────────────────────────────────────────────

    // ── Import Timesheet (format dọc: hàng = ngày, cột = trường) ──────────────

    static String sanitizeSheetName(String name) {
        String sanitized = name.replaceAll("[/\\\\?*\\[\\]]", "-");
        return sanitized.length() > 31 ? sanitized.substring(0, 31) : sanitized;
    }

    /** Dòng bảng công hiện tại của một NV trong khoảng ngày (như màn hình / file xuất). */
    @FunctionalInterface
    public interface TimesheetSource {
        List<AttendanceDTO.TimesheetRow> rows(com.bosskin.entity.employee.Employee employee, LocalDate from, LocalDate to);
    }

    /** Bản ghi chưa gắn ca mà ngày đó nhân viên có đúng một ca → dùng ca đó để chọn ngày cho giờ sửa tay. */
    void applyShiftHint(Attendance att) {
        if (att.getShiftAssignment() != null || att.getEmployee() == null || att.getDate() == null) return;
        List<ShiftAssignment> day = shiftAssignmentRepo.findByEmployeeIdAndWorkDate(att.getEmployee().getId(), att.getDate())
            .stream().filter(x -> !x.isDeleted()).toList();
        if (day.size() == 1) att.setShiftHint(day.get(0).effectiveStartTime(), day.get(0).effectiveEndTime());
    }

    // Parse "HH:mm" hoặc số phút nguyên → phút
    static int parseDurationToMinutes(String val) {
        val = val.trim();
        if (val.contains(":")) {
            String[] p = val.split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        }
        return (int) Math.round(Double.parseDouble(val) * 60);
    }

    static void autoSizeAll(Sheet sheet, int numCols) {
        for (int c = 0; c < numCols; c++) {
            sheet.autoSizeColumn(c);
            int current = sheet.getColumnWidth(c);
            sheet.setColumnWidth(c, Math.min(current + 512, 65280));
        }
    }

    static byte[] readBytes(MultipartFile file) {
        try { return file.getBytes(); } catch (IOException e) { return new byte[0]; }
    }

}
