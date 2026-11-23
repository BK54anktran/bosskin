package com.bosskin.service;
import com.bosskin.service.notification.ActiveReminderService;
import com.bosskin.service.notification.PushService;


import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.mail.MailService;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Nhắc công ty đang sử dụng sắp đến hạn: đúng mốc 3 ngày, một lần mỗi (công ty, ngày hạn), không doạ khoá. Không cần Docker. */
class ActiveReminderServiceTest {

    static class FakeMail implements MailService {
        boolean on = true; final List<String[]> sent = new ArrayList<>();
        @Override public boolean available() { return on; }
        @Override public void send(String to, String subject, String body) { sent.add(new String[]{to, subject, body}); }
    }

    static final LocalDate TODAY = LocalDate.of(2026, 11, 13);

    CompanyRepository companies = mock(CompanyRepository.class);
    UserRepository users = mock(UserRepository.class);
    PushService push = mock(PushService.class);
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    NotifyService notify = mock(NotifyService.class);
    FakeMail mail = new FakeMail();
    ActiveReminderService svc;
    User admin = mock(User.class), staff = mock(User.class);

    @BeforeEach
    void setUp() {
        svc = new ActiveReminderService(companies, users, mail, push, jdbc, mock(PlatformTransactionManager.class), notify, new com.bosskin.hrm.HrmCompanyNoticeContent());
        ReflectionTestUtils.setField(svc, "contactPhone", "0865 854 002");
        ReflectionTestUtils.setField(svc, "contactEmail", "lienhe@bosskin.io.vn");
        ReflectionTestUtils.setField(svc, "appUrl", "https://app.example/login");
        ReflectionTestUtils.setField(svc, "adminUrl", "https://app.example/admin");
        when(admin.isEnabled()).thenReturn(true); when(admin.hasPermission("COMPANY_SETTING_MANAGE")).thenReturn(true); when(admin.getLanguage()).thenReturn("vi");
        when(staff.isEnabled()).thenReturn(true); when(staff.hasPermission("COMPANY_SETTING_MANAGE")).thenReturn(false);
        when(users.findByCompanyId(any())).thenReturn(List.of(admin, staff));
        when(jdbc.update(anyString(), any(), any(), any(), any())).thenReturn(1);
    }

    private Company company(long id, int daysLeft, String signupEmail, String email) {
        Company c = new Company();
        c.setId(id); c.setName("Cty " + id); c.setSignupEmail(signupEmail); c.setEmail(email); c.setActiveUntil(TODAY.plusDays(daysLeft));
        return c;
    }

    @SuppressWarnings("unchecked")
    private void found(Company... cs) { when(companies.findActiveUntilOn(any(Collection.class))).thenReturn(List.of(cs)); }

    @Test
    void asksOnlyForThe3DayDate() {
        found();
        svc.run(TODAY);
        @SuppressWarnings("unchecked") ArgumentCaptor<Collection<LocalDate>> c = ArgumentCaptor.forClass(Collection.class);
        verify(companies).findActiveUntilOn(c.capture());
        assertEquals(List.of(TODAY.plusDays(3)), List.copyOf(c.getValue()));
    }

    @Test
    void remindsAdminsEmailAndTeamAt3Days_withoutLockWarning() {
        found(company(1, 3, "khach1@x.vn", "cty1@x.vn"));
        assertEquals(1, svc.run(TODAY));
        verify(push).notifyUser(eq(admin), eq("ACTIVE_REMINDER"), eq("Còn 3 ngày sử dụng BossKin"), contains("16/11/2026"), anyMap());
        verify(push, never()).notifyUser(eq(staff), any(), any(), any(), any());
        assertEquals("khach1@x.vn", mail.sent.get(0)[0]);                       // ưu tiên email đăng ký dùng thử
        assertTrue(mail.sent.get(0)[2].contains("0865 854 002") && mail.sent.get(0)[2].contains("16/11/2026"));
        assertFalse(mail.sent.get(0)[2].contains("khoá"), "công ty đang sử dụng không bị khoá khi hết hạn");
        ArgumentCaptor<NotifyMessage> m = ArgumentCaptor.forClass(NotifyMessage.class);
        verify(notify).publish(m.capture());
        assertEquals("billing-due", m.getValue().topic());
        assertTrue(m.getValue().title().contains("Cty 1"));
    }

    @Test
    void usesCompanyEmailWhenNoSignupEmail() {
        found(company(2, 3, null, "cty2@x.vn"));
        svc.run(TODAY);
        assertEquals("cty2@x.vn", mail.sent.get(0)[0]);
    }

    @Test
    void otherDaysAreIgnoredAndRepeatIsNotSent() {
        found(company(3, 7, "a@x.vn", null), company(4, 0, "b@x.vn", null));
        assertEquals(0, svc.run(TODAY));
        found(company(5, 3, "c@x.vn", null));
        when(jdbc.update(anyString(), any(), any(), any(), any())).thenReturn(0);      // đã nhắc
        assertEquals(0, svc.run(TODAY));
        assertTrue(mail.sent.isEmpty());
        verifyNoInteractions(push);
    }

    @Test
    void claimsMilestoneInDedicatedRangeSoTrialReminderIsNotBlocked() {
        found(company(6, 3, "d@x.vn", null));
        svc.run(TODAY);
        verify(jdbc).update(anyString(), eq(6L), eq(1003), any(), any());
    }

    @Test
    void failuresDoNotStopOthers() {
        mail.on = false;
        found(company(7, 3, null, null), company(8, 3, null, null));
        doThrow(new RuntimeException("lỗi")).when(push).notifyUser(any(), any(), any(), any(), any());
        doThrow(new RuntimeException("lỗi")).when(notify).publish(any());
        assertEquals(2, svc.run(TODAY));
    }
}
