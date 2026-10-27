package com.bosskin.service.connector.drivers.zk;

import com.bosskin.service.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.service.connector.TimeclockDriver;
import com.bosskin.service.connector.drivers.zk.ZkProtocol.AttRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.Socket;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Driver ZKTeco qua TCP 4370 (giao thức nhị phân, server GỌI VÀO máy). Chỉ đọc (kết nối, xác thực, đọc dữ liệu chấm công, thoát) — không bao giờ
 * xoá dữ liệu trên máy. Dữ liệu trên máy giữ nguyên; lượt trùng bị loại ở ingest. Giờ máy hiểu theo múi giờ công ty.
 *
 * <p>Cấu hình: {@code host}, {@code port} (4370), {@code intervalSeconds}, {@code windowMinutes}, {@code timeoutSeconds}. Bí mật: {@code commKey}
 * (mật khẩu kết nối của máy, số 0–999999999; trống = máy không đặt mật khẩu).
 *
 * <p>Cổng 4370 KHÔNG có mã hoá và xác thực yếu: chỉ dùng trong LAN / VPN, không mở ra Internet. {@link NetGuard} vẫn chặn địa chỉ nguy hiểm.
 */
@Component
@RequiredArgsConstructor
public class ZkTcpDriver implements TimeclockDriver {

    static final int DEFAULT_PORT = 4370;
    static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final ObjectMapper OM = new ObjectMapper();

    private final NetGuard guard;

    @Override public String type() { return "ZK_TCP"; }

    @Override public Mode mode() { return Mode.POLLING; }

    @Override public Set<String> secretKeys() { return Set.of("commKey"); }

    @Override
    public ObjectNode normalize(JsonNode config, Map<String, String> secrets) {
        String host = config.path("host").asText("").trim();
        if (host.isEmpty() || host.length() > 253 || host.contains("/") || host.contains(" ") || host.contains("@")) throw invalid("host");
        int port = config.path("port").asInt(DEFAULT_PORT);
        if (port < 1 || port > 65535) throw invalid("port");
        int interval = config.path("intervalSeconds").asInt(300);
        if (interval < 30 || interval > 86400) throw invalid("intervalSeconds");
        int window = config.path("windowMinutes").asInt(1440);
        if (window < 5 || window > 60 * 24 * 31) throw invalid("windowMinutes");
        int timeout = config.path("timeoutSeconds").asInt(10);
        if (timeout < 3 || timeout > 60) throw invalid("timeoutSeconds");
        String key = secrets == null ? null : secrets.get("commKey");
        if (key != null && !key.isBlank() && !key.trim().matches("\\d{1,9}")) throw invalid("commKey");
        ObjectNode n = OM.createObjectNode();
        n.put("host", host).put("port", port).put("intervalSeconds", interval).put("windowMinutes", window).put("timeoutSeconds", timeout);
        return n;
    }

    @Override public int intervalSeconds(JsonNode c) { return c.path("intervalSeconds").asInt(300); }

    @Override public int windowMinutes(JsonNode c) { return c.path("windowMinutes").asInt(1440); }

    @Override
    public SyncResult poll(SyncContext ctx) {
        int[] invalid = {0};
        List<AttRecord> all = readAll(ctx.config(), ctx.secrets().get("commKey"), ctx.deadlineNanos(), invalid);
        List<AttRecord> fresh = all.stream().filter(r -> !r.at().isBefore(ctx.from()) && !r.at().isAfter(ctx.now().plusMinutes(5)))
            .sorted(Comparator.comparing(AttRecord::at)).toList();
        boolean truncated = fresh.size() > ctx.maxRecords();
        List<Incoming> out = fresh.stream().limit(ctx.maxRecords()).map(r -> toIncoming(r, ctx.device() == null ? null : ctx.device().getId())).toList();
        return new SyncResult(out, truncated, invalid[0]);
    }

    @Override
    public TestResult test(TestContext ctx) {
        try {
            int[] invalid = {0};
            List<AttRecord> all = readAll(ctx.config(), ctx.secrets().get("commKey"), ctx.deadlineNanos(), invalid);
            List<PreviewRow> rows = all.stream().sorted(Comparator.comparing(AttRecord::at).reversed()).limit(ctx.maxPreview())
                .map(r -> new PreviewRow(r.userId(), r.at(), null)).toList();
            return new TestResult(true, null, rows, all.size() + invalid[0], null);
        } catch (ConnectorException e) {
            return TestResult.failed(e.code());
        }
    }

    private List<AttRecord> readAll(JsonNode cfg, String commKey, long deadlineNanos, int[] invalid) {
        int timeoutMs = cfg.path("timeoutSeconds").asInt(10) * 1000;
        long remaining = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
        if (remaining <= 0) throw new ConnectorException("timeout");
        Socket s = guard.connect(cfg.path("host").asText(), cfg.path("port").asInt(DEFAULT_PORT), (int) Math.min(timeoutMs, remaining));
        try (ZkClient c = new ZkClient(s, deadlineNanos)) {
            c.connect(commKey);
            int count = c.readRecordCount();
            if (count <= 0) return List.of();
            byte[] raw = c.readAttlog(MAX_BYTES);
            return ZkProtocol.parseAttlog(raw, count, Integer.MAX_VALUE, invalid);
        }
    }

    private static Incoming toIncoming(AttRecord r, Long deviceId) {
        String raw = "uid=" + r.uid() + ";status=" + r.status() + ";punch=" + r.punch();
        long epoch = ZkProtocol.encodeTime(r.at());
        return new Incoming(r.userId(), r.at(), raw, r.userId() + "@" + epoch, "ZK_TCP", null);
    }

    private static ResponseStatusException invalid(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|" + why);
    }
}
