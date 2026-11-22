package com.bosskin.it.timeclock;

import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.connector.drivers.zk.FakeZkServer;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.LocalDate;
import java.util.Map;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockPunchService;
import com.bosskin.service.timeclock.TimeclockSyncLogService;
import com.bosskin.service.connector.ConnectorRuntime;

import static org.assertj.core.api.Assertions.assertThat;

/** Máy ZKTeco TCP 4370 đi qua API → ConnectorRuntime → TimeclockPunchService; máy giả là server TCP ở loopback. */
class TimeclockZkConnectorTest extends IntegrationTest {

    // ngày thật (múi giờ VN): driver gọi máy lọc theo cửa sổ tính từ giờ hệ thống thật, ngày cứng sẽ trôi ra ngoài cửa sổ
    private static final LocalDate MON = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
    @Autowired TimeclockDeviceRepository deviceRepo;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired com.bosskin.repository.timeclock.TimeclockSyncLogRepository logRepo;
    @Autowired com.bosskin.service.timeclock.TimeclockSyncLogService logService;

    private FakeZkServer zk;

    @AfterEach
    void stop() {
        if (zk != null) zk.close();
    }

    private record Setup(Fixture.TestCompany c, long deviceId, Fixture.Emp emp) {}

    private Setup setup(Map<String, Object> secrets) throws Exception {
        zk = new FakeZkServer();
        zk.records.add(new FakeZkServer.Rec("1001", MON.atTime(7, 58, 3)));
        zk.records.add(new FakeZkServer.Rec("1001", MON.atTime(17, 5, 0)));
        var c = fixture.standardCompany();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(17, 10));
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "ZK_TCP", "name", "Máy ZK", "acceptFrom", "2026-01-01",
            "driverConfig", Map.of("host", "127.0.0.1", "port", zk.port(), "timeoutSeconds", 5), "secrets", secrets)).expectOk().id();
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
    @DisplayName("Tạo máy ZK_TCP: cấu hình sai bị từ chối; mật khẩu kết nối mã hoá, không bao giờ trả ra, chỉ báo đã đặt")
    void createAndSecrets() throws Exception {
        var s = setup(Map.of("commKey", "123456"));
        zk.password = 123456L;
        JsonNode d = device(s);
        assertThat(d.path("vendor").asString()).isEqualTo("ZK_TCP");
        assertThat(d.path("secretsSet").toString()).isEqualTo("[\"commKey\"]");
        assertThat(d.toString()).doesNotContain("123456\"");
        assertThat(d.path("driverConfig").path("host").asString()).isEqualTo("127.0.0.1");
        TimeclockDevice stored = deviceRepo.findById(s.deviceId()).orElseThrow();
        assertThat(stored.getSecretsJson()).isNotBlank().doesNotContain("123456");
        assertThat(stored.getDriverJson()).doesNotContain("123456");

        String url = "/api/v1/timeclock/devices";
        String t = s.c().adminToken;
        assertThat(api.post(t, url, Map.of("vendor", "ZK_TCP", "name", "A")).raw()).contains("config_invalid|missing");
        assertThat(api.post(t, url, Map.of("vendor", "ZK_TCP", "name", "A", "driverConfig", Map.of("host", "a b"))).raw()).contains("config_invalid|host");
        assertThat(api.post(t, url, Map.of("vendor", "ZK_TCP", "name", "A", "driverConfig", Map.of("host", "h"), "secrets", Map.of("commKey", "12ab"))).raw()).contains("config_invalid|commKey");
        assertThat(api.post(t, url, Map.of("vendor", "ZK_TCP", "name", "A", "driverConfig", Map.of("host", "h"), "secrets", Map.of("password", "x"))).raw()).contains("config_invalid|secret_key");
        assertThat(api.post(t, url, Map.of("vendor", "NOPE", "name", "A")).raw()).contains("vendor_invalid");
    }

    @Test
    @DisplayName("Gọi vào máy ZK: đúng mật khẩu thì ghi công qua pipeline chung; gọi lại không tạo trùng; trạng thái ONLINE")
    void pollApplies() throws Exception {
        var s = setup(Map.of("commKey", "123456"));
        zk.password = 123456L;
        JsonNode r = poll(s);
        assertThat(r.path("applied").asInt()).isEqualTo(2);
        var rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCheckOut()).isNotNull();
        // lượt gọi lần hai chỉ đọc từ mốc đã nhích tới giờ thật (cộng phần gối) → trả mốc về NULL để đọc lại cả cửa sổ và thử chống trùng
        TimeclockDevice dv = deviceRepo.findById(s.deviceId()).orElseThrow();
        dv.setPullCursor(null);
        deviceRepo.save(dv);
        assertThat(poll(s).path("existing").asInt()).isEqualTo(2);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
        JsonNode d = device(s);
        assertThat(d.path("status").asString()).isEqualTo("ONLINE");
        assertThat(d.path("lastSyncOkAt").isNull()).isFalse();
        assertThat(d.path("pullLastError").isNull()).isTrue();
        assertThat(zk.destructive.get()).isZero();
    }

    @Test
    @DisplayName("Sai mật khẩu / máy tắt: 502 kèm mã, trạng thái ERROR, mốc không đổi; sửa không gửi mật khẩu thì giữ mật khẩu cũ; gửi rỗng thì xoá")
    void failuresAndSecretKeep() throws Exception {
        var s = setup(Map.of("commKey", "654321"));
        zk.password = 123456L;
        var res = api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of());
        assertThat(res.status()).isEqualTo(502);
        assertThat(res.raw()).contains("pull_failed|auth");
        JsonNode d = device(s);
        assertThat(d.path("status").asString()).isEqualTo("ERROR");
        assertThat(d.path("lastErrorAt").isNull()).isFalse();
        assertThat(deviceRepo.findById(s.deviceId()).orElseThrow().getPullCursor()).isNull();

        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy ZK", "secrets", Map.of("commKey", "123456"))).expectOk();
        assertThat(poll(s).path("applied").asInt()).isEqualTo(2);
        int v = device(s).path("configVersion").asInt();
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Đổi tên")).expectOk();
        assertThat(device(s).path("secretsSet").size()).isEqualTo(1);
        assertThat(device(s).path("configVersion").asInt()).isEqualTo(v);
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Đổi tên", "secrets", Map.of("commKey", ""))).expectOk();
        assertThat(device(s).path("secretsSet").size()).isZero();

        zk.close();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|");
        assertThat(device(s).path("status").asString()).isEqualTo("ERROR");
    }

    @Test
    @DisplayName("Thử kết nối: không ghi gì, mã nhân viên che, dùng mật khẩu đã lưu của máy; lỗi trả mã; địa chỉ nguy hiểm bị chặn; thiếu quyền → 403")
    void testConnection() throws Exception {
        var s = setup(Map.of("commKey", "123456"));
        zk.password = 123456L;
        String url = "/api/v1/timeclock/devices/test-connection";
        Map<String, Object> cfg = Map.of("host", "127.0.0.1", "port", zk.port(), "timeoutSeconds", 5);
        JsonNode ok = api.post(s.c().adminToken, url, Map.of("vendor", "ZK_TCP", "deviceId", s.deviceId(), "driverConfig", cfg)).expectOk().body();
        assertThat(ok.path("ok").asBoolean()).isTrue();
        assertThat(ok.path("total").asInt()).isEqualTo(2);
        assertThat(ok.path("rows").get(0).path("code").asString()).isEqualTo("**01");
        assertThat(ok.toString()).doesNotContain("1001").doesNotContain("123456");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();

        JsonNode bad = api.post(s.c().adminToken, url, Map.of("vendor", "ZK_TCP", "driverConfig", cfg, "secrets", Map.of("commKey", "1"))).expectOk().body();
        assertThat(bad.path("ok").asBoolean()).isFalse();
        assertThat(bad.path("error").asString()).isEqualTo("auth");
        JsonNode none = api.post(s.c().adminToken, url, Map.of("vendor", "ZK_TCP", "driverConfig", cfg)).expectOk().body();
        assertThat(none.path("error").asString()).isEqualTo("auth");

        JsonNode meta = api.post(s.c().adminToken, url, Map.of("vendor", "ZK_TCP", "driverConfig", Map.of("host", "169.254.169.254"))).expectOk().body();
        assertThat(meta.path("error").asString()).isEqualTo("blocked_address");
        assertThat(api.post(s.c().adminToken, url, Map.of("vendor", "HTTP_PULL", "driverConfig", cfg)).raw()).as("HTTP_PULL cần cấu hình gọi vào, không dùng host / port").contains("pull_invalid");
        assertThat(api.post(s.c().tokenOf(s.emp()), url, Map.of("vendor", "ZK_TCP", "driverConfig", cfg)).status()).isEqualTo(403);
    }

    private JsonNode logs(Setup s) {
        return api.get(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/logs?size=50").expectOk().body().path("content");
    }

    @Test
    @DisplayName("Nhật ký đồng bộ: ghi cả lần thành công (kèm số lượt, người bấm) và lần lỗi (mã lỗi); không chứa bí mật / mã nhân viên; người ngoài công ty không xem được; dọn dòng quá hạn")
    void syncLog() throws Exception {
        var s = setup(Map.of("commKey", "123456"));
        zk.password = 123456L;
        // sai mật khẩu → dòng lỗi
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy ZK", "secrets", Map.of("commKey", "654321"))).expectOk();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).status()).isEqualTo(502);
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy ZK", "secrets", Map.of("commKey", "123456"))).expectOk();
        poll(s);
        JsonNode rows = logs(s);
        assertThat(rows.size()).isEqualTo(2);
        JsonNode ok = rows.get(0), bad = rows.get(1);
        assertThat(ok.path("ok").asBoolean()).isTrue();
        assertThat(ok.path("kind").asString()).isEqualTo("POLL");
        assertThat(ok.path("runBy").asString()).isEqualTo("MANUAL");
        assertThat(ok.path("userId").isNull()).isFalse();
        assertThat(ok.path("received").asInt()).isEqualTo(2);
        assertThat(ok.path("applied").asInt()).isEqualTo(2);
        assertThat(ok.path("durationMs").asInt()).isGreaterThanOrEqualTo(0);
        assertThat(bad.path("ok").asBoolean()).isFalse();
        assertThat(bad.path("errorCode").asString()).isEqualTo("auth");
        assertThat(rows.toString()).doesNotContain("123456").doesNotContain("654321").doesNotContain("1001");

        // người khác công ty: 404; nhân viên không có quyền xem máy: 403
        var other = fixture.standardCompany();
        assertThat(api.get(other.adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/logs").status()).isEqualTo(404);
        assertThat(api.get(s.c().tokenOf(s.emp()), "/api/v1/timeclock/devices/" + s.deviceId() + "/logs").status()).isEqualTo(403);

        // dọn: dòng cũ hơn thời hạn giữ bị xoá, dòng mới còn
        var old = com.bosskin.entity.timeclock.TimeclockSyncLog.builder().companyId(deviceRepo.findById(s.deviceId()).orElseThrow().getCompany().getId())
            .deviceId(s.deviceId()).at(com.bosskin.service.timeclock.TimeclockPullService.sysNow().minusDays(400)).kind("POLL").runBy("AUTO").ok(true).build();
        logRepo.save(old);
        assertThat(logs(s).size()).isEqualTo(3);
        assertThat(logService.purgeOld()).isGreaterThanOrEqualTo(1);
        assertThat(logs(s).size()).isEqualTo(2);
    }
}
