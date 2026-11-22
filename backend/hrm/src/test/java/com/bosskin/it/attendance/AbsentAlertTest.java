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
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V41 · Báo quản lý trực tiếp khi nhân viên vắng (quá giờ vào ca N phút mà chưa check-in).
 * Việc nền thật cũng chạy trong context test (cùng đồng hồ giả) nên mọi khẳng định đều đếm hộp thư của quản lý
 * trong test này, không dựa vào giá trị trả về của {@code run()}.
 */
class AbsentAlertTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);      // HC 08:00–17:00
    private static final LocalDate NOV_24 = LocalDate.of(2026, 11, 24);  // ngày lễ mẫu, nghỉ có lương

    @Autowired ManagerAttendanceAlertScheduler scheduler;
    @Autowired ShiftAssignmentRepository assignRepo;
    @Autowired JdbcTemplate jdbc;

    /** Quản lý = emp(1), nhân viên bị quản lý = emp(6) và emp(7); báo vắng bật với ngưỡng {@code minutes}. */
    private Fixture.TestCompany setup(int minutes) {
        var c = fixture.standardCompany();
        for (int i : new int[]{6, 7}) jdbc.update("UPDATE employees SET manager_id = ? WHERE id = ?", c.emp(1).id(), c.emp(i).id());
        api.patch(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings",
            Map.of("absentAlert", true, "absentMinutes", minutes)).expectOk();
        return c;
    }

    private int alerts(Fixture.TestCompany c) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND type = 'ATTENDANCE_ABSENT'",
            Integer.class, c.emp(1).userId());
    }

    private void runAt(LocalDateTime at) {
        clock.set(at);
        scheduler.run();
    }

    @Test
    @DisplayName("Quá ngưỡng thì báo đúng một lần; chưa tới ngưỡng không báo; quá cửa sổ 60 phút không báo bù")
    void alertsOnceAfterThreshold() {
        var c = setup(15);
        c.assign(c.emp(6), "HC", MON);

        runAt(MON.atTime(8, 14));
        assertThat(alerts(c)).as("chưa quá 15 phút").isZero();

        runAt(MON.atTime(8, 16));
        assertThat(alerts(c)).as("quá 15 phút, chưa check-in").isEqualTo(1);
        var n = jdbc.queryForMap("SELECT title, body, data FROM user_notifications WHERE user_id = ? AND type = 'ATTENDANCE_ABSENT'",
            c.emp(1).userId());
        assertThat(n.get("body").toString()).contains("Đặng Văn Hùng").contains("08:00");   // tiếng Việt mặc định
        assertThat(n.get("data").toString()).contains(String.valueOf(c.emp(6).id())).contains(MON.toString());

        runAt(MON.atTime(8, 21));
        runAt(MON.atTime(9, 0));
        assertThat(alerts(c)).as("chạy lại không báo trùng").isEqualTo(1);
    }

    @Test
    @DisplayName("Bật công tắc muộn (quá 60 phút sau mốc báo) không báo dồn; ca đã hết giờ cũng không báo")
    void staleShiftsAreNotAlerted() {
        var c = setup(15);
        c.assign(c.emp(6), "HC", MON);
        runAt(MON.atTime(9, 30));            // mốc 08:15 + 60 phút = 09:15 đã qua
        assertThat(alerts(c)).isZero();
        runAt(MON.atTime(17, 30));
        assertThat(alerts(c)).isZero();
    }

    @Test
    @DisplayName("Ngưỡng theo cài đặt của quản lý: 30 phút thì 08:20 chưa báo, 08:31 mới báo")
    void thresholdFollowsSetting() {
        var c = setup(30);
        c.assign(c.emp(6), "HC", MON);
        runAt(MON.atTime(8, 20));
        assertThat(alerts(c)).isZero();
        runAt(MON.atTime(8, 31));
        assertThat(alerts(c)).isEqualTo(1);
    }

    @Test
    @DisplayName("Đã check-in thì không báo")
    void checkedInIsNotAbsent() {
        var c = setup(15);
        var e = c.emp(6);
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(8, 5));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        runAt(MON.atTime(8, 20));
        assertThat(alerts(c)).isZero();
    }

    @Test
    @DisplayName("Quản lý tắt công tắc thì không báo")
    void managerOff() {
        var c = setup(15);
        api.patch(c.tokenOf(c.emp(1)), "/api/v1/profile/notification-settings", Map.of("absentAlert", false)).expectOk();
        c.assign(c.emp(6), "HC", MON);
        runAt(MON.atTime(8, 20));
        assertThat(alerts(c)).isZero();
    }

    @Test
    @DisplayName("Ngày lễ nghỉ, nghỉ phép đã duyệt, ca linh hoạt, nhân viên đã nghỉ việc → không báo; ca cố định của người khác vẫn báo")
    void exclusions() {
        var c = setup(15);
        var holidayEmp = c.emp(6);
        var leaveEmp = c.emp(7);
        var flexEmp = c.emp(8);
        var resignedEmp = c.emp(9);
        var absentEmp = c.emp(5);
        for (var e : new com.bosskin.support.Fixture.Emp[]{flexEmp, resignedEmp, absentEmp})
            jdbc.update("UPDATE employees SET manager_id = ? WHERE id = ?", c.emp(1).id(), e.id());

        Map<String, Object> flex = new HashMap<>(Map.of("code", "FLEX", "name", "Linh hoạt", "startTime", "07:00", "endTime", "19:00",
            "shiftType", "FLEXIBLE", "requiredMinutes", 480));
        c.shifts.put("FLEX", api.post(c.adminToken, "/api/v1/shifts", flex).expectOk().id());

        c.assign(holidayEmp, "HC", NOV_24);
        c.assign(leaveEmp, "HC", MON);
        c.assign(flexEmp, "FLEX", MON);
        c.assign(resignedEmp, "HC", MON);
        c.assign(absentEmp, "HC", MON);

        c.grantLeaveDays(leaveEmp, "PN", 5);
        Map<String, Object> leave = new LinkedHashMap<>();
        leave.put("leaveTypeId", c.leaveTypes.get("PN"));
        leave.put("mode", "DAY_RANGE");
        leave.put("fromDate", MON.toString());
        leave.put("toDate", MON.toString());
        leave.put("reason", "Việc riêng");
        long leaveId = api.post(c.tokenOf(leaveEmp), "/api/v1/leaves/requests", leave).expectOk().id();
        api.put(c.tokenOf(c.emp(1)), "/api/v1/leaves/requests/" + leaveId + "/approve", Map.of()).expectOk();

        jdbc.update("UPDATE employees SET status = 'INACTIVE' WHERE id = ?", resignedEmp.id());

        runAt(NOV_24.atTime(8, 20));
        assertThat(alerts(c)).as("ngày lễ").isZero();

        runAt(MON.atTime(8, 20));
        assertThat(alerts(c)).as("chỉ còn nhân viên vắng thật").isEqualTo(1);
        String data = jdbc.queryForObject("SELECT data FROM user_notifications WHERE user_id = ? AND type = 'ATTENDANCE_ABSENT'",
            String.class, c.emp(1).userId());
        assertThat(data).contains("\"employeeId\":\"" + absentEmp.id() + "\"");
    }

    @Test
    @DisplayName("Công ty tắt tính năng tự chấm công (ATT_SELF) thì không báo vắng")
    void selfCheckInFeatureOff() {
        var c = setup(15);
        c.assign(c.emp(6), "HC", MON);
        jdbc.update("UPDATE companies SET disabled_features = 'ATT_SELF' WHERE id = ?", c.id);
        runAt(MON.atTime(8, 20));
        assertThat(alerts(c)).isZero();
    }

    @Test
    @DisplayName("Chiếm quyền báo vắng chỉ thành công một lần (nhiều instance không gửi trùng)")
    void claimIsAtomic() {
        var c = setup(15);
        long sa = c.assign(c.emp(6), "HC", MON);
        LocalDateTime now = MON.atTime(8, 20);
        assertThat(assignRepo.claimAbsentAlert(sa, now)).isEqualTo(1);
        assertThat(assignRepo.claimAbsentAlert(sa, now)).isZero();
        runAt(now);
        assertThat(alerts(c)).as("đã bị chiếm trước nên việc nền không gửi").isZero();
    }

    @Test
    @DisplayName("Cài đặt: mặc định 15 phút; chỉ nhận 5–120; không gửi thì giữ nguyên")
    void settingsApi() {
        var c = fixture.standardCompany();
        String token = c.tokenOf(c.emp(1));
        var s = api.get(token, "/api/v1/profile/notification-settings").expectOk().body();
        assertThat(s.get("absentAlert").asBoolean()).isFalse();
        assertThat(s.get("absentMinutes").asInt()).isEqualTo(15);

        assertThat(api.patch(token, "/api/v1/profile/notification-settings", Map.of("absentMinutes", 4)).status()).isEqualTo(400);
        assertThat(api.patch(token, "/api/v1/profile/notification-settings", Map.of("absentMinutes", 121)).status()).isEqualTo(400);
        api.patch(token, "/api/v1/profile/notification-settings", Map.of("absentAlert", true, "absentMinutes", 120)).expectOk();
        api.patch(token, "/api/v1/profile/notification-settings", Map.of("lateAlert", true)).expectOk();

        s = api.get(token, "/api/v1/profile/notification-settings").expectOk().body();
        assertThat(s.get("absentAlert").asBoolean()).isTrue();
        assertThat(s.get("absentMinutes").asInt()).isEqualTo(120);
    }
}
