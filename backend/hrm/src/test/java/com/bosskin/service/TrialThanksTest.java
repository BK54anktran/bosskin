package com.bosskin.service;
import com.bosskin.service.company.CompanyService;
import com.bosskin.service.trial.TrialSignupService;


import com.bosskin.audit.AuditService;
import com.bosskin.dto.trial.TrialRequestDTO;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.trial.TrialSignupRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.mail.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Thư cảm ơn gửi khách khi nhận yêu cầu dùng thử (trước đây do edge function Supabase gửi). Không cần Docker. */
class TrialThanksTest {

    static class FakeMail implements MailService {
        boolean on = true, fail; final List<String[]> sent = new ArrayList<>();
        @Override public boolean available() { return on; }
        @Override public void send(String to, String subject, String body) {
            if (fail) throw new RuntimeException("lỗi giả");
            sent.add(new String[]{to, subject, body});
        }
    }

    FakeMail mail = new FakeMail();
    TrialSignupService svc;

    @BeforeEach
    void setUp() {
        svc = new TrialSignupService(mock(TrialSignupRepository.class), mock(CompanyRepository.class), mock(UserRepository.class),
            mock(CompanyService.class), mail, mock(PlatformTransactionManager.class), Clock.systemUTC(), mock(AuditService.class));
        ReflectionTestUtils.setField(svc, "autoSignup", false);
        ReflectionTestUtils.setField(svc, "contactPhone", "0865 854 002");
    }

    private static TrialRequestDTO.SubmitRequest req(String email, String lang) {
        TrialRequestDTO.SubmitRequest r = new TrialRequestDTO.SubmitRequest();
        r.setFullName("Nguyễn Văn A"); r.setCompanyName("Công ty A"); r.setPhone("0901234567"); r.setEmail(email); r.setLanguage(lang);
        return r;
    }

    @Test
    void sendsVietnameseThanks() {
        svc.thank(req(" khach@cty.vn ", "vi"));
        assertEquals(1, mail.sent.size());
        String[] m = mail.sent.get(0);
        assertEquals("khach@cty.vn", m[0]);
        assertEquals("BossKin đã nhận được yêu cầu dùng thử của bạn", m[1]);
        for (String s : new String[]{"Chào Nguyễn Văn A", "Công ty A", "0901234567", "0865 854 002"}) assertTrue(m[2].contains(s), s);
    }

    @Test
    void englishWhenRequested() {
        svc.thank(req("khach@cty.vn", "en"));
        assertEquals("BossKin has received your trial request", mail.sent.get(0)[1]);
        assertTrue(mail.sent.get(0)[2].startsWith("Hello Nguyễn Văn A"));
    }

    @Test
    void noThanksWithoutEmailOrSmtpOrWhenAutoSignupSendsTheActivationMail() {
        svc.thank(req(null, "vi"));
        svc.thank(req("  ", "vi"));
        mail.on = false;
        svc.thank(req("khach@cty.vn", "vi"));
        mail.on = true;
        ReflectionTestUtils.setField(svc, "autoSignup", true);
        svc.thank(req("khach@cty.vn", "vi"));
        assertTrue(mail.sent.isEmpty());
    }

    @Test
    void mailFailureNeverBreaksTheForm() {
        mail.fail = true;
        assertDoesNotThrow(() -> svc.thank(req("khach@cty.vn", "vi")));
    }
}
