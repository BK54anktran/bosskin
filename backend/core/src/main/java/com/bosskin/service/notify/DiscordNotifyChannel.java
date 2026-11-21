package com.bosskin.service.notify;

import com.bosskin.util.AppJson;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * Kênh Discord qua webhook ({@code NOTIFY_DISCORD_WEBHOOK_URL}). Gửi một thẻ (embed) có tiêu đề, mô tả, các trường và liên kết.
 * <ul>
 *   <li>Địa chỉ webhook là bí mật (ai có địa chỉ là gửi được): chỉ để ở biến môi trường, <b>không</b> ghi vào log / thông báo lỗi.</li>
 *   <li>Chỉ nhận máy chủ của Discord ({@link #HOSTS}) để cấu hình sai không biến thành gọi ra địa chỉ tuỳ ý.</li>
 *   <li>{@code allowed_mentions.parse = []}: chữ do người ngoài nhập (form công khai) không thể gọi {@code @everyone} / {@code @role}.</li>
 *   <li>Cắt theo giới hạn Discord (tiêu đề 256, mô tả 4096, 25 trường, giá trị 1024); gặp 429 thì chờ ngắn và thử lại một lần.</li>
 * </ul>
 */
@Component
public class DiscordNotifyChannel implements NotifyChannel {

    static final Set<String> HOSTS = Set.of("discord.com", "discordapp.com", "ptb.discord.com", "canary.discord.com");
    private static final ObjectMapper JSON = AppJson.MAPPER;

    private final URI webhook;
    private final HttpClient http;
    private final Environment env;
    private final boolean allowAnyHost;

    /** Webhook mặc định ({@code NOTIFY_DISCORD_WEBHOOK_URL}); chủ đề có webhook riêng ({@code app.notify.discord.webhooks.<chủ-đề>}) thì dùng cái riêng. */
    @Autowired
    public DiscordNotifyChannel(@Value("${app.notify.discord.webhook-url:}") String url,
                                @Value("${app.notify.discord.allow-any-host:false}") boolean allowAnyHost,
                                Environment env) {
        this.webhook = parse(url, allowAnyHost);
        this.allowAnyHost = allowAnyHost;
        this.env = env;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    }

    /** Chỉ webhook mặc định (dùng khi thử). */
    public DiscordNotifyChannel(String url, boolean allowAnyHost) {
        this(url, allowAnyHost, null);
    }

    /** Địa chỉ gửi cho chủ đề: webhook riêng nếu có và hợp lệ, không thì webhook mặc định. */
    private URI uriFor(String topic) {
        if (env != null && topic != null && !topic.isBlank()) {
            URI own = parse(env.getProperty("app.notify.discord.webhooks." + topic.toLowerCase(Locale.ROOT)), allowAnyHost);
            if (own != null) return own;
        }
        return webhook;
    }

    private static URI parse(String url, boolean allowAnyHost) {
        if (url == null || url.isBlank()) return null;
        try {
            URI u = URI.create(url.trim());
            if (!allowAnyHost) {
                if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || !HOSTS.contains(u.getHost().toLowerCase())
                    || u.getPath() == null || !u.getPath().startsWith("/api/webhooks/")) return null;
            } else if (u.getHost() == null) return null;
            return u;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override public String id() { return "discord"; }

    @Override public boolean available() { return webhook != null; }

    @Override public boolean available(String topic) { return uriFor(topic) != null; }

    @Override
    public void send(NotifyMessage m) throws IOException, InterruptedException {
        URI target = uriFor(m.topic());
        if (target == null) throw new IllegalStateException("Discord chưa cấu hình");
        byte[] body = JSON.writeValueAsBytes(payload(m));
        int status = post(target, body);
        if (status == 429) {
            Thread.sleep(2000);
            status = post(target, body);
        }
        if (status < 200 || status >= 300) throw new IOException("Discord trả mã " + status);   // không kèm địa chỉ webhook
    }

    private int post(URI target, byte[] body) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        return http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    static ObjectNode payload(NotifyMessage m) {
        ObjectNode root = JSON.createObjectNode();
        root.put("username", "BossKin");
        root.putObject("allowed_mentions").putArray("parse");
        ObjectNode e = root.putArray("embeds").addObject();
        e.put("title", cut(m.title(), 256));
        if (m.text() != null && !m.text().isBlank()) e.put("description", cut(m.text(), 4000));
        if (m.url() != null && !m.url().isBlank()) e.put("url", m.url());
        e.put("color", switch (m.severity()) { case ERROR -> 0xE53935; case WARN -> 0xFB8C00; default -> 0x1E88E5; });
        ArrayNode fields = e.putArray("fields");
        for (var f : m.fields().entrySet()) {
            if (fields.size() >= 25) break;
            ObjectNode n = fields.addObject();
            n.put("name", cut(f.getKey(), 256));
            n.put("value", cut(f.getValue(), 1024));
            n.put("inline", f.getValue().length() <= 40 && !f.getValue().contains("\n"));
        }
        return root;
    }

    private static String cut(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "…"; }
}
