package com.bosskin.service.connector.drivers;

import com.bosskin.util.AppJson;
import com.bosskin.service.timeclock.TimeclockMappingParser;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.service.connector.TimeclockDriver;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Driver TCP / UDP thô theo kiểu hỏi – đáp, server GỌI RA (không nghe cổng vào): kết nối, gửi MỘT lệnh do công ty khai báo (văn bản có biến, hoặc hex),
 * đọc phản hồi tới ký tự kết thúc / hết kết nối / hết thời gian, rồi đọc bằng "cách đọc dữ liệu" của máy ({@code mapping}: JSON, CSV, XML, TEXT).
 * Dùng cho thiết bị / phần mềm có giao thức văn bản đơn giản; KHÔNG giả định giao thức của hãng nào.
 *
 * <p>Cấu hình: {@code host}, {@code port}, {@code protocol} (TCP | UDP), {@code request} (≤ 2000 ký tự, hỗ trợ {@code \r \n \t \\ \xHH}; biến
 * {@code {from} {to} {fromEpoch} {toEpoch} {username} {password}}), {@code requestFormat} (TEXT | HEX), {@code readUntil} (ký tự kết thúc phản hồi, trống = tới khi
 * đóng kết nối / hết thời gian; UDP trống = một gói), {@code maxBytes}, {@code timeoutSeconds}, {@code intervalSeconds}, {@code windowMinutes},
 * {@code placeholderFormat}, {@code placeholderZone}, {@code username}. Bí mật: {@code password}.
 *
 * <p>Mọi kết nối qua {@link NetGuard} (địa chỉ nội bộ chỉ khi {@code TIMECLOCK_PULL_ALLOW_PRIVATE}); chặn cổng thư và cổng dịch vụ hạ tầng (cơ sở dữ liệu, bộ nhớ đệm, hàng đợi — xem {@link #BLOCKED_PORTS}). Chỉ đọc: không có lệnh xoá nào ngoài những gì người quản lý tự viết vào {@code request}.
 */
@Component
@RequiredArgsConstructor
public class SocketDriver implements TimeclockDriver {

    private static final ObjectMapper OM = AppJson.MAPPER;
    static final int DEFAULT_MAX_BYTES = 262_144;
    static final int HARD_MAX_BYTES = 1_048_576;
    /**
     * Cổng bị chặn: thư điện tử (không dùng làm máy gửi thư rác) và dịch vụ hạ tầng thường nằm trong mạng nội bộ (cơ sở dữ liệu, bộ nhớ đệm, hàng đợi, Docker…):
     * TCP thô gửi được byte tuỳ ý nên không được chạm tới chúng kể cả khi cho phép địa chỉ nội bộ. ZKTeco 4370 đã có driver riêng {@code ZK_TCP}.
     */
    static final Set<Integer> BLOCKED_PORTS = Set.of(25, 110, 143, 465, 587, 993, 995,
        3306, 5432, 1433, 1521, 6379, 11211, 27017, 9200, 9300, 5672, 9092, 2181, 2375, 2376, 8500, 4370);

    private final NetGuard guard;

    @Override public String type() { return "SOCKET"; }

    @Override public Mode mode() { return Mode.POLLING; }

    @Override public Set<String> secretKeys() { return Set.of("password"); }

    @Override public boolean needsMapping() { return true; }

    @Override
    public ObjectNode normalize(JsonNode c, Map<String, String> secrets) {
        String host = c.path("host").asString("").trim();
        if (host.isEmpty() || host.length() > 253 || host.contains("/") || host.contains(" ") || host.contains("@")) throw invalid("host");
        int port = c.path("port").asInt(0);
        if (port < 1 || port > 65535 || BLOCKED_PORTS.contains(port)) throw invalid("port");
        String protocol = c.path("protocol").asString("TCP").trim().toUpperCase(Locale.ROOT);
        if (!protocol.equals("TCP") && !protocol.equals("UDP")) throw invalid("protocol");
        String fmt = c.path("requestFormat").asString("TEXT").trim().toUpperCase(Locale.ROOT);
        if (!fmt.equals("TEXT") && !fmt.equals("HEX")) throw invalid("requestFormat");
        String request = c.path("request").asString("");
        if (request.isEmpty() || request.length() > 2000) throw invalid("request");
        if (fmt.equals("HEX")) hexBytes(request); else unescape(request);
        String readUntil = c.path("readUntil").asString("");
        if (readUntil.length() > 32) throw invalid("readUntil");
        unescape(readUntil);
        int maxBytes = c.path("maxBytes").asInt(DEFAULT_MAX_BYTES);
        if (maxBytes < 64 || maxBytes > HARD_MAX_BYTES) throw invalid("maxBytes");
        int interval = c.path("intervalSeconds").asInt(300);
        if (interval < 30 || interval > 86400) throw invalid("intervalSeconds");
        int window = c.path("windowMinutes").asInt(1440);
        if (window < 5 || window > 60 * 24 * 31) throw invalid("windowMinutes");
        int timeout = c.path("timeoutSeconds").asInt(10);
        if (timeout < 3 || timeout > 60) throw invalid("timeoutSeconds");
        String pf = c.path("placeholderFormat").asString("yyyy-MM-dd'T'HH:mm:ss").trim();
        if (pf.isEmpty() || pf.length() > 60) throw invalid("placeholderFormat");
        try { DateTimeFormatter.ofPattern(pf, Locale.ROOT); } catch (IllegalArgumentException e) { throw invalid("placeholderFormat"); }
        String pz = c.path("placeholderZone").asString("COMPANY").trim();
        if (!pz.equalsIgnoreCase("COMPANY")) {
            try { ZoneId.of(pz); } catch (java.time.DateTimeException e) { throw invalid("placeholderZone"); }
        } else pz = "COMPANY";
        String user = c.path("username").asString("").trim();
        if (user.length() > 100 || hasControl(user)) throw invalid("username");
        String password = secrets == null ? null : secrets.get("password");
        if (password != null && (password.length() > 300 || hasControl(password))) throw invalid("password");
        ObjectNode n = OM.createObjectNode();
        n.put("host", host).put("port", port).put("protocol", protocol).put("request", request).put("requestFormat", fmt);
        if (!readUntil.isEmpty()) n.put("readUntil", readUntil);
        n.put("maxBytes", maxBytes).put("intervalSeconds", interval).put("windowMinutes", window).put("timeoutSeconds", timeout)
            .put("placeholderFormat", pf).put("placeholderZone", pz);
        if (!user.isEmpty()) n.put("username", user);
        return n;
    }

    @Override public int intervalSeconds(JsonNode c) { return c.path("intervalSeconds").asInt(300); }

    @Override public int windowMinutes(JsonNode c) { return c.path("windowMinutes").asInt(1440); }

    @Override
    public SyncResult poll(SyncContext ctx) {
        if (ctx.mapping() == null) throw new ConnectorException("config");
        TimeclockMappingParser.Stats stats = new TimeclockMappingParser.Stats();
        List<TimeclockMappingParser.Row> rows = fetch(ctx.config(), ctx.secrets().get("password"), ctx.mapping(), ctx.zone(), ctx.from(), ctx.now(), ctx.deadlineNanos(), ctx.maxRecords(), stats);
        List<Incoming> out = new java.util.ArrayList<>();
        int invalid = 0;
        for (var r : rows) {
            if (r.valid()) out.add(new Incoming(r.code(), r.at(), r.raw()));
            else invalid++;
        }
        // đếm và lấy giờ cuối theo MỌI bản ghi đọc được (trước bộ lọc), như phân trang của máy HTTP
        return new SyncResult(out, stats.read >= ctx.maxRecords(), invalid, stats.lastAt);
    }

    @Override
    public TestResult test(TestContext ctx) {
        if (ctx.mapping() == null) return TestResult.failed("config");
        try {
            LocalDateTime now = LocalDateTime.now(ctx.zone());
            var rows = fetch(ctx.config(), ctx.secrets().get("password"), ctx.mapping(), ctx.zone(), now.minusMinutes(windowMinutes(ctx.config())), now, ctx.deadlineNanos(), 1000, null);
            List<PreviewRow> preview = rows.stream().filter(TimeclockMappingParser.Row::valid).limit(ctx.maxPreview()).map(r -> new PreviewRow(r.code(), r.at(), null)).toList();
            return new TestResult(true, null, preview, rows.size(), null);
        } catch (ConnectorException e) {
            return TestResult.failed(e.code());
        }
    }

    // ── Hỏi – đáp ──────────────────────────────────────────────────────

    private List<TimeclockMappingParser.Row> fetch(JsonNode cfg, String password, com.bosskin.dto.timeclock.TimeclockMapping mapping, ZoneId zone,
                                                   LocalDateTime from, LocalDateTime now, long deadlineNanos, int maxRows, TimeclockMappingParser.Stats stats) {
        byte[] request = requestBytes(cfg, password, zone, from, now);
        byte[] response = "UDP".equals(cfg.path("protocol").asString("TCP")) ? exchangeUdp(cfg, request, deadlineNanos) : exchangeTcp(cfg, request, deadlineNanos);
        try {
            return TimeclockMappingParser.parse(mapping, new String(response, StandardCharsets.UTF_8), null, null, zone, maxRows, stats);
        } catch (ResponseStatusException e) {
            throw new ConnectorException("body_invalid");
        }
    }

    private static byte[] requestBytes(JsonNode cfg, String password, ZoneId zone, LocalDateTime from, LocalDateTime now) {
        String req = cfg.path("request").asString("");
        if ("HEX".equals(cfg.path("requestFormat").asString("TEXT"))) return hexBytes(req);
        String pz = cfg.path("placeholderZone").asString("COMPANY");
        ZoneId phZone = pz.equals("COMPANY") ? zone : ZoneId.of(pz);
        DateTimeFormatter f = DateTimeFormatter.ofPattern(cfg.path("placeholderFormat").asString("yyyy-MM-dd'T'HH:mm:ss"), Locale.ROOT);
        ZonedDateTime zf = from.atZone(zone).withZoneSameInstant(phZone), zt = now.atZone(zone).withZoneSameInstant(phZone);
        Map<String, String> vars = new HashMap<>();
        vars.put("from", zf.format(f));
        vars.put("to", zt.format(f));
        vars.put("fromEpoch", String.valueOf(zf.toEpochSecond()));
        vars.put("toEpoch", String.valueOf(zt.toEpochSecond()));
        vars.put("username", cfg.path("username").asString(""));
        vars.put("password", password == null ? "" : password);
        String text = unescape(req);
        for (var e : vars.entrySet()) text = text.replace("{" + e.getKey() + "}", e.getValue());
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private byte[] exchangeTcp(JsonNode cfg, byte[] request, long deadlineNanos) {
        int timeoutMs = remainingMs(cfg, deadlineNanos);
        int max = cfg.path("maxBytes").asInt(DEFAULT_MAX_BYTES);
        byte[] until = unescape(cfg.path("readUntil").asString("")).getBytes(StandardCharsets.UTF_8);
        try (Socket s = guard.connect(cfg.path("host").asString(), cfg.path("port").asInt(), timeoutMs)) {
            s.getOutputStream().write(request);
            s.getOutputStream().flush();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            InputStream in = s.getInputStream();
            byte[] chunk = new byte[4096];
            while (true) {
                if (System.nanoTime() > deadlineNanos) throw new ConnectorException("timeout");
                int n;
                try {
                    n = in.read(chunk);
                } catch (SocketTimeoutException e) {
                    if (buf.size() > 0 && until.length == 0) break; // không có ký tự kết thúc: hết thời gian mà đã có dữ liệu thì coi là đủ
                    throw new ConnectorException("timeout", e);
                }
                if (n < 0) break;
                buf.write(chunk, 0, n);
                if (buf.size() > max) throw new ConnectorException("too_large");
                if (until.length > 0 && endsWith(buf.toByteArray(), until)) break;
            }
            if (buf.size() == 0) throw new ConnectorException("empty");
            return buf.toByteArray();
        } catch (IOException e) {
            throw new ConnectorException("connect", e);
        }
    }

    private byte[] exchangeUdp(JsonNode cfg, byte[] request, long deadlineNanos) {
        int timeoutMs = remainingMs(cfg, deadlineNanos);
        int max = cfg.path("maxBytes").asInt(DEFAULT_MAX_BYTES);
        byte[] until = unescape(cfg.path("readUntil").asString("")).getBytes(StandardCharsets.UTF_8);
        try (DatagramSocket s = guard.udp(cfg.path("host").asString(), cfg.path("port").asInt(), timeoutMs)) {
            s.send(new DatagramPacket(request, request.length));
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[65_507];
            while (true) {
                if (System.nanoTime() > deadlineNanos) throw new ConnectorException("timeout");
                DatagramPacket p = new DatagramPacket(chunk, chunk.length);
                try {
                    s.receive(p);
                } catch (SocketTimeoutException e) {
                    if (buf.size() > 0 && until.length > 0) break; // đã nhận một phần, hết thời gian: dùng phần có
                    throw new ConnectorException("timeout", e);
                }
                buf.write(chunk, 0, p.getLength());
                if (buf.size() > max) throw new ConnectorException("too_large");
                if (until.length == 0 || endsWith(buf.toByteArray(), until)) break; // không có ký tự kết thúc: một gói
            }
            return buf.toByteArray();
        } catch (IOException e) {
            throw new ConnectorException("connect", e);
        }
    }

    private static int remainingMs(JsonNode cfg, long deadlineNanos) {
        long remaining = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
        if (remaining <= 0) throw new ConnectorException("timeout");
        return (int) Math.min(cfg.path("timeoutSeconds").asInt(10) * 1000L, remaining);
    }

    // ── Hỗ trợ ─────────────────────────────────────────────────────────

    static boolean endsWith(byte[] data, byte[] tail) {
        if (data.length < tail.length) return false;
        for (int i = 0; i < tail.length; i++) if (data[data.length - tail.length + i] != tail[i]) return false;
        return true;
    }

    static boolean hasControl(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < 0x20 || s.charAt(i) == 0x7F) return true;
        return false;
    }

    /** {@code \r \n \t \\ \xHH} → ký tự thật; chuỗi escape sai → 400. */
    static String unescape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch != '\\') { sb.append(ch); continue; }
            if (i + 1 >= s.length()) throw invalid("escape");
            char n = s.charAt(++i);
            switch (n) {
                case 'r' -> sb.append('\r');
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case '\\' -> sb.append('\\');
                case 'x' -> {
                    try {
                        sb.append((char) Integer.parseInt(s.substring(i + 1, i + 3), 16));
                    } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
                        throw invalid("escape");
                    }
                    i += 2;
                }
                default -> throw invalid("escape");
            }
        }
        return sb.toString();
    }

    static byte[] hexBytes(String hex) {
        String h = hex.replaceAll("\\s+", "");
        if (h.isEmpty() || h.length() % 2 != 0 || h.length() > 4000 || !h.matches("[0-9A-Fa-f]+")) throw invalid("request");
        byte[] out = new byte[h.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        return out;
    }

    private static ResponseStatusException invalid(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|" + why);
    }
}
