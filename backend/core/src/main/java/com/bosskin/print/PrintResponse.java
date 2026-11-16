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

    /**
     * Tệp PDF tải về (Content-Disposition: attachment). {@code filename} chỉ giữ chữ, số, gạch ngang / dưới / chấm (còn lại thành "-")
     * để không chèn được header; luôn có đuôi .pdf.
     */
    public static ResponseEntity<byte[]> pdf(PrintFile f) { return pdf(f.bytes(), f.filename()); }

    /** Tên tệp an toàn: chỉ chữ, số, gạch ngang / dưới / chấm; luôn có đuôi .pdf. */
    public static String pdfFilename(String filename) {
        String safe = (filename == null ? "" : filename).replaceAll("[^A-Za-z0-9._-]", "-").replaceAll("^[.-]+", "");
        if (safe.isBlank()) safe = "document";
        if (!safe.toLowerCase().endsWith(".pdf")) safe += ".pdf";
        return safe;
    }

    public static ResponseEntity<byte[]> pdf(byte[] pdf, String filename) {
        String safe = pdfFilename(filename);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .cacheControl(CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff")
            .header("Content-Disposition", "attachment; filename=\"" + safe + "\"")
            .body(pdf);
    }
}
