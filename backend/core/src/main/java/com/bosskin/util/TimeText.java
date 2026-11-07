package com.bosskin.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Chuẩn hoá giờ gõ trong Excel về "HH:mm": "7", "07", "7h", "7:00", "7:5", "17h30", "7.30", "705", "750", "1730" → "07:00", "07:00", "07:00", "07:00", "07:05", "17:30", "07:30", "07:05", "07:50", "17:30". */
public final class TimeText {
    private static final Pattern HOUR_ONLY = Pattern.compile("^(\\d{1,2})\\s*[hH]?$");
    private static final Pattern DIGITS_HM = Pattern.compile("^(\\d{1,2})(\\d{2})$");
    private static final Pattern H_M = Pattern.compile("^(\\d{1,2})\\s*[:hH.]\\s*(\\d{1,2})(?:\\s*[:.]\\s*\\d{1,2})?$");

    private TimeText() {}

    /** Trả "HH:mm" nếu nhận ra được (giờ 0–23, phút 0–59); ngược lại trả nguyên văn để nơi gọi báo lỗi như cũ. */
    public static String normalize(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return s;
        Matcher m = HOUR_ONLY.matcher(t);
        if (m.matches()) return format(m.group(1), "0", s);
        m = DIGITS_HM.matcher(t);   // 3–4 chữ số: 705 → 07:05, 1730 → 17:30
        if (m.matches()) return format(m.group(1), m.group(2), s);
        m = H_M.matcher(t);
        if (m.matches()) return format(m.group(1), m.group(2), s);
        return s;
    }

    private static String format(String h, String min, String original) {
        int hh = Integer.parseInt(h), mm = Integer.parseInt(min);
        if (hh > 23 || mm > 59) return original;
        return String.format("%02d:%02d", hh, mm);
    }
}
