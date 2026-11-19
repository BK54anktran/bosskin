package com.bosskin.core;

import java.util.Base64;

/** Kiểm và giải mã ảnh chấm công do trình duyệt gửi (hàm thuần): JPEG, base64 (có thể kèm tiền tố data URL), tối đa {@link #MAX_BYTES}. */
public final class PunchPhotoCodec {

    public static final int MAX_BYTES = 300_000;

    private PunchPhotoCodec() {}

    /** Byte JPEG đã kiểm; null khi không hợp lệ (rỗng, sai base64, quá lớn, không phải JPEG). */
    public static byte[] decode(String s) {
        if (s == null || s.isBlank()) return null;
        String b64 = s.trim();
        int comma = b64.indexOf(',');
        if (b64.startsWith("data:") && comma > 0) b64 = b64.substring(comma + 1);
        // chặn sớm theo độ dài chuỗi (base64 ≈ 4/3 kích thước thật) trước khi giải mã
        if (b64.length() > (MAX_BYTES * 4 / 3) + 16) return null;
        byte[] raw;
        try {
            raw = Base64.getMimeDecoder().decode(b64);
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (raw.length < 4 || raw.length > MAX_BYTES) return null;
        boolean jpeg = (raw[0] & 0xFF) == 0xFF && (raw[1] & 0xFF) == 0xD8 && (raw[2] & 0xFF) == 0xFF;
        return jpeg ? raw : null;
    }
}
