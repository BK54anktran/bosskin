package com.bosskin.service.mail;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Gửi qua SMTP (spring-boot-starter-mail). Cấu hình bằng biến môi trường {@code SPRING_MAIL_HOST}, {@code SPRING_MAIL_PORT},
 * {@code SPRING_MAIL_USERNAME}, {@code SPRING_MAIL_PASSWORD}, {@code SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true},
 * {@code SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true} và địa chỉ người gửi {@code SMTP_FROM}. Không đặt host → không gửi được.
 */
@Service
public class SmtpMailService implements MailService {

    private final ObjectProvider<JavaMailSender> sender;
    private final String from;

    public SmtpMailService(ObjectProvider<JavaMailSender> sender, @Value("${app.mail.from:}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public boolean available() {
        return sender.getIfAvailable() != null && from != null && !from.isBlank();
    }

    @Override
    public void send(String to, String subject, String body) {
        JavaMailSender s = sender.getIfAvailable();
        if (s == null || from == null || from.isBlank()) throw new IllegalStateException("SMTP chưa cấu hình");
        SimpleMailMessage m = new SimpleMailMessage();
        m.setFrom(from);
        m.setTo(to);
        m.setSubject(subject);
        m.setText(body);
        s.send(m);
    }
}
