package com.bosskin.it.attendance;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V92: kiểm tra IP mạng khi tự chấm công — chỉ gắn cờ, theo công ty / phòng ban, tính năng ATT_IP độc lập. */
class IpCheckTest extends IntegrationTest {

    @Autowired AttendanceRepository attendanceRepository;
    @Autowired JdbcTemplate jdbc;

    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);
    private static final String LOCAL = "127.0.0.1\n::1\n0:0:0:0:0:0:0:1";

    private Attendance punch(Fixture.TestCompany c, int empNo) {
        var e = c.emp(empNo);
        c.assign(e, "HC", DAY);
        clock.set(DAY.atTime(8, 0));
        assertThat(api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).status()).isEqualTo(201);
        return attendanceRepository.findByEmployeeIdAndDate(e.id(), DAY).get(0);
    }

    private void company(Fixture.TestCompany c, boolean enabled, String ips) {
        jdbc.update("UPDATE companies SET ip_check_enabled = ?, allowed_ips = ? WHERE id = ?", enabled, ips, c.id);
    }

    @Test
    @DisplayName("Công ty tắt kiểm tra IP: không ghi IP, không cờ")
    void disabledRecordsNothing() {
        var c = fixture.standardCompany();
        company(c, false, "10.9.9.0/24");
        Attendance a = punch(c, 6);
        assertThat(a.getCheckInIp()).isNull();
        assertThat(a.getCheckInIpResult()).isNull();
    }

    @Test
    @DisplayName("Bật: IP ngoài danh sách = MISMATCH nhưng vẫn chấm được; IP trong danh sách = MATCH; chưa khai báo = không cờ")
    void flagOnlyNeverBlocks() {
        var c = fixture.standardCompany();
        company(c, true, "10.9.9.0/24");
        Attendance out = punch(c, 6);
        assertThat(out.getCheckInIp()).isNotBlank();
        assertThat(out.getCheckInIpResult()).isEqualTo("MISMATCH");

        var c2 = fixture.standardCompany();
        company(c2, true, LOCAL);
        assertThat(punch(c2, 6).getCheckInIpResult()).isEqualTo("MATCH");

        var c3 = fixture.standardCompany();
        company(c3, true, null);
        Attendance none = punch(c3, 6);
        assertThat(none.getCheckInIp()).isNotBlank();
        assertThat(none.getCheckInIpResult()).isNull();
    }

    @Test
    @DisplayName("Danh sách của phòng ban ghi đè danh sách công ty")
    void departmentListOverridesCompany() {
        var c = fixture.standardCompany();
        company(c, true, "10.9.9.0/24");
        jdbc.update("UPDATE departments SET allowed_ips = ? WHERE id = ?", LOCAL, c.emp(6).departmentId());
        assertThat(punch(c, 6).getCheckInIpResult()).isEqualTo("MATCH");
    }

    @Test
    @DisplayName("Tính năng ATT_IP bị system admin tắt: không ghi IP dù công tắc công ty bật; /attendances/my-ip bị chặn")
    void featureOffDisablesCheck() {
        var c = fixture.standardCompany();
        company(c, true, "10.9.9.0/24");
        jdbc.update("UPDATE companies SET disabled_features = 'ATT_IP' WHERE id = ?", c.id);
        assertThat(punch(c, 6).getCheckInIp()).isNull();
        assertThat(api.get(c.adminToken, "/api/v1/attendances/my-ip").status()).isEqualTo(403);
    }

    @Test
    @DisplayName("my-ip trả IP máy gọi cho quản trị; nhân viên thường 403")
    void myIpPermission() {
        var c = fixture.standardCompany();
        assertThat(api.get(c.adminToken, "/api/v1/attendances/my-ip").expectOk().raw()).contains("\"ip\"");
        assertThat(api.get(c.tokenOf(c.emp(6)), "/api/v1/attendances/my-ip").status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Cài đặt công ty trả trường ipCheckEnabled / allowedIps")
    void settingsExposeIpFields() {
        var c = fixture.newCompany();
        var cur = api.get(c.adminToken, "/api/v1/company-settings").expectOk();
        assertThat(cur.raw()).contains("ipCheckEnabled").contains("allowedIps");
    }

    @Test
    @DisplayName("Danh sách IP riêng của nhân viên ghi đè phòng ban và công ty; sai định dạng bị từ chối; chuỗi rỗng = xoá")
    void employeeListOverrides() {
        var c = fixture.standardCompany();
        company(c, true, "10.9.9.0/24");
        var e = c.emp(6);
        var bad = api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("allowedIps", "not-an-ip"));
        assertThat(bad.status()).isEqualTo(400);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("allowedIps", LOCAL)).expectOk();
        assertThat(punch(c, 6).getCheckInIpResult()).isEqualTo("MATCH");
        assertThat(api.get(c.adminToken, "/api/v1/employees/" + e.id()).expectOk().raw()).contains("allowedIps");
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("allowedIps", "")).expectOk();
        String left = jdbc.queryForObject("SELECT allowed_ips FROM employees WHERE id = ?", String.class, e.id());
        assertThat(left).isNull();
    }

    @Test
    @DisplayName("Bật chặn: sai IP bị từ chối 403 và không tạo lượt chấm; đúng IP vẫn chấm được; tắt chặn = chỉ gắn cờ")
    void enforceBlocksMismatch() {
        var c = fixture.standardCompany();
        company(c, true, "10.9.9.0/24");
        jdbc.update("UPDATE companies SET ip_check_enforced = 1 WHERE id = ?", c.id);
        var e = c.emp(6);
        c.assign(e, "HC", DAY);
        clock.set(DAY.atTime(8, 0));
        var blocked = api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of());
        assertThat(blocked.status()).isEqualTo(403);
        assertThat(blocked.raw()).contains("error.attendance.out_of_network");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(e.id(), DAY)).isEmpty();

        jdbc.update("UPDATE companies SET allowed_ips = ? WHERE id = ?", LOCAL, c.id);
        assertThat(api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).status()).isEqualTo(201);

        var c2 = fixture.standardCompany();
        company(c2, true, "10.9.9.0/24");
        assertThat(punch(c2, 6).getCheckInIpResult()).isEqualTo("MISMATCH");
    }
}
