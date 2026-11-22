package com.bosskin.it.timeclock;

import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.connector.ConnectorRuntime;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Máy chấm công loại "server gọi vào máy" (V61, HTTP_PULL): máy giả là một HTTP server ở loopback. */
class TimeclockPullTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final Map<String, Object> MAPPING = Map.of("format", "JSON", "recordsPath", "events",
        "codeField", "who", "timeField", "at", "timeFormat", "ISO");
    private static final String EVENTS = "{\"events\":[{\"who\":\"1001\",\"at\":\"2026-11-02T07:58:03+07:00\"},"
        + "{\"who\":\"1001\",\"at\":\"2026-11-02T17:05:00+07:00\"}]}";

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired TimeclockDeviceRepository deviceRepo;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired ConnectorRuntime runtime;
    @Autowired NetGuard netGuard;

    private final java.util.concurrent.atomic.AtomicInteger flakyCalls = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger flakyFails = new java.util.concurrent.atomic.AtomicInteger();
    /** Giờ UTC dạng "…SSS'Z'" của 8 sự kiện, mỗi phút một cái, bắt đầu từ 60 phút trước (tính theo giờ thật nên không phụ thuộc ngày chạy test). */
    private static final List<String> BIO = new java.util.ArrayList<>();
    static {
        java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        java.time.LocalDateTime t0 = java.time.LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(60).withSecond(0).withNano(0);
        for (int i = 0; i < 8; i++) BIO.add(f.format(t0.plusMinutes(i)));
    }

    private HttpServer server;
    private final List<String> seen = new CopyOnWriteArrayList<>();

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private static String bodyOf(HttpExchange ex) throws IOException {
        return new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private String start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/events", ex -> {
            seen.add(ex.getRequestMethod() + " " + ex.getRequestURI() + " " + bodyOf(ex) + " | " + ex.getRequestHeaders().getFirst("X-Api-Key"));
            reply(ex, 200, EVENTS);
        });
        server.createContext("/bio", ex -> {
            // Máy chủ giả kiểu BioStar 2: POST Query{limit, conditions[datetime BETWEEN từ..đến], orders} → EventCollection.rows sắp tăng dần; chỉ 4 dòng đầu KHÔNG có user_id.user_id
            JsonNode q = new tools.jackson.databind.ObjectMapper().readTree(bodyOf(ex)).path("Query");
            int limit = q.path("limit").asInt(0);
            String from = q.path("conditions").path(0).path("values").path(0).asString("");
            StringBuilder rows = new StringBuilder();
            int n = 0;
            for (int i = 0; i < BIO.size() && n < limit; i++) {
                if (BIO.get(i).compareTo(from) < 0) continue;
                if (n++ > 0) rows.append(',');
                rows.append("{\"id\":\"").append(i).append("\",\"datetime\":\"").append(BIO.get(i)).append("\",\"event_type_id\":{\"code\":\"4102\"},")
                    .append(i < 4 ? "\"user_id\":{\"photo_exists\":\"false\"}" : "\"user_id\":{\"user_id\":\"1001\",\"name\":\"A\"}").append("}");
            }
            seen.add("BIO limit=" + limit + " from=" + from);
            reply(ex, 200, "{\"EventCollection\":{\"rows\":[" + rows + "]}}");
        });
        server.createContext("/flaky", ex -> reply(ex, flakyCalls.incrementAndGet() <= flakyFails.get() ? 503 : 200, EVENTS));
        server.createContext("/slow", ex -> {
            try { Thread.sleep(7000); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            try { reply(ex, 200, EVENTS); } catch (IOException ignored) { /* client đã bỏ chờ */ }
        });
        server.createContext("/basic", ex -> {
            String h = ex.getRequestHeaders().getFirst("Authorization");
            String ok = "Basic " + java.util.Base64.getEncoder().encodeToString("admin:s3cret".getBytes(StandardCharsets.UTF_8));
            reply(ex, ok.equals(h) ? 200 : 401, EVENTS);
        });
        server.createContext("/bearer", ex -> reply(ex, "Bearer tok123".equals(ex.getRequestHeaders().getFirst("Authorization")) ? 200 : 401, EVENTS));
        server.createContext("/digest", ex -> {
            String h = ex.getRequestHeaders().getFirst("Authorization");
            if (h == null || !h.startsWith("Digest ") || !digestValid(ex.getRequestMethod(), h)) {
                ex.getResponseHeaders().add("WWW-Authenticate", "Digest realm=\"dev\", nonce=\"abc123\", qop=\"auth\", algorithm=MD5, opaque=\"op\"");
                reply(ex, 401, "");
            } else reply(ex, 200, EVENTS);
        });
        // đăng nhập lấy token trong JSON; rồi gọi dữ liệu bằng header Authorization: Token ...
        server.createContext("/login-json", ex -> {
            String b = bodyOf(ex);
            reply(ex, b.contains("\"username\":\"admin\"") && b.contains("\"password\":\"s3cret\"") ? 200 : 401, "{\"token\":\"T-777\"}");
        });
        server.createContext("/data-token", ex -> {
            seen.add(ex.getRequestURI().toString());
            reply(ex, "Token T-777".equals(ex.getRequestHeaders().getFirst("Authorization")) ? 200 : 401, EVENTS);
        });
        // đăng nhập: thân phải là JSON hợp lệ và mật khẩu (có dấu " và \\) đúng nguyên văn
        server.createContext("/login-esc", ex -> {
            try {
                JsonNode n = new tools.jackson.databind.ObjectMapper().readTree(bodyOf(ex));
                reply(ex, "p\"w\\x".equals(n.path("password").asString()) ? 200 : 401, "{\"token\":\"T-777\"}");
            } catch (Exception e) {
                reply(ex, 400, "");
            }
        });
        // đăng nhập lấy mã phiên trong header phản hồi
        server.createContext("/login-hdr", ex -> {
            ex.getResponseHeaders().add("bs-session-id", "SESS-9");
            reply(ex, 200, "{}");
        });
        server.createContext("/data-sess", ex -> reply(ex, "SESS-9".equals(ex.getRequestHeaders().getFirst("bs-session-id")) ? 200 : 401, EVENTS));
        // phân trang: 2 bản ghi / trang, trang 1 và 2 đầy, trang 3 rỗng
        server.createContext("/paged", ex -> {
            seen.add(ex.getRequestURI().toString());
            String q = ex.getRequestURI().getQuery();
            String page = q.replaceAll(".*page=(\\d+).*", "$1");
            String body = switch (page) {
                case "1" -> "{\"events\":[{\"who\":\"1001\",\"at\":\"2026-11-02T07:58:03+07:00\"},{\"who\":\"1001\",\"at\":\"2026-11-02T08:00:00+07:00\"}]}";
                case "2" -> "{\"events\":[{\"who\":\"1001\",\"at\":\"2026-11-02T17:05:00+07:00\"},{\"who\":\"1001\",\"at\":\"2026-11-02T17:06:00+07:00\"}]}";
                default -> "{\"events\":[]}";
            };
            reply(ex, 200, body);
        });
        server.createContext("/redirect", ex -> {
            ex.getResponseHeaders().add("Location", "/events");
            reply(ex, 302, "");
        });
        server.createContext("/error", ex -> reply(ex, 500, "boom"));
        server.createContext("/bad", ex -> reply(ex, 200, "{oops"));
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void reply(HttpExchange ex, int status, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, b.length == 0 ? -1 : b.length);
        if (b.length > 0) ex.getResponseBody().write(b);
        ex.close();
    }

    private static String md5(String s) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    private static boolean digestValid(String method, String header) {
        try {
            Map<String, String> p = new java.util.HashMap<>();
            Matcher m = Pattern.compile("(\\w+)=(?:\"([^\"]*)\"|([^,\\s]*))").matcher(header.substring(7));
            while (m.find()) p.put(m.group(1), m.group(2) != null ? m.group(2) : m.group(3));
            String ha1 = md5("admin:dev:s3cret");
            String ha2 = md5(method + ":" + p.get("uri"));
            String expect = md5(ha1 + ":abc123:" + p.get("nc") + ":" + p.get("cnonce") + ":auth:" + ha2);
            return "admin".equals(p.get("username")) && expect.equals(p.get("response")) && "op".equals(p.get("opaque"));
        } catch (Exception e) {
            return false;
        }
    }

    private record Setup(Fixture.TestCompany c, long deviceId, Fixture.Emp emp) {}

    private Setup setup(Map<String, Object> pull) {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(17, 10));
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "HTTP_PULL", "name", "Máy kéo",
            "acceptFrom", "2026-01-01", "mapping", MAPPING, "pull", pull)).expectOk().id();
        return new Setup(c, id, e);
    }

    private JsonNode poll(Setup s) {
        return api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).expectOk().body();
    }

    private JsonNode device(Setup s) {
        for (JsonNode d : api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body()) {
            if (d.get("id").asLong() == s.deviceId()) return d;
        }
        throw new AssertionError("không thấy máy");
    }

    @Test
    @DisplayName("Tạo máy HTTP_PULL: cần cách gọi + cách đọc; địa chỉ file:// / header Authorization / mapping QUERY bị từ chối; mật khẩu không bao giờ trả ra")
    void createValidation() {
        var c = fixture.standardCompany();
        String url = "/api/v1/timeclock/devices";
        Map<String, Object> ok = Map.of("url", "http://10.0.0.5/api/events", "authType", "BASIC", "username", "admin", "password", "s3cret");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING)).raw()).contains("pull_invalid");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "pull", ok)).raw()).contains("mapping_invalid");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "pull", ok,
            "mapping", Map.of("format", "QUERY", "codeField", "a", "timeField", "b"))).raw()).contains("pull_format");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "file:///etc/passwd"))).raw()).contains("pull_invalid|url");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "http://10.0.0.5/x", "authType", "BASIC", "username", "a", "password", "b",
                "headers", Map.of("Authorization", "x")))).raw()).contains("pull_invalid|headers");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "http://10.0.0.5/x", "headers", Map.of("Host", "evil")))).raw()).contains("pull_invalid|headers");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "http://10.0.0.5/x", "authType", "BASIC", "username", "admin"))).raw()).contains("pull_invalid|password");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "http://10.0.0.5/x", "intervalSeconds", 5))).raw()).contains("pull_invalid|intervalSeconds");
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "https://10.0.0.5/x", "loginUrl", "https://10.0.0.5/login"))).raw()).contains("pull_invalid|token");

        JsonNode created = api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING, "pull", ok)).expectOk().body();
        assertThat(created.path("pullHasSecret").asBoolean()).isTrue();
        assertThat(created.path("status").asString()).isEqualTo("NEVER");
        assertThat(created.toString()).doesNotContain("s3cret");
        assertThat(created.path("pull").path("password").isMissingNode()).isTrue();
        assertThat(created.path("pull").path("intervalSeconds").asInt()).isEqualTo(300);
        assertThat(created.path("pull").path("windowMinutes").asInt()).isEqualTo(1440);
        TimeclockDevice stored = deviceRepo.findById(created.get("id").asLong()).orElseThrow();
        assertThat(stored.getPullSecret()).isNotBlank().doesNotContain("s3cret");
        assertThat(stored.getPullJson()).doesNotContain("s3cret");
        assertThat(stored.getPullNextAt()).isNotNull();
    }

    @Test
    @DisplayName("Gọi vào máy: {from}/{to}/header thay đúng, đọc phản hồi theo mapping, lượt vào công; gọi lại → đã có; trạng thái ONLINE")
    void pollAppliesAndSubstitutes() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events?from={from}&to={to}&e={fromEpoch}", "headers", Map.of("X-Api-Key", "k-{toEpoch}"),
            "placeholderFormat", "yyyy-MM-dd HH:mm:ss"));
        JsonNode r = poll(s);
        assertThat(r.path("applied").asInt()).isEqualTo(2);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
        assertThat(seen.get(0)).startsWith("GET /events?from=").doesNotContain("{").contains("%3A").contains("e=");
        assertThat(seen.get(0)).matches(".*\\| k-\\d{10}$");
        JsonNode d = device(s);
        assertThat(d.path("pullLastAt").isNull()).isFalse();
        assertThat(d.path("pullLastError").isNull()).isTrue();
        assertThat(d.path("status").asString()).isEqualTo("ONLINE");
        assertThat(poll(s).path("existing").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("POST có thân: {from}/{to} thay trong thân, Content-Type JSON tự đặt; {username}/{password} dùng được làm khoá API trong header / tham số")
    void postBodyAndSecretsPlaceholders() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events?key={password}&u={username}", "method", "POST", "authType", "NONE", "username", "dev1", "password", "K-123",
            "body", "{\"start\":\"{from}\",\"end\":\"{to}\"}", "headers", Map.of("X-Api-Key", "{password}")));
        poll(s);
        assertThat(seen.get(0)).startsWith("POST /events?key=K-123&u=dev1 ").contains("\"start\":\"20").doesNotContain("{from}").endsWith("| K-123");
    }

    @Test
    @DisplayName("Xác thực Basic / Bearer / Digest: đúng thì lấy được; sai mật khẩu → 502 http_401, lỗi ghi vào máy, trạng thái ERROR; sửa không gửi mật khẩu → giữ mật khẩu đã lưu")
    void authTypes() throws Exception {
        String base = start();
        var basic = setup(Map.of("url", base + "/basic", "authType", "BASIC", "username", "admin", "password", "s3cret"));
        assertThat(poll(basic).path("applied").asInt()).isEqualTo(2);

        var bearer = setup(Map.of("url", base + "/bearer", "authType", "BEARER", "password", "tok123"));
        poll(bearer);

        var digest = setup(Map.of("url", base + "/digest?x=1", "authType", "DIGEST", "username", "admin", "password", "s3cret"));
        assertThat(poll(digest).path("applied").asInt()).isEqualTo(2);

        var wrong = setup(Map.of("url", base + "/basic", "authType", "BASIC", "username", "admin", "password", "sai"));
        var res = api.post(wrong.c().adminToken, "/api/v1/timeclock/devices/" + wrong.deviceId() + "/poll", Map.of());
        assertThat(res.status()).isEqualTo(502);
        assertThat(res.raw()).contains("error.timeclock.pull_failed|http_401");
        assertThat(device(wrong).path("pullLastError").asString()).isEqualTo("http_401");
        assertThat(device(wrong).path("status").asString()).isEqualTo("ERROR");
        api.put(wrong.c().adminToken, "/api/v1/timeclock/devices/" + wrong.deviceId(), Map.of("name", "Máy kéo", "pull",
            Map.of("url", base + "/basic", "authType", "BASIC", "username", "admin", "password", "s3cret"))).expectOk();
        poll(wrong);
        api.put(wrong.c().adminToken, "/api/v1/timeclock/devices/" + wrong.deviceId(), Map.of("name", "Đổi tên", "pull",
            Map.of("url", base + "/basic", "authType", "BASIC", "username", "admin", "intervalSeconds", 600))).expectOk();
        assertThat(device(wrong).path("pullHasSecret").asBoolean()).isTrue();
        poll(wrong);
    }

    @Test
    @DisplayName("Đổi địa chỉ gọi vào máy mà không gửi lại mật khẩu → mật khẩu cũ không đi theo (pull_invalid|password); cùng địa chỉ thì giữ")
    void passwordDoesNotFollowNewUrl() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/basic", "authType", "BASIC", "username", "admin", "password", "s3cret"));
        String put = "/api/v1/timeclock/devices/" + s.deviceId();
        api.put(s.c().adminToken, put, Map.of("name", "A", "pull", Map.of("url", base + "/basic", "authType", "BASIC", "username", "admin", "intervalSeconds", 600))).expectOk();
        assertThat(device(s).path("pullHasSecret").asBoolean()).isTrue();
        assertThat(api.put(s.c().adminToken, put, Map.of("name", "A", "pull", Map.of("url", "http://10.9.9.9/x", "authType", "BASIC", "username", "admin"))).raw())
            .contains("pull_invalid|password");
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getPullSecret()).isNotBlank();
    }

    @Test
    @DisplayName("Đăng nhập lấy token trước: token trong JSON phản hồi hoặc trong header phản hồi, rồi dùng {token}; đăng nhập sai → login_http_401")
    void loginToken() throws Exception {
        String base = start();
        var json = setup(Map.of("url", base + "/data-token", "headers", Map.of("Authorization", "Token {token}"), "username", "admin", "password", "s3cret",
            "loginUrl", base + "/login-json", "loginBody", "{\"username\":\"{username}\",\"password\":\"{password}\"}", "tokenPath", "token"));
        assertThat(poll(json).path("applied").asInt()).isEqualTo(2);

        var hdr = setup(Map.of("url", base + "/data-sess", "headers", Map.of("bs-session-id", "{token}"), "username", "admin", "password", "s3cret",
            "loginUrl", base + "/login-hdr", "loginBody", "{}", "tokenHeader", "bs-session-id"));
        assertThat(poll(hdr).path("applied").asInt()).isEqualTo(2);

        var bad = setup(Map.of("url", base + "/data-token", "headers", Map.of("Authorization", "Token {token}"), "username", "admin", "password", "sai",
            "loginUrl", base + "/login-json", "loginBody", "{\"username\":\"{username}\",\"password\":\"{password}\"}", "tokenPath", "token"));
        assertThat(api.post(bad.c().adminToken, "/api/v1/timeclock/devices/" + bad.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|login_http_401");

        var noTok = setup(Map.of("url", base + "/data-token", "username", "admin", "password", "s3cret",
            "loginUrl", base + "/login-json", "loginBody", "{\"username\":\"{username}\",\"password\":\"{password}\"}", "tokenPath", "khong.co"));
        assertThat(api.post(noTok.c().adminToken, "/api/v1/timeclock/devices/" + noTok.deviceId() + "/poll", Map.of()).raw()).contains("login_token_missing");
    }

    @Test
    @DisplayName("Phân trang: gọi lặp {page} / {offset} tới khi trang rỗng, gộp các trang rồi mới ghi")
    void paging() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/paged?page={page}&offset={offset}&size={pageSize}", "pageSize", 2, "maxPages", 5));
        JsonNode r = poll(s);
        assertThat(r.path("received").asInt()).isEqualTo(4);
        assertThat(seen).hasSize(3);
        assertThat(seen.get(1)).contains("page=2").contains("offset=2").contains("size=2");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).get(0).getCheckOut()).isNotNull();
        // maxPages chặn số lần gọi
        seen.clear();
        var capped = setup(Map.of("url", base + "/paged?page={page}", "pageSize", 2, "maxPages", 1));
        poll(capped);
        assertThat(seen).hasSize(1);
    }

    @Test
    @DisplayName("Lỗi từ máy: chuyển hướng không đi theo (http_302), 500 (http_500), phản hồi không đọc được (body_invalid), không kết nối được (connect)")
    void failures() throws Exception {
        String base = start();
        for (String[] t : new String[][]{{"/redirect", "http_302"}, {"/error", "http_500"}, {"/bad", "body_invalid"}}) {
            var s = setup(Map.of("url", base + t[0]));
            assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|" + t[1]);
        }
        var closed = setup(Map.of("url", "http://127.0.0.1:1/x"));
        assertThat(api.post(closed.c().adminToken, "/api/v1/timeclock/devices/" + closed.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|connect");
    }

    @Test
    @DisplayName("Chống SSRF: địa chỉ link-local / metadata luôn bị chặn; mạng riêng chỉ khi allow-private; máy không phải HTTP_PULL không gọi được")
    void addressGuard() throws Exception {
        var s = setup(Map.of("url", "http://169.254.169.254/latest/meta-data"));
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|blocked_address");
        var login = setup(Map.of("url", "http://127.0.0.1:1/x", "loginUrl", "http://169.254.169.254/login", "tokenPath", "t"));
        assertThat(api.post(login.c().adminToken, "/api/v1/timeclock/devices/" + login.deviceId() + "/poll", Map.of()).raw()).contains("blocked_address");

        assertThat(netGuard.allowed(InetAddress.getByName("169.254.169.254"))).isFalse();
        assertThat(netGuard.allowed(InetAddress.getByName("0.0.0.0"))).isFalse();
        assertThat(netGuard.allowed(InetAddress.getByName("224.0.0.1"))).isFalse();
        assertThat(netGuard.allowed(InetAddress.getByName("8.8.8.8"))).isTrue();
        assertThat(netGuard.allowed(InetAddress.getByName("192.168.1.10"))).isTrue();   // test bật allow-private
        ReflectionTestUtils.setField(netGuard, "allowPrivate", false);
        try {
            for (String ip : new String[]{"127.0.0.1", "10.1.2.3", "172.16.0.9", "192.168.1.10", "100.64.0.1", "::1", "fd00::1"}) {
                assertThat(netGuard.allowed(InetAddress.getByName(ip))).as(ip).isFalse();
            }
            assertThat(netGuard.allowed(InetAddress.getByName("8.8.8.8"))).isTrue();
        } finally {
            ReflectionTestUtils.setField(netGuard, "allowPrivate", true);
        }
        var zk = api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", "ZKP" + System.nanoTime(), "name", "ZK")).expectOk();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + zk.id() + "/poll", Map.of()).raw()).contains("not_pull");
    }

    @Test
    @DisplayName("Việc nền: máy tới hạn được gọi một lần rồi hẹn lần sau; máy tắt hoặc chưa tới hạn không bị gọi")
    void scheduler() throws Exception {
        String base = start();
        var due = setup(Map.of("url", base + "/events"));
        var later = setup(Map.of("url", base + "/events"));
        var off = setup(Map.of("url", base + "/events"));
        api.put(off.c().adminToken, "/api/v1/timeclock/devices/" + off.deviceId(), Map.of("name", "Tắt", "active", false)).expectOk();
        assertThat(device(off).path("status").asString()).isEqualTo("DISABLED");
        for (long id : new long[]{due.deviceId(), off.deviceId()}) {
            TimeclockDevice d = deviceRepo.findById(id).orElseThrow();
            d.setPullNextAt(LocalDateTime.now().minusMinutes(1));
            deviceRepo.save(d);
        }
        int before = seen.size();
        runtime.pollDue();
        assertThat(seen.size() - before).isEqualTo(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(due.emp().id(), MON)).hasSize(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(later.emp().id(), MON)).isEmpty();
        assertThat(deviceRepo.findById(due.deviceId()).orElseThrow().getPullNextAt()).isAfter(LocalDateTime.now());
        runtime.pollDue();
        assertThat(seen.size() - before).isEqualTo(1);
    }

    @Test
    @DisplayName("Mẫu theo hãng: liệt kê (chưa mẫu nào verified); tạo máy từ mẫu chỉ cần vài trường, thiếu trường → 400; có thể ghi đè từng phần")
    void templates() {
        var c = fixture.standardCompany();
        JsonNode list = api.get(c.adminToken, "/api/v1/timeclock/templates").expectOk().body();
        assertThat(list.findValuesAsString("id")).contains("HIKVISION_ISAPI", "ZKBIO_TIME", "SUPREMA_BIOSTAR2", "ZKTECO_ADMS", "JSON_FLAT");
        assertThat(list.findValuesAsString("verified")).containsOnly("false");
        assertThat(list.findValuesAsString("mode")).contains("PUSH", "PULL");

        String url = "/api/v1/timeclock/devices";
        assertThat(api.post(c.adminToken, url, Map.of("template", "HIKVISION_ISAPI", "name", "Hik", "templateValues", Map.of("host", "192.168.1.50"))).raw())
            .contains("template_field|username");
        assertThat(api.post(c.adminToken, url, Map.of("template", "KHONG_CO", "name", "X")).raw()).contains("template_unknown");

        JsonNode hik = api.post(c.adminToken, url, Map.of("template", "HIKVISION_ISAPI", "name", "Hik cổng", "templateValues",
            Map.of("host", "192.168.1.50:80", "username", "admin", "password", "Abc@123"))).expectOk().body();
        assertThat(hik.path("pull").path("url").asString()).isEqualTo("http://192.168.1.50:80/ISAPI/AccessControl/AcsEvent?format=json");
        assertThat(hik.path("pull").path("authType").asString()).isEqualTo("DIGEST");
        assertThat(hik.path("pull").path("username").asString()).isEqualTo("admin");
        assertThat(hik.path("pull").path("pageSize").asInt()).isEqualTo(30);
        assertThat(hik.path("mapping").path("recordsPath").asString()).isEqualTo("AcsEvent.InfoList");
        assertThat(hik.toString()).doesNotContain("Abc@123");
        assertThat(hik.path("vendor").asString()).isEqualTo("HTTP_PULL");

        JsonNode zkb = api.post(c.adminToken, url, Map.of("template", "ZKBIO_TIME", "name", "ZKBio", "templateValues",
            Map.of("scheme", "https", "host", "tt.example.vn", "username", "u", "password", "p"),
            "pull", Map.of("url", "https://tt.example.vn/iclock/api/transactions/?page={page}", "headers", Map.of("Authorization", "Token {token}"),
                "loginUrl", "https://tt.example.vn/api-token-auth/", "tokenPath", "token", "loginBody", "{}", "intervalSeconds", 120))).expectOk().body();
        assertThat(zkb.path("pull").path("intervalSeconds").asInt()).isEqualTo(120);   // ghi đè phần cách gọi, giữ mapping của mẫu
        assertThat(zkb.path("mapping").path("codeField").asString()).isEqualTo("emp_code");

        JsonNode zk = api.post(c.adminToken, url, Map.of("template", "ZKTECO_ADMS", "name", "ZK", "templateValues", Map.of("serial", "ZKTPL" + System.nanoTime())))
            .expectOk().body();
        assertThat(zk.path("vendor").asString()).isEqualTo("ZK_ADMS");
        JsonNode push = api.post(c.adminToken, url, Map.of("template", "JSON_FLAT", "name", "JSON")).expectOk().body();
        assertThat(push.path("vendor").asString()).isEqualTo("GENERIC");
        assertThat(push.path("ingestToken").asString()).startsWith("tck_");

        var emp = c.tokenOf(c.emp(2));
        assertThat(api.get(emp, "/api/v1/timeclock/templates").status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Trạng thái hoạt động: DISABLED / NEVER / ONLINE / OFFLINE theo lần kết nối cuối; máy kéo ERROR khi lần gọi gần nhất lỗi")
    void statuses() {
        var c = fixture.standardCompany();
        clock.set(LocalDateTime.of(2026, 11, 2, 10, 0));
        String serial = "SN" + System.nanoTime();
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", serial, "name", "ZK", "acceptFrom", "2026-01-01")).expectOk().id();
        java.util.function.Supplier<String> st = () -> {
            for (JsonNode d : api.get(c.adminToken, "/api/v1/timeclock/devices").expectOk().body()) if (d.get("id").asLong() == id) return d.path("status").asString();
            return "?";
        };
        assertThat(st.get()).isEqualTo("NEVER");
        TimeclockDevice d = deviceRepo.findById(id).orElseThrow();
        d.setLastSeenAt(LocalDateTime.of(2026, 11, 2, 9, 55));
        deviceRepo.save(d);
        assertThat(st.get()).isEqualTo("ONLINE");
        d.setLastSeenAt(LocalDateTime.of(2026, 11, 2, 9, 40));
        deviceRepo.save(d);
        assertThat(st.get()).isEqualTo("OFFLINE");
        api.put(c.adminToken, "/api/v1/timeclock/devices/" + id, Map.of("name", "ZK", "active", false)).expectOk();
        assertThat(st.get()).isEqualTo("DISABLED");
    }

    @Test
    @DisplayName("Mốc đã lấy tới: lần đầu lấy cả cửa sổ, lần sau chỉ gối ~30 phút; lần lỗi không đẩy mốc")
    void cursorAdvancesOnlyOnSuccess() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events?e={fromEpoch}", "windowMinutes", 1440));
        long nowEpoch = java.time.Instant.now().getEpochSecond();
        poll(s);
        assertThat(Long.parseLong(seen.get(0).replaceAll(".*e=(\\d+).*", "$1"))).isBetween(nowEpoch - 1440 * 60 - 60, nowEpoch - 1440 * 60 + 60);
        LocalDateTime cursor = deviceRepo.findById(s.deviceId()).orElseThrow().getPullCursor();
        assertThat(cursor).isNotNull();
        poll(s);
        long second = Long.parseLong(seen.get(1).replaceAll(".*e=(\\d+).*", "$1"));
        assertThat(second).isBetween(nowEpoch - 31 * 60 - 60, nowEpoch - 29 * 60 + 60);   // gối 30 phút, không phải cả cửa sổ 24 giờ
        // lần lỗi không đẩy mốc
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "pull", Map.of("url", base + "/error"))).expectOk();
        LocalDateTime before = deviceRepo.findById(s.deviceId()).orElseThrow().getPullCursor();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).status()).isEqualTo(502);
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getPullCursor()).isEqualTo(before);
    }

    @Test
    @DisplayName("Bị cắt do hết số trang mà trang cuối còn đầy: báo 'truncated', lần sau đọc tiếp từ đúng giờ của lượt quẹt mới nhất đã đọc (không bỏ sót)")
    void truncatedKeepsCursorAtLatestRow() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/paged?page={page}", "pageSize", 2, "maxPages", 1));
        poll(s);
        var d = deviceRepo.findById(s.deviceId()).orElseThrow();
        assertThat(d.getPullLastError()).isEqualTo("truncated");
        assertThat(device(s).path("status").asString()).isEqualTo("ERROR");
        // trang 1 có 07:58:03 và 08:00:00: mốc lưu = giờ cuối + 30 phút gối, nên lần sau (trừ 30 phút) đọc tiếp từ ĐÚNG 08:00 — không lùi về vùng đã đọc, không bỏ sót
        assertThat(d.getPullCursor()).isEqualTo(LocalDateTime.of(2026, 11, 2, 8, 30));
        // đủ trang để hết dữ liệu thì không còn bị cắt
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo",
            "pull", Map.of("url", base + "/paged?page={page}", "pageSize", 2, "maxPages", 5))).expectOk();
        poll(s);
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getPullLastError()).isNull();
    }

    @Test
    @DisplayName("Mật khẩu có dấu \" và \\ vẫn đăng nhập được: giá trị thay vào thân JSON được thoát ký tự")
    void jsonBodyEscapesSecrets() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/data-token", "headers", Map.of("Authorization", "Token {token}"), "username", "admin", "password", "p\"w\\x",
            "loginUrl", base + "/login-esc", "loginBody", "{\"username\":\"{username}\",\"password\":\"{password}\"}", "tokenPath", "token"));
        assertThat(poll(s).path("applied").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("HYBRID: máy gọi vào có thêm mã đẩy — nhận đẩy qua cổng chung VÀ gọi vào được; lượt đẩy rồi gọi vào cùng giờ không tạo hai lần; mã sai bị từ chối")
    void hybridPushAndPull() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events", "intervalSeconds", 3600));
        assertThat(device(s).path("hasToken").asBoolean()).isFalse();
        String token = api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/regenerate-token", Map.of()).expectOk().body().path("ingestToken").asString();
        assertThat(token).isNotBlank();
        assertThat(device(s).path("hasToken").asBoolean()).isTrue();

        String push = "/api/v1/public/timeclock/push";
        var first = api.call(org.springframework.http.HttpMethod.POST, null, push,
            Map.of("events", List.of(Map.of("who", "1001", "at", "2026-11-02T07:58:03+07:00"))), Map.of("X-Timeclock-Token", token));
        assertThat(first.status()).as(first.raw()).isEqualTo(200);
        assertThat(first.body().path("applied").asInt()).isEqualTo(1);

        // gọi vào: máy trả cả hai lượt, lượt 07:58:03 đã nhận qua đẩy → không áp lại
        JsonNode r = poll(s);
        assertThat(r.path("applied").asInt()).as(r.toString()).isEqualTo(1);
        assertThat(r.path("existing").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId())).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attendances WHERE employee_id = ? AND date = '2026-11-02' AND deleted = 0", Integer.class, s.emp().id()))
            .as("một dòng công, không nhân đôi").isEqualTo(1);

        var bad = api.call(org.springframework.http.HttpMethod.POST, null, push, Map.of("events", List.of()), Map.of("X-Timeclock-Token", token + "x"));
        assertThat(bad.status()).isEqualTo(401);
        // máy ngừng hoạt động thì không nhận đẩy
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "active", false)).expectOk();
        assertThat(api.call(org.springframework.http.HttpMethod.POST, null, push, Map.of("events", List.of()), Map.of("X-Timeclock-Token", token)).status()).isEqualTo(401);
        // loại không đẩy được (ZK_ADMS) không tạo được mã
        var adms = api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "ZK_ADMS", "name", "ZK", "serialNo", "HY" + System.nanoTime(), "acceptFrom", "2026-01-01")).expectOk();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + adms.id() + "/regenerate-token", Map.of()).raw()).contains("not_generic");
    }

    @Test
    @DisplayName("Phân trang theo thời gian (kiểu BioStar 2, không có offset): trang đầy toàn sự kiện không có người dùng vẫn làm mốc nhích; các lượt chấm công phía sau không bị mất")
    void timePagingWithNonUserEvents() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/bio", "method", "POST", "intervalSeconds", 3600, "pageSize", 3, "maxPages", 1,
            "placeholderFormat", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "placeholderZone", "UTC",
            "body", "{\"Query\":{\"limit\":{pageSize},\"conditions\":[{\"column\":\"datetime\",\"operator\":3,\"values\":[\"{from}\",\"{to}\"]}],\"orders\":[{\"column\":\"datetime\",\"descending\":false}]}}"));
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "mapping",
            Map.of("format", "JSON", "recordsPath", "EventCollection.rows", "codeField", "user_id.user_id", "timeField", "datetime", "timeFormat", "ISO"))).expectOk();
        int[] counts = new int[6];
        for (int i = 0; i < 6; i++) {
            counts[i] = poll(s) == null ? -1 : jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId());
            if (counts[i] >= 4) break;
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId()))
            .as("4 lượt chấm công phía sau 4 sự kiện không có người dùng: " + java.util.Arrays.toString(counts) + " " + seen).isEqualTo(4);
        assertThat(seen.get(0)).as("lần đầu đọc từ đầu cửa sổ").startsWith("BIO limit=3 from=");
        assertThat(seen.stream().map(x -> x.substring(x.indexOf("from="))).distinct().count()).as("mỗi lần gọi đọc từ một mốc mới, không đứng yên").isGreaterThan(2);
    }

    @Test
    @DisplayName("Bộ lọc + phân trang: trang đầy toàn bản ghi bị lọc loại vẫn tính là trang đầy (bị cắt) và làm mốc nhích — không mất các lượt chấm công phía sau")
    void filtersDoNotHidePageFullness() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/bio", "method", "POST", "intervalSeconds", 3600, "pageSize", 3, "maxPages", 1,
            "placeholderFormat", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "placeholderZone", "UTC",
            "body", "{\"Query\":{\"limit\":{pageSize},\"conditions\":[{\"column\":\"datetime\",\"operator\":3,\"values\":[\"{from}\",\"{to}\"]}]}}"));
        // chỉ nhận bản ghi có mã loại sự kiện 4102 VÀ có người dùng; 4 dòng đầu không có người dùng nên bị bộ lọc loại ngay ở trang đầu
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "mapping",
            Map.of("format", "JSON", "recordsPath", "EventCollection.rows", "codeField", "user_id.user_id", "timeField", "datetime", "timeFormat", "ISO",
                "filters", List.of(Map.of("field", "user_id.user_id", "op", "EXISTS"))))).expectOk();
        for (int i = 0; i < 6; i++) {
            poll(s);
            if (jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId()) >= 4) break;
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId()))
            .as("4 lượt chấm công phía sau 4 sự kiện bị lọc loại: " + seen).isEqualTo(4);
    }

    @Test
    @DisplayName("Thử lại: lỗi tạm thời (503) được thử lại tức thì theo maxRetries; hết lượt thì lỗi, đếm lỗi liên tiếp và hẹn gọi lại sớm (30 s) thay vì chờ cả chu kỳ; thành công thì đếm về 0")
    void retriesAndBackoff() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/flaky", "maxRetries", 2, "intervalSeconds", 3600));
        String poll = "/api/v1/timeclock/devices/" + s.deviceId() + "/poll";

        flakyFails.set(2);
        assertThat(api.post(s.c().adminToken, poll, Map.of()).expectOk().body().path("applied").asInt()).as("hai lần 503 rồi 200 trong cùng một lượt gọi").isEqualTo(2);
        assertThat(flakyCalls.get()).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT pull_fail_count FROM timeclock_devices WHERE id = ?", Integer.class, s.deviceId())).isZero();

        // hết số lần thử lại: lỗi, đếm 1, hẹn gọi lại sau 30 giây (không phải 3600)
        flakyCalls.set(0);
        flakyFails.set(99);
        var bad = api.post(s.c().adminToken, poll, Map.of());
        assertThat(bad.status()).isEqualTo(502);
        assertThat(bad.raw()).contains("pull_failed|http_503");
        assertThat(flakyCalls.get()).as("1 lần gọi + 2 lần thử lại").isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT pull_fail_count FROM timeclock_devices WHERE id = ?", Integer.class, s.deviceId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT TIMESTAMPDIFF(SECOND, pull_last_at, pull_next_at) FROM timeclock_devices WHERE id = ?", Integer.class, s.deviceId())).isEqualTo(30);
        assertThat(device(s).path("consecutiveFailures").asInt()).isEqualTo(1);
        api.post(s.c().adminToken, poll, Map.of());
        assertThat(jdbc.queryForObject("SELECT TIMESTAMPDIFF(SECOND, pull_last_at, pull_next_at) FROM timeclock_devices WHERE id = ?", Integer.class, s.deviceId())).as("lỗi thứ hai: 60 s").isEqualTo(60);

        // lỗi không tạm thời (404) không thử lại
        flakyCalls.set(0);
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "pull", Map.of("url", base + "/nope", "maxRetries", 2))).expectOk();
        assertThat(api.post(s.c().adminToken, poll, Map.of()).raw()).contains("http_404");
        assertThat(flakyCalls.get()).isZero();

        // thành công thì về 0
        flakyFails.set(0);
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "pull", Map.of("url", base + "/flaky"))).expectOk();
        api.post(s.c().adminToken, poll, Map.of()).expectOk();
        assertThat(jdbc.queryForObject("SELECT pull_fail_count FROM timeclock_devices WHERE id = ?", Integer.class, s.deviceId())).isZero();
        assertThat(device(s).path("pull").path("maxRetries").asInt()).as("màn hình cũ không gửi maxRetries: giữ giá trị đã lưu").isEqualTo(2);
    }

    @Test
    @DisplayName("Hạn yêu cầu: timeoutSeconds ngắn hơn thời gian máy trả lời → lỗi timeout; giá trị ngoài 5–120 và maxRetries ngoài 0–3 bị từ chối")
    void requestTimeout() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/slow", "timeoutSeconds", 5, "intervalSeconds", 3600));
        String poll = "/api/v1/timeclock/devices/" + s.deviceId() + "/poll";
        long t0 = System.nanoTime();
        assertThat(api.post(s.c().adminToken, poll, Map.of()).raw()).contains("pull_failed|timeout");
        assertThat((System.nanoTime() - t0) / 1_000_000_000.0).as("bỏ chờ sau ~5 giây, không đợi 7 giây của máy").isLessThan(6.8);
        String put = "/api/v1/timeclock/devices/" + s.deviceId();
        assertThat(api.put(s.c().adminToken, put, Map.of("name", "A", "pull", Map.of("url", base + "/events", "timeoutSeconds", 2))).raw()).contains("pull_invalid|timeoutSeconds");
        assertThat(api.put(s.c().adminToken, put, Map.of("name", "A", "pull", Map.of("url", base + "/events", "timeoutSeconds", 121))).raw()).contains("pull_invalid|timeoutSeconds");
        assertThat(api.put(s.c().adminToken, put, Map.of("name", "A", "pull", Map.of("url", base + "/events", "maxRetries", 4))).raw()).contains("pull_invalid|maxRetries");
    }

    @Test
    @DisplayName("Thử kết nối máy gọi vào: không ghi lượt quẹt, xem trước mã đã che; dấu che của header khoá được thay bằng giá trị đã lưu (máy không bao giờ nhận dấu che); lỗi xác thực / địa chỉ chặn trả mã ngắn")
    void testConnectionForPull() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events", "headers", Map.of("X-Api-Key", "SECRET-KEY-1")));
        String url = "/api/v1/timeclock/devices/test-connection";
        int punchesBefore = jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId());
        seen.clear();

        // cấu hình đang soạn gửi lại dấu che cho header khoá: máy phải nhận khoá thật
        JsonNode ok = api.post(s.c().adminToken, url, Map.of("vendor", "HTTP_PULL", "deviceId", s.deviceId(), "mapping", MAPPING,
            "driverConfig", Map.of("url", base + "/events", "headers", Map.of("X-Api-Key", "********"), "lockedHeaders", List.of("X-Api-Key")))).expectOk().body();
        assertThat(ok.path("ok").asBoolean()).as(ok.toString()).isTrue();
        assertThat(ok.path("total").asInt()).isEqualTo(2);
        assertThat(ok.path("rows").get(0).path("code").asString()).as("mã nhân viên đã che").startsWith("**");
        assertThat(seen).isNotEmpty();
        assertThat(seen.get(seen.size() - 1)).endsWith("| SECRET-KEY-1");
        assertThat(seen.toString()).doesNotContain("********");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId()))
            .as("thử không ghi lượt quẹt").isEqualTo(punchesBefore);

        // dấu che nhưng không có giá trị đã lưu để giữ (máy chưa lưu, dòng mới) → 400, không gửi gì ra máy
        seen.clear();
        assertThat(api.post(s.c().adminToken, url, Map.of("vendor", "HTTP_PULL", "mapping", MAPPING,
            "driverConfig", Map.of("url", base + "/events", "headers", Map.of("X-New", "********")))).status()).isEqualTo(400);
        assertThat(seen).isEmpty();

        // địa chỉ bị chặn / thiếu cách đọc / không có quyền
        JsonNode meta = api.post(s.c().adminToken, url, Map.of("vendor", "HTTP_PULL", "mapping", MAPPING,
            "driverConfig", Map.of("url", "http://169.254.169.254/latest"))).expectOk().body();
        assertThat(meta.path("ok").asBoolean()).isFalse();
        assertThat(api.post(s.c().adminToken, url, Map.of("vendor", "HTTP_PULL", "driverConfig", Map.of("url", base + "/events"))).status()).isEqualTo(400);
        assertThat(api.post(s.c().tokenOf(s.emp()), url, Map.of("vendor", "HTTP_PULL", "mapping", MAPPING,
            "driverConfig", Map.of("url", base + "/events"))).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Khoá header: màn hình không nhận lại giá trị khoá; lưu với dấu che giữ giá trị cũ và máy vẫn nhận đúng khoá; mở khoá trên màn hình thì hiện lại")
    void lockedHeadersProtectedOnScreen() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events", "headers", Map.of("X-Api-Key", "SECRET-KEY-1", "Accept", "application/json")));
        JsonNode pull = device(s).path("pull");
        assertThat(pull.path("headers").path("X-Api-Key").asString()).isEqualTo("********");
        assertThat(pull.path("headers").path("Accept").asString()).isEqualTo("application/json");
        assertThat(pull.path("lockedHeaders").toString()).isEqualTo("[\"X-Api-Key\"]");

        // màn hình gửi lại nguyên bản nhận được (kèm đổi chu kỳ): giá trị khoá giữ nguyên, máy vẫn nhận đúng khoá
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "pull",
            Map.of("url", base + "/events", "headers", Map.of("X-Api-Key", "********", "Accept", "application/json"),
                "lockedHeaders", List.of("X-Api-Key"), "intervalSeconds", 600))).expectOk();
        assertThat(poll(s).path("applied").asInt()).isEqualTo(2);
        assertThat(seen.get(seen.size() - 1)).endsWith("| SECRET-KEY-1");
        assertThat(device(s).path("pull").path("intervalSeconds").asInt()).isEqualTo(600);

        // mở khoá trên màn hình (giá trị rỗng + dấu che = giữ giá trị, danh sách khoá rỗng): lần xem sau hiện giá trị thật
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy kéo", "pull",
            Map.of("url", base + "/events", "headers", Map.of("X-Api-Key", "********", "Accept", "application/json"), "lockedHeaders", List.of()))).expectOk();
        assertThat(device(s).path("pull").path("headers").path("X-Api-Key").asString()).isEqualTo("SECRET-KEY-1");
    }

    @Test
    @DisplayName("Người chỉ được xem (không có quyền quản lý) không thấy cách gọi vào máy (header có thể chứa khoá API)")
    void viewOnlyDoesNotSeePullConfig() throws Exception {
        String base = start();
        var s = setup(Map.of("url", base + "/events", "headers", Map.of("X-Api-Key", "SECRET-KEY-1")));
        String roleName = "Xem máy " + System.nanoTime();
        s.c().createRole(roleName, List.of("TIMECLOCK_VIEW"));
        var viewer = s.c().emp(3);
        s.c().setRole(viewer, roleName);
        String token = s.c().tokenOf(viewer);
        JsonNode mine = api.get(token, "/api/v1/timeclock/devices").expectOk().body();
        assertThat(mine).isNotEmpty();
        assertThat(mine.toString()).doesNotContain("SECRET-KEY-1");
        assertThat(mine.get(0).path("pull").isNull()).isTrue();
        assertThat(mine.get(0).path("pullHasSecret").asBoolean()).isFalse();
        String manager = api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body().toString();
        assertThat(manager).as("người quản lý thấy cấu hình nhưng giá trị khoá chỉ là dấu che").doesNotContain("SECRET-KEY-1").contains("\"X-Api-Key\":\"********\"").contains("\"lockedHeaders\":[\"X-Api-Key\"]");
        assertThat(api.post(token, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Biến {…} không được nằm ở phần tên máy / cổng của địa chỉ (nội dung phản hồi hay mật khẩu không được quyết định đích kết nối)")
    void placeholderNotAllowedInHost() {
        var c = fixture.standardCompany();
        String url = "/api/v1/timeclock/devices";
        for (String bad : new String[]{"http://{token}/x", "http://{password}.evil.test/x", "http://10.0.0.5:{page}/x", "http://u:{password}@10.0.0.5/x",
                "http://10.0.0.{page}/x", "http://{host}"}) {
            assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
                "pull", Map.of("url", bad))).raw()).as(bad).contains("pull_invalid|url");
        }
        assertThat(api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "A", "mapping", MAPPING,
            "pull", Map.of("url", "http://10.0.0.5/x", "loginUrl", "http://{token}/login", "tokenPath", "t"))).raw()).contains("pull_invalid|loginUrl");
        // đường dẫn và tham số thì được
        api.post(c.adminToken, url, Map.of("vendor", "HTTP_PULL", "name", "OK", "mapping", MAPPING,
            "pull", Map.of("url", "http://10.0.0.5/x/{page}?from={from}&k={password}"))).expectOk();
    }
}
