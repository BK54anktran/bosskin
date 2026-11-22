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
import com.bosskin.service.excel.ExcelHistoryHelper;

import static com.bosskin.service.attendance.AttendanceExcelService.*;

/** Nhập bảng công từ Excel (xem trước + nhập thật), đọc sheet bảng công theo từng nhân viên. */
@Service
@RequiredArgsConstructor
public class AttendanceTimesheetImporter {

    private final AttendanceRepository attendanceRepo;
    private final PeriodLockService periodLockService;
    private final EmployeeRepository employeeRepo;
    private final DeptScopeService deptScopeService;
    private final ShiftAssignmentRepository shiftAssignmentRepo;
    private final ExcelI18n excelI18n;
    private final ExcelHistoryHelper historyHelper;
    private final AttendanceExcelService base;

    private List<TimesheetImportRow> readTimesheetSheet(MultipartFile file) {
        try (InputStream is = file.getInputStream();
             XSSFWorkbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();

            // Tự detect: row 0 là info row hay header row?
            // - Timesheet: row 0 = header, row 1 = info "EMP - Tên | date"
            // - Day view:  row 0 = info "Chấm công ngày: dd/MM/yyyy", row 1 = header
            Row row0 = sheet.getRow(0);
            if (row0 == null) return List.of();
            String row0First = fmt.formatCellValue(row0.getCell(0)).trim();
            // Day view: dòng 1 là header có cột "Nhân viên" / "Employee" (đầu cột theo ngôn ngữ lúc xuất)
            boolean isDayViewFormat = sheet.getRow(1) != null
                && col(headerIndex(sheet.getRow(1), fmt), "excel.col.attendance.employee") != null;
            LocalDate dayViewDate = isDayViewFormat ? findDate(row0First, sheet.getSheetName()) : null;

            Row headerRow = isDayViewFormat ? sheet.getRow(1) : sheet.getRow(0);
            if (headerRow == null) return List.of();

            // Info row chứa mã NV + from/to date (chỉ có ở timesheet format)
            String empCode = null;
            LocalDate periodFrom = null; // ngày bắt đầu kỳ lương — dùng để xác định tháng đúng
            if (!isDayViewFormat) {
                Row infoRow = sheet.getRow(1);
                if (infoRow != null) {
                    String info = fmt.formatCellValue(infoRow.getCell(0)).trim();
                    int dashIdx = info.indexOf(" - ");
                    if (dashIdx > 0) empCode = info.substring(0, dashIdx).trim();
                    // Parse from date: "... | 25/05/2026 → 24/06/2026"
                    int pipeIdx = info.indexOf("|");
                    if (pipeIdx >= 0) {
                        String datePart = info.substring(pipeIdx + 1).trim();
                        String fromStr = datePart.contains("→") ? datePart.substring(0, datePart.indexOf("→")).trim() : datePart.trim();
                        try { periodFrom = LocalDate.parse(fromStr, DateTimeFormatter.ofPattern("dd/MM/yyyy")); }
                        catch (Exception ignored) {}
                    }
                }
            }
            int dataStartRow = 2;

            // Đầu cột theo ngôn ngữ lúc xuất (vi / en) → khớp mọi bản dịch của key
            Map<String, Integer> colIdx = headerIndex(headerRow, fmt);
            Integer colNgay    = isDayViewFormat ? null : col(colIdx, "excel.col.attendance.date");
            Integer colCI      = col(colIdx, "excel.col.attendance.checkIn");
            Integer colCO      = col(colIdx, "excel.col.attendance.checkOut");
            Integer colBreak   = col(colIdx, "excel.col.attendance.breakTime");
            Integer colOtDay   = col(colIdx, "excel.col.attendance.otDay");
            Integer colOtNight = col(colIdx, "excel.col.attendance.otNight");
            Integer colDelete   = col(colIdx, "excel.col.attendance.delete");
            Integer colApproved = col(colIdx, "excel.col.attendance.approveStatus");
            // Cột Nhân viên (day view format)
            Integer colEmp     = isDayViewFormat ? col(colIdx, "excel.col.attendance.employee") : null;

            if (colNgay == null && colEmp == null) return List.of();

            List<TimesheetImportRow> result = new ArrayList<>();
            for (int r = dataStartRow; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;

                // Day view format: cột Nhân viên chứa "EMP - Tên\nPhòng ban"
                String rowEmpCode = empCode;
                if (colEmp != null) {
                    String empCell = fmt.formatCellValue(row.getCell(colEmp)).trim();
                    int dash = empCell.indexOf(" - ");
                    if (dash > 0) rowEmpCode = empCell.substring(0, dash).trim();
                    else if (!empCell.isBlank()) rowEmpCode = empCell.split("\n")[0].trim();
                }
                if (rowEmpCode == null || rowEmpCode.isBlank()) continue;

                // Parse ngày
                LocalDate date;
                if (isDayViewFormat) {
                    // Day view: ngày lấy từ dòng tiêu đề "… dd/MM/yyyy" (hoặc tên sheet "… dd-MM-yyyy")
                    if (dayViewDate == null) continue;
                    date = dayViewDate;
                } else {
                    // Timesheet: cột "Ngày" chứa số ngày trong tháng
                    if (colNgay == null) continue;
                    String dayStr = fmt.formatCellValue(row.getCell(colNgay)).trim();
                    if (dayStr.isBlank()) continue;
                    int dayOfMonth;
                    try { dayOfMonth = (int) Double.parseDouble(dayStr); }
                    catch (Exception e) { continue; }

                    if (periodFrom != null) {
                        // Xác định tháng đúng: nếu ngày >= cutoff (ngày bắt đầu kỳ) → tháng của periodFrom
                        // nếu ngày < cutoff → tháng tiếp theo
                        LocalDate candidate = periodFrom.withDayOfMonth(1);
                        // Thử xây ngày trong tháng periodFrom
                        try {
                            LocalDate d1 = periodFrom.withDayOfMonth(dayOfMonth);
                            // d1 phải >= periodFrom
                            date = !d1.isBefore(periodFrom) ? d1 : d1.plusMonths(1);
                        } catch (Exception e) {
                            // Ngày không hợp lệ trong tháng đó (vd 31/02) → tháng sau
                            try { date = candidate.plusMonths(1).withDayOfMonth(dayOfMonth); }
                            catch (Exception e2) { continue; }
                        }
                    } else {
                        // Fallback: dùng sheet name
                        LocalDate baseDate = parseBaseDateFromSheetName(sheet.getSheetName());
                        if (baseDate == null) continue;
                        try { date = LocalDate.of(baseDate.getYear(), baseDate.getMonthValue(), dayOfMonth); }
                        catch (Exception e) { continue; }
                    }
                }

                TimesheetImportRow ir = new TimesheetImportRow();
                ir.empCode      = rowEmpCode;
                ir.date         = date;
                ir.checkIn      = colCI      != null ? com.bosskin.util.TimeText.normalize(fmt.formatCellValue(row.getCell(colCI)).trim())      : null;
                ir.checkOut     = colCO      != null ? com.bosskin.util.TimeText.normalize(fmt.formatCellValue(row.getCell(colCO)).trim())      : null;
                ir.breakMinutes = colBreak   != null ? fmt.formatCellValue(row.getCell(colBreak)).trim()   : null;
                ir.otDayMinutes = colOtDay   != null ? fmt.formatCellValue(row.getCell(colOtDay)).trim()   : null;
                ir.otNightMinutes = colOtNight != null ? fmt.formatCellValue(row.getCell(colOtNight)).trim() : null;
                ir.deleteFlag   = colDelete  != null && !fmt.formatCellValue(row.getCell(colDelete)).trim().isEmpty();
                if (colApproved != null) {
                    String approvedVal = fmt.formatCellValue(row.getCell(colApproved)).trim().toLowerCase();
                    if (approvedVal.equals("true"))  ir.approved = true;
                    else if (approvedVal.equals("false")) ir.approved = false;
                    // blank = không đổi → null
                }

                boolean hasAnyCol = ir.deleteFlag || ir.approved != null
                    || ir.checkIn != null || ir.checkOut != null
                    || ir.breakMinutes != null || ir.otDayMinutes != null || ir.otNightMinutes != null;
                if (!hasAnyCol) continue;
                result.add(ir);
            }
            return result;
        } catch (IOException e) {
            throw new RuntimeException("error.excel.import_failed", e);
        }
    }

    private LocalDate parseBaseDateFromSheetName(String sheetName) {
        // "Chấm công MM-yyyy" / "Attendance MM-yyyy" (timesheet)
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})-(\\d{4})\\s*$").matcher(sheetName);
        if (!m.find()) return null;
        try { return LocalDate.of(Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)), 1); }
        catch (Exception e) { return null; }
    }

    /** Ngày dd/MM/yyyy trong dòng tiêu đề, không có thì dd-MM-yyyy trong tên sheet. */
    private static LocalDate findDate(String info, String sheetName) {
        for (String[] src : new String[][]{{info, "/"}, {sheetName, "-"}}) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d{1,2})" + src[1] + "(\\d{1,2})" + src[1] + "(\\d{4})").matcher(src[0]);
            if (m.find()) {
                try { return LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1))); }
                catch (Exception ignored) {}
            }
        }
        return null;
    }

    /** Đầu cột đã chuẩn hoá (bỏ xuống dòng, dấu " *", không phân biệt hoa thường) → chỉ số cột. */
    private static Map<String, Integer> headerIndex(Row headerRow, DataFormatter fmt) {
        Map<String, Integer> idx = new HashMap<>();
        for (int c = 0; c < headerRow.getLastCellNum(); c++) {
            Cell cell = headerRow.getCell(c);
            if (cell != null) idx.putIfAbsent(normHeader(fmt.formatCellValue(cell)), c);
        }
        return idx;
    }

    private static String normHeader(String s) {
        return s.replace("\n", " ").replaceAll("\\s+", " ").replaceAll("\\s*\\*\\s*$", "").trim().toLowerCase(Locale.ROOT);
    }

    /** NV → ngày → dòng bảng công hiện tại (ưu tiên dòng có bản ghi chấm công khi một ngày nhiều ca). */
    private Map<Long, Map<LocalDate, AttendanceDTO.TimesheetRow>> currentRows(List<TimesheetImportRow> rows,
            Map<String, com.bosskin.entity.employee.Employee> empMap, TimesheetSource source) {
        Map<Long, Map<LocalDate, AttendanceDTO.TimesheetRow>> out = new HashMap<>();
        if (source == null) return out;
        Map<String, List<LocalDate>> datesByEmp = new HashMap<>();
        for (TimesheetImportRow r : rows) datesByEmp.computeIfAbsent(r.empCode, k -> new ArrayList<>()).add(r.date);
        datesByEmp.forEach((code, dates) -> {
            com.bosskin.entity.employee.Employee emp = empMap.get(code);
            if (emp == null) return;
            LocalDate from = Collections.min(dates), to = Collections.max(dates);
            Map<LocalDate, AttendanceDTO.TimesheetRow> byDate = new HashMap<>();
            for (AttendanceDTO.TimesheetRow tr : source.rows(emp, from, to)) {
                AttendanceDTO.TimesheetRow prev = byDate.get(tr.getDate());
                if (prev == null || (prev.getAttendanceId() == null && tr.getAttendanceId() != null)) byDate.put(tr.getDate(), tr);
            }
            out.put(emp.getId(), byDate);
        });
        return out;
    }

    /** Giá trị đang có theo đúng cách file xuất ghi: check-in, check-out, giờ giải lao, tăng ca ngày, tăng ca đêm. */
    private String[] currentValues(AttendanceDTO.TimesheetRow r) {
        if (r == null) return new String[]{"", "", "", "", ""};
        String ci = r.getOverrideCheckIn() != null ? r.getOverrideCheckIn().format(TIME_FMT)
            : (r.getCheckIn() != null ? r.getCheckIn().format(TIME_FMT) : "");
        String co = r.getOverrideCheckOut() != null ? r.getOverrideCheckOut().format(TIME_FMT)
            : (r.getCheckOut() != null ? r.getCheckOut().format(TIME_FMT) : "");
        String br = r.getBreakMinutes() > 0 ? formatMins(r.getBreakMinutes()) : "";
        double otDay = r.getOverrideOtDayMinutes() != null ? r.getOverrideOtDayMinutes() / 60.0 : r.getOtDayHours();
        double otNight = r.getOverrideOtNightMinutes() != null ? r.getOverrideOtNightMinutes() / 60.0 : r.getOtNightHours();
        return new String[]{ci, co, br, otDay > 0 ? formatHours(otDay) : "", otNight > 0 ? formatHours(otNight) : ""};
    }

    /** Bản sao dòng file, ô nào trùng giá trị đang có thì bỏ (null = không đổi). */
    private TimesheetImportRow onlyChanged(TimesheetImportRow r, AttendanceDTO.TimesheetRow cur, Attendance att) {
        String[] v = currentValues(cur);
        TimesheetImportRow o = new TimesheetImportRow();
        o.empCode = r.empCode;
        o.date = r.date;
        o.deleteFlag = r.deleteFlag;
        o.checkIn = differs(r.checkIn, v[0]);
        o.checkOut = differs(r.checkOut, v[1]);
        o.breakMinutes = differs(r.breakMinutes, v[2]);
        o.otDayMinutes = differs(r.otDayMinutes, v[3]);
        o.otNightMinutes = differs(r.otNightMinutes, v[4]);
        o.approved = att == null || (r.approved != null && r.approved != att.isApproved()) ? r.approved : null;
        return o;
    }

    private static String differs(String value, String current) {
        if (value == null) return null;
        String v = value.trim();
        if (v.matches("\\d:\\d{2}")) v = "0" + v;      // Excel có thể bỏ số 0 đầu ("8:05")
        return v.equals(current) ? null : v;
    }

    private static boolean hasChange(TimesheetImportRow r, Attendance att) {
        return r.checkIn != null || r.checkOut != null || r.breakMinutes != null
            || r.otDayMinutes != null || r.otNightMinutes != null
            || (r.approved != null && att != null && r.approved != att.isApproved());
    }

    private Integer col(Map<String, Integer> colIdx, String key) {
        for (String v : excelI18n.allValues(key)) {
            Integer i = colIdx.get(normHeader(v));
            if (i != null) return i;
        }
        return null;
    }

    @Transactional(readOnly = true)
    private static class TimesheetImportRow {
        String empCode;
        LocalDate date;
        String checkIn;
        String checkOut;
        String breakMinutes;
        String otDayMinutes;
        String otNightMinutes;
        boolean deleteFlag;
        Boolean approved; // null = không đổi, true = duyệt, false = bỏ duyệt
    }

    public List<AttendanceDiff> previewImportTimesheet(Long companyId, Long userId, MultipartFile file, TimesheetSource source) {
        List<TimesheetImportRow> rows = readTimesheetSheet(file);
        if (rows.isEmpty()) return List.of();

        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "ATTENDANCE_VIEW");
        Map<String, com.bosskin.entity.employee.Employee> empMap = employeeRepo.findAllByCompanyIdFetchDepartment(companyId)
            .stream()
            .filter(e -> scopeIds.isEmpty() || (e.getDepartment() != null && scopeIds.contains(e.getDepartment().getId())))
            .collect(Collectors.toMap(com.bosskin.entity.employee.Employee::getEmployeeCode, e -> e, (a, b) -> a));

        Set<LocalDate> dates = rows.stream().map(r -> r.date).collect(Collectors.toSet());
        LocalDate minDate = dates.stream().min(Comparator.naturalOrder()).orElseThrow();
        LocalDate maxDate = dates.stream().max(Comparator.naturalOrder()).orElseThrow();
        List<Attendance> existing = attendanceRepo.findByCompanyAndDateRange(companyId, minDate, maxDate);
        Map<Long, Map<LocalDate, Attendance>> existingMap = new HashMap<>();
        for (Attendance a : existing) {
            existingMap.computeIfAbsent(a.getEmployee().getId(), k -> new HashMap<>()).put(a.getDate(), a);
        }

        DateTimeFormatter ddMM = DateTimeFormatter.ofPattern("dd/MM");
        Map<Long, Map<LocalDate, AttendanceDTO.TimesheetRow>> current = currentRows(rows, empMap, source);
        List<AttendanceDiff> result = new ArrayList<>();
        for (TimesheetImportRow fileRow : rows) {
            com.bosskin.entity.employee.Employee emp = empMap.get(fileRow.empCode);
            TimesheetImportRow row = emp == null ? fileRow : onlyChanged(fileRow,
                current.getOrDefault(emp.getId(), Map.of()).get(fileRow.date),
                existingMap.getOrDefault(emp.getId(), Map.of()).get(fileRow.date));
            if (emp == null) {
                result.add(AttendanceDiff.builder().action("CREATE").code(row.empCode)
                    .name(row.empCode + " — " + row.date.format(ddMM))
                    .changes(List.of()).warnings(List.of("error.employee.not_found|" + row.empCode)).build());
                continue;
            }
            Attendance att = existingMap.getOrDefault(emp.getId(), Map.of()).get(row.date);
            String label = emp.getFullName() + " — " + row.date.format(ddMM);

            if (row.deleteFlag) {
                if (att == null || att.isDeleted()) continue;
                result.add(AttendanceDiff.builder().action("DELETE").code(row.empCode).name(label)
                    .changes(List.of(new FieldChange("Chấm công", base.formatCellValue(att), "XÓA")))
                    .warnings(List.of()).build());
                continue;
            }

            List<FieldChange> changes = new ArrayList<>();
            // onlyChanged đã bỏ các ô trùng giá trị đang có (như file xuất) → ô còn lại là thay đổi thật
            String[] cur = currentValues(current.getOrDefault(emp.getId(), Map.of()).get(row.date));
            if (row.checkIn     != null)
                changes.add(new FieldChange("Check-in",      cur[0], row.checkIn));
            if (row.checkOut    != null)
                changes.add(new FieldChange("Check-out",     cur[1], row.checkOut));
            if (row.breakMinutes  != null)
                changes.add(new FieldChange("Giờ giải lao", cur[2], row.breakMinutes));
            if (row.otDayMinutes  != null)
                changes.add(new FieldChange("Tăng ca ngày", cur[3], row.otDayMinutes));
            if (row.otNightMinutes != null)
                changes.add(new FieldChange("Tăng ca đêm",  cur[4], row.otNightMinutes));
            if (row.approved != null && att != null && row.approved != att.isApproved())
                changes.add(new FieldChange("Trạng thái duyệt",
                    att.isApproved() ? "true" : "false", row.approved ? "true" : "false"));

            if (changes.isEmpty() && att != null) continue;
            if (changes.isEmpty() && att == null) continue; // row trống, không có gì để tạo
            String action = att == null ? "CREATE" : "UPDATE";
            result.add(AttendanceDiff.builder().action(action).code(row.empCode).name(label)
                .changes(changes).warnings(List.of()).build());
        }
        return result;
    }

    @Transactional
    public TimesheetImportResult importTimesheet(Long companyId, Long userId, MultipartFile file, TimesheetSource source) {
        List<TimesheetImportRow> rows = readTimesheetSheet(file);
        if (rows.isEmpty()) return new TimesheetImportResult(Map.of("created", 0, "updated", 0, "deleted", 0, "skipped", 0), List.of());

        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "ATTENDANCE_VIEW");
        Map<String, com.bosskin.entity.employee.Employee> empMap = employeeRepo.findAllByCompanyIdFetchDepartment(companyId)
            .stream()
            .filter(e -> scopeIds.isEmpty() || (e.getDepartment() != null && scopeIds.contains(e.getDepartment().getId())))
            .collect(Collectors.toMap(com.bosskin.entity.employee.Employee::getEmployeeCode, e -> e, (a, b) -> a));

        Set<LocalDate> dates = rows.stream().map(r -> r.date).collect(Collectors.toSet());
        LocalDate minDate = dates.stream().min(Comparator.naturalOrder()).orElseThrow();
        LocalDate maxDate = dates.stream().max(Comparator.naturalOrder()).orElseThrow();
        periodLockService.requireOpen(companyId, minDate, maxDate);
        List<Attendance> existing = attendanceRepo.findByCompanyAndDateRange(companyId, minDate, maxDate);
        Map<Long, Map<LocalDate, Attendance>> existingMap = new HashMap<>();
        for (Attendance a : existing) {
            existingMap.computeIfAbsent(a.getEmployee().getId(), k -> new HashMap<>()).put(a.getDate(), a);
        }

        // Load shift assignments cho toàn bộ date range — key: employeeId -> Set<date>
        List<com.bosskin.entity.shift.ShiftAssignment> allShiftAssignments =
            shiftAssignmentRepo.findByCompanyAndDateRange(companyId, minDate, maxDate);
        Map<Long, Set<LocalDate>> shiftDatesByEmployee = new HashMap<>();
        for (com.bosskin.entity.shift.ShiftAssignment sa : allShiftAssignments) {
            shiftDatesByEmployee
                .computeIfAbsent(sa.getEmployee().getId(), k -> new HashSet<>())
                .add(sa.getWorkDate());
        }

        List<Long> approveIds = new ArrayList<>();

        int created = 0, updated = 0, deleted = 0, skipped = 0;
        // toSave: entities to batch-persist; approveFlags[i] = shouldApprove for toSave[i]
        List<Attendance> toSave = new ArrayList<>();
        List<Boolean> approveFlags = new ArrayList<>();

        Map<Long, Map<LocalDate, AttendanceDTO.TimesheetRow>> current = currentRows(rows, empMap, source);
        for (TimesheetImportRow fileRow : rows) {
            com.bosskin.entity.employee.Employee emp = empMap.get(fileRow.empCode);
            if (emp == null) { skipped++; continue; }
            try {
                Attendance att = existingMap.getOrDefault(emp.getId(), Map.of()).get(fileRow.date);
                // Chỉ ghi ô đã đổi so với giá trị đang có — nhập lại nguyên file không sửa gì
                TimesheetImportRow row = onlyChanged(fileRow,
                    current.getOrDefault(emp.getId(), Map.of()).get(fileRow.date), att);
                if (row.deleteFlag) {
                    if (att == null || att.isDeleted()) { skipped++; continue; }
                    att.setDeleted(true);
                    att.setDeletedAt(com.bosskin.core.CompanyZone.now());
                    toSave.add(att); approveFlags.add(false);
                    deleted++; continue;
                }
                if (att == null) {
                    if (!hasChange(row, null)) continue;     // như xem trước: không có ô nào đổi → không tạo
                    boolean hasCheckIn = row.checkIn != null && !row.checkIn.isBlank();
                    boolean hasCheckOut = row.checkOut != null && !row.checkOut.isBlank();
                    boolean hasShift = shiftDatesByEmployee
                        .getOrDefault(emp.getId(), Set.of())
                        .contains(row.date);
                    if (!hasCheckIn && !hasCheckOut && !hasShift) { skipped++; continue; }
                    Attendance.AttendanceBuilder b = Attendance.builder()
                        .employee(emp).date(row.date).deleted(false).approved(false)
                        .status(null);
                    applyTimesheetRow(b, row);
                    Attendance built = b.build();
                    applyTimesheetOverrideTimes(built, row); // giờ sửa tay cần ngày công + ca → đặt sau khi dựng
                    toSave.add(built);
                    approveFlags.add(row.approved != null && row.approved);
                    created++;
                } else {
                    if (!hasChange(row, att)) continue;
                    boolean wasApproved = att.isApproved();
                    if (wasApproved) {
                        att.setApproved(false);
                        att.setApprovedAt(null); att.setApprovedBy(null);
                        att.setSnapActualHours(null); att.setSnapDayHours(null);
                        att.setSnapDayOt(null); att.setSnapNightHours(null);
                        att.setSnapNightOt(null); att.setWorkFlags(null);
                        // A5: giữ trạng thái; duyệt lại sẽ tính lại
                    }
                    applyTimesheetRowToExisting(att, row);
                    boolean shouldApprove = row.approved != null ? row.approved : wasApproved;
                    toSave.add(att); approveFlags.add(shouldApprove);
                    updated++;
                }
            } catch (Exception e) { skipped++; }
        }

        // Batch save tất cả → lấy IDs cho approval tasks
        List<Attendance> saved = attendanceRepo.saveAll(toSave);
        for (int i = 0; i < saved.size(); i++) {
            if (Boolean.TRUE.equals(approveFlags.get(i))) {
                approveIds.add(saved.get(i).getId());
            }
        }
        Map<String, Integer> result = Map.of("created", created, "updated", updated, "deleted", deleted, "skipped", skipped);
        historyHelper.save(companyId, userId, HistoryType.IMPORT, "attendance",
                "timesheet-import.xlsx", file.isEmpty() ? new byte[0] : readBytes(file),
                created + updated, 0, skipped);
        return new TimesheetImportResult(result, approveIds);
    }

    private void applyTimesheetOverrideTimes(Attendance att, TimesheetImportRow row) {
        base.applyShiftHint(att);
        LocalTime in = null, out = null;
        if (row.checkIn != null && !row.checkIn.isBlank())
            try { in = LocalTime.parse(com.bosskin.util.TimeText.normalize(row.checkIn.trim()), TIME_FMT); } catch (Exception ignored) {}
        if (row.checkOut != null && !row.checkOut.isBlank())
            try { out = LocalTime.parse(com.bosskin.util.TimeText.normalize(row.checkOut.trim()), TIME_FMT); } catch (Exception ignored) {}
        att.setOverrideTimes(in, out);
    }

    private void applyTimesheetRow(Attendance.AttendanceBuilder b, TimesheetImportRow row) {
        if (row.breakMinutes != null && !row.breakMinutes.isBlank())
            try { b.overrideBreakMinutes(parseDurationToMinutes(row.breakMinutes)); } catch (Exception ignored) {}
        if (row.otDayMinutes != null && !row.otDayMinutes.isBlank())
            try { b.overrideOtDayMinutes(parseDurationToMinutes(row.otDayMinutes)); } catch (Exception ignored) {}
        if (row.otNightMinutes != null && !row.otNightMinutes.isBlank())
            try { b.overrideOtNightMinutes(parseDurationToMinutes(row.otNightMinutes)); } catch (Exception ignored) {}
    }

    private void applyTimesheetRowToExisting(Attendance att, TimesheetImportRow row) {
        // approved được xử lý riêng qua doApprove() trong controller — không set ở đây
        base.applyShiftHint(att);
        if (row.checkIn != null) {
            if (row.checkIn.isBlank()) att.setOverrideCheckIn(null);
            else try { att.setOverrideCheckIn(LocalTime.parse(com.bosskin.util.TimeText.normalize(row.checkIn.trim()), TIME_FMT)); } catch (Exception ignored) {}
        }
        if (row.checkOut != null) {
            if (row.checkOut.isBlank()) att.setOverrideCheckOut(null);
            else try { att.setOverrideCheckOut(LocalTime.parse(com.bosskin.util.TimeText.normalize(row.checkOut.trim()), TIME_FMT)); } catch (Exception ignored) {}
        }
        if (row.breakMinutes != null) {
            if (row.breakMinutes.isBlank()) att.setOverrideBreakMinutes(null);
            else try { att.setOverrideBreakMinutes(parseDurationToMinutes(row.breakMinutes)); } catch (Exception ignored) {}
        }
        if (row.otDayMinutes != null) {
            if (row.otDayMinutes.isBlank()) att.setOverrideOtDayMinutes(null);
            else try { att.setOverrideOtDayMinutes(parseDurationToMinutes(row.otDayMinutes)); } catch (Exception ignored) {}
        }
        if (row.otNightMinutes != null) {
            if (row.otNightMinutes.isBlank()) att.setOverrideOtNightMinutes(null);
            else try { att.setOverrideOtNightMinutes(parseDurationToMinutes(row.otNightMinutes)); } catch (Exception ignored) {}
        }
    }
}
