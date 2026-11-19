package com.bosskin.core;

/**
 * So khớp khuôn mặt (hàm thuần, không CSDL): kiểm vector đặc trưng do trình duyệt gửi lên và tính khoảng cách Euclid.
 * Máy chủ KHÔNG tự nhận diện từ ảnh — vector do trình duyệt (face-api.js, 128 chiều) tính (cách A).
 */
public final class FaceMatcher {

    public static final int DIM = 128;
    public static final double MIN_THRESHOLD = 0.30, MAX_THRESHOLD = 0.80, DEFAULT_THRESHOLD = 0.50;

    public enum Result { MATCH, MISMATCH, NO_TEMPLATE }

    private FaceMatcher() {}

    /** Đúng {@link #DIM} số hữu hạn, không toàn 0, không có số bất thường (|x| ≤ 10). */
    public static boolean isValid(double[] v) {
        if (v == null || v.length != DIM) return false;
        double sq = 0;
        for (double x : v) {
            if (!Double.isFinite(x) || Math.abs(x) > 10) return false;
            sq += x * x;
        }
        return sq > 1e-6;
    }

    public static double distance(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length) throw new IllegalArgumentException("dim");
        double s = 0;
        for (int i = 0; i < a.length; i++) { double d = a[i] - b[i]; s += d * d; }
        return Math.sqrt(s);
    }

    public static boolean thresholdValid(double t) { return t >= MIN_THRESHOLD && t <= MAX_THRESHOLD; }

    public static Result evaluate(double distance, double threshold) {
        return distance <= threshold ? Result.MATCH : Result.MISMATCH;
    }

    /** Vector → chuỗi "0.1,0.2,…" (trước khi mã hoá). */
    public static String serialize(double[] v) {
        StringBuilder sb = new StringBuilder(v.length * 10);
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(Double.toString(v[i]));
        }
        return sb.toString();
    }

    /** Ngược lại với {@link #serialize}; null khi chuỗi hỏng hoặc sai số chiều. */
    public static double[] parse(String s) {
        if (s == null || s.isBlank()) return null;
        String[] parts = s.split(",");
        if (parts.length != DIM) return null;
        double[] v = new double[DIM];
        try {
            for (int i = 0; i < DIM; i++) v[i] = Double.parseDouble(parts[i].trim());
        } catch (NumberFormatException e) {
            return null;
        }
        return isValid(v) ? v : null;
    }
}
