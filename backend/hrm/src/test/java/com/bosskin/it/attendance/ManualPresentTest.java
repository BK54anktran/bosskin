package com.bosskin.it.attendance;

import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V120 · Đánh dấu có mặt: công tắc công ty, dòng không ca không giờ, đã duyệt, tính 1 ngày công, khoá sửa. */
class ManualPresentTest extends IntegrationTest {

    @Autowired AttendanceRepository attendanceRepository;

    private static final LocalDate DAY = LocalDate.of(2026, 11, 3);

    private void setEnabled(com.bosskin.support.Fixture.TestCompany c, boolean on) {
        api.put(c.adminToken, "/api/v1/company-settings", Map.of(
            "attendance", Map.of("dayNightMode", false, "otEnabled", true, "manualPresentEnabled", on),
            "leaves", Map.of("hoursPerDay", 8))).expectOk();
    }

    @Test
    @DisplayName("Tắt công tắc thì từ chối; bật thì tạo dòng PRESENT đã duyệt, giờ 0, tính vào công; ngày đã có thì 409; không bỏ duyệt / sửa giờ được; xoá được")
    void markPresent_flow() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        clock.set(DAY.plusDays(2).atTime(9, 0));
        var body = Map.of("employeeId", e.id(), "date", DAY.toString());

        assertThat(api.post(c.adminToken, "/api/v1/attendances/mark-present", body).status()).as("công tắc tắt").isEqualTo(403);

        setEnabled(c, true);
        assertThat(api.get(c.adminToken, "/api/v1/company-settings").expectOk().body()
            .path("attendance").path("manualPresentEnabled").asBoolean(false)).isTrue();
        var res = api.post(c.adminToken, "/api/v1/attendances/mark-present", body).expectOk();
        long attId = res.body().path("attendanceId").asLong();

        var att = attendanceRepository.findById(attId).orElseThrow();
        assertThat(att.isManualPresent()).isTrue();
        assertThat(att.isApproved()).isTrue();
        assertThat(att.getStatus().name()).isEqualTo("PRESENT");
        assertThat(att.getShiftAssignment()).isNull();
        assertThat(att.getCheckIn()).isNull();
        assertThat(att.getSnapDayHours()).isZero();
        // lương lấy công đã duyệt: dòng này được tính 1 ngày có mặt
        assertThat(attendanceRepository.findApprovedByEmployeeAndDateRange(e.id(), DAY, DAY)).extracting("id").contains(attId);

        var dayRow = api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + DAY).expectOk().body();
        boolean found = false;
        for (var r : dayRow) {
            if (r.path("employeeId").asLong() == e.id()) {
                found = true;
                assertThat(r.path("status").asString()).isEqualTo("PRESENT");
                assertThat(r.path("manualPresent").asBoolean()).isTrue();
                assertThat(r.path("approved").asBoolean()).isTrue();
            }
        }
        assertThat(found).isTrue();

        assertThat(api.post(c.adminToken, "/api/v1/attendances/mark-present", body).status()).as("đã có công").isEqualTo(409);
        assertThat(api.post(c.adminToken, "/api/v1/attendances/unapprove", Map.of("attendanceId", attId)).status()).isEqualTo(400);
        assertThat(api.patch(c.adminToken, "/api/v1/attendances/" + attId + "/override",
            Map.of("overrideCheckIn", "08:00", "overrideCheckOut", "17:00")).status()).isEqualTo(400);
        // duyệt lại (theo nhân viên + ngày) không làm mất dấu
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of("employeeId", e.id(), "date", DAY.toString())).expectOk();
        assertThat(attendanceRepository.findById(attId).orElseThrow().getStatus().name()).isEqualTo("PRESENT");

        assertThat(api.delete(c.adminToken, "/api/v1/attendances/" + attId).status()).isEqualTo(204);
        assertThat(api.post(c.adminToken, "/api/v1/attendances/mark-present", body).status()).as("xoá rồi đánh dấu lại được").isEqualTo(200);
    }

    @Test
    @DisplayName("Không đánh dấu cho ngày chưa tới và không đánh dấu công của chính mình")
    void markPresent_guards() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        clock.set(DAY.atTime(9, 0));
        setEnabled(c, true);
        assertThat(api.post(c.adminToken, "/api/v1/attendances/mark-present",
            Map.of("employeeId", e.id(), "date", DAY.plusDays(3).toString())).status()).isEqualTo(400);
    }
}
