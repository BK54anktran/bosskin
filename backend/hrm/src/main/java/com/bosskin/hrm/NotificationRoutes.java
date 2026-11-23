package com.bosskin.hrm;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Màn hình mở ra khi bấm một thông báo của nhân sự (hộp thư, thông báo đẩy mobile / web): mỗi loại có đường dẫn riêng, đặt vào khoá
 * {@code route} của dữ liệu kèm thông báo. Lõi chỉ mang dữ liệu đi, app chỉ việc mở {@code route} (quyền xem màn do bộ định tuyến kiểm).
 * Đường dẫn khớp {@code HrmRoutes} / {@code AppRoutes} của app.
 */
public final class NotificationRoutes {
    public static final String KEY = "route";

    public static final String ATTENDANCE = "/attendance";
    public static final String CHECK_IN_OUT = "/check-in-out";
    public static final String ATTENDANCE_REQUESTS = "/attendance-requests";
    public static final String SELF_PAYROLL = "/payroll/self";
    public static final String SHIFT_SWAPS = "/shift-swaps";
    public static final String SHIFT_REGISTRATION = "/shift-registration";
    public static final String LEAVES = "/leaves";
    public static final String PROFILE = "/profile";
    public static final String EDIT_REQUESTS = "/profile/edit-requests";
    public static final String TEAM_APPROVALS = "/team-approvals";
    public static final String WORKFLOWS = "/workflows";
    public static final String CONTRACTS = "/contracts";
    public static final String DOCUMENTS = "/documents";
    public static final String PIECE = "/piece";

    private NotificationRoutes() {}

    /** Đường dẫn mặc định theo loại thông báo; {@code kind} (loại đơn / phiếu, nếu có trong dữ liệu) chọn màn cho loại dùng chung. null = không có hành động. */
    public static String forType(String type, String kind) {
        if (type == null) return null;
        return switch (type) {
            case "REQUEST_RESULT" -> kind == null ? null : switch (kind) {
                case "LEAVE" -> LEAVES;
                case "ATTENDANCE" -> ATTENDANCE_REQUESTS;
                case "SWAP" -> SHIFT_SWAPS;
                case "PROFILE", "DOCUMENT" -> PROFILE;
                default -> null;
            };
            case "PAYROLL" -> SELF_PAYROLL;
            case "SHIFT_CHANGED" -> SHIFT_SWAPS;
            case "SHIFT_REGISTRATION" -> SHIFT_REGISTRATION;
            case "TEAM_APPROVAL" -> TEAM_APPROVALS;
            case "CONTRACT_EXPIRING" -> CONTRACTS;
            case "DOCUMENT_EXPIRING" -> DOCUMENTS;
            case "PROFILE_EDIT" -> EDIT_REQUESTS;
            case "WORKFLOW" -> WORKFLOWS;
            case "PIECE" -> PIECE;
            case "SHIFT_REMINDER", "CHECK_IN_REMINDER", "CHECK_OUT_REMINDER" -> CHECK_IN_OUT;
            default -> null;
        };
    }

    /** Chấm công của một nhân viên vào một ngày; {@code kind} "in" / "out" thì mở thẳng chi tiết lượt vào / ra (null = chỉ tới dòng của nhân viên). */
    public static String attendance(Object employeeId, Object date, String kind) {
        StringBuilder b = new StringBuilder(ATTENDANCE).append("?date=").append(date).append("&employeeId=").append(employeeId);
        if (kind != null) b.append("&kind=").append(kind);
        return b.toString();
    }

    /** Dữ liệu kèm thông báo + đường dẫn mặc định theo loại (đã có {@code route} thì giữ nguyên). */
    public static Map<String, String> withRoute(String type, Map<String, String> data) {
        Map<String, String> m = new LinkedHashMap<>(data != null ? data : Map.of());
        if (!m.containsKey(KEY)) {
            String r = forType(type, m.get("kind"));
            if (r != null) m.put(KEY, r);
        }
        return m;
    }

    /** Như {@link #withRoute(String, Map)} nhưng đặt đường dẫn cụ thể. */
    public static Map<String, String> withRoute(Map<String, String> data, String route) {
        Map<String, String> m = new LinkedHashMap<>(data != null ? data : Map.of());
        if (route != null) m.put(KEY, route);
        return m;
    }
}
