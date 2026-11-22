package com.bosskin.service;
import com.bosskin.service.trial.TrialRequestService;
import com.bosskin.service.trial.TrialSignupService;


import com.bosskin.audit.AuditService;
import com.bosskin.dto.trial.TrialRequestDTO;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.notify.NotifyTopics;
import com.bosskin.service.trial.TrialRequestStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Có yêu cầu dùng thử mới → báo qua kênh thông báo (email / Discord…); yêu cầu bị bỏ (bot, gửi trùng) thì không báo. Không cần Docker. */
class TrialRequestNotifyTest {

    TrialRequestStore store = mock(TrialRequestStore.class);
    NotifyService notify = mock(NotifyService.class);
    TrialRequestService service;

    @BeforeEach
    void setUp() {
        service = new TrialRequestService(store, mock(TrialSignupService.class), mock(AuditService.class), notify,
            Clock.fixed(Instant.parse("2026-10-26T03:00:00Z"), ZoneOffset.UTC), allowAll());
        ReflectionTestUtils.setField(service, "maxPerIpHour", 5);
        ReflectionTestUtils.setField(service, "adminUrl", "https://app.example/admin");
    }

    private static com.bosskin.service.RateLimiter allowAll() {
        var rl = mock(com.bosskin.service.RateLimiter.class);
        org.mockito.Mockito.when(rl.tryAcquire(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyLong())).thenReturn(true);
        return rl;
    }

    private static TrialRequestDTO.SubmitRequest valid() {
        TrialRequestDTO.SubmitRequest r = new TrialRequestDTO.SubmitRequest();
        r.setFullName("Nguyễn Văn A"); r.setCompanyName("Công ty A"); r.setPhone("0901 234 567"); r.setEmail("a@cty.vn");
        r.setCompanySize("11–50"); r.setNeed("Chấm công GPS"); r.setConsent(true);
        return r;
    }

    @Test
    void newRequestIsAnnounced() {
        assertTrue(service.submit(valid(), "1.2.3.4"));
        ArgumentCaptor<NotifyMessage> c = ArgumentCaptor.forClass(NotifyMessage.class);
        verify(notify).publishAfterCommit(c.capture());
        NotifyMessage m = c.getValue();
        assertEquals(NotifyTopics.TRIAL_REQUEST, m.topic());
        assertTrue(m.title().contains("Công ty A"));
        assertEquals("0901234567", m.fields().get("Điện thoại"));
        assertEquals("a@cty.vn", m.fields().get("Email"));
        assertEquals("https://app.example/admin", m.url());
    }

    @Test
    void botAndDuplicateAreNotAnnounced() {
        TrialRequestDTO.SubmitRequest bot = valid();
        bot.setWebsite("http://spam");
        assertFalse(service.submit(bot, "1.2.3.4"));
        when(store.phoneSubmittedAfter(any(), any())).thenReturn(true);
        assertFalse(service.submit(valid(), "1.2.3.5"));
        verifyNoInteractions(notify);
    }
}
