package com.bosskin.service.connector.drivers;

import com.bosskin.dto.TimeclockMapping;
import com.bosskin.service.TimeclockMappingParser;
import com.bosskin.service.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.service.connector.TimeclockDriver;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Driver WebSocket (ws / wss), server MỞ kết nối tới máy / phần mềm hãng và nhận tin sự kiện liên tục. Mỗi tin văn bản đọc bằng "cách đọc dữ liệu"
 * ({@code mapping}) của máy. Bí mật {@code token} (nếu có) gửi trong header {@code Authorization: Bearer} và thay vào tin đăng ký ({@code subscribeMessage}).
 *
 * <p>Địa chỉ cố định theo cấu hình (không có placeholder, dữ liệu máy không đổi được nơi kết nối); {@link NetGuard#check} ở MỖI lần kết nối / kết nối lại.
 * {@code java.net.http} không ghim được địa chỉ đã kiểm: còn khe hở rất nhỏ giữa lúc kiểm và lúc kết nối (xem tài liệu).
 * Tin dài quá {@value #MAX_MESSAGE} byte bị bỏ. Kết nối lại có lùi dần (tối đa 60 giây) kèm nhiễu. Trạng thái "còn sống" chỉ tính khi có tin / pong thật.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketDriver implements TimeclockDriver {

    static final int MAX_MESSAGE = 1_048_576;
    private static final ObjectMapper OM = new ObjectMapper();
    private static final Pattern HEADER_NAME = Pattern.compile("^[A-Za-z0-9-]{1,40}$");
    private static final Set<String> BLOCKED_HEADERS = Set.of("host", "upgrade", "connection", "content-length", "authorization", "cookie", "transfer-encoding");

    private final NetGuard guard;

    @Override public String type() { return "WEBSOCKET"; }

    @Override public Mode mode() { return Mode.STREAMING; }

    @Override public boolean needsMapping() { return true; }

    @Override public Set<String> secretKeys() { return Set.of("token"); }

    @Override
    public ObjectNode normalize(JsonNode config, Map<String, String> secrets) {
        String url = config.path("url").asText("").trim();
        URI u = parse(url);
        int ping = config.path("pingSeconds").asInt(30);
        if (ping < 10 || ping > 300) throw invalid("pingSeconds");
        String sub = config.path("subscribeMessage").asText("");
        if (sub.length() > 2000) throw invalid("subscribeMessage");
        String auth = config.path("authType").asText("NONE").trim().toUpperCase(Locale.ROOT);
        if (!auth.equals("NONE") && !auth.equals("BEARER")) throw invalid("authType");
        boolean hasToken = secrets != null && secrets.get("token") != null && !secrets.get("token").isBlank();
        if (auth.equals("BEARER") && !hasToken) throw invalid("token");
        ObjectNode headers = OM.createObjectNode();
        JsonNode h = config.path("headers");
        if (h.isObject()) {
            if (h.size() > 10) throw invalid("headers");
            Iterator<Map.Entry<String, JsonNode>> it = h.fields();
            while (it.hasNext()) {
                var e = it.next();
                String name = e.getKey();
                String v = e.getValue().asText("");
                if (!HEADER_NAME.matcher(name).matches() || BLOCKED_HEADERS.contains(name.toLowerCase(Locale.ROOT)) || name.toLowerCase(Locale.ROOT).startsWith("sec-")
                    || v.length() > 500 || v.contains("\r") || v.contains("\n")) throw invalid("headers");
                headers.put(name, v);
            }
        }
        ObjectNode n = OM.createObjectNode();
        n.put("url", u.toString()).put("authType", auth).put("pingSeconds", ping);
        if (!sub.isEmpty()) n.put("subscribeMessage", sub);
        if (!headers.isEmpty()) n.set("headers", headers);
        return n;
    }

    private static URI parse(String url) {
        try {
            URI u = new URI(url);
            if (url.length() > 500 || u.getHost() == null || u.getRawUserInfo() != null || u.getRawFragment() != null
                || !("ws".equalsIgnoreCase(u.getScheme()) || "wss".equalsIgnoreCase(u.getScheme()))) throw invalid("url");
            return u;
        } catch (java.net.URISyntaxException e) {
            throw invalid("url");
        }
    }

    private static ResponseStatusException invalid(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|" + why);
    }

    // ── Phiên nghe ─────────────────────────────────────────────────────

    @Override
    public StreamSession open(StreamContext ctx, PunchSink sink) {
        if (ctx.mapping() == null) throw new ConnectorException("config");
        Session s = new Session(ctx.config(), ctx.secrets(), ctx.mapping(), ctx.zone(), ctx.executor(), sink, null);
        s.scheduleConnect(0);
        return s;
    }

    /** Thử: mở kết nối, đợi tối đa ~8 giây lấy vài tin, rồi đóng. Không ingest. */
    @Override
    public TestResult test(TestContext ctx) {
        if (ctx.mapping() == null) return TestResult.failed("config");
        List<Incoming> got = new ArrayList<>();
        int[] bad = {0};
        String[] err = {null};
        CountDownLatch opened = new CountDownLatch(1);
        CountDownLatch enough = new CountDownLatch(1);
        PunchSink sink = new PunchSink() {
            @Override public void accept(Incoming p) { synchronized (got) { got.add(p); if (got.size() >= ctx.maxPreview()) enough.countDown(); } }
            @Override public void alive() { opened.countDown(); }
            @Override public void invalid() { bad[0]++; }
            @Override public void failed(String code) { err[0] = code; opened.countDown(); enough.countDown(); }
        };
        var exec = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "ws-test"); t.setDaemon(true); return t; });
        Session s = new Session(ctx.config(), ctx.secrets(), ctx.mapping(), ctx.zone(), exec, sink, 1);
        try {
            s.scheduleConnect(0);
            long wait = Math.max(1, Math.min(8, TimeUnit.NANOSECONDS.toSeconds(ctx.deadlineNanos() - System.nanoTime())));
            opened.await(wait, TimeUnit.SECONDS);
            if (err[0] == null) enough.await(Math.max(1, wait / 2), TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            s.close();
            exec.shutdownNow();
        }
        if (err[0] != null) return TestResult.failed(err[0]);
        synchronized (got) {
            List<PreviewRow> rows = got.stream().limit(ctx.maxPreview()).map(i -> new PreviewRow(i.code(), i.at(), null)).toList();
            return new TestResult(true, null, rows, got.size() + bad[0], got.isEmpty() ? "no_messages" : null);
        }
    }

    private final class Session implements StreamSession, WebSocket.Listener {
        private final JsonNode cfg;
        private final Secrets secrets;
        private final TimeclockMapping mapping;
        private final ZoneId zone;
        private final ScheduledExecutorService exec;
        private final PunchSink sink;
        private final Integer maxAttempts;   // null = thử mãi (phiên thật); số = thử bấy nhiêu lần (thử kết nối)
        private volatile boolean closed;
        private volatile WebSocket ws;
        private volatile long lastActivity = System.nanoTime();
        private volatile ScheduledFuture<?> watchdog;
        private int attempt;
        private final StringBuilder buf = new StringBuilder();
        private boolean overflow;

        Session(JsonNode cfg, Secrets secrets, TimeclockMapping mapping, ZoneId zone, ScheduledExecutorService exec, PunchSink sink, Integer maxAttempts) {
            this.cfg = cfg; this.secrets = secrets; this.mapping = mapping; this.zone = zone; this.exec = exec; this.sink = sink; this.maxAttempts = maxAttempts;
        }

        void scheduleConnect(long delaySeconds) {
            if (closed) return;
            try {
                exec.schedule(this::connect, delaySeconds, TimeUnit.SECONDS);
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // đang tắt
            }
        }

        private void retryLater(String code) {
            if (closed) return;
            sink.failed(code);
            attempt++;
            if (maxAttempts != null && attempt >= maxAttempts) { closed = true; return; }
            long base = Math.min(60L, 1L << Math.min(attempt, 6));
            long delay = base + ThreadLocalRandom.current().nextLong(0, Math.max(1, base / 4) + 1);
            scheduleConnect(delay);
        }

        private void connect() {
            if (closed) return;
            try {
                URI uri = URI.create(cfg.path("url").asText());
                guard.check(uri);   // mỗi lần kết nối / kết nối lại đều kiểm lại đích
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
                WebSocket.Builder b = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10));
                JsonNode headers = cfg.path("headers");
                if (headers.isObject()) headers.fields().forEachRemaining(e -> b.header(e.getKey(), e.getValue().asText()));
                if ("BEARER".equals(cfg.path("authType").asText()) && secrets.get("token") != null) b.header("Authorization", "Bearer " + secrets.get("token"));
                b.buildAsync(uri, this).whenComplete((w, t) -> {
                    if (t != null) retryLater(codeOf(t));
                });
            } catch (ConnectorException e) {
                retryLater(e.code());
            } catch (RuntimeException e) {
                retryLater("connect");
            }
        }

        private String codeOf(Throwable t) {
            String code = "connect";
            for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
                if (c instanceof java.net.http.WebSocketHandshakeException h) return "http_" + h.getResponse().statusCode();
                if (c instanceof java.net.http.HttpConnectTimeoutException || c instanceof java.net.http.HttpTimeoutException) code = "timeout";
                else if (c instanceof javax.net.ssl.SSLException && "connect".equals(code)) code = "tls";
            }
            return code;
        }

        @Override
        public void onOpen(WebSocket w) {
            ws = w;
            attempt = 0;
            lastActivity = System.nanoTime();
            buf.setLength(0);
            overflow = false;
            String sub = cfg.path("subscribeMessage").asText("");
            if (!sub.isEmpty()) {
                String tok = secrets.get("token");
                w.sendText(sub.replace("{token}", tok == null ? "" : tok), true);
            }
            sink.alive();
            int ping = cfg.path("pingSeconds").asInt(30);
            ScheduledFuture<?> old = watchdog;
            if (old != null) old.cancel(false);
            try {
                watchdog = exec.scheduleWithFixedDelay(() -> watch(w, ping), ping, ping, TimeUnit.SECONDS);
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // đang tắt
            }
            w.request(1);
        }

        private void watch(WebSocket w, int ping) {
            if (closed || ws != w) return;
            if (TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - lastActivity) > 3L * ping) {
                w.abort();   // im lặng quá lâu: coi như đứt, onError sẽ kết nối lại
                return;
            }
            try {
                w.sendPing(ByteBuffer.allocate(0));
            } catch (RuntimeException ignored) {
                // onError xử lý
            }
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
            lastActivity = System.nanoTime();
            if (!overflow) {
                if (buf.length() + data.length() > MAX_MESSAGE) { overflow = true; buf.setLength(0); } else buf.append(data);
            }
            if (last) {
                String text = buf.toString();
                boolean over = overflow;
                buf.setLength(0);
                overflow = false;
                if (over) sink.invalid(); else handle(text);
            }
            w.request(1);
            return null;
        }

        private void handle(String text) {
            List<TimeclockMappingParser.Row> rows;
            try {
                rows = TimeclockMappingParser.parse(mapping, text, null, zone, 500);
            } catch (RuntimeException e) {
                sink.invalid();
                return;
            }
            boolean any = false;
            for (TimeclockMappingParser.Row r : rows) {
                if (!r.valid()) { sink.invalid(); continue; }
                try {
                    sink.accept(new Incoming(r.code(), r.at(), r.raw(), null, "WEBSOCKET", null));
                    any = true;
                } catch (RuntimeException e) {
                    log.warn("Ghi lượt quẹt từ WebSocket lỗi", e);
                    sink.failed("ingest");
                }
            }
            if (!any) sink.alive();   // tin hợp lệ nhưng không có lượt quẹt (nhịp tim…) vẫn là bằng chứng còn sống
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket w, ByteBuffer data, boolean last) {
            lastActivity = System.nanoTime();
            sink.invalid();
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onPong(WebSocket w, ByteBuffer message) {
            lastActivity = System.nanoTime();
            sink.alive();
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onPing(WebSocket w, ByteBuffer message) {
            lastActivity = System.nanoTime();
            w.sendPong(message);
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket w, int statusCode, String reason) {
            if (ws == w) { ws = null; retryLater("closed"); }
            return null;
        }

        @Override
        public void onError(WebSocket w, Throwable error) {
            if (ws == w || ws == null) { ws = null; retryLater("connect"); }
        }

        @Override
        public void close() {
            closed = true;
            ScheduledFuture<?> wd = watchdog;
            if (wd != null) wd.cancel(false);
            WebSocket w = ws;
            ws = null;
            if (w != null) {
                try {
                    w.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
                } catch (RuntimeException ignored) {
                    // đã đóng
                }
                w.abort();
            }
        }
    }
}
