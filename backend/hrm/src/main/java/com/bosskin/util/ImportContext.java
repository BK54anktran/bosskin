package com.bosskin.util;

import java.util.Set;

/**
 * Ngữ cảnh của MỘT lượt xem trước nhập Excel (cùng luồng): tên biến Global mà sheet "Biến số" trong cùng file sẽ tạo.
 * Xem trước chạy từng sheet trên dữ liệu hiện có nên công thức dùng biến mới của cùng file sẽ bị báo "biến lạ" sai;
 * danh sách này cho bộ kiểm tra công thức biết các tên đó là hợp lệ. Nhập thật chạy theo thứ tự nên không cần.
 */
public final class ImportContext {
    private static final ThreadLocal<Set<String>> PENDING_VARIABLES = new ThreadLocal<>();

    private static final ThreadLocal<Set<String>> PENDING_SHIFTS = new ThreadLocal<>();

    private static final ThreadLocal<Set<String>> PENDING_BANDS = new ThreadLocal<>();

    private ImportContext() {}

    /** Mã khung giờ (viết hoa) mà sheet Khung giờ trong cùng file sẽ tạo — để đơn giá theo khung trong file đó tham chiếu được khi xem trước. */
    public static void setPendingBandCodes(Set<String> codes) { PENDING_BANDS.set(codes); }

    public static Set<String> pendingBandCodes() {
        Set<String> s = PENDING_BANDS.get();
        return s == null ? Set.of() : s;
    }

    /** Mã ca (viết hoa) mà sheet Ca trong cùng file sẽ tạo — để mẫu xoay ca trong file đó tham chiếu được khi xem trước. */
    public static void setPendingShiftCodes(Set<String> codes) { PENDING_SHIFTS.set(codes); }

    public static Set<String> pendingShiftCodes() {
        Set<String> s = PENDING_SHIFTS.get();
        return s == null ? Set.of() : s;
    }

    public static void setPendingVariables(Set<String> names) { PENDING_VARIABLES.set(names); }

    public static Set<String> pendingVariables() {
        Set<String> s = PENDING_VARIABLES.get();
        return s == null ? Set.of() : s;
    }

    public static void clear() { PENDING_VARIABLES.remove(); PENDING_SHIFTS.remove(); PENDING_BANDS.remove(); }
}
