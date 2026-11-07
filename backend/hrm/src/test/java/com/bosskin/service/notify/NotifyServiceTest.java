package com.bosskin.service.notify;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NotifyServiceTest {

    static class Fake implements NotifyChannel {
        final String id; final boolean available; final boolean fail; final List<NotifyMessage> got = new ArrayList<>();
        Fake(String id, boolean available, boolean fail) { this.id = id; this.available = available; this.fail = fail; }
        @Override public String id() { return id; }
        @Override public boolean available() { return available; }
        @Override public void send(NotifyMessage m) throws Exception { got.add(m); if (fail) throw new java.io.IOException("lỗi giả"); }
    }

    private static NotifyMessage msg(String topic) { return NotifyMessage.of(topic, "Tiêu đề").build(); }

    private static NotifyService svc(MockEnvironment env, NotifyChannel... ch) { return new NotifyService(List.of(ch), env, false); }

    @Test
    void defaultsToAllAvailableChannelsAndSkipsUnconfigured() {
        Fake email = new Fake("email", true, false), discord = new Fake("discord", true, false), tele = new Fake("telegram", true, false), off = new Fake("off", false, false);
        NotifyService s = svc(new MockEnvironment(), email, discord, tele, off);
        s.publish(msg("trial-request"));
        assertEquals(1, email.got.size());
        assertEquals(1, discord.got.size());
        assertEquals(0, tele.got.size(), "kênh không nằm trong danh sách mặc định (email,discord)");
        assertEquals(List.of("email", "discord"), s.activeChannels("trial-request"));
    }

    @Test
    void routePerTopicOverridesDefault() {
        Fake email = new Fake("email", true, false), discord = new Fake("discord", true, false);
        NotifyService s = svc(new MockEnvironment().withProperty("app.notify.routes.trial-request", "discord"), email, discord);
        s.publish(msg("trial-request"));
        s.publish(msg("khac"));
        assertEquals(1, email.got.size(), "chủ đề khác vẫn theo mặc định");
        assertEquals(2, discord.got.size());
    }

    @Test
    void oneFailingChannelDoesNotBlockOthersOrCaller() {
        Fake bad = new Fake("email", true, true), good = new Fake("discord", true, false);
        NotifyService s = svc(new MockEnvironment(), bad, good);
        assertDoesNotThrow(() -> s.publish(msg("trial-request")));
        assertEquals(1, good.got.size());
    }

    @Test
    void noChannelAvailableIsSilent() {
        assertDoesNotThrow(() -> svc(new MockEnvironment(), new Fake("email", false, false)).publish(msg("trial-request")));
    }

    @Test
    void asyncDeliversOffTheCallerThread() throws Exception {
        Fake f = new Fake("email", true, false);
        NotifyService s = new NotifyService(List.of(f), new MockEnvironment(), true);
        s.publish(msg("trial-request"));
        for (int i = 0; i < 50 && f.got.isEmpty(); i++) Thread.sleep(100);
        assertEquals(1, f.got.size());
    }

    @Test
    void messageIsSanitised() {
        NotifyMessage m = NotifyMessage.of("t", "Công ty\r\nBcc: evil@x.com\tX").text("a\r\nb\u0000c").field("k\n1", "v\u0007v").field("trống", "").build();
        assertEquals("Công ty Bcc: evil@x.com X", m.title(), "tiêu đề một dòng, chặn chèn tiêu đề thư");
        assertEquals("a\nbc", m.text());
        assertEquals("vv", m.fields().get("k 1"));
        assertFalse(m.fields().containsKey("trống"));
        assertEquals(200, NotifyMessage.of("t", "x".repeat(500)).build().title().length());
    }
}
