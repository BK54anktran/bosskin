package com.bosskin.service.report;
import com.bosskin.entity.ExcelHistory;
import com.bosskin.entity.payroll.Payroll;


import com.bosskin.entity.*;
import com.bosskin.entity.ExcelHistory.HistoryType;
import com.bosskin.repository.*;
import com.bosskin.util.ExcelI18n;
import com.bosskin.util.ExcelUtils;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.Locale;
import java.util.stream.Collectors;

/** Tiện ích dựng file Excel cho các báo cáo (kiểu ô, ghi tiêu đề, biểu đồ). */
final class ReportExcelKit {

    private ReportExcelKit() {}

    /** Column bar chart nhúng vào sheet, tham chiếu dữ liệu từ cell range. */
    static void addBarChart(XSSFSheet sheet, String title,
            int r1, int r2, int catCol, int[] valCols, String[] names,
            int ancC1, int ancR1, int ancC2, int ancR2) {
        XSSFDrawing d = sheet.createDrawingPatriarch();
        XSSFChart chart = d.createChart(d.createAnchor(0, 0, 0, 0, ancC1, ancR1, ancC2, ancR2));
        chart.setTitleText(title); chart.setTitleOverlay(false);
        XDDFChartLegend legend = chart.getOrAddLegend();
        legend.setPosition(LegendPosition.BOTTOM);
        XDDFCategoryAxis catAxis = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis valAxis = chart.createValueAxis(AxisPosition.LEFT);
        valAxis.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFBarChartData data = (XDDFBarChartData) chart.createData(ChartTypes.BAR, catAxis, valAxis);
        data.setBarDirection(BarDirection.COL);
        XDDFCategoryDataSource cats = XDDFDataSourcesFactory.fromStringCellRange(
            sheet, new CellRangeAddress(r1, r2, catCol, catCol));
        for (int i = 0; i < valCols.length; i++) {
            XDDFNumericalDataSource<Double> vals = XDDFDataSourcesFactory.fromNumericCellRange(
                sheet, new CellRangeAddress(r1, r2, valCols[i], valCols[i]));
            XDDFBarChartData.Series s = (XDDFBarChartData.Series) data.addSeries(cats, vals);
            s.setTitle(names[i], null);
        }
        chart.plot(data);
    }

    /** Line chart nhúng vào sheet, tham chiếu dữ liệu từ cell range. */
    static void addLineChart(XSSFSheet sheet, String title,
            int r1, int r2, int catCol, int[] valCols, String[] names,
            int ancC1, int ancR1, int ancC2, int ancR2) {
        XSSFDrawing d = sheet.createDrawingPatriarch();
        XSSFChart chart = d.createChart(d.createAnchor(0, 0, 0, 0, ancC1, ancR1, ancC2, ancR2));
        chart.setTitleText(title); chart.setTitleOverlay(false);
        XDDFChartLegend legend = chart.getOrAddLegend();
        legend.setPosition(LegendPosition.BOTTOM);
        XDDFCategoryAxis catAxis = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis valAxis = chart.createValueAxis(AxisPosition.LEFT);
        valAxis.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFLineChartData data = (XDDFLineChartData) chart.createData(ChartTypes.LINE, catAxis, valAxis);
        XDDFCategoryDataSource cats = XDDFDataSourcesFactory.fromStringCellRange(
            sheet, new CellRangeAddress(r1, r2, catCol, catCol));
        for (int i = 0; i < valCols.length; i++) {
            XDDFNumericalDataSource<Double> vals = XDDFDataSourcesFactory.fromNumericCellRange(
                sheet, new CellRangeAddress(r1, r2, valCols[i], valCols[i]));
            XDDFLineChartData.Series s = (XDDFLineChartData.Series) data.addSeries(cats, vals);
            s.setTitle(names[i], null);
            s.setSmooth(false);
            s.setMarkerStyle(MarkerStyle.CIRCLE);
        }
        chart.plot(data);
    }

    static void writeHeader(XSSFSheet sheet, XSSFCellStyle hdrStyle, String[] headers) {
        writeHeader(sheet, hdrStyle, 0, headers);
    }

    static void writeHeader(XSSFSheet sheet, XSSFCellStyle hdrStyle, int rowIdx, String[] headers) {
        Row hRow = sheet.createRow(rowIdx);
        hRow.setHeight((short) 500);
        for (int i = 0; i < headers.length; i++) {
            Cell c = hRow.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(hdrStyle);
        }
    }

    static void setCell(Row row, int col, String val, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(val != null ? val : "");
        c.setCellStyle(style);
    }

    static void setCell(Row row, int col, int val, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(val);
        c.setCellStyle(style);
    }

    /** Picks intStyle for whole numbers to avoid LibreOffice trailing-dot rendering. */
    static void setCellD(Row row, int col, double val, CellStyle decStyle, CellStyle intStyle) {
        Cell c = row.createCell(col);
        c.setCellValue(val);
        c.setCellStyle(val % 1.0 == 0.0 ? intStyle : decStyle);
    }

    static void setCellBD(Row row, int col, BigDecimal val, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(val != null ? val.doubleValue() : 0);
        c.setCellStyle(style);
    }

    /** Picks intStyle for whole-number BigDecimals to avoid LibreOffice trailing-dot rendering. */
    static void setCellBD(Row row, int col, BigDecimal val, CellStyle decStyle, CellStyle intStyle) {
        Cell c = row.createCell(col);
        double dv = val != null ? val.doubleValue() : 0;
        c.setCellValue(dv);
        c.setCellStyle(dv % 1.0 == 0.0 ? intStyle : decStyle);
    }

    static void autoSizeColumns(XSSFSheet sheet, int count) {
        for (int i = 0; i < count; i++) {
            sheet.setColumnWidth(i, Math.min(30 * 256, Math.max(12 * 256, 18 * 256)));
        }
    }

    static XSSFCellStyle headerStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(new byte[]{(byte)0xFF,(byte)0xFF,(byte)0xFF}, null));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new byte[]{(byte)0x21,(byte)0x5C,(byte)0x98}, null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.MEDIUM);
        style.setWrapText(true);
        return style;
    }

    static XSSFCellStyle dataStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    static XSSFCellStyle numStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    static XSSFCellStyle moneyStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("#,##0.##"));
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    static XSSFCellStyle moneyIntStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("#,##0"));
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    static XSSFCellStyle hrsStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("#,##0.0#"));
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    static XSSFCellStyle pctStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setDataFormat(wb.getCreationHelper().createDataFormat().getFormat("0.0"));
        style.setAlignment(HorizontalAlignment.RIGHT);
        style.setBorderRight(BorderStyle.HAIR);
        style.setBorderBottom(BorderStyle.HAIR);
        return style;
    }

    static XSSFCellStyle boldStyle(XSSFWorkbook wb) {
        XSSFCellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setBorderTop(BorderStyle.MEDIUM);
        return style;
    }

    static byte[] toBytes(XSSFWorkbook wb) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        }
    }

    static BigDecimal sumPayrollEntries(Map<String, Payroll.DeductionEntry> m) {
        if (m == null || m.isEmpty()) return BigDecimal.ZERO;
        return m.values().stream()
            .map(Payroll.DeductionEntry::getAmount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    static BigDecimal sum(List<Payroll> payrolls, java.util.function.Function<Payroll, BigDecimal> getter) {
        return payrolls.stream()
            .map(getter)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static String nz(String v) { return v == null ? "" : v; }

    static double nvl(Double v) { return v != null ? v : 0.0; }

    static BigDecimal bdNvl(BigDecimal v) { return v != null ? v : BigDecimal.ZERO; }

    static int asInt(Object o) { return o == null ? 0 : ((Number) o).intValue(); }

    static double asDbl(Object o) { return o == null ? 0.0 : ((Number) o).doubleValue(); }
}
