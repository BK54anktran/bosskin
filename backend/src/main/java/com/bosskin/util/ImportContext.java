package com.bosskin.util;

import java.util.Set;

/**
 * Ngữ cảnh của MỘT lượt xem trước nhập Excel (cùng luồng): tên biến Global mà sheet "Biến số" trong cùng file sẽ tạo.
 * Xem trước chạy từng sheet trên dữ liệu hiện có nên công thức dùng biến mới của cùng file sẽ bị báo "biến lạ" sai;
 * danh sách này cho bộ kiểm tra công thức biết các tên đó là hợp lệ. Nhập thật chạy theo thứ tự nên không cần.
 */
public final class ImportContext {
    private static final ThreadLocal<Set<String>> PENDING_VARIABLES = new ThreadLocal<>();

    private ImportContext() {}

    public static void setPendingVariables(Set<String> names) { PENDING_VARIABLES.set(names); }

    public static Set<String> pendingVariables() {
        Set<String> s = PENDING_VARIABLES.get();
        return s == null ? Set.of() : s;
    }

    public static void clear() { PENDING_VARIABLES.remove(); }
}
