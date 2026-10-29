package com.bosskin.service.notify;

import com.bosskin.service.mail.MailService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmailNotifyChannelTest {

    static class FakeMail implements MailService {
        boolean on = true; final List<String[]> sent = new ArrayList<>(); String failFor;
        @Override public boolean available() { return on; }
        @Override public void send(String to, String subject, String body) {
            if (to.equals(failFor)) throw new RuntimeException("lỗi giả");
            sent.add(new String[]{to, subject, body});
        }
    }

    @Test
    void needsRecipientsAndSmtp() {
        FakeMail mail = new FakeMail();
        assertFalse(new EmailNotifyChannel(mail, "").available());
        assertFalse(new EmailNotifyChannel(mail, "khong-phai-email").available());
        assertTrue(new EmailNotifyChannel(mail, " a@x.com ; b@y.vn ").available());
        mail.on = false;
        assertFalse(new EmailNotifyChannel(mail, "a@x.com").available(), "chưa cấu hình SMTP");
    }

    @Test
    void acceptsOneOrManyRecipientsWithAnySeparator() {
        for (String cfg : new String[]{"a@x.com", "a@x.com,b@y.vn", "a@x.com; b@y.vn", "a@x.com b@y.vn", "a@x.com,\n b@y.vn ,, bad"}) {
            FakeMail mail = new FakeMail();
            EmailNotifyChannel c = new EmailNotifyChannel(mail, cfg);
            assertTrue(c.available(), cfg);
            c.send(NotifyMessage.of("t", "x").build());
            assertEquals(cfg.contains("b@y.vn") ? 2 : 1, mail.sent.size(), cfg);
        }
    }

    @Test
    void sendsToAllEvenIfOneFails() {
        FakeMail mail = new FakeMail();
        mail.failFor = "a@x.com";
        EmailNotifyChannel c = new EmailNotifyChannel(mail, "a@x.com,b@y.vn");
        NotifyMessage m = NotifyMessage.of("t", "Yêu cầu mới").field("Công ty", "A").url("https://u").severity(NotifyMessage.Severity.WARN).build();
        assertThrows(RuntimeException.class, () -> c.send(m));
        assertEquals(1, mail.sent.size(), "địa chỉ còn lại vẫn nhận");
        assertEquals("b@y.vn", mail.sent.get(0)[0]);
        assertEquals("[BossKin] WARN · Yêu cầu mới", mail.sent.get(0)[1]);
        assertTrue(mail.sent.get(0)[2].contains("Công ty: A"));
        assertTrue(mail.sent.get(0)[2].contains("https://u"));
    }
}
