package com.bosskin.util;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Tiêu đề 2 tầng của sheet Excel (như bảng ở màn hình): ô nhóm gộp NGANG trên các cột liền nhau cùng nhóm, tiêu đề con ở tầng dưới;
 * cột không thuộc nhóm (và cột Lệnh) gộp DỌC qua cả hai tầng. Dữ liệu bắt đầu ở dòng thứ 3 (chỉ số 2).
 */
public final class ExcelHeaderTiers {

    private ExcelHeaderTiers() {}

    /** Số dòng tiêu đề của sheet có nhóm. */
    public static final int ROWS = 2;

    public static boolean any(List<? extends ExcelColumn<?>> cols) {
        return cols.stream().anyMatch(c -> c.getHeaderGroup() != null);
    }

    /**
     * Ghi 2 dòng tiêu đề từ cột {@code firstCol}. {@code label} cho chữ tiêu đề của cột không có nhóm; cột Lệnh (nếu có) do nơi gọi
     * ghi trước (chữ ở dòng 0) — hàm này chỉ gộp dọc ô đó.
     */
    public static <T> void write(Sheet sh, boolean commandColumn, String commandHeader, List<ExcelColumn<T>> cols,
                                 Function<ExcelColumn<T>, String> label, CellStyle style) {
        Row top = sh.getRow(0) != null ? sh.getRow(0) : sh.createRow(0);
        Row sub = sh.getRow(1) != null ? sh.getRow(1) : sh.createRow(1);
        top.setHeight((short) 600);
        sub.setHeight((short) 600);
        // Tiêu đề dài xuống dòng thay vì bị cắt hai đầu; ô nhóm (tầng trên) chỉ có đường phân cách mảnh màu trắng,
        // không mang viền dưới đậm màu đen của tiêu đề cuối (viền đó chỉ nằm dưới tầng con / ô gộp dọc).
        CellStyle wrapped = sh.getWorkbook().createCellStyle();
        wrapped.cloneStyleFrom(style);
        wrapped.setWrapText(true);
        CellStyle groupTop = sh.getWorkbook().createCellStyle();
        groupTop.cloneStyleFrom(wrapped);
        groupTop.setBorderBottom(BorderStyle.THIN);
        groupTop.setBottomBorderColor(IndexedColors.WHITE.getIndex());
        style = wrapped;
        int ci = 0;
        if (commandColumn) {
            put(top, 0, commandHeader, style);
            put(sub, 0, null, style);
            sh.addMergedRegion(new CellRangeAddress(0, 1, 0, 0));
            ci = 1;
        }
        int i = 0;
        while (i < cols.size()) {
            ExcelColumn<T> col = cols.get(i);
            String g = col.getHeaderGroup();
            if (g == null) {
                put(top, ci, label.apply(col), style);
                put(sub, ci, null, style);
                sh.addMergedRegion(new CellRangeAddress(0, 1, ci, ci));
                ci++;
                i++;
                continue;
            }
            int j = i;
            while (j < cols.size() && g.equals(cols.get(j).getHeaderGroup())) j++;
            put(top, ci, g, groupTop);
            for (int k = i; k < j; k++) {
                if (k > i) put(top, ci + (k - i), null, groupTop);
                put(sub, ci + (k - i), cols.get(k).getSubHeader() != null ? cols.get(k).getSubHeader() : label.apply(cols.get(k)), style);
            }
            if (j - i > 1) sh.addMergedRegion(new CellRangeAddress(0, 0, ci, ci + (j - i) - 1));
            ci += j - i;
            i = j;
        }
    }

    private static void put(Row row, int col, String value, CellStyle style) {
        Cell c = row.createCell(col);
        if (value != null) c.setCellValue(value);
        if (style != null) c.setCellStyle(style);
    }

    /**
     * File có tiêu đề 2 tầng? Dòng 1 (tầng dưới) có ô tiêu đề con khớp {@code knownSubHeaders} và ô ở cột Lệnh (cột {@code commandCol},
     * nếu có) để trống — dòng dữ liệu của file 1 tầng không bao giờ thoả cả hai.
     */
    public static boolean looksTiered(Sheet sh, int commandCol, java.util.Set<String> knownSubHeaders, java.util.function.Function<Cell, String> read) {
        Row top = sh.getRow(0), sub = sh.getRow(1);
        if (top == null || sub == null) return false;
        if (commandCol >= 0) {
            Cell c = sub.getCell(commandCol);
            if (c != null && !read.apply(c).isBlank()) return false;
        }
        for (Cell c : sub) {
            if (c.getColumnIndex() == commandCol) continue;
            if (knownSubHeaders.contains(read.apply(c).trim().toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    /**
     * Tên cột hiệu lực của file 2 tầng → chỉ số cột: có tiêu đề con thì {@code nhóm + GROUP_SEP + con} (nhóm lấy từ ô gộp, hoặc ô nhóm
     * gần nhất bên trái khi file đã mất vùng gộp); không có thì tiêu đề tầng trên.
     */
    public static Map<String, Integer> readHeaderMap(Sheet sh, Function<Cell, String> read) {
        Map<String, Integer> map = new HashMap<>();
        Row top = sh.getRow(0), sub = sh.getRow(1);
        if (top == null) return map;
        int last = Math.max(top.getLastCellNum(), sub == null ? 0 : sub.getLastCellNum());
        String carry = "";
        for (int c = 0; c < last; c++) {
            String t = regionValue(sh, 0, c, read);
            if (t.isEmpty()) {
                Cell tc = top.getCell(c);
                t = tc == null ? "" : read.apply(tc).trim();
            }
            String s = "";
            if (sub != null && sub.getCell(c) != null) s = read.apply(sub.getCell(c)).trim();
            String name;
            if (s.isEmpty()) {
                name = t;
                if (!t.isEmpty()) carry = "";
            } else {
                if (!t.isEmpty()) carry = t; else t = carry;
                name = t.isEmpty() ? s : t + ExcelColumn.GROUP_SEP + s;
            }
            if (!name.isEmpty()) map.put(name.toLowerCase(Locale.ROOT), c);
        }
        return map;
    }

    /** Giá trị của vùng gộp chứa ô (row, col) (ô đầu vùng); rỗng nếu ô không nằm trong vùng gộp. */
    private static String regionValue(Sheet sh, int row, int col, Function<Cell, String> read) {
        for (CellRangeAddress r : sh.getMergedRegions()) {
            if (r.isInRange(row, col)) {
                Row fr = sh.getRow(r.getFirstRow());
                Cell fc = fr == null ? null : fr.getCell(r.getFirstColumn());
                return fc == null ? "" : read.apply(fc).trim();
            }
        }
        return "";
    }
}
