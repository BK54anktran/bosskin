package com.bosskin.it.timeclock;

import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.connector.StreamManager;
import com.bosskin.support.FakeWsServer;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.LocalDate;
import java.util.Map;
import java.util.function.BooleanSupplier;
import com.bosskin.service.timeclock.TimeclockPullService;

import static org.assertj.core.api.Assertions.assertThat;

/** Máy WebSocket: server mở kết nối tới máy giả, nhận tin → ghép công; mất kết nối thì tự nối lại; giữ chỗ nghe trong CSDL. */
class TimeclockWsConnectorTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final Map<String, Object> MAPPING = Map.of("format", "JSON", "codeField", "who", "timeField", "at", "timeFormat", "ISO");

    @Autowired TimeclockDeviceRepository deviceRepo;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired StreamManager streams;

    private FakeWsServer ws;

    @AfterEach
    void stop() {
        if (ws != null) ws.close();
    }

    private record Setup(Fixture.TestCompany c, long deviceId, Fixture.Emp emp) {}

    private Setup setup(Map<String, Object> extra) throws Exception {
        ws = new FakeWsServer();
        var c = fixture.standardCompany();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(17, 10));
        Map<String, Object> body = new java.util.HashMap<>(Map.of("vendor", "WEBSOCKET", "name", "Máy WS", "acceptFrom", "2026-01-01",
            "mapping", MAPPING, "driverConfig", Map.of("url", ws.url())));
        Map<String, Object> cfg = new java.util.HashMap<>(Map.of("url", ws.url(), "pingSeconds", 10));
        for (String k : new String[]{"authType", "subscribeMessage"}) if (extra.containsKey(k)) cfg.put(k, extra.get(k));
        body.put("driverConfig", cfg);
        if (extra.containsKey("secrets")) body.put("secrets", extra.get("secrets"));
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", body).expectOk().id();
        return new Setup(c, id, e);
    }

    private static void await(BooleanSupplier cond, String what) throws Exception {
        for (int i = 0; i < 100; i++) {
            if (cond.getAsBoolean()) return;
            Thread.sleep(100);
        }
        throw new AssertionError("hết thời gian chờ: " + what);
    }

    private JsonNode device(Setup s) {
        for (JsonNode d : api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body()) {
            if (d.get("id").asLong() == s.deviceId()) return d;
        }
        throw new AssertionError("không thấy máy");
    }

    private static String msg(String code, String at) {
        return "{\"who\":\"" + code + "\",\"at\":\"" + at + "\"}";
    }

    @Test
    @DisplayName("Nhận tin qua WebSocket → ghi công qua pipeline chung; gửi lại không trùng; tin hỏng không làm sập; token vào header + tin đăng ký, không lộ ra API")
    void receivesAndIngests() throws Exception {
        var s = setup(Map.of("secrets", Map.of("token", "T0K"), "authType", "BEARER", "subscribeMessage", "SUB {token}"));
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "WEBSOCKET", "name", "B", "mapping", MAPPING,
            "driverConfig", Map.of("url", ws.url()), "secrets", Map.of("password", "p"))).raw()).contains("secret_key");
        streams.reconcile();
        await(() -> ws.clientCount() == 1, "kết nối");
        assertThat(ws.authHeaders).containsExactly("Bearer T0K");
        await(() -> ws.received.contains("SUB T0K"), "tin đăng ký");

        ws.send(msg("1001", "2026-11-02T07:58:03+07:00"));
        ws.send("{hỏng");
        ws.send("{\"heartbeat\":1}");
        ws.send(msg("1001", "2026-11-02T17:05:00+07:00"));
        await(() -> attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).stream().anyMatch(a -> a.getCheckOut() != null), "công đã ghi");
        ws.send(msg("1001", "2026-11-02T17:05:00+07:00"));
        Thread.sleep(500);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);

        JsonNode d = device(s);
        assertThat(d.path("status").asString()).isEqualTo("ONLINE");
        assertThat(d.path("lastEventAt").isNull()).isFalse();
        assertThat(d.toString()).doesNotContain("T0K");
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getSecretsJson()).doesNotContain("T0K");
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getStreamOwner()).isNotNull();
    }

    @Test
    @DisplayName("Mất kết nối đột ngột → tự nối lại và nhận tiếp; sau khi nối lại hết lỗi")
    void reconnects() throws Exception {
        var s = setup(Map.of());
        streams.reconcile();
        await(() -> ws.clientCount() == 1, "kết nối");
        ws.dropAll();
        await(() -> ws.connections.get() >= 2 && ws.clientCount() == 1, "nối lại");
        ws.send(msg("1001", "2026-11-02T07:58:03+07:00"));
        await(() -> !attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).isEmpty(), "công sau khi nối lại");
        assertThat(device(s).path("pullLastError").isNull()).isTrue();
    }

    @Test
    @DisplayName("Máy từ chối (401): trạng thái ERROR kèm mã http_401, không có bằng chứng sống thì không bao giờ ONLINE")
    void handshakeRejected() throws Exception {
        var s = setup(Map.of());
        ws.rejectWith = 401;
        streams.reconcile();
        await(() -> "http_401".equals(device(s).path("pullLastError").asString(null)), "lỗi 401");
        assertThat(device(s).path("status").asString()).isEqualTo("ERROR");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();
    }

    @Test
    @DisplayName("Giữ chỗ nghe: instance khác đang giữ thì không mở; chỗ hết hạn thì tiếp quản; tắt máy → đóng kết nối và nhả chỗ; đổi cấu hình → mở lại")
    void leaseAndLifecycle() throws Exception {
        var s = setup(Map.of());
        var now = com.bosskin.service.timeclock.TimeclockPullService.sysNow();
        assertThat(deviceRepo.claimStream(s.deviceId(), "other-node", now, now.plusSeconds(60))).isEqualTo(1);
        streams.reconcile();
        Thread.sleep(500);
        assertThat(ws.connections.get()).isZero();
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getStreamOwner()).isEqualTo("other-node");

        assertThat(deviceRepo.claimStream(s.deviceId(), "other-node", now, now.minusSeconds(5))).isEqualTo(1);   // chỗ đã hết hạn
        streams.reconcile();
        await(() -> ws.clientCount() == 1, "tiếp quản");

        int before = ws.connections.get();
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy WS",
            "driverConfig", Map.of("url", ws.url(), "pingSeconds", 20))).expectOk();
        streams.reconcile();
        await(() -> ws.connections.get() > before, "mở lại sau đổi cấu hình");

        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy WS", "active", false)).expectOk();
        streams.reconcile();
        await(() -> deviceRepo.findById(s.deviceId()).orElseThrow().getStreamOwner() == null, "nhả chỗ");
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getStreamOwner()).isNull();
        assertThat(device(s).path("status").asString()).isEqualTo("DISABLED");
    }

    @Test
    @DisplayName("Thử kết nối WebSocket: không ghi công; máy từ chối trả mã lỗi; địa chỉ nguy hiểm bị chặn; thiếu cách đọc → config")
    void testConnection() throws Exception {
        var s = setup(Map.of());
        String url = "/api/v1/timeclock/devices/test-connection";
        Map<String, Object> cfg = Map.of("url", ws.url());
        new Thread(() -> {
            try {
                Thread.sleep(1500);
                ws.send(msg("1001", "2026-11-02T07:58:03+07:00"));
            } catch (InterruptedException ignored) {
                // thôi
            }
        }).start();
        JsonNode ok = api.post(s.c().adminToken, url, Map.of("vendor", "WEBSOCKET", "driverConfig", cfg, "mapping", MAPPING)).expectOk().body();
        assertThat(ok.path("ok").asBoolean()).isTrue();
        assertThat(ok.path("rows").get(0).path("code").asString()).isEqualTo("**01");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();

        ws.rejectWith = 401;
        JsonNode rej = api.post(s.c().adminToken, url, Map.of("vendor", "WEBSOCKET", "driverConfig", cfg, "mapping", MAPPING)).expectOk().body();
        assertThat(rej.path("ok").asBoolean()).isFalse();
        assertThat(rej.path("error").asString()).isEqualTo("http_401");
        JsonNode meta = api.post(s.c().adminToken, url, Map.of("vendor", "WEBSOCKET", "driverConfig", Map.of("url", "ws://169.254.169.254/x"), "mapping", MAPPING)).expectOk().body();
        assertThat(meta.path("error").asString()).isEqualTo("blocked_address");
        assertThat(api.post(s.c().adminToken, url, Map.of("vendor", "WEBSOCKET", "driverConfig", cfg)).expectOk().body().path("error").asString()).isEqualTo("config");
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "WEBSOCKET", "name", "X", "driverConfig", Map.of("url", "http://a/b"), "mapping", MAPPING)).raw()).contains("config_invalid|url");
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "WEBSOCKET", "name", "X", "driverConfig", Map.of("url", ws.url()))).raw()).contains("mapping_invalid");
    }

    @Test
    @DisplayName("Bí mật đã lưu không đi theo địa chỉ mới: thử kết nối / sửa máy sang địa chỉ khác mà không gửi lại token bị từ chối; cùng địa chỉ thì dùng lại được")
    void savedSecretDoesNotFollowNewTarget() throws Exception {
        var s = setup(Map.of("secrets", Map.of("token", "T0K"), "authType", "BEARER"));
        try (FakeWsServer other = new FakeWsServer()) {
            String url = "/api/v1/timeclock/devices/test-connection";
            // cùng địa chỉ: dùng lại token đã lưu → kết nối được
            JsonNode same = api.post(s.c().adminToken, url, Map.of("vendor", "WEBSOCKET", "deviceId", s.deviceId(), "mapping", MAPPING,
                "driverConfig", Map.of("url", ws.url(), "authType", "BEARER"))).expectOk().body();
            assertThat(same.path("ok").asBoolean()).isTrue();
            assertThat(ws.authHeaders).contains("Bearer T0K");
            // địa chỉ khác: token cũ không đi theo → cần nhập lại, và máy kia không nhận được token
            assertThat(api.post(s.c().adminToken, url, Map.of("vendor", "WEBSOCKET", "deviceId", s.deviceId(), "mapping", MAPPING,
                "driverConfig", Map.of("url", other.url(), "authType", "BEARER"))).raw()).contains("config_invalid|token");
            assertThat(other.authHeaders).isEmpty();
            assertThat(other.connections.get()).isZero();
            // sửa máy sang địa chỉ khác không gửi token → từ chối, cấu hình cũ giữ nguyên
            String before = deviceRepo.findById(s.deviceId()).orElseThrow().getDriverJson();
            assertThat(api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy WS",
                "driverConfig", Map.of("url", other.url(), "authType", "BEARER"))).raw()).contains("config_invalid|token");
            assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getDriverJson()).isEqualTo(before);
            // gửi lại token thì được
            api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy WS",
                "driverConfig", Map.of("url", other.url(), "authType", "BEARER"), "secrets", Map.of("token", "MỚI"))).expectOk();
            assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getConfigUpdatedBy()).isNotNull();
        }
    }

    @Test
    @DisplayName("Nhật ký đồng bộ streaming: ghi lúc mở phiên, nối được, đổi mã lỗi, đóng phiên — không ghi lặp mỗi lần thử nối lại, không ghi từng tin")
    void streamLog() throws Exception {
        var s = setup(Map.of());
        String logsUrl = "/api/v1/timeclock/devices/" + s.deviceId() + "/logs?size=50";
        streams.reconcile();
        await(() -> ws.clientCount() == 1, "kết nối");
        ws.send(msg("1001", "2026-11-02T07:58:03+07:00"));
        ws.send(msg("1001", "2026-11-02T17:05:00+07:00"));
        await(() -> attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).stream().anyMatch(a -> a.getCheckOut() != null), "công đã ghi");
        JsonNode rows = api.get(s.c().adminToken, logsUrl).expectOk().body().path("content");
        java.util.List<String> notes = new java.util.ArrayList<>();
        rows.forEach(r -> notes.add(r.path("note").asString("")));
        assertThat(notes).contains("SESSION_OPENED", "CONNECTED");
        assertThat(rows.size()).isEqualTo(2);   // không có dòng cho từng tin

        ws.rejectWith = 401;
        ws.dropAll();
        await(() -> "http_401".equals(device(s).path("pullLastError").asString(null)), "lỗi 401");
        Thread.sleep(6000);   // vài lần thử nối lại cùng lỗi
        long errs = 0;
        for (JsonNode r : api.get(s.c().adminToken, logsUrl).expectOk().body().path("content")) {
            if ("http_401".equals(r.path("errorCode").asString(null))) errs++;
        }
        assertThat(errs).isEqualTo(1);

        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy WS", "active", false)).expectOk();
        streams.reconcile();
        await(() -> {
            for (JsonNode r : api.get(s.c().adminToken, logsUrl).expectOk().body().path("content")) {
                if ("SESSION_CLOSED".equals(r.path("note").asString(null))) return true;
            }
            return false;
        }, "dòng đóng phiên");
    }
}
