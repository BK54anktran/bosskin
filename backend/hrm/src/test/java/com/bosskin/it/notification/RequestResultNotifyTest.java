package com.bosskin.it.notification;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Báo kết quả duyệt / từ chối đơn cho nhân viên (hộp thư; FCM đi cùng khi có thiết bị). */
class RequestResultNotifyTest extends IntegrationTest {

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Map<String, Object> dayLeave(long typeId, String date) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("leaveTypeId", typeId);
        m.put("mode", "DAY_RANGE");
        m.put("fromDate", date);
        m.put("toDate", date);
        m.put("reason", "Việc riêng");
        return m;
    }

    private List<String> types(long userId) {
        return jdbc.queryForList("SELECT type FROM user_notifications WHERE user_id = ? ORDER BY id", String.class, userId);
    }

    @Test
    @DisplayName("Duyệt / từ chối đơn nghỉ → nhân viên nhận REQUEST_RESULT, người khác không nhận")
    void leaveDecision_notifiesRequester() {
        var c = fixture.standardCompany();
        var staff = c.emp(7);
        var other = c.emp(8);
        String hr = c.tokenOf(c.emp(1));
        c.grantLeaveDays(staff, "PN", 5);

        long a = api.post(c.tokenOf(staff), "/api/v1/leaves/requests", dayLeave(c.leaveTypes.get("PN"), "2026-11-10")).expectOk().id();
        api.put(hr, "/api/v1/leaves/requests/" + a + "/approve", Map.of()).expectOk();
        assertThat(types(staff.userId())).containsExactly("REQUEST_RESULT");
        assertThat(jdbc.queryForObject("SELECT title FROM user_notifications WHERE user_id = ?", String.class, staff.userId()))
            .contains("duyệt");

        long b = api.post(c.tokenOf(staff), "/api/v1/leaves/requests", dayLeave(c.leaveTypes.get("PN"), "2026-11-11")).expectOk().id();
        api.put(hr, "/api/v1/leaves/requests/" + b + "/reject", Map.of()).expectOk();
        assertThat(types(staff.userId())).containsExactly("REQUEST_RESULT", "REQUEST_RESULT");
        assertThat(types(other.userId())).isEmpty();
    }

    @Test
    @DisplayName("Tắt loại REQUEST_RESULT ở cài đặt → không còn nhận báo kết quả; mã lạ bị bỏ qua; bật lại thì nhận")
    void categoryToggle_mutesAndRestores() {
        var c = fixture.standardCompany();
        var staff = c.emp(7);
        String hr = c.tokenOf(c.emp(1));
        c.grantLeaveDays(staff, "PN", 5);

        var before = api.get(c.tokenOf(staff), "/api/v1/profile/notification-settings").expectOk().body();
        assertThat(before.get("categories").get("REQUEST_RESULT").asBoolean()).isTrue();
        // chỉ hiện mục đủ quyền + tính năng đang bật: nhân viên thường không có nhóm quản lý / nhân sự
        var av = before.get("available");
        assertThat(av.get("REQUEST_RESULT").asBoolean()).isTrue();
        assertThat(av.get("TEAM_APPROVAL").asBoolean()).isFalse();
        assertThat(av.get("CONTRACT_EXPIRING").asBoolean()).isFalse();
        assertThat(av.get("PROFILE_EDIT").asBoolean()).isFalse();
        api.patch(c.tokenOf(staff), "/api/v1/profile/notification-settings",
            Map.of("categories", Map.of("REQUEST_RESULT", false, "NOPE", false))).expectOk();
        var after = api.get(c.tokenOf(staff), "/api/v1/profile/notification-settings").expectOk().body();
        assertThat(after.get("categories").get("REQUEST_RESULT").asBoolean()).isFalse();
        assertThat(after.get("categories").has("NOPE")).isFalse();

        long a = api.post(c.tokenOf(staff), "/api/v1/leaves/requests", dayLeave(c.leaveTypes.get("PN"), "2026-11-10")).expectOk().id();
        api.put(hr, "/api/v1/leaves/requests/" + a + "/approve", Map.of()).expectOk();
        assertThat(types(staff.userId())).isEmpty();

        api.patch(c.tokenOf(staff), "/api/v1/profile/notification-settings", Map.of("categories", Map.of("REQUEST_RESULT", true))).expectOk();
        long b = api.post(c.tokenOf(staff), "/api/v1/leaves/requests", dayLeave(c.leaveTypes.get("PN"), "2026-11-11")).expectOk().id();
        api.put(hr, "/api/v1/leaves/requests/" + b + "/approve", Map.of()).expectOk();
        assertThat(types(staff.userId())).containsExactly("REQUEST_RESULT");
    }
}
