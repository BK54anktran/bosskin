package com.bosskin.service.notify;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AlertServiceTest {

    static class Fake implements NotifyChannel {
        final List<NotifyMessage> got = new ArrayList<>();
        @Override public String id() { return "discord"; }
        @Override public boolean available() { return true; }
        @Override public void send(NotifyMessage m) { got.add(m); }
    }

    private final Fake discord = new Fake();
    private final AlertService svc = new AlertService(new NotifyService(List.of(discord), new MockEnvironment(), false),
        new AlertThrottle(), true, "test");

    @Test
    void unhandledErrorSendsOneMessageWithoutExceptionMessageAndMergesRepeats() {
        Exception ex = new IllegalStateException("bí mật: khach@example.com lương 99.000.000");
        svc.unhandledError("GET", "/api/v1/payrolls", "rid-1", ex);
        svc.unhandledError("GET", "/api/v1/payrolls", "rid-2", ex);   // trong 5 phút: bị gộp
        assertEquals(1, discord.got.size());
        NotifyMessage m = discord.got.get(0);
        assertEquals(NotifyTopics.SYSTEM_ERROR, m.topic());
        assertEquals(NotifyMessage.Severity.ERROR, m.severity());
        assertTrue(m.title().startsWith("[test]"));
        String all = m.title() + m.text() + m.fields();
        assertFalse(all.contains("khach@example.com"), "không lộ thông điệp lỗi (có thể chứa dữ liệu khách)");
        assertTrue(m.fields().containsValue("rid-1"));
        assertTrue(m.fields().containsValue("java.lang.IllegalStateException"));
    }

    @Test
    void differentPathsAreNotMerged() {
        Exception ex = new RuntimeException("x");
        svc.unhandledError("GET", "/a", "r1", ex);
        svc.unhandledError("GET", "/b", "r2", ex);
        assertEquals(2, discord.got.size());
    }

    @Test
    void jobFailureUsesJobTopic() {
        svc.jobFailed("service.Foo.run(Foo.java:10)", new RuntimeException("boom"));
        assertEquals(NotifyTopics.JOB_FAILED, discord.got.get(0).topic());
    }

    @Test
    void disabledSendsNothingAndNeverThrows() {
        AlertService off = new AlertService(new NotifyService(List.of(discord), new MockEnvironment(), false), new AlertThrottle(), false, "x");
        assertDoesNotThrow(() -> off.unhandledError("GET", "/a", "r", new RuntimeException()));
        assertDoesNotThrow(() -> off.timeclockChanged(false, "C", "D", "OFFLINE", 0));
        assertEquals(0, discord.got.size());
    }

    @Test
    void timeclockAndHealthMessagesRouteToOpsTopics() {
        svc.timeclockChanged(false, "Cty A", "Máy 1", "OFFLINE", 0);
        svc.healthChanged(false, "db=DOWN", 0);
        svc.healthChanged(true, "", 12);
        assertEquals(List.of(NotifyTopics.TIMECLOCK_OFFLINE, NotifyTopics.OPS_HEALTH, NotifyTopics.OPS_HEALTH),
            discord.got.stream().map(NotifyMessage::topic).toList());
        assertEquals(NotifyMessage.Severity.INFO, discord.got.get(2).severity());
    }

    @Test
    void firstAppFramePointsToBosskinCode() {
        String w = AlertService.firstAppFrame(new RuntimeException("x"));
        assertTrue(w.contains("AlertServiceTest"), w);
    }
}
