package com.bosskin.service.connector.drivers;

import com.bosskin.util.AppJson;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.service.timeclock.TimeclockMappingParser;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.service.connector.TimeclockDriver;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * Driver MQTT 3.1.1: server kết nối tới broker và đăng ký một chủ đề ({@code topic}); mỗi tin nhắn (văn bản) đọc bằng "cách đọc dữ liệu" của máy.
 * Bí mật {@code password} (nếu broker cần). Địa chỉ broker lấy từ cấu hình, dữ liệu trong tin không đổi được nơi kết nối.
 *
 * <p><b>Độ tin cậy</b>: QoS 1 + phiên bền ({@code cleanSession=false}, mã khách cố định theo máy) nên broker giữ tin khi server tạm tắt. Tin chỉ được xác nhận
 * (PUBACK) SAU khi ghi công thành công: nếu {@code ingest} ném lỗi thì ngoại lệ thoát khỏi callback, Paho đóng kết nối và broker gửi lại. Tin hỏng
 * (không đọc được) vẫn được xác nhận để không lặp mãi; gửi lại cùng một lượt không tạo trùng nhờ khoá (máy, mã, giờ).
 *
 * <p><b>Trạng thái "còn sống" chỉ là broker còn sống</b> (kết nối mở qua một chu kỳ keep-alive, hoặc có tin), KHÔNG chứng minh máy chấm công còn gửi.
 * {@code tcp://} đi qua socket ghim địa chỉ đã kiểm ({@link NetGuard#guardedFactory}); {@code ssl://} chỉ kiểm lại ở mỗi lần kết nối (xem tài liệu).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MqttDriver implements TimeclockDriver {

    static final int MAX_PAYLOAD = 1_048_576;
    private static final ObjectMapper OM = AppJson.MAPPER;

    private final NetGuard guard;

    @Override public String type() { return "MQTT"; }

    @Override public Mode mode() { return Mode.STREAMING; }

    @Override public boolean needsMapping() { return true; }

    @Override public Set<String> secretKeys() { return Set.of("password"); }

    @Override
    public ObjectNode normalize(JsonNode config, Map<String, String> secrets) {
        String broker = config.path("brokerUrl").asString("").trim();
        URI u = parse(broker);
        String scheme = u.getScheme().toLowerCase(Locale.ROOT);
        int port = u.getPort() > 0 ? u.getPort() : ("ssl".equals(scheme) ? 8883 : 1883);
        String topic = config.path("topic").asString("").trim();
        if (topic.isEmpty() || topic.length() > 200 || topic.startsWith("$") || topic.indexOf('\0') >= 0) throw invalid("topic");
        int qos = config.path("qos").asInt(1);
        if (qos != 0 && qos != 1) throw invalid("qos");
        int keep = config.path("keepAliveSeconds").asInt(30);
        if (keep < 10 || keep > 300) throw invalid("keepAliveSeconds");
        String user = config.path("username").asString("").trim();
        if (user.length() > 100) throw invalid("username");
        ObjectNode n = OM.createObjectNode();
        n.put("brokerUrl", scheme + "://" + u.getHost() + ":" + port).put("topic", topic).put("qos", qos).put("keepAliveSeconds", keep);
        if (!user.isEmpty()) n.put("username", user);
        return n;
    }

    private static URI parse(String url) {
        try {
            URI u = new URI(url);
            String sc = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            if (url.length() > 300 || u.getHost() == null || u.getRawUserInfo() != null || u.getRawFragment() != null
                || (u.getRawPath() != null && !u.getRawPath().isEmpty()) || u.getRawQuery() != null || !(sc.equals("tcp") || sc.equals("ssl"))) throw invalid("brokerUrl");
            return u;
        } catch (java.net.URISyntaxException e) {
            throw invalid("brokerUrl");
        }
    }

    private static ResponseStatusException invalid(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|" + why);
    }

    @Override
    public StreamSession open(StreamContext ctx, PunchSink sink) {
        if (ctx.mapping() == null) throw new ConnectorException("config");
        Session s = new Session(ctx.config(), ctx.secrets(), ctx.mapping(), ctx.zone(), ctx.executor(), sink, "bosskin-" + ctx.device().getId(), false, null);
        s.scheduleConnect(0);
        return s;
    }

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
        var exec = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "mqtt-test"); t.setDaemon(true); return t; });
        // phiên tạm, không bền: không đụng phiên thật của máy
        Session s = new Session(ctx.config(), ctx.secrets(), ctx.mapping(), ctx.zone(), exec, sink, "bosskin-test-" + UUID.randomUUID().toString().substring(0, 8), true, 1);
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
            return new TestResult(true, null, rows, got.size() + bad[0], got.isEmpty() ? "no_messages" : "broker_only");
        }
    }

    private final class Session implements StreamSession, MqttCallback {
        private final JsonNode cfg;
        private final Secrets secrets;
        private final TimeclockMapping mapping;
        private final ZoneId zone;
        private final ScheduledExecutorService exec;
        private final PunchSink sink;
        private final String clientId;
        private final boolean clean;
        private final Integer maxAttempts;
        private volatile boolean closed;
        private volatile MqttClient client;
        private volatile ScheduledFuture<?> watchdog;
        private int attempt;

        Session(JsonNode cfg, Secrets secrets, TimeclockMapping mapping, ZoneId zone, ScheduledExecutorService exec, PunchSink sink,
                String clientId, boolean clean, Integer maxAttempts) {
            this.cfg = cfg; this.secrets = secrets; this.mapping = mapping; this.zone = zone; this.exec = exec; this.sink = sink;
            this.clientId = clientId; this.clean = clean; this.maxAttempts = maxAttempts;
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
            scheduleConnect(base + ThreadLocalRandom.current().nextLong(0, Math.max(1, base / 4) + 1));
        }

        private void connect() {
            if (closed) return;
            MqttClient c = null;
            try {
                URI u = URI.create(cfg.path("brokerUrl").asString());
                guard.check(u);   // mỗi lần kết nối / kết nối lại đều kiểm lại đích
                c = new MqttClient(u.toString(), clientId, new MemoryPersistence());
                c.setCallback(this);
                c.setTimeToWait(10_000);
                MqttConnectOptions o = new MqttConnectOptions();
                o.setCleanSession(clean);
                o.setAutomaticReconnect(false);
                o.setConnectionTimeout(10);
                o.setKeepAliveInterval(cfg.path("keepAliveSeconds").asInt(30));
                o.setMqttVersion(MqttConnectOptions.MQTT_VERSION_3_1_1);
                if ("tcp".equals(u.getScheme())) o.setSocketFactory(guard.guardedFactory());
                String user = cfg.path("username").asString("");
                if (!user.isEmpty()) o.setUserName(user);
                String pw = secrets.get("password");
                if (pw != null && !pw.isEmpty()) o.setPassword(pw.toCharArray());
                c.connect(o);
                c.subscribe(cfg.path("topic").asString(), cfg.path("qos").asInt(1));
                client = c;
                attempt = 0;
                sink.alive();
                startWatchdog(c);
            } catch (ConnectorException e) {
                abandon(c);
                retryLater(e.code());
            } catch (MqttException e) {
                abandon(c);
                retryLater(codeOf(e));
            } catch (RuntimeException e) {
                abandon(c);
                retryLater("connect");
            }
        }

        private String codeOf(MqttException e) {
            return switch (e.getReasonCode()) {
                case MqttException.REASON_CODE_FAILED_AUTHENTICATION, MqttException.REASON_CODE_NOT_AUTHORIZED -> "auth";
                case MqttException.REASON_CODE_CLIENT_TIMEOUT, MqttException.REASON_CODE_CONNECT_IN_PROGRESS -> "timeout";
                case MqttException.REASON_CODE_SERVER_CONNECT_ERROR -> {
                    Throwable c = e.getCause();
                    while (c != null && c.getCause() != null && c.getCause() != c) c = c.getCause();
                    if (c instanceof ConnectorException ce) yield ce.code();
                    if (c instanceof javax.net.ssl.SSLException) yield "tls";
                    if (c instanceof java.io.IOException io && io.getCause() instanceof ConnectorException ce2) yield ce2.code();
                    yield "connect";
                }
                default -> "connect";
            };
        }

        private void abandon(MqttClient c) {
            if (c == null) return;
            try {
                c.disconnectForcibly(0, 0);
            } catch (MqttException ignored) {
                // chưa kết nối
            }
            try {
                c.close(true);
            } catch (MqttException ignored) {
                // đã đóng
            }
        }

        private void startWatchdog(MqttClient c) {
            ScheduledFuture<?> old = watchdog;
            if (old != null) old.cancel(false);
            int keep = cfg.path("keepAliveSeconds").asInt(30);
            try {
                watchdog = exec.scheduleWithFixedDelay(() -> {
                    if (!closed && client == c && c.isConnected()) sink.alive();   // qua một chu kỳ keep-alive mà vẫn nối = broker còn trả lời
                }, keep, keep, TimeUnit.SECONDS);
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // đang tắt
            }
        }

        @Override
        public void connectionLost(Throwable cause) {
            MqttClient c = client;
            client = null;
            abandon(c);
            retryLater("closed");
        }

        /** Ném lỗi ra ngoài = không xác nhận tin (Paho đóng kết nối, broker gửi lại) — dùng cho lỗi ghi công. Tin hỏng thì xác nhận bình thường. */
        @Override
        public void messageArrived(String topic, MqttMessage message) {
            byte[] payload = message.getPayload();
            if (payload.length > MAX_PAYLOAD) { sink.invalid(); return; }
            List<TimeclockMappingParser.Row> rows;
            try {
                rows = TimeclockMappingParser.parse(mapping, new String(payload, StandardCharsets.UTF_8), null, zone, 500);
            } catch (RuntimeException e) {
                sink.invalid();
                return;
            }
            boolean any = false;
            for (TimeclockMappingParser.Row r : rows) {
                if (!r.valid()) { sink.invalid(); continue; }
                sink.accept(new Incoming(r.code(), r.at(), r.raw(), null, "MQTT", null));
                any = true;
            }
            if (!any) sink.alive();
        }

        @Override
        public void deliveryComplete(IMqttDeliveryToken token) {
            // chỉ nhận, không gửi
        }

        @Override
        public void close() {
            closed = true;
            ScheduledFuture<?> wd = watchdog;
            if (wd != null) wd.cancel(false);
            MqttClient c = client;
            client = null;
            if (c != null) {
                try {
                    c.disconnect(2000);
                } catch (MqttException ignored) {
                    // đã đứt
                }
                abandon(c);
            }
        }
    }
}
