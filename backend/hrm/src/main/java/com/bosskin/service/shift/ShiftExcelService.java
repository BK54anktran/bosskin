package com.bosskin.service.shift;

import com.bosskin.dto.shift.ShiftDTO;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.shift.WorkShift;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.repository.shift.WorkShiftRepository;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelI18n;
import com.bosskin.util.ExcelUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.attendance.PeriodLockService;
import com.bosskin.service.excel.UniversalExcelService;
import com.bosskin.service.shift.WorkShiftService;

@Service
@RequiredArgsConstructor
public class ShiftExcelService {

    private final ShiftExcelExporter exporter;
    private final WorkShiftRepository shiftRepo;
    private final PeriodLockService periodLockService;
    private final DepartmentRepository deptRepo;
    private final WorkShiftService shiftService;
    private final ShiftAssignmentRepository assignRepo;
    private final com.bosskin.repository.employee.EmployeeRepository employeeRepo;
    private final DeptScopeService deptScopeService;
    private final ExcelI18n excelI18n;

    static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    // Import columns — i18n: match bất kỳ ngôn ngữ nào
    static final List<ExcelColumn<ShiftRow>> IMPORT_COLUMNS = List.of(
        ExcelColumn.ofI18n("excel.col.shift.code",      r -> r.code,       (r, v) -> r.code = v),
        ExcelColumn.ofI18n("excel.col.shift.name",      r -> r.name,       (r, v) -> r.name = v),
        ExcelColumn.ofI18n("excel.col.shift.startTime", r -> r.startTime,  (r, v) -> r.startTime = v),
        ExcelColumn.ofI18n("excel.col.shift.endTime",   r -> r.endTime,    (r, v) -> r.endTime = v),
        ExcelColumn.ofI18n("excel.col.shift.breakStart",r -> r.breakStart, (r, v) -> r.breakStart = v),
        ExcelColumn.ofI18n("excel.col.shift.breakEnd",  r -> r.breakEnd,   (r, v) -> r.breakEnd = v),
        ExcelColumn.ofI18n("excel.col.shift.groupName", r -> r.groupName,  (r, v) -> r.groupName = v),
        ExcelColumn.ofI18n("excel.col.shift.color",     r -> r.color,      (r, v) -> r.color = v),
        ExcelColumn.ofI18n("excel.col.shift.deptCodes", r -> r.deptCodes,  (r, v) -> r.deptCodes = v),
        ExcelColumn.ofI18n("excel.col.shift.shiftType", r -> r.shiftType,  (r, v) -> r.shiftType = v),
        ExcelColumn.ofI18n("excel.col.shift.requiredMinutes", r -> r.requiredMinutes, (r, v) -> r.requiredMinutes = v)
    );

    public static class ShiftRow {
        public String code, name, startTime, endTime, breakStart, breakEnd, groupName, color, deptCodes, shiftType, requiredMinutes;
    }

    static final DateTimeFormatter SHEET_DATE_FMT = DateTimeFormatter.ofPattern("MM-yyyy");
    static final String[] WEEKDAY_VI = {"CN", "T2", "T3", "T4", "T5", "T6", "T7"};

    // ─── Preview import ca làm ───────────────────────────────────────────────

    @lombok.Data @lombok.Builder
    public static class ShiftDiff {
        private String action; // CREATE | UPDATE | NO_CHANGE
        private String code;
        private String name;
        private java.util.List<FieldChange> changes;
        private java.util.List<String> warnings;
    }

    @lombok.Data @lombok.Builder
    public static class ImportPreviewBundle {
        private java.util.List<ShiftDiff> diffs;
        private java.util.List<String> sectionLabels;
        private java.util.List<Integer> sectionCounts;
    }

    @lombok.Data @lombok.AllArgsConstructor
    public static class FieldChange {
        private String field;
        private String oldValue;
        private String newValue;
    }

    @Transactional(readOnly = true)
    public List<ShiftDiff> previewImport(Long companyId, MultipartFile file) {
        String listSheet = findShiftListSheetName(file);
        if (listSheet == null) return List.of();
        List<ShiftRow> rows = ExcelUtils.importRowsByHeader(file, listSheet, IMPORT_COLUMNS, ShiftRow::new, excelI18n);
        Map<String, WorkShift> existingMap = shiftRepo.findByCompanyIdAndActiveTrue(companyId)
            .stream().collect(Collectors.toMap(WorkShift::getCode, s -> s, (a, b) -> a));

        List<ShiftDiff> result = new ArrayList<>();
        for (ShiftRow row : rows) {
            if (row.code == null || row.code.isBlank()) continue;
            if (row.name == null || row.name.isBlank()) continue;
            String code = row.code.trim();
            WorkShift existing = existingMap.get(code);
            List<FieldChange> changes = new ArrayList<>();
            List<String> warnings = new ArrayList<>();

            if (existing == null) {
                result.add(ShiftDiff.builder().action("CREATE").code(code).name(row.name.trim())
                    .changes(changes).warnings(warnings).build());
            } else {
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.shiftName"), existing.getName(), row.name);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.startTime"), fmt(existing.getStartTime()), row.startTime);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.endTime"), fmt(existing.getEndTime()), row.endTime);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.breakFrom"), fmt(existing.getBreakStart()), row.breakStart);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.breakTo"), fmt(existing.getBreakEnd()), row.breakEnd);
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.shiftGroup"), nvl(existing.getGroupName()), nvl(row.groupName));
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.color"), nvl(existing.getColor()), nvl(row.color));
                addChange(changes, com.bosskin.i18n.AppText.msg("import.field.department"),
                    existing.getDepartments().stream()
                        .map(Department::getCode)
                        .filter(Objects::nonNull)
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .collect(Collectors.joining(",")),
                    normalizeDeptCodes(row.deptCodes));
                result.add(ShiftDiff.builder()
                    .action(changes.isEmpty() ? "NO_CHANGE" : "UPDATE")
                    .code(code).name(row.name.trim())
                    .changes(changes).warnings(warnings).build());
            }
        }
        return result;
    }

    @Transactional
    public Map<String, Integer> importFromExcel(Long companyId, MultipartFile file) {
        String listSheet = findShiftListSheetName(file);
        if (listSheet == null) return Map.of("created", 0, "updated", 0);
        List<ShiftRow> rows = ExcelUtils.importRowsByHeader(file, listSheet, IMPORT_COLUMNS, ShiftRow::new, excelI18n);
        Map<String, Department> deptMap = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)
            .stream().collect(Collectors.toMap(Department::getCode, d -> d, (a, b) -> a));
        Map<String, WorkShift> existingMap = shiftRepo.findByCompanyIdAndActiveTrue(companyId)
            .stream().collect(Collectors.toMap(WorkShift::getCode, s -> s, (a, b) -> a));

        int created = 0, updated = 0;
        for (ShiftRow row : rows) {
            if (row.code == null || row.code.isBlank()) continue;
            if (row.name == null || row.name.isBlank()) continue;

            List<Long> deptIds = parseDeptIds(row.deptCodes, deptMap);
            ShiftDTO.ShiftRequest req = new ShiftDTO.ShiftRequest(
                row.name.trim(), row.code.trim(),
                parseTime(row.startTime), parseTime(row.endTime),
                parseTime(row.breakStart), parseTime(row.breakEnd),
                row.groupName != null && !row.groupName.isBlank() ? row.groupName.trim() : null,
                row.color != null && !row.color.isBlank() ? row.color.trim() : "#1976D2",
                deptIds
            ,
                parseShiftType(row.shiftType), parseIntOrNull(row.requiredMinutes));

            WorkShift existing = existingMap.get(row.code.trim());
            if (existing != null) { shiftService.updateShift(existing.getId(), companyId, req); updated++; }
            else { shiftService.createShift(companyId, req); created++; }
        }
        return Map.of("created", created, "updated", updated);
    }

    // ─── Import trực tiếp từ List<ShiftRow> (dùng bởi UniversalExcelService) ──

    @Transactional
    public List<com.bosskin.util.SheetImportResult.RowResult> importRowsDirect(
            Long companyId,
            List<ShiftRow> rows,
            List<com.bosskin.util.ImportCommand> commands,
            boolean dryRun) {

        Map<String, Department> deptMap = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId)
            .stream().collect(Collectors.toMap(Department::getCode, d -> d, (a, b) -> a));
        Map<String, WorkShift> existingMap = shiftRepo.findByCompanyIdAndActiveTrue(companyId)
            .stream().collect(Collectors.toMap(WorkShift::getCode, s -> s, (a, b) -> a));

        List<com.bosskin.util.SheetImportResult.RowResult> results = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            ShiftRow row = rows.get(i);
            com.bosskin.util.ImportCommand cmd = commands.get(i);
            int rowNum = i + 2;

            if (row.code == null || row.code.isBlank()) {
                results.add(com.bosskin.util.SheetImportResult.RowResult.error(rowNum, "error.shift.code_required"));
                continue;
            }

            try {
                WorkShift existing = existingMap.get(row.code.trim());

                if (cmd == com.bosskin.util.ImportCommand.DELETE) {
                    if (!dryRun && existing != null) {
                        shiftService.deleteShift(existing.getId(), companyId);
                    }
                    results.add(com.bosskin.util.SheetImportResult.RowResult.ok(rowNum));
                    continue;
                }

                if (row.name == null || row.name.isBlank()) {
                    results.add(com.bosskin.util.SheetImportResult.RowResult.error(rowNum, "error.shift.name_required"));
                    continue;
                }

                List<Long> deptIds = parseDeptIds(row.deptCodes, deptMap);
                ShiftDTO.ShiftRequest req = new ShiftDTO.ShiftRequest(
                    row.name.trim(), row.code.trim(),
                    parseTime(row.startTime), parseTime(row.endTime),
                    parseTime(row.breakStart), parseTime(row.breakEnd),
                    row.groupName != null && !row.groupName.isBlank() ? row.groupName.trim() : null,
                    row.color != null && !row.color.isBlank() ? row.color.trim() : "#1976D2",
                    deptIds
                ,
                parseShiftType(row.shiftType), parseIntOrNull(row.requiredMinutes));

                // NO_CHANGE check
                if (existing != null) {
                    boolean sameName  = req.getName().equals(existing.getName());
                    boolean sameStart = java.util.Objects.equals(req.getStartTime(), existing.getStartTime());
                    boolean sameEnd   = java.util.Objects.equals(req.getEndTime(),   existing.getEndTime());
                    boolean sameGroup = java.util.Objects.equals(req.getGroupName(), existing.getGroupName());
                    boolean sameColor = java.util.Objects.equals(req.getColor(),     existing.getColor());
                    if (sameName && sameStart && sameEnd && sameGroup && sameColor) {
                        results.add(com.bosskin.util.SheetImportResult.RowResult.of(rowNum, "OK", "preview.noChange"));
                        continue;
                    }
                    if (dryRun) {
                        java.util.List<String> parts = new java.util.ArrayList<>();
                        if (!sameName)  parts.add("name: " + existing.getName() + " → " + req.getName());
                        if (!sameStart) parts.add("startTime: " + existing.getStartTime() + " → " + req.getStartTime());
                        if (!sameEnd)   parts.add("endTime: "   + existing.getEndTime()   + " → " + req.getEndTime());
                        if (!sameGroup) parts.add("group: " + existing.getGroupName() + " → " + req.getGroupName());
                        if (!sameColor) parts.add("color: " + existing.getColor() + " → " + req.getColor());
                        results.add(com.bosskin.util.SheetImportResult.RowResult.of(rowNum, "OK", String.join(" | ", parts)));
                        continue;
                    }
                }

                if (!dryRun) {
                    if (existing != null) shiftService.updateShift(existing.getId(), companyId, req);
                    else shiftService.createShift(companyId, req);
                }
                results.add(com.bosskin.util.SheetImportResult.RowResult.ok(rowNum));
            } catch (Exception e) {
                results.add(com.bosskin.util.SheetImportResult.RowResult.error(rowNum, e.getMessage()));
            }
        }
        return results;
    }

    // ─── Import phân công ca từ sheet 0 (bảng ngang) ─────────────────────────

    @lombok.Value
    public static class AssignCell {
        String empCode; String empName;
        /** null = ô trống → xóa assignment nếu có */
        String shiftCode;
        java.time.LocalDate date;
    }

    @lombok.Value
    private static class AssignDayKey {
        String empCode;
        String empName;
        java.time.LocalDate date;
    }

    private List<AssignCell> readAssignSheet(MultipartFile file, Long companyId) {
        try (java.io.InputStream is = file.getInputStream();
             org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(is)) {

            org.apache.poi.ss.usermodel.Sheet sheet = wb.getSheetAt(0);
            org.apache.poi.ss.usermodel.DataFormatter formatter = new org.apache.poi.ss.usermodel.DataFormatter();
            org.apache.poi.ss.usermodel.Row headerRow = sheet.getRow(0);
            if (headerRow == null) return List.of();

            // Parse năm từ tên sheet "Phan cong ca MM-yyyy"
            String sheetName = sheet.getSheetName();
            int sheetYear;
            try {
                String[] parts = sheetName.replace("Phan cong ca ", "").split("-");
                if (parts.length < 2) throw new IllegalArgumentException();
                sheetYear = Integer.parseInt(parts[1]);
            } catch (Exception e) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST,
                        "error.shift.invalid_sheet_name");
            }

            // Header cell format: "day/month\nWeekday" — đọc day và month trực tiếp
            List<java.time.LocalDate> dates = new ArrayList<>();
            List<Integer> dateCols = new ArrayList<>();
            for (int c = 3; c < headerRow.getLastCellNum(); c++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.getCell(c);
                if (cell == null) continue;
                String raw = formatter.formatCellValue(cell).trim();
                // Lấy phần trước "\n": "26/5"
                String dayMonthPart = raw.contains("\n") ? raw.substring(0, raw.indexOf('\n')).trim() : raw.trim();
                if (dayMonthPart.isBlank()) continue;
                try {
                    String[] dm = dayMonthPart.split("/");
                    int day   = Integer.parseInt(dm[0].trim());
                    int month = Integer.parseInt(dm[1].trim());
                    // Tháng 12 trong kỳ tháng 1 thuộc năm trước
                    int year = (month == 12 && sheetYear > 2000) ? sheetYear - 1 : sheetYear;
                    dates.add(java.time.LocalDate.of(year, month, day));
                    dateCols.add(c);
                } catch (Exception ignored) {}
            }

            List<AssignCell> cells = new ArrayList<>();
            int lastDataRow = Math.max(1, sheet.getLastRowNum() - 2);
            for (int r = 1; r <= lastDataRow; r++) {
                org.apache.poi.ss.usermodel.Row row = sheet.getRow(r);
                if (row == null) continue;
                org.apache.poi.ss.usermodel.Cell empCell = row.getCell(0);
                org.apache.poi.ss.usermodel.Cell nameCell = row.getCell(1);
                if (empCell == null) continue;
                String empCode = formatter.formatCellValue(empCell).trim();
                String empName = nameCell != null ? formatter.formatCellValue(nameCell).trim() : empCode;
                if (empCode.isBlank()) continue;
                for (int ci = 0; ci < dateCols.size(); ci++) {
                    org.apache.poi.ss.usermodel.Cell cell = row.getCell(dateCols.get(ci));
                    String raw = (cell == null) ? null : formatter.formatCellValue(cell).trim();
                    if (raw == null || raw.isBlank()) {
                        // Ô trống → xóa tất cả ca ngày đó
                        cells.add(new AssignCell(empCode, empName, null, dates.get(ci)));
                    } else {
                        // Nhiều ca ngăn cách bằng \n
                        for (String part : raw.split("\n")) {
                            String code = part.trim();
                            if (!code.isBlank())
                                cells.add(new AssignCell(empCode, empName, code, dates.get(ci)));
                        }
                    }
                }
            }
            return cells;
        } catch (java.io.IOException e) {
            throw new RuntimeException("error.excel.import_failed", e);
        }
    }

    @Transactional(readOnly = true)
    public ImportPreviewBundle previewAssignments(Long companyId, Long userId, MultipartFile file) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "SHIFT_VIEW");
        List<ShiftDiff> shiftDiffs = new ArrayList<>();
        Map<String, ShiftRow> importedShiftRows = new LinkedHashMap<>();
        String listSheet = findShiftListSheetName(file);
        if (listSheet != null) {
            for (ShiftRow row : ExcelUtils.importRowsByHeader(file, listSheet, IMPORT_COLUMNS, ShiftRow::new, excelI18n)) {
                if (row.code == null || row.code.isBlank()) continue;
                importedShiftRows.put(row.code.trim(), row);
            }
            shiftDiffs.addAll(previewImport(companyId, file));
        }

        List<AssignCell> cells = readAssignSheet(file, companyId);
        if (cells.isEmpty()) {
            return ImportPreviewBundle.builder()
                .diffs(shiftDiffs)
                .sectionLabels(new ArrayList<>(java.util.List.of(com.bosskin.i18n.AppText.msg("shift.xl.sectionShifts"), com.bosskin.i18n.AppText.msg("shift.xl.sectionAssignments"))))
                .sectionCounts(new ArrayList<>(java.util.List.of(shiftDiffs.size(), 0)))
                .build();
        }

        Map<AssignDayKey, List<String>> grouped = groupAssignCells(cells);
        Map<String, WorkShift> shiftMap = shiftRepo.findByCompanyIdAndActiveTrue(companyId)
            .stream().collect(Collectors.toMap(WorkShift::getCode, s -> s, (a, b) -> a));
        Map<String, com.bosskin.entity.employee.Employee> empMap = employeeRepo.findAllByCompanyIdFetchDepartment(companyId)
            .stream()
            .filter(e -> scopeIds.isEmpty() || (e.getDepartment() != null && scopeIds.contains(e.getDepartment().getId())))
            .collect(Collectors.toMap(com.bosskin.entity.employee.Employee::getEmployeeCode, e -> e, (a, b) -> a));
        // empId -> date -> Set<label> (hỗ trợ nhiều ca/ngày)
        Map<Long, Map<java.time.LocalDate, java.util.Set<String>>> existingLabelMap = new HashMap<>();
        assignRepo.findByCompanyAndDateRange(companyId,
            grouped.keySet().stream().map(AssignDayKey::getDate).min(Comparator.naturalOrder()).orElse(com.bosskin.core.CompanyZone.today()),
            grouped.keySet().stream().map(AssignDayKey::getDate).max(Comparator.naturalOrder()).orElse(com.bosskin.core.CompanyZone.today()))
            .forEach(a -> {
                Long empId = a.getEmployee().getId();
                String label;
                if (a.getShift() != null) {
                    label = a.getShift().getCode();
                } else if (a.getCustomStartTime() != null && a.getCustomEndTime() != null) {
                    label = formatCustomTime(a.getCustomStartTime(), a.getCustomEndTime(),
                        a.getCustomBreakStart(), a.getCustomBreakEnd());
                } else {
                    label = "?";
                }
                existingLabelMap.computeIfAbsent(empId, k -> new HashMap<>())
                    .computeIfAbsent(a.getWorkDate(), k -> new java.util.LinkedHashSet<>())
                    .add(label);
            });

        java.time.format.DateTimeFormatter ddMM = java.time.format.DateTimeFormatter.ofPattern("dd/MM");
        List<ShiftDiff> assignmentDiffs = new ArrayList<>();
        for (Map.Entry<AssignDayKey, List<String>> entry : grouped.entrySet()) {
            AssignDayKey day = entry.getKey();
            com.bosskin.entity.employee.Employee emp = empMap.get(day.getEmpCode());
            List<String> warnings = new ArrayList<>();
            if (emp == null) warnings.add("error.employee.not_found|" + day.getEmpCode());

            String action = "NO_CHANGE";
            List<FieldChange> changes = new ArrayList<>();
            java.util.LinkedHashSet<String> desiredSet = new java.util.LinkedHashSet<>();
            List<String> desiredDisplay = new ArrayList<>();
            for (String raw : entry.getValue()) {
                if (raw == null || raw.isBlank()) continue;
                WorkShift shift = shiftMap.get(raw);
                if (shift != null || importedShiftRows.containsKey(raw)) {
                    desiredSet.add(shift != null ? shift.getCode() : raw);
                    desiredDisplay.add(raw);
                    continue;
                }
                LocalTime[] custom = parseCustomTime(raw);
                if (custom == null) {
                    warnings.add("error.shift.import_shift_not_found|" + raw);
                    continue;
                }
                desiredSet.add(formatCustomTime(custom[0], custom[1], custom[2], custom[3]));
                desiredDisplay.add(raw);
            }

            if (emp != null) {
                Map<java.time.LocalDate, java.util.Set<String>> dateMap = existingLabelMap.getOrDefault(emp.getId(), Map.of());
                java.util.Set<String> existingSet = dateMap.getOrDefault(day.getDate(), java.util.Set.of());
                boolean hasExisting = !existingSet.isEmpty();

                if (desiredSet.isEmpty()) {
                    if (hasExisting) action = "DELETE";
                    else if (warnings.isEmpty()) continue;
                } else {
                    if (existingSet.equals(desiredSet)) action = "NO_CHANGE";
                    else action = hasExisting ? "UPDATE" : "CREATE";
                }

                if (!existingSet.equals(desiredSet)) {
                    changes.add(new FieldChange(
                        com.bosskin.i18n.AppText.msg("shift.xl.fieldShifts"),
                        String.join(", ", existingSet),
                        String.join(", ", desiredDisplay)
                    ));
                }
            }

            // Bỏ qua NO_CHANGE không có warnings
            if (action.equals("NO_CHANGE") && warnings.isEmpty()) continue;

            java.util.Set<String> existingSet2 = emp != null
                ? existingLabelMap.getOrDefault(emp.getId(), Map.of()).getOrDefault(day.getDate(), java.util.Set.of())
                : java.util.Set.of();
            String label = day.getEmpName() + " — " + day.getDate().format(ddMM)
                + (desiredSet.isEmpty()
                ? " " + com.bosskin.i18n.AppText.msg("shift.xl.deleteShifts", String.join(", ", existingSet2))
                : " → " + String.join(", ", desiredDisplay));
            assignmentDiffs.add(ShiftDiff.builder()
                .action(action).code(day.getEmpCode()).name(label)
                .changes(changes).warnings(warnings).build());
        }
        List<ShiftDiff> combined = new ArrayList<>(shiftDiffs.size() + assignmentDiffs.size());
        combined.addAll(shiftDiffs);
        combined.addAll(assignmentDiffs);
        return ImportPreviewBundle.builder()
            .diffs(combined)
            .sectionLabels(new ArrayList<>(java.util.List.of(com.bosskin.i18n.AppText.msg("shift.xl.sectionShifts"), com.bosskin.i18n.AppText.msg("shift.xl.sectionAssignments"))))
            .sectionCounts(new ArrayList<>(java.util.List.of(shiftDiffs.size(), assignmentDiffs.size())))
            .build();
    }

    @org.springframework.transaction.annotation.Transactional
    public Map<String, Integer> importAssignments(Long companyId, Long userId, MultipartFile file) {
        Set<Long> scopeIds = deptScopeService.resolvedScopes(userId, "SHIFT_VIEW");
        int createdShifts = 0, updatedShifts = 0;
        if (findShiftListSheetName(file) != null) {
            Map<String, Integer> shiftResult = importFromExcel(companyId, file);
            createdShifts = shiftResult.getOrDefault("created", 0);
            updatedShifts = shiftResult.getOrDefault("updated", 0);
        }

        List<AssignCell> cells = readAssignSheet(file, companyId);
        if (cells.isEmpty()) {
            return Map.of("created", createdShifts, "updated", updatedShifts,
                          "assigned", 0, "deleted", 0, "skipped", 0);
        }

        // ── Pre-load lookup maps ──────────────────────────────────────────────
        Map<String, com.bosskin.entity.employee.Employee> empMap = employeeRepo
            .findAllByCompanyIdFetchDepartment(companyId).stream()
            .filter(e -> scopeIds.isEmpty() ||
                         (e.getDepartment() != null && scopeIds.contains(e.getDepartment().getId())))
            .collect(Collectors.toMap(com.bosskin.entity.employee.Employee::getEmployeeCode, e -> e, (a, b) -> a));
        Map<String, WorkShift> shiftMap = shiftRepo.findByCompanyIdAndActiveTrue(companyId)
            .stream().collect(Collectors.toMap(WorkShift::getCode, s -> s, (a, b) -> a));

        Map<AssignDayKey, List<String>> grouped = groupAssignCells(cells);

        // ── Determine scope for bulk delete ───────────────────────────────────
        List<java.time.LocalDate> allDates = grouped.keySet().stream()
            .map(AssignDayKey::getDate).distinct().sorted().toList();
        java.time.LocalDate minDate = allDates.get(0);
        java.time.LocalDate maxDate = allDates.get(allDates.size() - 1);
        periodLockService.requireOpen(companyId, minDate, maxDate);

        List<Long> affectedEmpIds = grouped.keySet().stream()
            .map(k -> empMap.get(k.getEmpCode()))
            .filter(Objects::nonNull)
            .map(com.bosskin.entity.employee.Employee::getId)
            .distinct().toList();

        // ── Đối chiếu từng ngày rồi cập nhật (A6) ─────────────────────────────
        // Trước đây xoá mềm toàn bộ phân ca trong khoảng ngày rồi tạo mới (id mới) → dòng công
        // cũ trỏ vào phân ca đã xoá, mất khỏi bảng công. Nay: giữ phân ca trùng, chỉ tạo phần
        // thiếu, xoá phần thừa; phân ca đã có dữ liệu chấm công thì giữ lại và báo "conflicts".
        Set<Long> affected = new java.util.HashSet<>(affectedEmpIds);
        Map<String, List<ShiftAssignment>> existingByDay = assignRepo
            .findByCompanyAndDateRange(companyId, minDate, maxDate).stream()
            .filter(a -> affected.contains(a.getEmployee().getId()))
            .collect(Collectors.groupingBy(a -> a.getEmployee().getId() + "|" + a.getWorkDate()));

        List<ShiftAssignment> toCreate = new ArrayList<>();
        int skipped = 0, deleted = 0, kept = 0, conflicts = 0;
        for (Map.Entry<AssignDayKey, List<String>> entry : grouped.entrySet()) {
            AssignDayKey day = entry.getKey();
            com.bosskin.entity.employee.Employee emp = empMap.get(day.getEmpCode());
            if (emp == null) { skipped++; continue; }
            List<String> desiredRaw = entry.getValue().stream()
                .filter(Objects::nonNull).map(String::trim).filter(s -> !s.isBlank()).toList();

            // Dựng danh sách phân ca mong muốn của ngày
            List<ShiftAssignment> desired = new ArrayList<>();
            boolean invalid = false;
            for (String raw : desiredRaw) {
                WorkShift shift = shiftMap.get(raw);
                if (shift != null) {
                    ShiftAssignment a = ShiftAssignment.builder()
                        .employee(emp).shift(shift).workDate(day.getDate()).build();
                    applyAssignSnapshot(a, shift);
                    desired.add(a);
                } else {
                    LocalTime[] custom = parseCustomTime(raw);
                    if (custom == null) { invalid = true; break; }
                    desired.add(ShiftAssignment.builder()
                        .employee(emp).workDate(day.getDate())
                        .customStartTime(custom[0]).customEndTime(custom[1])
                        .customBreakStart(custom[2]).customBreakEnd(custom[3])
                        .build());
                }
            }
            if (invalid) { skipped++; continue; }

            List<ShiftAssignment> existing = new ArrayList<>(
                existingByDay.getOrDefault(emp.getId() + "|" + day.getDate(), List.of()));
            // Giữ phân ca đã có nếu trùng ca mong muốn
            for (ShiftAssignment want : desired) {
                ShiftAssignment match = existing.stream()
                    .filter(ex -> assignKey(ex).equals(assignKey(want))).findFirst().orElse(null);
                if (match != null) {
                    existing.remove(match);
                    kept++;
                } else {
                    toCreate.add(want);
                }
            }
            // Phần còn lại không còn trong file → xoá, trừ khi đã có dữ liệu chấm công
            for (ShiftAssignment extra : existing) {
                if (extra.isApproved() || shiftService.hasAttendanceData(emp.getId(), day.getDate(), extra.getId())) {
                    conflicts++;
                } else {
                    assignRepo.softDeleteById(extra.getId());
                    deleted++;
                }
            }
        }

        assignRepo.saveAll(toCreate);

        return Map.of("created", createdShifts, "updated", updatedShifts,
                      "assigned", toCreate.size(), "kept", kept, "deleted", deleted,
                      "skipped", skipped, "conflicts", conflicts);
    }

    /** Khoá so sánh phân ca: cùng ca mẫu, hoặc cùng giờ tuỳ chỉnh. */
    private static String assignKey(ShiftAssignment a) {
        if (a.getShift() != null && a.getCustomStartTime() == null && a.getCustomEndTime() == null) {
            return "S:" + a.getShift().getId();
        }
        return "C:" + a.getCustomStartTime() + "-" + a.getCustomEndTime()
            + "-" + a.getCustomBreakStart() + "-" + a.getCustomBreakEnd();
    }

    private static void applyAssignSnapshot(ShiftAssignment a, WorkShift shift) {
        if (shift == null) return;
        a.setSnapshotName(shift.getName());
        a.setSnapshotCode(shift.getCode());
        a.setSnapshotStartTime(shift.getStartTime());
        a.setSnapshotEndTime(shift.getEndTime());
        a.setSnapshotBreakStart(shift.getBreakStart());
        a.setSnapshotBreakEnd(shift.getBreakEnd());
        a.setSnapshotWorkMinutes(shift.getWorkMinutes());
        a.setSnapshotColor(shift.getColor());
        a.setSnapshotShiftType(shift.getShiftType().name());
        a.setSnapshotRequiredMinutes(shift.getRequiredMinutes());
    }

    private static String parseShiftType(String v) {
        if (v == null || v.isBlank()) return "FIXED";
        String t = v.trim().toUpperCase();
        return t.startsWith("FLEX") || t.startsWith("LINH") ? "FLEXIBLE" : "FIXED";
    }

    private static Integer parseIntOrNull(String v) {
        if (v == null || v.isBlank()) return null;
        try { return (int) Double.parseDouble(v.trim().replace(",", ".")); } catch (NumberFormatException e) { return null; }
    }

    /**
     * Tìm tên sheet "Danh sach ca" trong file theo bất kỳ locale nào.
     * Trả về tên sheet thực tế trong file, null nếu không tìm thấy.
     */
    private String findShiftListSheetName(MultipartFile file) {
        List<String> candidates = excelI18n.allValues("excel.sheet.shift.list");
        try (java.io.InputStream is = file.getInputStream();
             org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(is)) {
            for (String name : candidates) {
                if (wb.getSheet(name) != null) return name;
            }
            return null;
        } catch (java.io.IOException e) {
            throw new RuntimeException("error.excel.import_failed", e);
        }
    }

    private Map<AssignDayKey, List<String>> groupAssignCells(List<AssignCell> cells) {
        Map<AssignDayKey, List<String>> grouped = new LinkedHashMap<>();
        for (AssignCell cell : cells) {
            AssignDayKey key = new AssignDayKey(cell.getEmpCode(), cell.getEmpName(), cell.getDate());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(cell.getShiftCode());
        }
        return grouped;
    }

    /**
     * Bước E: thay phân ca của một dòng import trong CÙNG một transaction mới. Trước đây xoá ở transaction ngoài
     * (giữ khoá khoảng trên shift_assignments) rồi thêm ở REQUIRES_NEW → chờ khoá đến hết giờ (Lock wait timeout)
     * khi nhân viên chưa có phân ca ngày đó. Xoá theo ID thì kiểm tra công ty / đã duyệt / đã có công.
     * {@code req == null} → chỉ xoá (lệnh DELETE).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void replaceOneInNewTx(Long companyId, Long assignmentId, Long employeeId, java.time.LocalDate date,
                                  ShiftDTO.AssignRequest req) {
        if (assignmentId != null) shiftService.deleteAssignmentById(assignmentId, companyId);
        else shiftService.deleteAssignment(employeeId, date, companyId);
        if (req != null) shiftService.assign(companyId, req, null);
    }

    /** Sửa ghi chú + địa điểm của phân ca tại chỗ (nhập Excel khi ca không đổi). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateMetaInPlace(Long companyId, Long assignmentId, String note, Long workLocationId) {
        shiftService.updateAssignmentMeta(companyId, assignmentId, note, workLocationId);
    }

    // Format: "HH:MM~HH:MM" hoặc "HH:MM~HH:MM(HH:MM-HH:MM)" với break
    static final java.util.regex.Pattern CUSTOM_TIME_PATTERN =
        java.util.regex.Pattern.compile(
            "^(\\d{1,2}(?::\\d{2})?)\\s*[~-]\\s*(\\d{1,2}(?::\\d{2})?)(?:\\((\\d{1,2}(?::\\d{2})?)\\s*[~-]\\s*(\\d{1,2}(?::\\d{2})?)\\))?$");
    // Legacy format: "HH:MM-HH:MM" (không có break, dùng - thay ~)
    static final java.util.regex.Pattern CUSTOM_TIME_LEGACY =
        java.util.regex.Pattern.compile("^(\\d{1,2}(?::\\d{2})?)\\s*[-]\\s*(\\d{1,2}(?::\\d{2})?)$");

    static String colLetter(int colNum) { // 1-based
        StringBuilder sb = new StringBuilder();
        while (colNum > 0) {
            colNum--;
            sb.insert(0, (char)('A' + colNum % 26));
            colNum /= 26;
        }
        return sb.toString();
    }

    /** Public wrapper để các descriptor khác gọi được */
    public LocalTime[] parseCustomTimePublic(String val) { return parseCustomTime(val); }

    private LocalTime[] parseCustomTime(String val) {
        if (val == null) return null;
        String v = val.trim();
        java.util.regex.Matcher m = CUSTOM_TIME_PATTERN.matcher(v);
        if (m.matches()) {
            try {
                LocalTime start      = parseFlexTime(m.group(1));
                LocalTime end        = parseFlexTime(m.group(2));
                LocalTime breakStart = m.group(3) != null ? parseFlexTime(m.group(3)) : null;
                LocalTime breakEnd   = m.group(4) != null ? parseFlexTime(m.group(4)) : null;
                return new LocalTime[]{start, end, breakStart, breakEnd};
            } catch (Exception e) { return null; }
        }
        // Legacy: "HH:MM-HH:MM"
        java.util.regex.Matcher leg = CUSTOM_TIME_LEGACY.matcher(v);
        if (leg.matches()) {
            try {
                return new LocalTime[]{parseFlexTime(leg.group(1)), parseFlexTime(leg.group(2)), null, null};
            } catch (Exception e) { return null; }
        }
        return null;
    }

    static String formatCustomTime(LocalTime start, LocalTime end, LocalTime breakStart, LocalTime breakEnd) {
        String base = start.format(TIME_FMT) + "~" + end.format(TIME_FMT);
        if (breakStart != null && breakEnd != null)
            base += "(" + breakStart.format(TIME_FMT) + "~" + breakEnd.format(TIME_FMT) + ")";
        return base;
    }

    static Integer calcWorkMinutes(LocalTime start, LocalTime end, LocalTime breakStart, LocalTime breakEnd) {
        if (start == null || end == null) return null;
        int total = (int) java.time.Duration.between(start, end).toMinutes();
        if (breakStart != null && breakEnd != null) {
            total -= (int) java.time.Duration.between(breakStart, breakEnd).toMinutes();
        }
        return Math.max(0, total);
    }

    private LocalTime parseFlexTime(String s) {
        return LocalTime.parse(com.bosskin.util.TimeText.normalize(s.trim()), TIME_FMT);
    }

    private void addChange(List<FieldChange> changes, String field, String oldVal, String newVal) {
        String o = nvl(oldVal); String n = nvl(newVal);
        if (!o.equals(n)) changes.add(new FieldChange(field, o, n));
    }
    private String fmt(java.time.LocalTime t) { return t != null ? t.format(TIME_FMT) : ""; }
    private String nvl(String s) { return s != null ? s.trim() : ""; }

    private LocalTime parseTime(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return LocalTime.parse(com.bosskin.util.TimeText.normalize(val.trim()), TIME_FMT);
        } catch (Exception e) {
            return null;
        }
    }

    private List<Long> parseDeptIds(String deptCodes, Map<String, Department> deptMap) {
        if (deptCodes == null || deptCodes.isBlank()) return List.of();
        return Arrays.stream(deptCodes.split(","))
            .map(String::trim)
            .filter(c -> !c.isBlank())
            .map(deptMap::get)
            .filter(Objects::nonNull)
            .map(Department::getId)
            .collect(Collectors.toList());
    }

    private String normalizeDeptCodes(String deptCodes) {
        if (deptCodes == null || deptCodes.isBlank()) return "";
        return Arrays.stream(deptCodes.split(","))
            .map(String::trim)
            .filter(c -> !c.isBlank())
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.joining(","));
    }
}
