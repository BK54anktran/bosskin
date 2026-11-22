package com.bosskin.service.ops;

import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.notify.AlertService;
import com.bosskin.service.notify.AlertThrottle;
import com.bosskin.service.notify.NotifyChannel;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.notify.NotifyTopics;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.mock.env.MockEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.ops.OpsWatchdog;
import com.bosskin.service.JobClaimService;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpsWatchdogTest {

    static class Fake implements NotifyChannel {
        final List<NotifyMessage> got = new ArrayList<>();
        @Override public String id() { return "discord"; }
        @Override public boolean available() { return true; }
        @Override public void send(NotifyMessage m) { got.add(m); }
    }

    private final Fake discord = new Fake();
    private final AtomicReference<Status> current = new AtomicReference<>(Status.UP);
    private final HealthDescriptor up = descriptor(Status.UP), down = descriptor(Status.DOWN);
    private final HealthEndpoint endpoint = org.mockito.Mockito.mock(HealthEndpoint.class);
    { org.mockito.Mockito.when(endpoint.health()).thenAnswer(i -> Status.UP.equals(current.get()) ? up : down); }

    /** {@code IndicatedHealthDescriptor} chỉ có constructor không công khai (lớp kín nên không mock được) — dựng bản thật. */
    private static HealthDescriptor descriptor(Status status) {
        try {
            var ctor = org.springframework.boot.health.actuate.endpoint.IndicatedHealthDescriptor.class
                .getDeclaredConstructor(org.springframework.boot.health.contributor.Health.class);
            ctor.setAccessible(true);
            return ctor.newInstance(org.springframework.boot.health.contributor.Health.status(status).build());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private final OpsWatchdog dog = new OpsWatchdog(endpoint, (TimeclockDeviceRepository) null,
        new AlertService(new NotifyService(List.of(discord), new MockEnvironment(), false), new AlertThrottle(), true, "test"),
        org.mockito.Mockito.mock(com.bosskin.service.JobClaimService.class), true);

    @Test
    void downOnlyAnnouncedAfterTwoConsecutiveChecksAndRecoveryIsReported() {
        dog.checkHealth();
        assertEquals(0, discord.got.size());
        current.set(Status.DOWN);
        dog.checkHealth();                      // lần DOWN thứ nhất: chưa báo (tránh chập chờn)
        assertEquals(0, discord.got.size());
        dog.checkHealth();                      // lần thứ hai: báo
        dog.checkHealth();                      // vẫn DOWN: không báo lặp
        assertEquals(1, discord.got.size());
        assertEquals(NotifyTopics.OPS_HEALTH, discord.got.get(0).topic());
        assertEquals(NotifyMessage.Severity.ERROR, discord.got.get(0).severity());
        current.set(Status.UP);
        dog.checkHealth();
        assertEquals(2, discord.got.size());
        assertEquals(NotifyMessage.Severity.INFO, discord.got.get(1).severity());
    }

    @Test
    void singleBlipDoesNotAlert() {
        current.set(Status.DOWN);
        dog.checkHealth();
        current.set(Status.UP);
        dog.checkHealth();
        assertEquals(0, discord.got.size());
    }

    /** Máy chưa từng đồng bộ thành công: khoá chiếm lượt không được là "null" cố định (lần mất kết nối sau sẽ không báo được). */
    @Test
    void deviceWithoutSyncMarkUsesLastSeenAsClaimKey() {
        TimeclockDeviceRepository repo = org.mockito.Mockito.mock(TimeclockDeviceRepository.class);
        com.bosskin.service.JobClaimService claims = org.mockito.Mockito.mock(com.bosskin.service.JobClaimService.class);
        org.mockito.Mockito.when(claims.tryClaim(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        OpsWatchdog d = new OpsWatchdog(endpoint, repo,
            new AlertService(new NotifyService(List.of(discord), new MockEnvironment(), false), new AlertThrottle(), true, "test"), claims, true);

        com.bosskin.entity.company.Company company = new com.bosskin.entity.company.Company();
        company.setName("Cty");
        com.bosskin.entity.timeclock.TimeclockDevice dev = new com.bosskin.entity.timeclock.TimeclockDevice();
        dev.setId(7L);
        dev.setName("May 1");
        dev.setCompany(company);
        dev.setActive(true);
        dev.setVendor(com.bosskin.entity.timeclock.TimeclockDevice.VENDOR_ZK_ADMS);
        dev.setLastSeenAt(TimeclockPullService.sysNow());           // đang ONLINE, chưa có lastSyncOkAt
        org.mockito.Mockito.when(repo.findAllActiveWithCompany()).thenReturn(List.of(dev));

        d.checkTimeclocks();                                         // lượt đầu: chỉ ghi nhớ
        dev.setLastSeenAt(TimeclockPullService.sysNow().minusDays(1)); // mất kết nối
        d.checkTimeclocks();

        org.mockito.ArgumentCaptor<String> key = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(claims).tryClaim(org.mockito.ArgumentMatchers.eq("timeclock-offline"), key.capture());
        org.junit.jupiter.api.Assertions.assertTrue(key.getValue().startsWith("7:down:seen@"), key.getValue());
        assertEquals(1, discord.got.size());
    }
}
