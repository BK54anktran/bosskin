package com.bosskin.it.attendance;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V25: công ty bật "chấm công không cần xếp ca" → ngày không có ca vẫn tự chấm vào / ra được, công không gắn ca. */
class CheckInWithoutShiftTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);

    @Autowired AttendanceRepository attendanceRepository;
    @Autowired CompanyRepository companyRepository;

    private void enable(Fixture.TestCompany c) {
        Company company = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(company, s -> s.setCheckInWithoutShift(true));
        companyRepository.save(company);
    }

    private com.bosskin.support.Api.Res post(String token, String url, LocalDateTime at) {
        clock.set(at);
        return api.post(token, url, Map.of());
    }

    @Test
    @DisplayName("Tắt (mặc định): ngày không có ca thì không chấm được")
    void disabled_noShift_rejected() {
        var c = fixture.standardCompany();
        String token = c.tokenOf(c.emp(6));
        var r = post(token, "/api/v1/attendances/self/check-in", MON.atTime(8, 0));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.raw()).contains("error.attendance.no_shift_today");
    }

    @Test
    @DisplayName("Bật: ngày không có ca chấm vào / ra một lần, công không gắn ca, không xét đi muộn")
    void enabled_noShift_checkInOutOnce() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);

        clock.set(MON.atTime(10, 30));
        var today = api.get(token, "/api/v1/attendances/self/today").expectOk();
        assertThat(today.body().path("canCheckIn").asBoolean()).isTrue();
        assertThat(today.text("message")).isEqualTo("attendanceNoShiftFreeCheckIn");

        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(10, 30)).status()).isEqualTo(201);
        var again = post(token, "/api/v1/attendances/self/check-in", MON.atTime(10, 35));
        assertThat(again.status()).isEqualTo(400);
        assertThat(again.raw()).contains("error.attendance.already_checked_in");

        assertThat(post(token, "/api/v1/attendances/self/check-out", MON.atTime(16, 0)).status()).isEqualTo(200);
        var outAgain = post(token, "/api/v1/attendances/self/check-out", MON.atTime(16, 5));
        assertThat(outAgain.status()).isEqualTo(400);
        assertThat(outAgain.raw()).contains("error.attendance.already_checked_out");

        List<Attendance> rows = attendanceRepository.findByEmployeeIdAndDate(e.id(), MON);
        assertThat(rows).hasSize(1);
        Attendance a = rows.get(0);
        assertThat(a.getShiftAssignment()).isNull();
        assertThat(a.getStatus()).isEqualTo(Attendance.Status.PRESENT);
        assertThat(a.getCheckIn()).isEqualTo(MON.atTime(10, 30));
        assertThat(a.getCheckOut()).isEqualTo(MON.atTime(16, 0));
    }

    @Test
    @DisplayName("Bật: chấm ra trước khi chấm vào báo chưa chấm vào")
    void enabled_checkOutWithoutCheckIn() {
        var c = fixture.standardCompany();
        enable(c);
        var r = post(c.tokenOf(c.emp(6)), "/api/v1/attendances/self/check-out", MON.atTime(17, 0));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.raw()).contains("error.attendance.not_checked_in");
    }

    @Test
    @DisplayName("Bật: chấm vào tối, chấm ra sáng hôm sau (không có ca) → công của ngày chấm vào")
    void enabled_noShift_overnight() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(22, 0)).status()).isEqualTo(201);
        assertThat(post(token, "/api/v1/attendances/self/check-out", MON.plusDays(1).atTime(6, 0)).status()).isEqualTo(200);
        Attendance a = attendanceRepository.findByEmployeeIdAndDate(e.id(), MON).get(0);
        assertThat(a.getCheckOut()).isEqualTo(MON.plusDays(1).atTime(6, 0));
    }

    @Test
    @DisplayName("Bật: ngày có ca vẫn chấm theo khung giờ ca như cũ")
    void enabled_dayWithShift_keepsWindow() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        c.assign(e, "HC", MON);
        var r = post(c.tokenOf(e), "/api/v1/attendances/self/check-in", MON.atTime(14, 0));
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.raw()).contains("error.attendance.outside_check_in_window");
        assertThat(post(c.tokenOf(e), "/api/v1/attendances/self/check-in", MON.atTime(8, 20)).status()).isEqualTo(201);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(e.id(), MON).get(0).getStatus())
            .isEqualTo(Attendance.Status.LATE);
    }

    @Test
    @DisplayName("Bật: công không ca duyệt được, bảng công có giờ làm và trạng thái PRESENT")
    void enabled_noShift_approveAndTimesheet() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        post(token, "/api/v1/attendances/self/check-in", MON.atTime(9, 0));
        post(token, "/api/v1/attendances/self/check-out", MON.atTime(13, 0));

        assertThat(api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e.id(), "date", MON.toString())).status()).isEqualTo(200);

        var rows = api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e.id() + "&year=2026&month=11")
            .expectOk().body();
        boolean found = false;
        for (var row : rows) {
            if (MON.toString().equals(row.path("date").asString()) && row.path("checkIn").asString("").endsWith("T09:00")) {
                found = true;
                assertThat(row.path("actualHours").asDouble()).as("giờ làm").isGreaterThan(0.0);
                assertThat(row.path("status").asString()).isEqualTo("PRESENT");
            }
        }
        assertThat(found).as("dòng công không ca có trên bảng công").isTrue();

        boolean inDay = false;
        for (var row : api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + MON).expectOk().body()) {
            if (row.path("employeeId").asLong() == e.id() && row.path("checkIn").asString("").endsWith("T09:00")) inDay = true;
        }
        assertThat(inDay).as("dòng công không ca có trên bảng công theo ngày").isTrue();
    }

    @Test
    @DisplayName("Bật: quên chấm ra công không ca tối hôm trước → chấm ra sáng hôm sau (trong 24 giờ) đóng đúng bản ghi đó, dù hôm sau đã có ca")
    void enabled_openNoShiftYesterday_checkOutClosesThatRecord() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        post(token, "/api/v1/attendances/self/check-in", MON.atTime(20, 0));      // không ca, quên chấm ra
        c.assign(e, "HC", MON.plusDays(1));                                       // hôm sau có ca HC 08:00–17:00
        var r = post(token, "/api/v1/attendances/self/check-out", MON.plusDays(1).atTime(7, 0));
        assertThat(r.status()).isEqualTo(200);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(e.id(), MON).get(0).getCheckOut())
            .isEqualTo(MON.plusDays(1).atTime(7, 0));
        // ca HC hôm sau không bị dính: chưa có công nào cho ca đó
        assertThat(attendanceRepository.findByEmployeeIdAndDate(e.id(), MON.plusDays(1))).isEmpty();
    }

    @Test
    @DisplayName("V34: quá giờ tối đa của lượt (12 giờ) thì không chấm ra được, lượt đó không có check-out và không chặn lượt mới")
    void enabled_sessionLimit_expiredPunchHasNoCheckOut() {
        var c = fixture.standardCompany();
        enable(c);
        Company company = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(company, s -> s.setNoShiftMaxSessionMinutes(12 * 60));
        companyRepository.save(company);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(8, 0)).status()).isEqualTo(201);
        var late = post(token, "/api/v1/attendances/self/check-out", MON.atTime(20, 30));
        assertThat(late.status()).isEqualTo(400);
        assertThat(late.raw()).contains("error.attendance.session_expired");
        // lượt cũ quá hạn không chặn lượt mới
        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(20, 31)).status()).isEqualTo(201);
        var rows = attendanceRepository.findByEmployeeIdAndDate(e.id(), MON);
        assertThat(rows).hasSize(2);
        assertThat(rows.stream().filter(a -> a.getCheckOut() == null)).hasSize(2);
    }

    @Test
    @DisplayName("V34: giờ tính công tối đa 8 giờ — chấm ra sau 11 giờ vẫn chỉ tính 8")
    void enabled_countedLimit_capsHours() {
        var c = fixture.standardCompany();
        enable(c);
        Company company = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(company, s -> s.setNoShiftMaxCountedMinutes(8 * 60));
        companyRepository.save(company);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        post(token, "/api/v1/attendances/self/check-in", MON.atTime(8, 0));
        post(token, "/api/v1/attendances/self/check-out", MON.atTime(19, 0));
        var rows = api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e.id() + "&year=2026&month=11").expectOk().body();
        double hours = -1;
        for (var row : rows) {
            if (MON.toString().equals(row.path("date").asString()) && !row.path("checkIn").asString("").isEmpty()) {
                hours = row.path("actualHours").asDouble();
            }
        }
        assertThat(hours).isEqualTo(8.0);
    }

    @Test
    @DisplayName("Vào rồi ra ngay trong cùng một phút → 0 giờ làm (không bị tính 24 giờ như ca qua đêm)")
    void sameMinuteCheckInOut_isZeroHours() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(10, 0, 5)).status()).isEqualTo(201);
        assertThat(post(token, "/api/v1/attendances/self/check-out", MON.atTime(10, 0, 40)).status()).isEqualTo(200);
        var rows = api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e.id() + "&year=2026&month=11").expectOk().body();
        boolean found = false;
        for (var row : rows) {
            if (MON.toString().equals(row.path("date").asString()) && !row.path("checkIn").asString("").isEmpty()) {
                found = true;
                assertThat(row.path("actualHours").asDouble()).as("giờ làm").isEqualTo(0.0);
            }
        }
        assertThat(found).isTrue();
    }

    @Test
    @DisplayName("Danh sách chọn nhân viên ở bảng công chỉ cần ATTENDANCE_VIEW (không cần EMPLOYEE_VIEW)")
    void attendancePicker_needsOnlyAttendanceView() {
        var c = fixture.standardCompany();
        c.createRole("Chỉ xem công", java.util.List.of("ATTENDANCE_VIEW"));
        var viewer = c.emp(8);
        c.setRole(viewer, "Chỉ xem công");
        String token = c.tokenOf(viewer);
        assertThat(api.get(token, "/api/v1/employees?page=0&size=5").status()).isEqualTo(403);
        var list = api.get(token, "/api/v1/attendances/employees").expectOk().body();
        assertThat(list.size()).isGreaterThan(1);
        assertThat(api.get(token, "/api/v1/departments/flat").status()).isEqualTo(403);
        assertThat(api.get(token, "/api/v1/departments/flat?permission=ATTENDANCE_VIEW").status()).isEqualTo(200);
        c.createRole("Không xem công", java.util.List.of("DASHBOARD_VIEW"));
        c.setRole(c.emp(9), "Không xem công");
        assertThat(api.get(c.tokenOf(c.emp(9)), "/api/v1/attendances/employees").status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Không có ca: nhiều lượt vào / ra trong ngày, mỗi lượt một dòng; chưa chấm ra thì không vào lượt mới")
    void noShift_multiplePunches_eachOwnRow() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(8, 0)).status()).isEqualTo(201);
        var again = post(token, "/api/v1/attendances/self/check-in", MON.atTime(8, 30));
        assertThat(again.status()).isEqualTo(400);
        assertThat(again.raw()).contains("error.attendance.already_checked_in");
        assertThat(post(token, "/api/v1/attendances/self/check-out", MON.atTime(11, 0)).status()).isEqualTo(200);
        assertThat(post(token, "/api/v1/attendances/self/check-in", MON.atTime(13, 0)).status()).isEqualTo(201);
        assertThat(post(token, "/api/v1/attendances/self/check-out", MON.atTime(17, 0)).status()).isEqualTo(200);

        assertThat(attendanceRepository.findByEmployeeIdAndDate(e.id(), MON)).hasSize(2);
        int inDay = 0;
        for (var row : api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + MON).expectOk().body()) {
            if (row.path("employeeId").asLong() == e.id()) inDay++;
        }
        assertThat(inDay).as("2 lượt = 2 dòng trên bảng công theo ngày").isEqualTo(2);
        int inMonth = 0;
        double hours = 0;
        for (var row : api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e.id() + "&year=2026&month=11").expectOk().body()) {
            if (MON.toString().equals(row.path("date").asString()) && row.hasNonNull("checkIn")) { inMonth++; hours += row.path("actualHours").asDouble(); }
        }
        assertThat(inMonth).isEqualTo(2);
        assertThat(hours).isEqualTo(7.0);
    }

    @Test
    @DisplayName("Lịch sử chấm công của tôi hiện cả lượt chưa duyệt, kèm cờ approved = false")
    void selfHistory_includesUnapproved() {
        var c = fixture.standardCompany();
        enable(c);
        var e = c.emp(6);
        String token = c.tokenOf(e);
        post(token, "/api/v1/attendances/self/check-in", MON.atTime(9, 0));
        post(token, "/api/v1/attendances/self/check-out", MON.atTime(11, 0));
        var hist = api.get(token, "/api/v1/attendances/self/history?year=2026&month=11").expectOk().body();
        assertThat(hist.size()).isEqualTo(1);
        assertThat(hist.get(0).path("approved").asBoolean(true)).isFalse();
    }
}
