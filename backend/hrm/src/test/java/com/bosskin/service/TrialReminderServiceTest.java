package com.bosskin.service;
import com.bosskin.service.notification.PushService;
import com.bosskin.service.trial.TrialReminderService;


import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.mail.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Nhắc lịch dùng thử: mốc 20 / 10 / 3 / 1 ngày, một lần mỗi mốc, cảnh báo khoá từ mốc 3. Không cần Docker. */
class TrialReminderServiceTest {

    static class FakeMail implements MailService {
        boolean on = true; final List<String[]> sent = new ArrayList<>();
        @Override public boolean available() { return on; }
        @Override public void send(String to, String subject, String body) { sent.add(new String[]{to, subject, body}); }
    }

    static final LocalDate TODAY = LocalDate.of(2026, 10, 30);

    CompanyRepository companies = mock(CompanyRepository.class);
    UserRepository users = mock(UserRepository.class);
    PushService push = mock(PushService.class);
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    NotifyService notify = mock(NotifyService.class);
    FakeMail mail = new FakeMail();
    TrialReminderService svc;
    User admin = mock(User.class), staff = mock(User.class);

    @BeforeEach
    void setUp() {
        svc = new TrialReminderService(companies, users, mail, push, jdbc, mock(PlatformTransactionManager.class), notify, new com.bosskin.hrm.HrmCompanyNoticeContent());
        ReflectionTestUtils.setField(svc, "contactPhone", "0865 854 002");
        ReflectionTestUtils.setField(svc, "contactEmail", "lienhe@bosskin.io.vn");
        ReflectionTestUtils.setField(svc, "appUrl", "https://app.example/login");
        ReflectionTestUtils.setField(svc, "adminUrl", "https://app.example/admin");
        when(admin.isEnabled()).thenReturn(true); when(admin.hasPermission("COMPANY_SETTING_MANAGE")).thenReturn(true); when(admin.getLanguage()).thenReturn("vi");
        when(staff.isEnabled()).thenReturn(true); when(staff.hasPermission("COMPANY_SETTING_MANAGE")).thenReturn(false);
        when(users.findByCompanyId(any())).thenReturn(List.of(admin, staff));
        when(jdbc.update(anyString(), any(), any(), any(), any())).thenReturn(1);      // chiếm chỗ được
    }

    private Company company(long id, int daysLeft) {
        Company c = new Company();
        c.setId(id); c.setName("Cty " + id); c.setSignupEmail("khach" + id + "@x.vn"); c.setTrialExpiresAt(TODAY.plusDays(daysLeft));
        return c;
    }

    @SuppressWarnings("unchecked")
    private void found(Company... cs) { when(companies.findTrialExpiringOn(any(Collection.class))).thenReturn(List.of(cs)); }

    @Test
    void asksForExactlyTheFourMilestoneDates() {
        found();
        svc.run(TODAY);
        @SuppressWarnings("unchecked") ArgumentCaptor<Collection<LocalDate>> c = ArgumentCaptor.forClass(Collection.class);
        verify(companies).findTrialExpiringOn(c.capture());
        assertEquals(List.of(TODAY.plusDays(20), TODAY.plusDays(10), TODAY.plusDays(3), TODAY.plusDays(1)), List.copyOf(c.getValue()));
    }

    @Test
    void infoReminderAt20And10DaysWithoutLockWarning() {
        found(company(1, 20), company(2, 10));
        assertEquals(2, svc.run(TODAY));
        assertEquals(2, mail.sent.size());
        String[] m = mail.sent.get(0);
        assertEquals("khach1@x.vn", m[0]);
        assertEquals("Công ty Cty 1 còn 20 ngày dùng thử BossKin", m[1]);
        assertTrue(m[2].contains("20 ngày") && m[2].contains("19/11/2026") && m[2].contains("0865 854 002") && m[2].contains("https://app.example/login"));
        assertFalse(m[2].contains("khoá"), "mốc 20 / 10 ngày chưa cảnh báo khoá");
        verify(push, times(2)).notifyUser(eq(admin), eq("TRIAL_REMINDER"), anyString(), anyString(), anyMap());
        verify(push, never()).notifyUser(eq(staff), any(), any(), any(), any());       // chỉ tài khoản quản trị công ty
    }

    @Test
    void warningAt3And1DaysTellsToContactAdminOrBeLocked() {
        found(company(3, 3), company(4, 1));
        assertEquals(2, svc.run(TODAY));
        for (String[] m : mail.sent) {
            assertTrue(m[1].startsWith("[Quan trọng]"), m[1]);
            assertTrue(m[2].contains("liên hệ quản trị BossKin") && m[2].contains("bị khoá") && m[2].contains("lienhe@bosskin.io.vn"), m[2]);
        }
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(push, times(2)).notifyUser(eq(admin), eq("TRIAL_REMINDER"), anyString(), body.capture(), anyMap());
        assertTrue(body.getAllValues().stream().allMatch(b -> b.contains("bị khoá")));
    }

    @Test
    void otherDaysAreIgnoredEvenIfReturned() {
        found(company(5, 7), company(6, 0));
        assertEquals(0, svc.run(TODAY));
        assertTrue(mail.sent.isEmpty());
        verifyNoInteractions(push);
    }

    @Test
    void alreadyRemindedMilestoneIsNotSentAgain() {
        found(company(7, 10));
        when(jdbc.update(anyString(), any(), any(), any(), any())).thenReturn(0);      // đã có dòng chiếm chỗ
        assertEquals(0, svc.run(TODAY));
        assertTrue(mail.sent.isEmpty());
        verifyNoInteractions(push);
    }

    @Test
    void noSmtpOrNoEmailStillNotifiesInApp_andFailuresDoNotStopOthers() {
        mail.on = false;
        Company noEmail = company(8, 3); noEmail.setSignupEmail(null);
        found(noEmail, company(9, 3));
        doThrow(new RuntimeException("fcm lỗi")).when(push).notifyUser(any(), any(), any(), any(), any());
        assertEquals(2, svc.run(TODAY), "lỗi đẩy thông báo không chặn công ty khác");
        assertTrue(mail.sent.isEmpty());
        verify(push, times(2)).notifyUser(any(), any(), any(), any(), any());
    }

    @Test
    void englishForEnglishAdmin() {
        when(admin.getLanguage()).thenReturn("en");
        found(company(10, 1));
        svc.run(TODAY);
        assertEquals("[Important] Company Cty 10: only 1 day(s) left in your BossKin trial", mail.sent.get(0)[1]);
        @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> data = ArgumentCaptor.forClass(Map.class);
        verify(push).notifyUser(eq(admin), eq("TRIAL_REMINDER"), eq("Only 1 day(s) left in your BossKin trial"), anyString(), data.capture());
        assertEquals("1", data.getValue().get("daysLeft"));
    }

    @Test
    void teamIsToldOnDiscordTopicWithWarningOnlyFrom3Days() {
        Company c3 = company(11, 3), c10 = company(12, 10);
        found(c3, c10);
        svc.run(TODAY);
        ArgumentCaptor<NotifyMessage> m = ArgumentCaptor.forClass(NotifyMessage.class);
        verify(notify, times(2)).publish(m.capture());
        NotifyMessage warn = m.getAllValues().get(0), info = m.getAllValues().get(1);
        assertEquals("trial-expiring", warn.topic());
        assertEquals("Dùng thử còn 3 ngày: Cty 11", warn.title());
        assertEquals(NotifyMessage.Severity.WARN, warn.severity());
        assertTrue(warn.fields().isEmpty());
        assertTrue(warn.text().contains("**Còn lại:** 3 ngày · **Hết hạn:** 02/11/2026"));
        assertTrue(warn.text().contains("**Email:** khach11@x.vn"));
        assertTrue(warn.text().contains("Sắp hết hạn"));
        assertEquals(NotifyMessage.Severity.INFO, info.severity());
        assertTrue(info.text().contains("**Còn lại:** 10 ngày"));
        assertFalse(info.text().contains("Sắp hết hạn"));
    }

    @Test
    void teamNoticeFailureDoesNotBreakCustomerReminder() {
        found(company(13, 1));
        doThrow(new RuntimeException("lỗi")).when(notify).publish(any());
        assertEquals(1, svc.run(TODAY));
        assertEquals(1, mail.sent.size());
    }
}
