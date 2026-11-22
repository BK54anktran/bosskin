package com.bosskin.it.attendance;

import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.service.attendance.ManagerAttendanceAlertScheduler;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V42 · Báo quản lý trực tiếp khi nhân viên quên check-out (đã check-in, quá giờ ra ca N phút vẫn chưa check-out).
 * Việc nền thật cũng chạy trong context test (cùng đồng hồ giả) nên mọi khẳng định đều đếm hộp thư của quản lý
 * trong test này, không dựa vào giá trị trả về của {@code run()}.
 */
class MissedCheckoutAlertTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);      // HC 08:00–17:00
    private static final LocalDate TUE = MON.plusDays(1);

    @Autowired ManagerAttendanceAlertScheduler scheduler;
    @Autowired ShiftAssignmentRepository assignRepo;
    @Autowired JdbcTemplate jdbc;

    /** Quản lý = emp(1), nhân viên bị quản lý = emp(6) và emp(7); báo quên check-out bật với ngưỡng {@code minutes}. */
    private Fixture.TestCompany setup(int minutes) {
        var c = fixture.standardCompany();
        for (int i : new int[]{6, 7}) jdbc.update("UPDATE employees SET manager_id = ? WHERE id = ?", c.emp(1).id(), c.emp(i).id());
        api.patch(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings",
            Map.of("missedCheckoutAlert", true, "missedCheckoutMinutes", minutes)).expectOk();
        return c;
    }

    private int alerts(Fixture.TestCompany c, String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND type = ?",
            Integer.class, c.emp(1).userId(), type);
    }

    private int missed(Fixture.TestCompany c) { return alerts(c, "ATTENDANCE_MISSED_CHECKOUT"); }

    private void runAt(LocalDateTime at) {
        clock.set(at);
        scheduler.run();
    }

    private void checkIn(Fixture.TestCompany c, Fixture.Emp e, LocalDateTime at) {
        clock.set(at);
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
    }

    @Test
    @DisplayName("Đã check-in, quá giờ ra ca N phút chưa check-out → báo đúng một lần; chưa tới ngưỡng không báo")
    void alertsOnceAfterThreshold() {
        var c = setup(15);
        var e = c.emp(6);
        c.assign(e, "HC", MON);
        checkIn(c, e, MON.atTime(7, 58));

        runAt(MON.atTime(17, 14));
        assertThat(missed(c)).as("chưa quá 15 phút sau 17:00").isZero();

        runAt(MON.atTime(17, 16));
        assertThat(missed(c)).isEqualTo(1);
        var n = jdbc.queryForMap("SELECT body, data FROM user_notifications WHERE user_id = ? AND type = 'ATTENDANCE_MISSED_CHECKOUT'",
            c.emp(1).userId());
        assertThat(n.get("body").toString()).contains("Đặng Văn Hùng").contains("17:00");
        assertThat(n.get("data").toString()).contains(String.valueOf(e.id())).contains(MON.toString());

        runAt(MON.atTime(17, 21));
        runAt(MON.atTime(17, 50));
        assertThat(missed(c)).as("chạy lại không báo trùng").isEqualTo(1);
    }

    @Test
    @DisplayName("Quá cửa sổ 60 phút sau mốc báo thì không báo bù")
    void staleIsNotAlerted() {
        var c = setup(15);
        c.assign(c.emp(6), "HC", MON);
        checkIn(c, c.emp(6), MON.atTime(7, 58));
        runAt(MON.atTime(18, 30));          // mốc 17:15 + 60 phút = 18:15 đã qua
        assertThat(missed(c)).isZero();
    }

    @Test
    @DisplayName("Đã check-out thì không báo")
    void checkedOutIsFine() {
        var c = setup(15);
        var e = c.emp(6);
        c.assign(e, "HC", MON);
        checkIn(c, e, MON.atTime(7, 58));
        clock.set(MON.atTime(17, 2));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        runAt(MON.atTime(17, 20));
        assertThat(missed(c)).isZero();
    }

    @Test
    @DisplayName("Không check-in cả ngày là VẮNG chứ không phải quên check-out: đúng một báo vắng, không báo quên check-out")
    void neverCheckedInIsAbsentNotMissedCheckout() {
        var c = setup(15);
        api.patch(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings",
            Map.of("absentAlert", true, "absentMinutes", 15)).expectOk();
        c.assign(c.emp(6), "HC", MON);

        runAt(MON.atTime(8, 20));
        runAt(MON.atTime(17, 20));
        assertThat(alerts(c, "ATTENDANCE_ABSENT")).isEqualTo(1);
        assertThat(missed(c)).isZero();
    }

    @Test
    @DisplayName("Công đã duyệt rồi thì không báo")
    void approvedIsNotAlerted() {
        var c = setup(15);
        var e = c.emp(6);
        c.assign(e, "HC", MON);
        checkIn(c, e, MON.atTime(7, 58));
        jdbc.update("UPDATE attendances SET approved = 1 WHERE employee_id = ?", e.id());
        runAt(MON.atTime(17, 20));
        assertThat(missed(c)).isZero();
    }

    @Test
    @DisplayName("Ca đêm 22:00–06:00: check-in tối thứ Hai, 06:10 sáng thứ Ba chưa báo, 06:16 mới báo (quét cả phân ca hôm qua)")
    void overnightShift() {
        var c = setup(15);
        var e = c.emp(6);
        c.assign(e, "DEM", MON);
        checkIn(c, e, MON.atTime(21, 55));

        runAt(TUE.atTime(6, 10));
        assertThat(missed(c)).isZero();
        runAt(TUE.atTime(6, 16));
        assertThat(missed(c)).isEqualTo(1);
        runAt(TUE.atTime(6, 30));
        assertThat(missed(c)).isEqualTo(1);
    }

    @Test
    @DisplayName("Ca linh hoạt và nhân viên đã nghỉ việc không báo; ca cố định của người khác vẫn báo")
    void exclusions() {
        var c = setup(15);
        var flexEmp = c.emp(7);
        var resigned = c.emp(8);
        var forgetful = c.emp(6);
        jdbc.update("UPDATE employees SET manager_id = ? WHERE id = ?", c.emp(1).id(), resigned.id());

        Map<String, Object> flex = new HashMap<>(Map.of("code", "FLEX", "name", "Linh hoạt", "startTime", "07:00", "endTime", "19:00",
            "shiftType", "FLEXIBLE", "requiredMinutes", 480));
        c.shifts.put("FLEX", api.post(c.adminToken, "/api/v1/shifts", flex).expectOk().id());
        c.assign(flexEmp, "FLEX", MON);
        c.assign(resigned, "HC", MON);
        c.assign(forgetful, "HC", MON);

        checkIn(c, flexEmp, MON.atTime(10, 0));
        checkIn(c, resigned, MON.atTime(7, 58));
        checkIn(c, forgetful, MON.atTime(7, 59));
        jdbc.update("UPDATE employees SET status = 'INACTIVE' WHERE id = ?", resigned.id());

        runAt(MON.atTime(17, 20));
        runAt(MON.atTime(19, 20));
        assertThat(missed(c)).as("chỉ ca cố định của NV còn làm").isEqualTo(1);
        String data = jdbc.queryForObject("SELECT data FROM user_notifications WHERE user_id = ? AND type = 'ATTENDANCE_MISSED_CHECKOUT'",
            String.class, c.emp(1).userId());
        assertThat(data).contains("\"employeeId\":\"" + forgetful.id() + "\"");
    }

    @Test
    @DisplayName("Quản lý tắt công tắc, hoặc công ty tắt tự chấm công (ATT_SELF) → không báo")
    void switchedOff() {
        var c = setup(15);
        c.assign(c.emp(6), "HC", MON);
        checkIn(c, c.emp(6), MON.atTime(7, 58));

        jdbc.update("UPDATE companies SET disabled_features = 'ATT_SELF' WHERE id = ?", c.id);
        runAt(MON.atTime(17, 20));
        assertThat(missed(c)).as("ATT_SELF tắt").isZero();

        // Tắt công tắc quản lý TRƯỚC khi bật lại ATT_SELF: việc nền thật cũng chạy với đồng hồ giả, không để hở một lúc cả hai đều mở
        api.patch(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings", Map.of("missedCheckoutAlert", false)).expectOk();
        jdbc.update("UPDATE companies SET disabled_features = NULL WHERE id = ?", c.id);
        runAt(MON.atTime(17, 21));
        assertThat(missed(c)).as("quản lý tắt").isZero();
    }

    @Test
    @DisplayName("Chiếm quyền báo chỉ thành công một lần và độc lập với dấu báo vắng")
    void claimIsAtomicAndIndependent() {
        var c = setup(15);
        long sa = c.assign(c.emp(6), "HC", MON);
        LocalDateTime now = MON.atTime(17, 20);
        assertThat(assignRepo.claimMissedCheckoutAlert(sa, now)).isEqualTo(1);
        assertThat(assignRepo.claimMissedCheckoutAlert(sa, now)).isZero();
        assertThat(assignRepo.claimAbsentAlert(sa, now)).as("dấu báo vắng không bị ảnh hưởng").isEqualTo(1);
    }

    @Test
    @DisplayName("Cài đặt: mặc định 15 phút; chỉ nhận 5–120; không gửi thì giữ nguyên")
    void settingsApi() {
        var c = fixture.standardCompany();
        String token = c.tokenOf(c.emp(1));
        var s = api.get(token, "/api/v1/profile/notification-settings").expectOk().body();
        assertThat(s.get("missedCheckoutAlert").asBoolean()).isFalse();
        assertThat(s.get("missedCheckoutMinutes").asInt()).isEqualTo(15);

        assertThat(api.patch(token, "/api/v1/profile/notification-settings", Map.of("missedCheckoutMinutes", 4)).status()).isEqualTo(400);
        assertThat(api.patch(token, "/api/v1/profile/notification-settings", Map.of("missedCheckoutMinutes", 121)).status()).isEqualTo(400);
        api.patch(token, "/api/v1/profile/notification-settings", Map.of("missedCheckoutAlert", true, "missedCheckoutMinutes", 120)).expectOk();
        api.patch(token, "/api/v1/profile/notification-settings", Map.of("lateAlert", true)).expectOk();

        s = api.get(token, "/api/v1/profile/notification-settings").expectOk().body();
        assertThat(s.get("missedCheckoutAlert").asBoolean()).isTrue();
        assertThat(s.get("missedCheckoutMinutes").asInt()).isEqualTo(120);
        assertThat(s.get("absentAlert").asBoolean()).as("không đụng tới báo vắng").isFalse();
    }
}
