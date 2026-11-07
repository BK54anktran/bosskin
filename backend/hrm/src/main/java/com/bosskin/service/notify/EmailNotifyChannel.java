package com.bosskin.service.notify;

import com.bosskin.service.mail.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/** Kênh email: dùng {@link MailService} (SMTP) gửi thư văn bản tới một hoặc nhiều địa chỉ trong {@code NOTIFY_EMAIL_TO} (cách nhau bằng dấu phẩy, chấm phẩy hoặc khoảng trắng; địa chỉ sai định dạng bị bỏ). */
@Component
public class EmailNotifyChannel implements NotifyChannel {

    private final MailService mail;
    private final List<String> to;

    public EmailNotifyChannel(MailService mail, @Value("${app.notify.email.to:}") String to) {
        this.mail = mail;
        this.to = Arrays.stream(to == null ? new String[0] : to.split("[,;\\s]+")).map(String::trim)
            .filter(s -> s.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")).toList();
    }

    @Override public String id() { return "email"; }

    @Override public boolean available() { return !to.isEmpty() && mail.available(); }

    @Override
    public void send(NotifyMessage m) {
        StringBuilder b = new StringBuilder();
        if (m.text() != null && !m.text().isBlank()) b.append(m.text()).append("\n\n");
        m.fields().forEach((k, v) -> b.append(k).append(": ").append(v).append('\n'));
        if (m.url() != null && !m.url().isBlank()) b.append('\n').append(m.url()).append('\n');
        String subject = "[BossKin] " + (m.severity() == NotifyMessage.Severity.INFO ? "" : m.severity() + " · ") + m.title();
        RuntimeException first = null;
        for (String addr : to) {            // một địa chỉ lỗi không chặn các địa chỉ còn lại
            try { mail.send(addr, subject, b.toString()); } catch (RuntimeException e) { if (first == null) first = e; }
        }
        if (first != null) throw first;
    }
}
