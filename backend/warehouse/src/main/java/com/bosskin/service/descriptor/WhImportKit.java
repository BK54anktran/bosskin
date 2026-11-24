package com.bosskin.service.descriptor;

import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;

import java.math.BigDecimal;
import java.util.Locale;

/** Hàm nhỏ dùng chung của các descriptor Excel Kho: số, cờ có / không, so sánh "không đổi". */
final class WhImportKit {
    private WhImportKit() {}

    static String trim(String s) { return s == null ? "" : s.trim(); }

    static String blankToNull(String s) { String t = trim(s); return t.isEmpty() ? null : t; }

    /** Số thập phân (chấp nhận dấu phẩy); rỗng → null; sai → ném IllegalArgumentException với khoá lỗi. */
    static BigDecimal decimal(String raw, String errorKey) {
        String t = trim(raw);
        if (t.isEmpty()) return null;
        try { return new BigDecimal(t.replace(" ", "").replace(',', '.')); }
        catch (NumberFormatException e) { throw new IllegalArgumentException(errorKey); }
    }

    /** 1 / có / yes / true / x → true; 0 / không / no / false → false; rỗng → null. */
    static Boolean flag(String raw, String errorKey) {
        String t = trim(raw).toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return null;
        return switch (t) {
            case "1", "có", "co", "yes", "true", "y", "x" -> true;
            case "0", "không", "khong", "no", "false", "n" -> false;
            default -> throw new IllegalArgumentException(errorKey);
        };
    }

    static String num(BigDecimal v) { return v == null ? "" : v.stripTrailingZeros().toPlainString(); }

    static boolean same(BigDecimal a, BigDecimal b) { return a == null ? b == null : b != null && a.compareTo(b) == 0; }

    static boolean same(String a, String b) { return trim(a).equals(trim(b)); }

    static SheetImportResult.RowResult unsupported(int row) { return SheetImportResult.RowResult.error(row, "error.excel.import_not_supported"); }

    /** Chặn lệnh sai ngữ cảnh: tạo mà đã có, sửa mà chưa có. */
    static SheetImportResult.RowResult checkCommand(int row, ImportCommand cmd, boolean exists, String code) {
        if (cmd == ImportCommand.CREATE && exists) return SheetImportResult.RowResult.error(row, "error.warehouse.item_code_exists|" + code);
        if (cmd == ImportCommand.UPDATE && !exists) return SheetImportResult.RowResult.error(row, "error.warehouse.item_not_found");
        return null;
    }
}
