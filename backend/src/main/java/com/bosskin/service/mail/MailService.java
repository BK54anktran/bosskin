package com.bosskin.service.mail;

/** Gửi email văn bản thuần. Chưa cấu hình SMTP ({@code SPRING_MAIL_HOST} + {@code SMTP_FROM}) thì {@link #available()} = false. */
public interface MailService {
    boolean available();

    /** Ném {@link RuntimeException} nếu gửi lỗi (người gọi quyết định bỏ qua hay báo). */
    void send(String to, String subject, String body);
}
