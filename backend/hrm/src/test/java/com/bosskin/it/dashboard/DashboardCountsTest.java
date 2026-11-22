package com.bosskin.it.dashboard;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Tổng quan: quân số không tính NV đã nghỉ việc; tỷ lệ chuyên cần chia theo người có ca (rà soát 22/10/2026). */
class DashboardCountsTest extends IntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    @Test
    @DisplayName("Quân số ở KPI và thẻ Hôm nay không tính NV đã nghỉ việc")
    void headcountExcludesResigned() {
        var c = fixture.standardCompany();
        LocalDate leave = LocalDate.now().minusDays(1);   // nghỉ việc dùng ngày thật của máy (không theo đồng hồ giả)
        api.post(c.adminToken, "/api/v1/employees/" + c.emp(9).id() + "/resign", Map.of("leaveDate", leave.toString())).expectOk();

        var kpi = api.get(c.adminToken, "/api/v1/dashboard/kpi?date=" + DAY).expectOk().body();
        assertThat(kpi.path("totalActiveEmployees").asInt()).isEqualTo(9);
        var dash = api.get(c.adminToken, "/api/v1/dashboard?date=" + DAY).expectOk().body();
        assertThat(dash.path("todayStats").path("totalEmployees").asInt()).isEqualTo(9);
    }

    @Test
    @DisplayName("Tỷ lệ chuyên cần = người có mặt / người có ca; 5 người có ca và cả 5 đều chấm → 100%, có mặt 5")
    void attendanceRateOverScheduledPeople() {
        var c = fixture.standardCompany();
        for (int i = 5; i < 10; i++) {
            var e = c.emp(i);
            c.assign(e, "HC", DAY);
            clock.set(DAY.atTime(7, 55));
            api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
            clock.set(DAY.atTime(17, 5));
            api.post(c.tokenOf(e), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        }
        clock.set(DAY.atTime(18, 0));
        var kpi = api.get(c.adminToken, "/api/v1/dashboard/kpi?date=" + DAY).expectOk().body();
        assertThat(kpi.path("todayPresent").asLong()).isEqualTo(5);
        assertThat(kpi.path("todayAbsent").asLong()).isZero();
        assertThat(kpi.path("todayAttendanceRate").asDouble()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Thẻ Vắng ở KPI và ở thẻ Hôm nay cùng một số")
    void absentSameInBothCards() {
        var c = fixture.standardCompany();
        c.assign(c.emp(6), "HC", DAY);
        c.assign(c.emp(7), "HC", DAY);
        clock.set(DAY.atTime(7, 55));
        api.post(c.tokenOf(c.emp(6)), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(DAY.atTime(17, 30));
        long kpiAbsent = api.get(c.adminToken, "/api/v1/dashboard/kpi?date=" + DAY).expectOk().body().path("todayAbsent").asLong();
        long cardAbsent = api.get(c.adminToken, "/api/v1/dashboard?date=" + DAY).expectOk().body().path("todayStats").path("absent").asLong();
        assertThat(kpiAbsent).isEqualTo(1);
        assertThat(cardAbsent).isEqualTo(kpiAbsent);
    }
}
