package com.bosskin.core;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Mã hoá hai chiều (AES-256-GCM) cho bí mật phải đọc lại được, ví dụ mật khẩu để server gọi vào máy chấm công (V61).
 * Khoá lấy từ khoá bí mật của ứng dụng ({@code JWT_SECRET}) cộng nhãn mục đích; đổi {@code JWT_SECRET} thì bí mật đã lưu không giải mã được nữa
 * (phải nhập lại). Kết quả: base64(IV 12 byte + bản mã + thẻ xác thực).
 */
public final class SecretBox {

    private static final SecureRandom RANDOM = new SecureRandom();

    private SecretBox() {}

    private static SecretKeySpec key(String secret, String purpose) throws GeneralSecurityException {
        if (secret == null || secret.length() < 16) throw new GeneralSecurityException("secret");
        byte[] k = MessageDigest.getInstance("SHA-256").digest((purpose + "|" + secret).getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(k, "AES");
    }

    public static String encrypt(String plain, String secret, String purpose) {
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key(secret, purpose), new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = Arrays.copyOf(iv, iv.length + ct.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không mã hoá được (kiểm tra JWT_SECRET)", e);
        }
    }

    /** Giải mã; null khi hỏng hoặc khoá đã đổi. */
    public static String decrypt(String boxed, String secret, String purpose) {
        try {
            byte[] in = Base64.getDecoder().decode(boxed);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(secret, purpose), new GCMParameterSpec(128, Arrays.copyOf(in, 12)));
            return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return null;
        }
    }
}
