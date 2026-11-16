package com.bosskin.print;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/**
 * Phản hồi chuẩn của API trang in: HTML UTF-8, không cache, chống đoán kiểu nội dung.
 * Controller của MỌI module trả phiếu in bằng {@code PrintResponse.html(...)}; web tải bằng Dio (có token) rồi mở bản blob để In / Lưu PDF
 * (FE: {@code openHtmlInNewTab} ở gói {@code bosskin_core}). Quyền kiểm ở controller / service như mọi API khác — phiếu in có thể chứa dữ liệu nhạy cảm.
 */
public final class PrintResponse {
    private PrintResponse() {}

    public static ResponseEntity<byte[]> html(String html) {
        return ResponseEntity.ok()
            .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
            .cacheControl(CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff")
            .body(html.getBytes(StandardCharsets.UTF_8));
    }
}
