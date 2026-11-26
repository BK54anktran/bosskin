package com.bosskin.it.attendance;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Quản lý trực tiếp nhận báo mỗi lần nhân viên check-in / check-out (V105), chỉ khi tự bật; trễ / sớm không báo thêm lần nữa. */
class CheckInOutManagerAlertTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2); // HC 08:00–17:00

    @Autowired JdbcTemplate jdbc;

    private Fixture.TestCompany setup(Map<String, Object> settings) {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE employees SET manager_id = ? WHERE id = ?", c.emp(1).id(), c.emp(6).id());
        api.patch(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings", settings).expectOk();
        c.assign(c.emp(6), "HC", MON);
        return c;
    }

    private int count(Fixture.TestCompany c, String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND type = ?", Integer.class, c.emp(1).userId(), type);
    }

    private void checkIn(Fixture.TestCompany c, java.time.LocalDateTime at) {
        clock.set(at);
        api.post(c.tokenOf(c.emp(6)), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
    }

    private void checkOut(Fixture.TestCompany c, java.time.LocalDateTime at) {
        clock.set(at);
        api.post(c.tokenOf(c.emp(6)), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
    }

    @Test
    @DisplayName("Bật báo check-in / check-out: mỗi lượt chấm đúng giờ báo một lần cho quản lý")
    void alertsEveryPunch() {
        var c = setup(Map.of("checkInAlert", true, "checkOutAlert", true));
        assertThat(api.get(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings").expectOk().body().get("checkInAlert").asBoolean()).isTrue();
        checkIn(c, MON.atTime(7, 58));
        assertThat(count(c, "ATTENDANCE_CHECK_IN")).isEqualTo(1);
        checkOut(c, MON.atTime(17, 2));
        assertThat(count(c, "ATTENDANCE_CHECK_OUT")).isEqualTo(1);
    }

    @Test
    @DisplayName("Mặc định tắt: không báo gì")
    void offByDefault() {
        var c = setup(Map.of());
        checkIn(c, MON.atTime(7, 58));
        checkOut(c, MON.atTime(17, 2));
        assertThat(count(c, "ATTENDANCE_CHECK_IN")).isZero();
        assertThat(count(c, "ATTENDANCE_CHECK_OUT")).isZero();
    }

    @Test
    @DisplayName("Quản lý bật cả báo trễ lẫn báo check-in: check-in trễ chỉ nhận báo trễ, không thêm báo check-in")
    void lateReplacesCheckIn() {
        var c = setup(Map.of("checkInAlert", true, "lateAlert", true));
        checkIn(c, MON.atTime(8, 25));   // trễ nhưng còn trong cửa sổ check-in mặc định (30 phút sau giờ vào ca 08:00)
        assertThat(count(c, "ATTENDANCE_LATE")).isEqualTo(1);
        assertThat(count(c, "ATTENDANCE_CHECK_IN")).isZero();
    }
}
