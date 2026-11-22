package com.bosskin.service.attendance;

/**
 * Ô giờ (V95) thuộc khung giờ của bậc lương (V96) hay không. Thuần tính toán.
 *
 * <p>Ô {@code slot} = số giờ kể từ 00:00 ngày công (25 = 01–02h hôm sau, âm = hôm trước); giờ trong ngày = ô mod 24.
 * Khung {@code [startHour, endHour)} có thể qua nửa đêm (endHour &gt; 24). Khung tròn giờ nên một ô nằm trọn trong khung hoặc ngoài hẳn.
 */
public final class HourSlotBands {

    private HourSlotBands() {}

    public static boolean covers(int startHour, int endHour, int slot) {
        int hod = Math.floorMod(slot, 24);
        for (int k = -1; k <= 1; k++) {
            int h = hod + 24 * k;
            if (h >= startHour && h + 1 <= endHour) return true;
        }
        return false;
    }

    /** Khung giờ tính lương của bậc: mã khung + giờ bắt đầu / kết thúc (V96). */
    public record Def(String code, int startHour, int endHour) {}

    /**
     * Mã khung của ô giờ {@code slotKey} ("12", "25", "-3"; "x" = không rõ giờ), hoặc {@code null} nếu nằm ngoài mọi khung
     * (tính theo giá cơ bản). Khung trước thắng khi chồng nhau (lưu khung đã kiểm không chồng).
     */
    public static String bandOf(java.util.List<Def> bands, String slotKey) {
        if (slotKey == null || "x".equals(slotKey)) return null;
        int slot;
        try { slot = Integer.parseInt(slotKey); } catch (NumberFormatException e) { return null; }
        for (Def d : bands) if (covers(d.startHour(), d.endHour(), slot)) return d.code();
        return null;
    }

    /** Hai khung của cùng một bậc có chung giờ nào không (xét cả khung qua nửa đêm). */
    public static boolean overlaps(int startA, int endA, int startB, int endB) {
        for (int h = 0; h < 24; h++) {
            if (covers(startA, endA, h) && covers(startB, endB, h)) return true;
        }
        return false;
    }
}
