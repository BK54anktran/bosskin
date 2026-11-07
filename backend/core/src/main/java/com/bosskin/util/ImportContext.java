package com.bosskin.util;

import java.util.Map;
import java.util.Set;

/**
 * Ngữ cảnh của MỘT lượt xem trước nhập Excel (cùng luồng): mã (viết hoa) mà từng sheet trong cùng file sẽ tạo, khoá theo khoá chuỗi
 * của sheet (vd. {@code excel.sheet.shift.list}). Xem trước chạy từng sheet trên dữ liệu hiện có nên một dòng tham chiếu mã mà sheet
 * khác của CÙNG file sẽ tạo bị báo "không có" sai; các bộ kiểm tra của module đọc danh sách này để coi mã đó là hợp lệ.
 * Nhập thật chạy theo thứ tự nên không cần. Sheet nào được quét do {@code FeatureModule.excelPendingRefs()} quyết định.
 */
public final class ImportContext {
    private static final ThreadLocal<Map<String, Set<String>>> PENDING = new ThreadLocal<>();

    private ImportContext() {}

    public static void setPending(Map<String, Set<String>> bySheet) { PENDING.set(bySheet); }

    /** Mã mà sheet {@code sheetKey} trong cùng file sẽ tạo / cập nhật (rỗng nếu không có). */
    public static Set<String> pending(String sheetKey) {
        Map<String, Set<String>> m = PENDING.get();
        Set<String> s = m == null ? null : m.get(sheetKey);
        return s == null ? Set.of() : s;
    }

    public static void clear() { PENDING.remove(); }
}
