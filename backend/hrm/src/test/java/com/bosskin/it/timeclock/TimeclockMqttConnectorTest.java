package com.bosskin.it.timeclock;

import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.connector.StreamManager;
import com.bosskin.support.EmbeddedMqttBroker;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

/** Máy MQTT: broker nhúng ở loopback; tin QoS 1 → ghép công; phiên bền giữ tin khi server tạm tắt; broker khởi động lại thì tự nối lại. */
class TimeclockMqttConnectorTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final Map<String, Object> MAPPING = Map.of("format", "JSON", "codeField", "who", "timeField", "at", "timeFormat", "ISO");
    private static final String TOPIC = "att/events";

    @Autowired TimeclockDeviceRepository deviceRepo;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired StreamManager streams;

    private EmbeddedMqttBroker broker;

    @AfterEach
    void stop() {
        if (broker != null) broker.close();
    }

    private record Setup(Fixture.TestCompany c, long deviceId, Fixture.Emp emp) {}

    private Setup setup(String brokerUser, String brokerPw, Map<String, Object> secrets, String cfgUser) throws Exception {
        broker = new EmbeddedMqttBroker(brokerUser, brokerPw);
        var c = fixture.standardCompany();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(17, 10));
        Map<String, Object> cfg = new HashMap<>(Map.of("brokerUrl", broker.url(), "topic", TOPIC, "qos", 1, "keepAliveSeconds", 10));
        if (cfgUser != null) cfg.put("username", cfgUser);
        Map<String, Object> body = new HashMap<>(Map.of("vendor", "MQTT", "name", "Máy MQTT", "acceptFrom", "2026-01-01", "mapping", MAPPING, "driverConfig", cfg));
        if (secrets != null) body.put("secrets", secrets);
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", body).expectOk().id();
        return new Setup(c, id, e);
    }

    private static void await(BooleanSupplier cond, String what) throws Exception {
        for (int i = 0; i < 150; i++) {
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

    private boolean hasCheckOut(Setup s) {
        return attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).stream().anyMatch(a -> a.getCheckOut() != null);
    }

    @Test
    @DisplayName("Nhận tin qua MQTT (có tài khoản broker) → ghi công; gửi lại không trùng; tin hỏng không làm sập; mật khẩu không lộ")
    void receivesAndIngests() throws Exception {
        var s = setup("bosskin", "s3cret", Map.of("password", "s3cret"), "bosskin");
        streams.reconcile();
        await(() -> "ONLINE".equals(device(s).path("status").asString()), "kết nối broker");
        broker.publish(TOPIC, msg("1001", "2026-11-02T07:58:03+07:00"));
        broker.publish(TOPIC, "{hỏng");
        broker.publish(TOPIC, msg("1001", "2026-11-02T17:05:00+07:00"));
        await(() -> hasCheckOut(s), "công đã ghi");
        broker.publish(TOPIC, msg("1001", "2026-11-02T17:05:00+07:00"));
        Thread.sleep(700);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
        JsonNode d = device(s);
        assertThat(d.path("lastEventAt").isNull()).isFalse();
        assertThat(d.toString()).doesNotContain("s3cret");
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getSecretsJson()).doesNotContain("s3cret");
    }

    @Test
    @DisplayName("Sai mật khẩu broker → ERROR mã auth, không bao giờ ONLINE")
    void wrongPassword() throws Exception {
        var s = setup("bosskin", "s3cret", Map.of("password", "sai"), "bosskin");
        streams.reconcile();
        await(() -> "auth".equals(device(s).path("pullLastError").asString(null)), "lỗi auth");
        assertThat(device(s).path("status").asString()).isEqualTo("ERROR");
    }

    @Test
    @DisplayName("Server tạm tắt kết nối (tắt máy) thì broker giữ tin QoS 1 của phiên bền; bật lại nhận đủ. Broker khởi động lại → tự nối lại")
    void durableSessionAndBrokerRestart() throws Exception {
        var s = setup(null, null, null, null);
        streams.reconcile();
        await(() -> "ONLINE".equals(device(s).path("status").asString()), "kết nối broker");
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy MQTT", "active", false)).expectOk();
        streams.reconcile();
        broker.publish(TOPIC, msg("1001", "2026-11-02T07:58:03+07:00"));   // lúc server không nghe
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy MQTT", "active", true)).expectOk();
        streams.reconcile();
        await(() -> !attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).isEmpty(), "tin giữ hộ được giao");

        broker.stop();
        await(() -> "ERROR".equals(device(s).path("status").asString()), "báo lỗi khi broker tắt");
        broker.start();
        await(() -> "ONLINE".equals(device(s).path("status").asString()), "nối lại sau khi broker bật");
    }

    @Test
    @DisplayName("Thử kết nối MQTT: ok; sai mật khẩu → auth; địa chỉ nguy hiểm bị chặn; cấu hình sai bị từ chối")
    void testConnection() throws Exception {
        var s = setup("bosskin", "s3cret", Map.of("password", "s3cret"), "bosskin");
        String url = "/api/v1/timeclock/devices/test-connection";
        Map<String, Object> cfg = Map.of("brokerUrl", broker.url(), "topic", TOPIC, "username", "bosskin");
        JsonNode ok = api.post(s.c().adminToken, url, Map.of("vendor", "MQTT", "deviceId", s.deviceId(), "driverConfig", cfg, "mapping", MAPPING)).expectOk().body();
        assertThat(ok.path("ok").asBoolean()).isTrue();
        assertThat(ok.path("note").asString()).isEqualTo("no_messages");
        JsonNode bad = api.post(s.c().adminToken, url, Map.of("vendor", "MQTT", "driverConfig", cfg, "mapping", MAPPING, "secrets", Map.of("password", "x"))).expectOk().body();
        assertThat(bad.path("error").asString()).isEqualTo("auth");
        JsonNode meta = api.post(s.c().adminToken, url, Map.of("vendor", "MQTT", "mapping", MAPPING,
            "driverConfig", Map.of("brokerUrl", "tcp://169.254.169.254:1883", "topic", "a"))).expectOk().body();
        assertThat(meta.path("error").asString()).isEqualTo("blocked_address");
        String create = "/api/v1/timeclock/devices";
        assertThat(api.post(s.c().adminToken, create, Map.of("vendor", "MQTT", "name", "X", "mapping", MAPPING, "driverConfig", Map.of("brokerUrl", "http://a", "topic", "t"))).raw()).contains("config_invalid|brokerUrl");
        assertThat(api.post(s.c().adminToken, create, Map.of("vendor", "MQTT", "name", "X", "mapping", MAPPING, "driverConfig", Map.of("brokerUrl", "tcp://a:1883", "topic", "$SYS/#"))).raw()).contains("config_invalid|topic");
        assertThat(api.post(s.c().adminToken, create, Map.of("vendor", "MQTT", "name", "X", "mapping", MAPPING, "driverConfig", Map.of("brokerUrl", "tcp://a:1883", "topic", "t", "qos", 2))).raw()).contains("config_invalid|qos");
    }
}
