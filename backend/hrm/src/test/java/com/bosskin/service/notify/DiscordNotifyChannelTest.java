package com.bosskin.service.notify;

import com.bosskin.util.AppJson;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import org.springframework.mock.env.MockEnvironment;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Kênh Discord: gửi thật tới máy chủ giả trên localhost (không cần Docker / mạng ngoài). */
class DiscordNotifyChannelTest {

    private HttpServer server;
    private final List<String> bodies = new CopyOnWriteArrayList<>();
    private final AtomicInteger status = new AtomicInteger(204);
    private final AtomicInteger calls = new AtomicInteger();

    private String start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/webhooks/1/secret-token", ex -> {
            calls.incrementAndGet();
            bodies.add(new String(ex.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            ex.sendResponseHeaders(status.get(), -1);
            ex.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/api/webhooks/1/secret-token";
    }

    @AfterEach void stop() { if (server != null) server.stop(0); }

    private static NotifyMessage sample() {
        return NotifyMessage.of("trial-request", "Yêu cầu dùng thử mới: Công ty A")
            .field("Công ty", "Công ty A").field("Nhu cầu", "x".repeat(2000)).field("Rỗng", "  ")
            .severity(NotifyMessage.Severity.WARN).url("https://app.example/admin").build();
    }

    @Test
    void postsEmbedAndDisablesMentions() throws Exception {
        DiscordNotifyChannel c = new DiscordNotifyChannel(start(), true);
        assertTrue(c.available());
        c.send(sample());
        assertEquals(1, calls.get());
        JsonNode j = AppJson.MAPPER.readTree(bodies.get(0));
        assertEquals(0, j.at("/allowed_mentions/parse").size(), "chữ từ form công khai không được gọi @everyone");
        assertEquals("Yêu cầu dùng thử mới: Công ty A", j.at("/embeds/0/title").asString());
        assertEquals("https://app.example/admin", j.at("/embeds/0/url").asString());
        assertEquals(1, j.at("/embeds/0/fields").findValues("name").stream().filter(n -> n.asString().equals("Công ty")).count());
        assertEquals(2, j.at("/embeds/0/fields").size(), "trường rỗng bị bỏ");
        assertTrue(j.at("/embeds/0/fields/1/value").asString().length() <= 1024, "cắt theo giới hạn của Discord");
    }

    @Test
    void errorStatusThrowsWithoutLeakingWebhook() throws Exception {
        String url = start();
        status.set(500);
        DiscordNotifyChannel c = new DiscordNotifyChannel(url, true);
        IOException e = assertThrows(IOException.class, () -> c.send(sample()));
        assertFalse(e.getMessage().contains("secret-token"), "địa chỉ webhook là bí mật");
        assertTrue(e.getMessage().contains("500"));
    }

    @Test
    void realConfigOnlyAcceptsDiscordHosts() {
        assertTrue(new DiscordNotifyChannel("https://discord.com/api/webhooks/1/abc", false).available());
        assertTrue(new DiscordNotifyChannel("https://ptb.discord.com/api/webhooks/1/abc", false).available());
        assertFalse(new DiscordNotifyChannel("http://discord.com/api/webhooks/1/abc", false).available(), "bắt buộc https");
        assertFalse(new DiscordNotifyChannel("https://evil.example/api/webhooks/1/abc", false).available(), "không gọi ra địa chỉ tuỳ ý");
        assertFalse(new DiscordNotifyChannel("https://discord.com.evil.example/api/webhooks/1/abc", false).available());
        assertFalse(new DiscordNotifyChannel("https://discord.com/other", false).available());
        assertFalse(new DiscordNotifyChannel("", false).available());
        assertFalse(new DiscordNotifyChannel("not a url", false).available());
    }

    @Test
    void topicCanHaveItsOwnWebhookWithFallbackToDefault() throws Exception {
        String own = start();                                         // máy chủ giả nhận webhook riêng
        MockEnvironment env = new MockEnvironment().withProperty("app.notify.discord.webhooks.trial-expiring", own);
        DiscordNotifyChannel c = new DiscordNotifyChannel("", true, env);
        assertFalse(c.available(), "chưa có webhook mặc định");
        assertTrue(c.available("trial-expiring"), "chủ đề có webhook riêng");
        assertFalse(c.available("trial-request"), "chủ đề khác không có gì để dùng");
        c.send(NotifyMessage.of("trial-expiring", "Dùng thử còn 3 ngày").build());
        assertEquals(1, calls.get());
        // webhook riêng sai (không phải Discord khi allowAnyHost=false) → bỏ qua, quay về mặc định
        DiscordNotifyChannel strict = new DiscordNotifyChannel("https://discord.com/api/webhooks/1/abc", false,
            new MockEnvironment().withProperty("app.notify.discord.webhooks.trial-expiring", "https://evil.example/api/webhooks/1/x"));
        assertTrue(strict.available("trial-expiring"), "dùng lại webhook mặc định");
    }
}
