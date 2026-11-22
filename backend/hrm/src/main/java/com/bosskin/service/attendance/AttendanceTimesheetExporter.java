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
import org.apache.poi.common.usermodel.HyperlinkType;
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
import com.bosskin.service.excel.ExcelHistoryHelper;

import static com.bosskin.service.attendance.AttendanceExcelService.*;

/** Xuất bảng công (theo khoảng ngày) và bảng công theo ngày ra Excel. */
@Service
@RequiredArgsConstructor
public class AttendanceTimesheetExporter {

    private final ExcelI18n excelI18n;
    private final ExcelHistoryHelper historyHelper;

    public ResponseEntity<byte[]> exportTimesheetRange(
            Long companyId, Long userId,
            String employeeName, String employeeCode,
            LocalDate from, LocalDate to,
            List<com.bosskin.dto.attendance.AttendanceDTO.TimesheetRow> rows,
            boolean dayNightMode, boolean otEnabled, boolean showPunchLocation,
            java.util.Locale locale) {

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Map<CellStyle, CellStyle> linkStyles = new HashMap<>();
            XSSFColor blue  = new XSSFColor(new byte[]{(byte)0x21,(byte)0x5C,(byte)0x98}, null);
            XSSFColor red   = new XSSFColor(new byte[]{(byte)0xDC,(byte)0x26,(byte)0x26}, null);
            XSSFColor redBg = new XSSFColor(new byte[]{(byte)0xFE,(byte)0xE2,(byte)0xE2}, null);

            XSSFFont whiteFont = wb.createFont(); whiteFont.setBold(true);
            whiteFont.setColor(new XSSFColor(new byte[]{(byte)0xFF,(byte)0xFF,(byte)0xFF}, null));
            XSSFFont redFont = wb.createFont(); redFont.setBold(true); redFont.setColor(red);

            XSSFCellStyle hStyle = wb.createCellStyle();
            hStyle.setFont(whiteFont); hStyle.setFillForegroundColor(blue);
            hStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            hStyle.setAlignment(HorizontalAlignment.CENTER);
            hStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            hStyle.setBorderBottom(BorderStyle.MEDIUM); hStyle.setBorderRight(BorderStyle.THIN);
            hStyle.setWrapText(true);

            XSSFCellStyle wStyle = wb.createCellStyle();
            wStyle.setFont(redFont); wStyle.setFillForegroundColor(redBg);
            wStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            wStyle.setAlignment(HorizontalAlignment.CENTER);
            wStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            wStyle.setBorderBottom(BorderStyle.MEDIUM); wStyle.setBorderRight(BorderStyle.HAIR);
            wStyle.setWrapText(true);

            CellStyle cellStyle = wb.createCellStyle();
            cellStyle.setAlignment(HorizontalAlignment.CENTER);
            cellStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            cellStyle.setBorderRight(BorderStyle.HAIR); cellStyle.setBorderBottom(BorderStyle.HAIR);

            CellStyle wCellStyle = wb.createCellStyle();
            wCellStyle.setAlignment(HorizontalAlignment.CENTER);
            wCellStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            wCellStyle.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            wCellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            wCellStyle.setBorderRight(BorderStyle.HAIR); wCellStyle.setBorderBottom(BorderStyle.HAIR);

            CellStyle fixedStyle = wb.createCellStyle();
            fixedStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            fixedStyle.setBorderRight(BorderStyle.THIN); fixedStyle.setBorderBottom(BorderStyle.HAIR);

            String sheetName = sanitizeSheetName(
                excelI18n.resolve("excel.sheet.attendance.timesheet", locale, to.format(SHEET_DATE_FMT)));
            Sheet sheet = wb.createSheet(sheetName);

            // Build column list
            List<String> cols = new java.util.ArrayList<>(java.util.Arrays.asList(
                excelI18n.resolve("excel.col.attendance.date",           locale),
                excelI18n.resolve("excel.col.attendance.dayOfWeek",      locale),
                excelI18n.resolve("excel.col.attendance.leave",          locale),
                excelI18n.resolve("excel.col.attendance.shift",          locale),
                excelI18n.resolve("excel.col.attendance.breakTime",      locale),
                excelI18n.resolve("excel.col.attendance.checkIn",        locale),
                excelI18n.resolve("excel.col.attendance.checkOut",       locale),
                excelI18n.resolve("excel.col.attendance.requestCheckIn", locale),
                excelI18n.resolve("excel.col.attendance.requestCheckOut",locale),
                excelI18n.resolve("excel.col.attendance.totalHours",     locale),
                excelI18n.resolve("excel.col.attendance.dayHours",       locale)
            ));
            if (otEnabled) cols.add(excelI18n.resolve("excel.col.attendance.otDay",     locale));
            if (dayNightMode) {
                cols.add(excelI18n.resolve("excel.col.attendance.nightHours", locale));
                if (otEnabled) cols.add(excelI18n.resolve("excel.col.attendance.otNight", locale));
            }
            cols.add(excelI18n.resolve("excel.col.attendance.checkInNote",   locale)); // chỉ đọc (V37)
            cols.add(excelI18n.resolve("excel.col.attendance.checkOutNote",  locale));
            if (showPunchLocation) { // chỉ đọc: tên địa điểm đã lưu, không có thì toạ độ + link Google Maps
                cols.add(excelI18n.resolve("excel.col.attendance.checkInSavedLocation",  locale));
                cols.add(excelI18n.resolve("excel.col.attendance.checkOutSavedLocation", locale));
            }
            cols.add(excelI18n.resolve("excel.col.attendance.status",        locale));
            cols.add(excelI18n.resolve("excel.col.attendance.approveStatus", locale));
            cols.add(excelI18n.resolve("excel.col.attendance.delete",        locale));

            int[] colWidths = new int[cols.size()];
            colWidths[0] = 8; colWidths[1] = 6;
            for (int i = 2; i < cols.size(); i++) colWidths[i] = 16;

            // Header row
            Row hRow = sheet.createRow(0); hRow.setHeight((short)600);
            for (int c = 0; c < cols.size(); c++) {
                Cell cell = hRow.createCell(c); cell.setCellValue(cols.get(c));
                cell.setCellStyle(hStyle);
                sheet.setColumnWidth(c, colWidths[c] * 256);
            }

            // Info row (employee)
            Row infoRow = sheet.createRow(1);
            Cell infoCell = infoRow.createCell(0);
            infoCell.setCellValue(employeeCode + " - " + employeeName + "   |   "
                + from.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + " → " + to.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            infoCell.setCellStyle(fixedStyle);
            if (cols.size() > 1) sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(1, 1, 0, cols.size() - 1));

            int rowIdx = 2;
            for (com.bosskin.dto.attendance.AttendanceDTO.TimesheetRow r : rows) {
                boolean weekend = r.isWeekend();
                CellStyle cs = weekend ? wCellStyle : cellStyle;
                Row row = sheet.createRow(rowIdx++);
                row.setHeight((short)400);
                // Ca làm: dùng shiftStart-shiftEnd nếu có, fallback shiftName
                String caLam = "";
                if (r.getShiftStart() != null && r.getShiftEnd() != null)
                    caLam = r.getShiftStart().format(TIME_FMT) + " - " + r.getShiftEnd().format(TIME_FMT);
                else if (r.getShiftName() != null)
                    caLam = r.getShiftName();

                // Trạng thái: từ workFlags (giống màn hình); fallback status chỉ khi có record thực
                String trangThai = "";
                if (r.getWorkFlags() != null && !r.getWorkFlags().isEmpty()) {
                    trangThai = java.util.Arrays.stream(r.getWorkFlags().split(","))
                        .map(f -> workFlagLabel(f.trim(), locale))
                        .collect(java.util.stream.Collectors.joining(", "));
                } else if (r.getStatus() != null && r.getAttendanceId() != null) {
                    // Chỉ hiện status khi có record chấm công thực (tránh hiện "Vắng" ngày không có ca)
                    trangThai = attendanceStatusLabel(r.getStatus().name(), locale);
                }

                int ci = 0;
                setCell(row, ci++, r.getDate() != null ? String.valueOf(r.getDate().getDayOfMonth()) : "", cs);
                setCell(row, ci++, r.getDate() != null ? weekdayLabel(r.getDate().getDayOfWeek().getValue() % 7, locale) : "", cs);
                setCell(row, ci++, r.getLeaveCode() != null ? r.getLeaveCode() : "", cs);
                setCell(row, ci++, caLam, cs);
                setCell(row, ci++, r.getBreakMinutes() > 0 ? formatMins(r.getBreakMinutes()) : "", cs);
                // Check-in: ưu tiên override → actual (giống màn hình)
                String checkInVal = r.getOverrideCheckIn() != null ? r.getOverrideCheckIn().format(TIME_FMT)
                    : (r.getCheckIn() != null ? r.getCheckIn().format(TIME_FMT) : "");
                String checkOutVal = r.getOverrideCheckOut() != null ? r.getOverrideCheckOut().format(TIME_FMT)
                    : (r.getCheckOut() != null ? r.getCheckOut().format(TIME_FMT) : "");
                setCell(row, ci++, checkInVal, cs);
                setCell(row, ci++, checkOutVal, cs);
                setCell(row, ci++, r.getRequestedCheckIn() != null ? r.getRequestedCheckIn().format(TIME_FMT) : "", cs);
                setCell(row, ci++, r.getRequestedCheckOut() != null ? r.getRequestedCheckOut().format(TIME_FMT) : "", cs);
                setCell(row, ci++, r.getTotalHours() > 0 ? formatHours(r.getTotalHours()) : "", cs);
                setCell(row, ci++, r.getRegularDayHours() > 0 ? formatHours(r.getRegularDayHours()) : "", cs);
                if (otEnabled) {
                    double otDay = r.getOverrideOtDayMinutes() != null
                        ? r.getOverrideOtDayMinutes() / 60.0 : r.getOtDayHours();
                    setCell(row, ci++, otDay > 0 ? formatHours(otDay) : "", cs);
                }
                if (dayNightMode) {
                    setCell(row, ci++, r.getRegularNightHours() > 0 ? formatHours(r.getRegularNightHours()) : "", cs);
                    if (otEnabled) {
                        double otNight = r.getOverrideOtNightMinutes() != null
                            ? r.getOverrideOtNightMinutes() / 60.0 : r.getOtNightHours();
                        setCell(row, ci++, otNight > 0 ? formatHours(otNight) : "", cs);
                    }
                }
                setCell(row, ci++, r.getCheckInNote() != null ? r.getCheckInNote() : "", cs);
                setCell(row, ci++, r.getCheckOutNote() != null ? r.getCheckOutNote() : "", cs);
                if (showPunchLocation) {
                    locationCell(wb, linkStyles, row, ci++, r.getCheckInSavedLocationName(), r.getCheckInLatitude(), r.getCheckInLongitude(), cs);
                    locationCell(wb, linkStyles, row, ci++, r.getCheckOutSavedLocationName(), r.getCheckOutLatitude(), r.getCheckOutLongitude(), cs);
                }
                setCell(row, ci++, trangThai, cs);
                setCell(row, ci++, r.isApproved() ? "true" : "false", cs);
                setCell(row, ci++, "", cs); // Xóa — user điền "x" để xóa khi import
            }

            sheet.createFreezePane(0, 2);
            autoSizeAll(sheet, cols.size());

            wb.setForceFormulaRecalculation(true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            String filenameBase = excelI18n.resolve("excel.file.attendance.timesheet", locale)
                + "-" + employeeCode
                + "-" + from.format(DateTimeFormatter.ofPattern("ddMMyyyy"))
                + "-" + to.format(DateTimeFormatter.ofPattern("ddMMyyyy"));
            historyHelper.save(companyId, userId, HistoryType.EXPORT, "attendance",
                    filenameBase + ".xlsx", out.toByteArray(), null, null, null);
            return ExcelUtils.buildFileResponse(filenameBase, out.toByteArray());
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    public ResponseEntity<byte[]> exportDayView(
            Long companyId, Long userId,
            LocalDate date,
            List<com.bosskin.dto.attendance.AttendanceDTO.DayViewRow> dayRows,
            boolean dayNightMode, boolean otEnabled, boolean showPunchLocation,
            java.util.Locale locale) {

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            Map<CellStyle, CellStyle> linkStyles = new HashMap<>();
            wb.setCellFormulaValidation(false);

            XSSFColor blue = new XSSFColor(new byte[]{(byte)0x21,(byte)0x5C,(byte)0x98}, null);

            XSSFFont whiteFont = wb.createFont(); whiteFont.setBold(true);
            whiteFont.setColor(new XSSFColor(new byte[]{(byte)0xFF,(byte)0xFF,(byte)0xFF}, null));

            XSSFCellStyle hStyle = wb.createCellStyle();
            hStyle.setFont(whiteFont); hStyle.setFillForegroundColor(blue);
            hStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            hStyle.setAlignment(HorizontalAlignment.CENTER);
            hStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            hStyle.setBorderBottom(BorderStyle.MEDIUM); hStyle.setBorderRight(BorderStyle.THIN);
            hStyle.setWrapText(true);

            CellStyle cellStyle = wb.createCellStyle();
            cellStyle.setAlignment(HorizontalAlignment.CENTER);
            cellStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            cellStyle.setBorderRight(BorderStyle.HAIR); cellStyle.setBorderBottom(BorderStyle.HAIR);

            CellStyle empStyle = wb.createCellStyle();
            empStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            empStyle.setBorderRight(BorderStyle.THIN); empStyle.setBorderBottom(BorderStyle.HAIR);
            empStyle.setWrapText(true);

            CellStyle fixedStyle = wb.createCellStyle();
            fixedStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            fixedStyle.setBorderRight(BorderStyle.THIN); fixedStyle.setBorderBottom(BorderStyle.HAIR);

            // Cột: Nhân viên (fixed) + các cột giống tab Theo tháng
            List<String> cols = new ArrayList<>(java.util.Arrays.asList(
                excelI18n.resolve("excel.col.attendance.employee",       locale),
                excelI18n.resolve("excel.col.attendance.leave",          locale),
                excelI18n.resolve("excel.col.attendance.shift",          locale),
                excelI18n.resolve("excel.col.attendance.breakTime",      locale),
                excelI18n.resolve("excel.col.attendance.checkIn",        locale),
                excelI18n.resolve("excel.col.attendance.checkOut",       locale),
                excelI18n.resolve("excel.col.attendance.requestCheckIn", locale),
                excelI18n.resolve("excel.col.attendance.requestCheckOut",locale),
                excelI18n.resolve("excel.col.attendance.totalHours",     locale),
                excelI18n.resolve("excel.col.attendance.dayHours",       locale)
            ));
            if (otEnabled) cols.add(excelI18n.resolve("excel.col.attendance.otDay",     locale));
            if (dayNightMode) {
                cols.add(excelI18n.resolve("excel.col.attendance.nightHours", locale));
                if (otEnabled) cols.add(excelI18n.resolve("excel.col.attendance.otNight", locale));
            }
            cols.add(excelI18n.resolve("excel.col.attendance.checkInNote",   locale)); // chỉ đọc (V37)
            cols.add(excelI18n.resolve("excel.col.attendance.checkOutNote",  locale));
            if (showPunchLocation) { // chỉ đọc: tên địa điểm đã lưu, không có thì toạ độ + link Google Maps
                cols.add(excelI18n.resolve("excel.col.attendance.checkInSavedLocation",  locale));
                cols.add(excelI18n.resolve("excel.col.attendance.checkOutSavedLocation", locale));
            }
            cols.add(excelI18n.resolve("excel.col.attendance.status",        locale));
            cols.add(excelI18n.resolve("excel.col.attendance.approveStatus", locale));
            cols.add(excelI18n.resolve("excel.col.attendance.delete",        locale));

            String sheetName = sanitizeSheetName(
                excelI18n.resolve("excel.sheet.attendance.day", locale, date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))));
            Sheet sheet = wb.createSheet(sheetName);

            // Info row — ngày
            Row infoRow = sheet.createRow(0);
            Cell infoCell = infoRow.createCell(0);
            String dayLabel = excelI18n.resolve("excel.sheet.attendance.day", locale, date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            infoCell.setCellValue(dayLabel);
            infoCell.setCellStyle(fixedStyle);
            if (cols.size() > 1) sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, cols.size() - 1));

            // Header
            Row hRow = sheet.createRow(1); hRow.setHeight((short)600);
            sheet.setColumnWidth(0, 32 * 256); // Nhân viên
            for (int c = 0; c < cols.size(); c++) {
                Cell cell = hRow.createCell(c); cell.setCellValue(cols.get(c));
                cell.setCellStyle(hStyle);
                if (c > 0) sheet.setColumnWidth(c, 16 * 256);
            }

            // Data rows — group by employee, mỗi slot 1 dòng, merge cột NV nếu nhiều slot
            int rowIdx = 2;
            // group theo employeeId giữ thứ tự
            java.util.LinkedHashMap<Long, List<com.bosskin.dto.attendance.AttendanceDTO.DayViewRow>> byEmp = new java.util.LinkedHashMap<>();
            for (var r : dayRows) byEmp.computeIfAbsent(r.getEmployeeId(), k -> new ArrayList<>()).add(r);

            for (var entry : byEmp.entrySet()) {
                var slots = entry.getValue();
                if (slots.isEmpty()) continue;
                var firstSlot = slots.get(0);
                String empLabel = (firstSlot.getEmployeeCode() != null ? firstSlot.getEmployeeCode() : "")
                    + " - " + (firstSlot.getEmployeeFullName() != null ? firstSlot.getEmployeeFullName() : "")
                    + (firstSlot.getDepartmentName() != null ? "\n" + firstSlot.getDepartmentName() : "");

                int empStartRow = rowIdx;
                for (var r : slots) {
                    Row row = sheet.createRow(rowIdx++); row.setHeight((short)-1);

                    // Cột NV: chỉ ghi ở slot đầu, merge sau
                    if (r == firstSlot) {
                        Cell empCell = row.createCell(0);
                        empCell.setCellValue(empLabel);
                        empCell.setCellStyle(empStyle);
                    } else {
                        row.createCell(0).setCellStyle(empStyle);
                    }

                    String caLam = "";
                    if (r.getShiftStart() != null && r.getShiftEnd() != null)
                        caLam = r.getShiftStart().format(TIME_FMT) + " - " + r.getShiftEnd().format(TIME_FMT);
                    else if (r.getShiftName() != null) caLam = r.getShiftName();

                    String trangThai = "";
                    if (r.getWorkFlags() != null && !r.getWorkFlags().isEmpty()) {
                        trangThai = java.util.Arrays.stream(r.getWorkFlags().split(","))
                            .map(f -> workFlagLabel(f.trim(), locale))
                            .collect(java.util.stream.Collectors.joining(", "));
                    } else if (r.getStatus() != null && r.getAttendanceId() != null) {
                        trangThai = attendanceStatusLabel(r.getStatus().name(), locale);
                    }

                    String checkInVal = r.getOverrideCheckIn() != null ? r.getOverrideCheckIn().format(TIME_FMT)
                        : (r.getCheckIn() != null ? r.getCheckIn().format(TIME_FMT) : "");
                    String checkOutVal = r.getOverrideCheckOut() != null ? r.getOverrideCheckOut().format(TIME_FMT)
                        : (r.getCheckOut() != null ? r.getCheckOut().format(TIME_FMT) : "");

                    int ci = 1;
                    setCell(row, ci++, r.getLeaveCode() != null ? r.getLeaveCode() : "", cellStyle);
                    setCell(row, ci++, caLam, cellStyle);
                    setCell(row, ci++, r.getBreakMinutes() > 0 ? formatMins(r.getBreakMinutes()) : "", cellStyle);
                    setCell(row, ci++, checkInVal, cellStyle);
                    setCell(row, ci++, checkOutVal, cellStyle);
                    setCell(row, ci++, r.getRequestedCheckIn() != null ? r.getRequestedCheckIn().format(TIME_FMT) : "", cellStyle);
                    setCell(row, ci++, r.getRequestedCheckOut() != null ? r.getRequestedCheckOut().format(TIME_FMT) : "", cellStyle);
                    setCell(row, ci++, r.getTotalHours() > 0 ? formatHours(r.getTotalHours()) : "", cellStyle);
                    setCell(row, ci++, r.getRegularDayHours() > 0 ? formatHours(r.getRegularDayHours()) : "", cellStyle);
                    if (otEnabled) {
                        double otDay = r.getOverrideOtDayMinutes() != null
                            ? r.getOverrideOtDayMinutes() / 60.0 : r.getOtDayHours();
                        setCell(row, ci++, otDay > 0 ? formatHours(otDay) : "", cellStyle);
                    }
                    if (dayNightMode) {
                        setCell(row, ci++, r.getRegularNightHours() > 0 ? formatHours(r.getRegularNightHours()) : "", cellStyle);
                        if (otEnabled) {
                            double otNight = r.getOverrideOtNightMinutes() != null
                                ? r.getOverrideOtNightMinutes() / 60.0 : r.getOtNightHours();
                            setCell(row, ci++, otNight > 0 ? formatHours(otNight) : "", cellStyle);
                        }
                    }
                    setCell(row, ci++, r.getCheckInNote() != null ? r.getCheckInNote() : "", cellStyle);
                    setCell(row, ci++, r.getCheckOutNote() != null ? r.getCheckOutNote() : "", cellStyle);
                    if (showPunchLocation) {
                        locationCell(wb, linkStyles, row, ci++, r.getCheckInSavedLocationName(), r.getCheckInLatitude(), r.getCheckInLongitude(), cellStyle);
                        locationCell(wb, linkStyles, row, ci++, r.getCheckOutSavedLocationName(), r.getCheckOutLatitude(), r.getCheckOutLongitude(), cellStyle);
                    }
                    setCell(row, ci++, trangThai, cellStyle);
                    setCell(row, ci++, r.isApproved() ? "true" : "false", cellStyle);
                    setCell(row, ci++, "", cellStyle); // Xóa — user điền "x" để xóa khi import
                }
                // Merge cột NV nếu nhiều slot
                if (slots.size() > 1) {
                    sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(empStartRow, rowIdx - 1, 0, 0));
                }
            }

            sheet.createFreezePane(1, 2);
            autoSizeAll(sheet, cols.size());

            wb.setForceFormulaRecalculation(true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            String filenameBase = excelI18n.resolve("excel.file.attendance.day", locale)
                + "-" + date.format(DateTimeFormatter.ofPattern("ddMMyyyy"));
            historyHelper.save(companyId, userId, HistoryType.EXPORT, "attendance",
                    filenameBase + ".xlsx", out.toByteArray(), null, null, null);
            return ExcelUtils.buildFileResponse(filenameBase, out.toByteArray());
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /**
     * Ô vị trí lúc chấm: có địa điểm đã lưu thì ghi tên, không có mà có toạ độ thì ghi "vĩ độ, kinh độ"; có toạ độ thì gắn
     * liên kết mở Google Maps. Không có cả hai → ô trống.
     */
    static void locationCell(Workbook wb, Map<CellStyle, CellStyle> linkStyles, Row row, int col,
                                     String savedName, Double lat, Double lng, CellStyle cs) {
        boolean hasCoords = lat != null && lng != null;
        String text = savedName != null && !savedName.isBlank() ? savedName
            : hasCoords ? String.format(Locale.ROOT, "%.5f, %.5f", lat, lng) : "";
        if (text.isEmpty()) {
            setCell(row, col, "", cs);
            return;
        }
        if (!hasCoords) {
            setCell(row, col, text, cs);
            return;
        }
        Cell cell = row.createCell(col);
        cell.setCellValue(text);
        Hyperlink link = wb.getCreationHelper().createHyperlink(HyperlinkType.URL);
        link.setAddress(String.format(Locale.ROOT, "https://www.google.com/maps?q=%.6f,%.6f", lat, lng));
        cell.setHyperlink(link);
        cell.setCellStyle(linkStyles.computeIfAbsent(cs, base -> {
            CellStyle ls = wb.createCellStyle();
            ls.cloneStyleFrom(base);
            Font f = wb.createFont();
            f.setColor(IndexedColors.BLUE.getIndex());
            f.setUnderline(Font.U_SINGLE);
            ls.setFont(f);
            return ls;
        }));
    }

    /** Nhãn cờ công (đúng giờ, đi trễ…) theo ngôn ngữ người xuất file; cờ lạ giữ nguyên mã. */
    private String workFlagLabel(String flag, Locale locale) {
        String key = "excel.enum.attFlag." + flag;
        String v = excelI18n.resolve(key, locale);
        return v == null || v.equals(key) ? flag : v;
    }

    private String attendanceStatusLabel(String status, Locale locale) {
        String key = "excel.enum.attStatus." + status;
        String v = excelI18n.resolve(key, locale);
        return v == null || v.equals(key) ? status : v;
    }

    /** Thứ viết tắt theo ngôn ngữ; [dow] 0 = chủ nhật … 6 = thứ bảy. */
    private String weekdayLabel(int dow, Locale locale) {
        String key = "excel.enum.weekday." + dow;
        String v = excelI18n.resolve(key, locale);
        return v == null || v.equals(key) ? WEEKDAY_VI[dow] : v;
    }
}
