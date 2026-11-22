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
import com.bosskin.service.employee.EmployeeScopeGuard;
import com.bosskin.service.calendar.WorkCalendarService;

import static com.bosskin.service.shift.ShiftExcelService.*;

/** Xuất danh sách ca và lưới phân ca ra Excel. */
@Service
@RequiredArgsConstructor
public class ShiftExcelExporter {

    private final WorkShiftRepository shiftRepo;
    private final ShiftAssignmentRepository assignRepo;
    private final com.bosskin.repository.employee.EmployeeRepository employeeRepo;
    private final ExcelI18n excelI18n;
    private final WorkCalendarService workCalendarService;

    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> export(Long companyId, LocalDate from, LocalDate to, List<Long> departmentIds, java.util.Locale locale) {
        return export(companyId, from, to, departmentIds, locale, null, null);
    }

    /**
     * {@code scope} = phạm vi SHIFT_VIEW đã phân giải của người xuất (null / rỗng = cả công ty); {@code selfEmployeeId} dùng cho phạm vi "chỉ bản thân".
     * Danh sách phòng ban rỗng KHÔNG có nghĩa là "tất cả" khi người xuất bị giới hạn phạm vi — lọc theo từng nhân viên ở đây.
     */
    public ResponseEntity<byte[]> export(Long companyId, LocalDate from, LocalDate to, List<Long> departmentIds, java.util.Locale locale,
                                         java.util.Set<Long> scope, Long selfEmployeeId) {
        List<WorkShift> shifts = shiftRepo.findByCompanyIdAndActiveTrue(companyId);
        List<ShiftAssignment> assignments = assignRepo.findByCompanyAndDateRange(companyId, from, to);

        // Build date list
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) dates.add(d);
        // Bước J: ngày nghỉ theo lịch làm việc + ngày lễ (thay cho T7/CN cố định)
        WorkCalendarService.CalendarView calendar = workCalendarService.view(companyId, from, to);
        Map<Long, Long> empDeptIds = new HashMap<>();

        // All employees sorted by name, filtered by department if specified
        List<com.bosskin.entity.employee.Employee> allEmps = employeeRepo.findAllByCompanyIdFetchDepartment(companyId)
            .stream()
            .filter(e -> e.getStatus() == com.bosskin.entity.employee.Employee.Status.ACTIVE)
            .filter(e -> departmentIds == null || departmentIds.isEmpty() || departmentIds.contains(e.getDepartment() != null ? e.getDepartment().getId() : null))
            .filter(e -> EmployeeScopeGuard.inScope(scope, e, selfEmployeeId))
            .sorted(Comparator.comparing(com.bosskin.entity.employee.Employee::getFullName))
            .collect(Collectors.toList());

        // Group assignments by employeeId -> date -> list of shift labels (nhiều ca/ngày)
        Map<Long, Map<LocalDate, List<String>>> grid = new LinkedHashMap<>();
        Map<Long, String> empNames = new LinkedHashMap<>();
        Map<Long, String> empDepts = new LinkedHashMap<>();
        Map<Long, String> empCodes = new LinkedHashMap<>();
        Map<String, Integer> customShiftMinutes = new LinkedHashMap<>();

        // Pre-populate with all employees (empty grid)
        for (com.bosskin.entity.employee.Employee e : allEmps) {
            empCodes.put(e.getId(), e.getEmployeeCode());
            empNames.put(e.getId(), e.getFullName());
            empDepts.put(e.getId(), e.getDepartment() != null ? e.getDepartment().getName() : "");
            if (e.getDepartment() != null) empDeptIds.put(e.getId(), e.getDepartment().getId());
            grid.put(e.getId(), new HashMap<>());
        }

        // Fill assignments into grid
        assignments.forEach(a -> {
            Long empId = a.getEmployee().getId();
            String cellVal;
            if (a.getSnapshotCode() != null) {
                cellVal = a.getSnapshotCode();
            } else if (a.getCustomStartTime() != null && a.getCustomEndTime() != null) {
                cellVal = formatCustomTime(a.getCustomStartTime(), a.getCustomEndTime(),
                    a.getCustomBreakStart(), a.getCustomBreakEnd());
                customShiftMinutes.putIfAbsent(cellVal,
                    calcWorkMinutes(a.getCustomStartTime(), a.getCustomEndTime(),
                        a.getCustomBreakStart(), a.getCustomBreakEnd()));
            } else {
                cellVal = "?";
            }
            grid.computeIfAbsent(empId, k -> new HashMap<>())
                .computeIfAbsent(a.getWorkDate(), k -> new ArrayList<>())
                .add(cellVal);
        });

        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            wb.setCellFormulaValidation(false); // bypass POI parser cho Excel 365 functions
            // ── Sheet 1: Phân công ca (bảng ngang) ──
            org.apache.poi.ss.usermodel.Sheet s1 = wb.createSheet("Phan cong ca " + from.format(SHEET_DATE_FMT));

            // Styles — màu chủ đạo: xanh đậm nền, chữ trắng; cuối tuần: đỏ tươi
            org.apache.poi.xssf.usermodel.XSSFColor blue = new org.apache.poi.xssf.usermodel.XSSFColor(
                new byte[]{(byte)0x21, (byte)0x5C, (byte)0x98}, null);
            org.apache.poi.xssf.usermodel.XSSFColor red = new org.apache.poi.xssf.usermodel.XSSFColor(
                new byte[]{(byte)0xDC, (byte)0x26, (byte)0x26}, null);
            org.apache.poi.xssf.usermodel.XSSFColor redBg = new org.apache.poi.xssf.usermodel.XSSFColor(
                new byte[]{(byte)0xFE, (byte)0xE2, (byte)0xE2}, null);

            org.apache.poi.xssf.usermodel.XSSFFont whiteFont = wb.createFont();
            whiteFont.setBold(true);
            whiteFont.setColor(new org.apache.poi.xssf.usermodel.XSSFColor(
                new byte[]{(byte)0xFF, (byte)0xFF, (byte)0xFF}, null));

            org.apache.poi.xssf.usermodel.XSSFFont redFont = wb.createFont();
            redFont.setBold(true);
            redFont.setColor(red);

            org.apache.poi.xssf.usermodel.XSSFCellStyle hStyle = wb.createCellStyle(); // fixed col header
            hStyle.setFont(whiteFont);
            hStyle.setFillForegroundColor(blue);
            hStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            hStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            hStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            hStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.MEDIUM);
            hStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);

            org.apache.poi.xssf.usermodel.XSSFCellStyle dayStyle = wb.createCellStyle(); // weekday header
            dayStyle.setFont(whiteFont);
            dayStyle.setFillForegroundColor(blue);
            dayStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            dayStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            dayStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            dayStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.MEDIUM);
            dayStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.HAIR);
            dayStyle.setWrapText(false);

            org.apache.poi.xssf.usermodel.XSSFCellStyle wStyle = wb.createCellStyle(); // weekend header
            wStyle.setFont(redFont);
            wStyle.setFillForegroundColor(redBg);
            wStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            wStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            wStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            wStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.MEDIUM);
            wStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.HAIR);

            org.apache.poi.ss.usermodel.CellStyle cellStyle = wb.createCellStyle(); // data cell
            cellStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            cellStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            cellStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.HAIR);
            cellStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.HAIR);

            org.apache.poi.ss.usermodel.CellStyle wCellStyle = wb.createCellStyle(); // weekend data cell
            wCellStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            wCellStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            wCellStyle.setFillForegroundColor(org.apache.poi.ss.usermodel.IndexedColors.ROSE.getIndex());
            wCellStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            wCellStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.HAIR);
            wCellStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.HAIR);

            // Row 0: header — Mã NV | Họ tên | Phòng ban | [day numbers]
            org.apache.poi.ss.usermodel.Row hRow = s1.createRow(0);
            hRow.setHeight((short)(600));
            String[] fixedCols = {com.bosskin.i18n.AppText.msgIn(locale, "shift.xl.empCode"), com.bosskin.i18n.AppText.msgIn(locale, "import.field.fullName"), com.bosskin.i18n.AppText.msgIn(locale, "import.field.department")};
            int[] fixedWidths = {14, 28, 20};
            for (int c = 0; c < fixedCols.length; c++) {
                org.apache.poi.ss.usermodel.Cell cell = hRow.createCell(c);
                cell.setCellValue(fixedCols[c]);
                cell.setCellStyle(hStyle);
                s1.setColumnWidth(c, fixedWidths[c] * 256);
            }
            for (int c = 0; c < dates.size(); c++) {
                LocalDate d = dates.get(c);
                boolean weekend = calendar.isOff(null, d);
                int dow = d.getDayOfWeek().getValue() % 7;
                org.apache.poi.ss.usermodel.Cell cell = hRow.createCell(fixedCols.length + c);
                cell.setCellValue(d.getDayOfMonth() + "/" + d.getMonthValue() + "\n" + WEEKDAY_VI[dow]);
                org.apache.poi.ss.usermodel.CellStyle cs = wb.createCellStyle();
                cs.cloneStyleFrom(weekend ? wStyle : dayStyle);
                cs.setWrapText(true);
                cell.setCellStyle(cs);
                s1.setColumnWidth(fixedCols.length + c, 6 * 256);
            }

            // Style cho 3 cột cố định — căn giữa dọc
            org.apache.poi.ss.usermodel.CellStyle fixedStyle = wb.createCellStyle();
            fixedStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            fixedStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.THIN);
            fixedStyle.setBorderBottom(org.apache.poi.ss.usermodel.BorderStyle.HAIR);

            // Data rows
            int rowIdx = 1;
            for (Long empId : grid.keySet()) {
                Map<LocalDate, List<String>> dayMap = grid.get(empId);
                // Tính chiều cao row: max số ca trong 1 ngày
                int maxCa = dayMap.values().stream().mapToInt(List::size).max().orElse(1);
                org.apache.poi.ss.usermodel.Row row = s1.createRow(rowIdx++);
                row.setHeight((short)(400 * maxCa));
                for (int fc = 0; fc < 3; fc++) {
                    String val = fc == 0 ? empCodes.getOrDefault(empId, "")
                               : fc == 1 ? empNames.getOrDefault(empId, "")
                               : empDepts.getOrDefault(empId, "");
                    org.apache.poi.ss.usermodel.Cell c = row.createCell(fc);
                    c.setCellValue(val);
                    c.setCellStyle(fixedStyle);
                }
                for (int c = 0; c < dates.size(); c++) {
                    LocalDate d = dates.get(c);
                    boolean weekend = calendar.isOff(empDeptIds.get(empId), d);
                    List<String> vals = dayMap.getOrDefault(d, List.of());
                    String val = String.join("\n", vals);
                    org.apache.poi.ss.usermodel.Cell cell = row.createCell(fixedCols.length + c);
                    if (!val.isEmpty()) cell.setCellValue(val); // ô trống → BLANK, COUNTIF không đếm
                    // wrapText nếu có nhiều ca
                    if (vals.size() > 1) {
                        org.apache.poi.ss.usermodel.CellStyle cs = wb.createCellStyle();
                        cs.cloneStyleFrom(weekend ? wCellStyle : cellStyle);
                        cs.setWrapText(true);
                        cs.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
                        cell.setCellStyle(cs);
                    } else {
                        cell.setCellStyle(weekend ? wCellStyle : cellStyle);
                    }
                }
            }

            // ── Summary rows (Số người + Số giờ) ──
            int firstDataRow = 2; // row index 1-based: header=1, data từ 2
            int lastDataRow  = rowIdx; // rowIdx đã tăng sau vòng lặp data

            org.apache.poi.ss.usermodel.CellStyle summaryLabelStyle = wb.createCellStyle();
            summaryLabelStyle.cloneStyleFrom(fixedStyle);
            org.apache.poi.xssf.usermodel.XSSFFont summaryFont = wb.createFont();
            summaryFont.setBold(true);
            summaryLabelStyle.setFont(summaryFont);
            summaryLabelStyle.setFillForegroundColor(new org.apache.poi.xssf.usermodel.XSSFColor(
                new byte[]{(byte)0xE8, (byte)0xF0, (byte)0xFE}, null));
            summaryLabelStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);

            org.apache.poi.ss.usermodel.CellStyle summaryValStyle = wb.createCellStyle();
            summaryValStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            summaryValStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            summaryValStyle.setBorderRight(org.apache.poi.ss.usermodel.BorderStyle.HAIR);
            summaryValStyle.setBorderTop(org.apache.poi.ss.usermodel.BorderStyle.MEDIUM);
            summaryValStyle.setFillForegroundColor(new org.apache.poi.xssf.usermodel.XSSFColor(
                new byte[]{(byte)0xE8, (byte)0xF0, (byte)0xFE}, null));
            summaryValStyle.setFillPattern(org.apache.poi.ss.usermodel.FillPatternType.SOLID_FOREGROUND);
            summaryValStyle.setFont(summaryFont);

            // Row: Số người
            org.apache.poi.ss.usermodel.Row rowCount = s1.createRow(rowIdx++);
            org.apache.poi.ss.usermodel.Cell countLabel = rowCount.createCell(0);
            countLabel.setCellValue(com.bosskin.i18n.AppText.msgIn(locale, "shift.xl.headcount"));
            countLabel.setCellStyle(summaryLabelStyle);
            rowCount.createCell(1).setCellStyle(summaryLabelStyle);
            rowCount.createCell(2).setCellStyle(summaryLabelStyle);
            for (int c = 0; c < dates.size(); c++) {
                String colLetter = colLetter(fixedCols.length + c + 1);
                String formula = String.format("COUNTIF(%s%d:%s%d,\"<>\")",
                    colLetter, firstDataRow, colLetter, lastDataRow);
                org.apache.poi.ss.usermodel.Cell cell = rowCount.createCell(fixedCols.length + c);
                cell.setCellFormula(formula);
                cell.setCellStyle(summaryValStyle);
            }

            // Row: Số giờ — dùng placeholder, sẽ patch XML sau
            org.apache.poi.ss.usermodel.Row rowHours = s1.createRow(rowIdx++);
            org.apache.poi.ss.usermodel.Cell hoursLabel = rowHours.createCell(0);
            hoursLabel.setCellValue(com.bosskin.i18n.AppText.msgIn(locale, "shift.xl.hours"));
            hoursLabel.setCellStyle(summaryLabelStyle);
            rowHours.createCell(1).setCellStyle(summaryLabelStyle);
            rowHours.createCell(2).setCellStyle(summaryLabelStyle);
            org.apache.poi.ss.usermodel.CellStyle hoursValStyle = wb.createCellStyle();
            hoursValStyle.cloneStyleFrom(summaryValStyle);
            hoursValStyle.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("0.0"));
            String s2Name = excelI18n.resolve("excel.sheet.shift.list", locale);
            String s3Name = "_calc_hours";
            org.apache.poi.ss.usermodel.Sheet s3 = wb.createSheet(s3Name);
            java.util.Map<String, String> formulaPatches = new java.util.LinkedHashMap<>();
            int hoursRowNum = rowHours.getRowNum() + 1;
            for (int c = 0; c < dates.size(); c++) {
                String colLetter = colLetter(fixedCols.length + c + 1);
                String cellRef = colLetter + hoursRowNum;
                org.apache.poi.xssf.usermodel.XSSFCell cell =
                    (org.apache.poi.xssf.usermodel.XSSFCell) rowHours.createCell(fixedCols.length + c);
                cell.setCellValue(0.0);
                cell.setCellStyle(hoursValStyle);
                String realFormula = String.format("SUM('%s'!%s%d:%s%d)/60",
                    s3Name, colLetter, firstDataRow, colLetter, lastDataRow);
                formulaPatches.put(cellRef, realFormula);
            }

            // Freeze 3 cột đầu, freeze hàng header
            s1.createFreezePane(3, 1);

            // ── Sheet 2: Danh sách ca ──
            org.apache.poi.ss.usermodel.Sheet s2 = wb.createSheet(s2Name);
            org.apache.poi.ss.usermodel.Row s2Header = s2.createRow(0);
            // Cột J (index 9): Phút làm — dùng để SUMIF từ sheet phân công
            String[] shiftCols = shiftListHeaders(locale);
            for (int c = 0; c < shiftCols.length; c++) {
                org.apache.poi.ss.usermodel.Cell cell = s2Header.createCell(c);
                cell.setCellValue(shiftCols[c]);
                cell.setCellStyle(hStyle);
                s2.setColumnWidth(c, 20 * 256);
            }
            // Ẩn cột J (Phút làm)
            //s2.setColumnHidden(9, true); // tạm bỏ để debug

            int si = 1;
            for (WorkShift sh : shifts) {
                org.apache.poi.ss.usermodel.Row row = s2.createRow(si++);
                row.createCell(0).setCellValue(sh.getCode());
                row.createCell(1).setCellValue(sh.getName());
                row.createCell(2).setCellValue(sh.getStartTime() != null ? sh.getStartTime().format(TIME_FMT) : "");
                row.createCell(3).setCellValue(sh.getEndTime() != null ? sh.getEndTime().format(TIME_FMT) : "");
                row.createCell(4).setCellValue(sh.getBreakStart() != null ? sh.getBreakStart().format(TIME_FMT) : "");
                row.createCell(5).setCellValue(sh.getBreakEnd() != null ? sh.getBreakEnd().format(TIME_FMT) : "");
                row.createCell(6).setCellValue(sh.getGroupName() != null ? sh.getGroupName() : "");
                row.createCell(7).setCellValue(sh.getColor());
                row.createCell(8).setCellValue(sh.getDepartments().stream().map(Department::getCode).collect(Collectors.joining(",")));
                row.createCell(10).setCellValue(sh.isFlexible() ? "FLEXIBLE" : "FIXED");
                if (sh.getRequiredMinutes() != null) row.createCell(11).setCellValue(sh.getRequiredMinutes());
                // Cột J: phút làm tính sẵn từ backend (để SUMIF lấy được ngay)
                int workMinutes = 0;
                if (sh.getStartTime() != null && sh.getEndTime() != null) {
                    workMinutes = (int) java.time.Duration.between(sh.getStartTime(), sh.getEndTime()).toMinutes();
                    if (sh.getBreakStart() != null && sh.getBreakEnd() != null) {
                        workMinutes -= (int) java.time.Duration.between(sh.getBreakStart(), sh.getBreakEnd()).toMinutes();
                    }
                    workMinutes = Math.max(0, workMinutes);
                }
                row.createCell(9).setCellValue(workMinutes);
            }

            int helperTokenStartCol = fixedCols.length + dates.size();
            for (int r = firstDataRow; r <= lastDataRow; r++) {
                org.apache.poi.ss.usermodel.Row helperRow = s3.createRow(r - 1);
                for (int c = 0; c < dates.size(); c++) {
                    int colIndex = fixedCols.length + c;
                    String visibleRef = "'" + s1.getSheetName() + "'!" + colLetter(colIndex + 1) + r;
                    int tokenBaseCol = helperTokenStartCol + (c * 5);
                    for (int tokenIndex = 1; tokenIndex <= 5; tokenIndex++) {
                        org.apache.poi.ss.usermodel.Cell tokenCell = helperRow.createCell(tokenBaseCol + tokenIndex - 1);
                        tokenCell.setCellFormula(buildHoursTokenTerm(s2Name, visibleRef, tokenIndex));
                    }
                    org.apache.poi.ss.usermodel.Cell helperTotalCell = helperRow.createCell(colIndex);
                    helperTotalCell.setCellFormula(String.format("SUM(%s%d:%s%d)",
                        colLetter(tokenBaseCol + 1), r, colLetter(tokenBaseCol + 5), r));
                }
            }
            wb.setSheetHidden(wb.getSheetIndex(s3), true);

            for (java.util.Map.Entry<String, String> p : formulaPatches.entrySet()) {
                String ref = p.getKey();
                String col = ref.replaceAll("[0-9]", "");
                int rowN = Integer.parseInt(ref.replaceAll("[A-Z]", "")) - 1;
                int colN = 0;
                for (char ch : col.toCharArray()) colN = colN * 26 + (ch - 'A' + 1);
                colN--;
                org.apache.poi.ss.usermodel.Row r = s1.getRow(rowN);
                if (r != null) {
                    org.apache.poi.ss.usermodel.Cell fc = r.getCell(colN);
                    if (fc != null) fc.setCellFormula(p.getValue());
                }
            }
            wb.setForceFormulaRecalculation(true);            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            wb.write(out);
            // Patch workbook.xml để Excel nhận diện file Excel 365 (hỗ trợ LAMBDA/MAP/LET)
            byte[] bytes = patchWorkbook(out.toByteArray());

            String filenameBase = excelI18n.resolve("excel.file.shift", locale);
            return com.bosskin.util.ExcelUtils.buildFileResponse(filenameBase, bytes);
        } catch (java.io.IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /** Trả về [start, end, breakStart|null, breakEnd|null] hoặc null nếu không parse được */
    /** Unzip xlsx, patch sheet1.xml: thay string cell chứa placeholder bằng formula cell */
    private static byte[] patchWorkbook(byte[] xlsx) throws java.io.IOException {
        java.io.ByteArrayOutputStream result = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(xlsx));
             java.util.zip.ZipOutputStream zout = new java.util.zip.ZipOutputStream(result)) {
            java.util.zip.ZipEntry entry;
            boolean hasCalcChain = false;
            StringBuilder calcChainEntries = new StringBuilder();
            while ((entry = zin.getNextEntry()) != null) {
                if (entry.getName().equals("xl/calcChain.xml")) hasCalcChain = true;
                byte[] data = zin.readAllBytes();
                if (entry.getName().equals("xl/worksheets/sheet1.xml")) {
                    String xml = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    // Thêm namespaces từ template để Excel nhận biết dynamic array, tránh @
                    xml = xml.replace("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"",
                        "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                        "xmlns:mc=\"http://schemas.openxmlformats.org/markup-compatibility/2006\" " +
                        "mc:Ignorable=\"x14ac xr xr2 xr3\" " +
                        "xmlns:x14ac=\"http://schemas.microsoft.com/office/spreadsheetml/2009/9/ac\" " +
                        "xmlns:xr=\"http://schemas.microsoft.com/office/spreadsheetml/2014/revision\" " +
                        "xmlns:xr2=\"http://schemas.microsoft.com/office/spreadsheetml/2015/revision2\" " +
                        "xmlns:xr3=\"http://schemas.microsoft.com/office/spreadsheetml/2016/revision3\"");
                    data = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                if (entry.getName().equals("xl/_rels/workbook.xml.rels")) {
                    String xml = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    if (!xml.contains("metadata")) {
                        xml = xml.replace("</Relationships>",
                            "<Relationship Id=\"rIdMeta\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/sheetMetadata\" Target=\"metadata.xml\"/></Relationships>");
                    }
                    data = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                if (entry.getName().equals("[Content_Types].xml")) {
                    String xml = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    if (!xml.contains("calcChain")) {
                        xml = xml.replace("</Types>",
                            "<Override PartName=\"/xl/calcChain.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.calcChain+xml\"/></Types>");
                    }
                    if (!xml.contains("metadata")) {
                        xml = xml.replace("</Types>",
                            "<Override PartName=\"/xl/metadata.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheetMetadata+xml\"/></Types>");
                    }
                    data = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                if (entry.getName().equals("xl/workbook.xml")) {
                    String xml = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                    if (!xml.contains("fileVersion")) {
                        xml = xml.replace("<workbookPr",
                            "<fileVersion appName=\"xl\" lastEdited=\"7\" lowestEdited=\"7\" rupBuild=\"29929\"/><workbookPr");
                    }
                    if (!xml.contains("calcPr")) {
                        xml = xml.replace("</workbook>", "<calcPr calcId=\"191029\"/></workbook>");
                    }
                    // Thêm calcFeatures để Excel nhận biết dynamic array (tránh @ implicit intersection)
                    if (!xml.contains("calcFeatures")) {
                        xml = xml.replace("</workbook>",
                            "<extLst>" +
                            "<ext uri=\"{B58B0392-4F1F-4190-BB64-5DF3571DCE5F}\" xmlns:xcalcf=\"http://schemas.microsoft.com/office/spreadsheetml/2018/calcfeatures\">" +
                            "<xcalcf:calcFeatures>" +
                            "<xcalcf:feature name=\"microsoft.com:RD\"/>" +
                            "<xcalcf:feature name=\"microsoft.com:Single\"/>" +
                            "<xcalcf:feature name=\"microsoft.com:FV\"/>" +
                            "<xcalcf:feature name=\"microsoft.com:CNMTM\"/>" +
                            "<xcalcf:feature name=\"microsoft.com:LET_WF\"/>" +
                            "<xcalcf:feature name=\"microsoft.com:LAMBDA_WF\"/>" +
                            "<xcalcf:feature name=\"microsoft.com:ARRAYTEXT_WF\"/>" +
                            "</xcalcf:calcFeatures></ext></extLst>" +
                            "</workbook>");
                    }
                    data = xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                java.util.zip.ZipEntry newEntry = new java.util.zip.ZipEntry(entry.getName());
                zout.putNextEntry(newEntry);
                zout.write(data);
                zout.closeEntry();
            }
            // Thêm metadata.xml để bật dynamic array (tắt @ implicit intersection)
            zout.putNextEntry(new java.util.zip.ZipEntry("xl/metadata.xml"));
            String metadata = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<metadata xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:xda=\"http://schemas.microsoft.com/office/spreadsheetml/2017/dynamicarray\">" +
                "<metadataTypes count=\"1\"><metadataType name=\"XLDAPR\" minSupportedVersion=\"120000\" " +
                "copy=\"1\" pasteAll=\"1\" pasteValues=\"1\" merge=\"1\" splitFirst=\"1\" rowColShift=\"1\" " +
                "clearFormats=\"1\" clearComments=\"1\" assign=\"1\" coerce=\"1\" cellMeta=\"1\"/></metadataTypes>" +
                "<futureMetadata name=\"XLDAPR\" count=\"1\"><bk><extLst>" +
                "<ext uri=\"{bdbb8cdc-fa1e-496e-a857-3c3f30c029c3}\">" +
                "<xda:dynamicArrayProperties fDynamic=\"1\" fCollapsed=\"0\"/></ext></extLst></bk></futureMetadata>" +
                "<cellMetadata count=\"1\"><bk><rc t=\"1\" v=\"0\"/></bk></cellMetadata></metadata>";
            zout.write(metadata.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zout.closeEntry();

            if (!hasCalcChain) {
                zout.putNextEntry(new java.util.zip.ZipEntry("xl/calcChain.xml"));
                String calcChain = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<calcChain xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                    calcChainEntries.toString() + "</calcChain>";
                zout.write(calcChain.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                zout.closeEntry();
            }
        }
        return result.toByteArray();
    }

    private String buildHoursTokenTerm(String sheetName, String ref, int tokenIndex) {
        String tokenExpr = String.format(
            "TRIM(MID(SUBSTITUTE(%1$s,CHAR(10),REPT(\" \",99)),%2$d,99))",
            ref, ((tokenIndex - 1) * 99) + 1);
        String normalizedTokenExpr = String.format("SUBSTITUTE(%s,\"~\",\"-\")", tokenExpr);
        String startRaw = String.format("LEFT(%1$s,FIND(\"-\",%1$s)-1)", normalizedTokenExpr);
        String endRaw = String.format(
            "MID(%1$s,FIND(\"-\",%1$s)+1,IFERROR(FIND(\"(\",%1$s),LEN(%1$s)+1)-FIND(\"-\",%1$s)-1)",
            normalizedTokenExpr);
        String breakStartRaw = String.format(
            "MID(%1$s,FIND(\"(\",%1$s)+1,FIND(\"-\",%1$s,FIND(\"(\",%1$s))-FIND(\"(\",%1$s)-1)",
            normalizedTokenExpr);
        String breakEndRaw = String.format(
            "MID(%1$s,FIND(\"-\",%1$s,FIND(\"(\",%1$s))+1,FIND(\")\",%1$s)-FIND(\"-\",%1$s,FIND(\"(\",%1$s))-1)",
            normalizedTokenExpr);
        String startTime = String.format("TIMEVALUE(IF(ISNUMBER(SEARCH(\":\",%1$s)),%1$s,%1$s&\":00\"))", startRaw);
        String endTime = String.format("TIMEVALUE(IF(ISNUMBER(SEARCH(\":\",%1$s)),%1$s,%1$s&\":00\"))", endRaw);
        String breakStartTime = String.format("TIMEVALUE(IF(ISNUMBER(SEARCH(\":\",%1$s)),%1$s,%1$s&\":00\"))", breakStartRaw);
        String breakEndTime = String.format("TIMEVALUE(IF(ISNUMBER(SEARCH(\":\",%1$s)),%1$s,%1$s&\":00\"))", breakEndRaw);
        return String.format(
            "IF(%1$s=\"\",0,IFERROR(VLOOKUP(%1$s,'%2$s'!A:J,10,FALSE),IF(ISNUMBER(SEARCH(\"-\",%3$s)),(MOD(%4$s-%5$s,1)-IFERROR(MOD(%6$s-%7$s,1),0))*1440,0)))",
            tokenExpr, sheetName, normalizedTokenExpr, endTime, startTime, breakEndTime, breakStartTime);
    }

    /** Tên cột sheet "Danh sach ca" theo locale — gồm cả cột Phút làm (internal). */
    private String[] shiftListHeaders(java.util.Locale locale) {
        return new String[]{
            excelI18n.resolve("excel.col.shift.code",      locale),
            excelI18n.resolve("excel.col.shift.name",      locale),
            excelI18n.resolve("excel.col.shift.startTime", locale),
            excelI18n.resolve("excel.col.shift.endTime",   locale),
            excelI18n.resolve("excel.col.shift.breakStart",locale),
            excelI18n.resolve("excel.col.shift.breakEnd",  locale),
            excelI18n.resolve("excel.col.shift.groupName", locale),
            excelI18n.resolve("excel.col.shift.color",     locale),
            excelI18n.resolve("excel.col.shift.deptCodes", locale),
            "Phut lam", // internal column — not user-facing, kept as fixed key
            excelI18n.resolve("excel.col.shift.shiftType", locale),
            excelI18n.resolve("excel.col.shift.requiredMinutes", locale)
        };
    }
}
