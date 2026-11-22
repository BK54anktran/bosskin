package com.bosskin.it.attendance;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V45: công tắc công ty "hiện vị trí lúc chấm cho quản lý" (bảng công / theo ngày); lịch sử của chính mình luôn có toạ độ. */
class PunchLocationVisibilityTest extends IntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    @Test
    @DisplayName("Bật (mặc định): quản lý thấy toạ độ; tắt: dòng bảng công / theo ngày không có toạ độ, lịch sử cá nhân vẫn có")
    void toggleHidesCoordinatesFromManagerViews() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        c.assign(e, "HC", DAY);
        String token = c.tokenOf(e);
        clock.set(DAY.atTime(8, 0));
        assertThat(api.post(token, "/api/v1/attendances/self/check-in",
            Map.of("latitude", 10.84464, "longitude", 106.64229)).status()).isEqualTo(201);

        String dayUrl = "/api/v1/attendances/day-view?date=" + DAY;
        String tsUrl = "/api/v1/attendances/timesheet?employeeId=" + e.id() + "&year=2026&month=11";
        assertThat(api.get(c.adminToken, dayUrl).expectOk().raw()).contains("10.84464");
        assertThat(api.get(c.adminToken, tsUrl).expectOk().raw()).contains("10.84464");

        api.put(c.adminToken, "/api/v1/company-settings",
            Map.of("attendance", Map.of("dayNightMode", false, "otEnabled", true, "showPunchLocation", false), "leaves", Map.of("hoursPerDay", 8))).expectOk();

        assertThat(api.get(c.adminToken, "/api/v1/company-settings").expectOk().body()
            .path("attendance").path("showPunchLocation").asBoolean(true)).isFalse();
        assertThat(api.get(c.adminToken, "/api/v1/company-settings").expectOk().body()
            .path("attendance").path("showPunchLocation").asBoolean(true)).isFalse();
        assertThat(api.get(c.adminToken, dayUrl).expectOk().raw()).doesNotContain("10.84464");
        assertThat(api.get(c.adminToken, tsUrl).expectOk().raw()).doesNotContain("10.84464");
        assertThat(api.get(token, "/api/v1/attendances/self/history?year=2026&month=11").expectOk().raw())
            .contains("10.84464");
    }
}
