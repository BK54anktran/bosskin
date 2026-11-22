package com.bosskin.it.payroll;

import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.service.payroll.PayrollService;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V95–V97: phút theo ô giờ lúc duyệt, khung giờ khai trong bậc lương theo giờ, biến công thức, bù ô giờ cho công cũ. */
class SalaryGradeBandTest extends IntegrationTest {

    @Autowired PayrollService payrollService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired CompanyRepository companyRepository;
    @Autowired com.bosskin.repository.payroll.PayrollRepository payrollRepository;

    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    private static Map<String, Object> band(String code, String name, int from, int to, int rate) {
        return new HashMap<>(Map.of("code", code, "name", name, "startHour", from, "endHour", to, "rate", rate));
    }

    private static Map<String, Object> bands(Map<String, Object>... b) {
        return Map.of("bands", List.of(b));
    }

    @Test
    @DisplayName("Khung của bậc: chỉ bậc theo giờ; chồng giờ / trùng biến hệ thống / sai mã / trùng mã / giờ sai bị từ chối; nhân viên không có quyền")
    @SuppressWarnings("unchecked")
    void validation() {
        var c = fixture.standardCompany();
        long grade = c.salaryGrades.get("NGAY300");
        String url = "/api/v1/salary-grades/" + grade + "/bands";

        assertThat(api.put(c.adminToken, url, bands(band("NGAY", "Ngày", 7, 17, 30000))).status())
            .as("bậc theo ngày không có khung").isEqualTo(400);
        jdbc.update("UPDATE salary_grades SET pay_type = 'HOURLY' WHERE id = ?", grade);

        assertThat(api.put(c.tokenOf(c.emp(6)), url, bands(band("NGAY", "Ngày", 7, 17, 30000))).status())
            .as("nhân viên không có quyền").isEqualTo(403);
        api.put(c.adminToken, url, bands(band("GIO_NGAY", "Ngày", 7, 17, 30000), band("GIO_DEM", "Đêm", 22, 5, 90000))).expectOk();
        assertThat(api.get(c.adminToken, url).expectOk().body()).hasSize(2);
        assertThat(api.get(c.adminToken, url).expectOk().body().get(1).path("endHour").asInt())
            .as("22 → 5 = qua nửa đêm, lưu 29").isEqualTo(29);

        assertThat(api.put(c.adminToken, url, bands(band("A", "Ngày", 7, 17, 1), band("B", "Chồng", 16, 20, 1))).status())
            .as("chồng khung").isEqualTo(400);
        assertThat(api.put(c.adminToken, url, bands(band("A", "Đêm", 22, 5, 1), band("B", "Chồng đêm", 3, 6, 1))).status())
            .as("chồng khung qua nửa đêm").isEqualTo(400);
        assertThat(api.put(c.adminToken, url, bands(band("DAY_HOURS", "Trùng", 7, 17, 1))).status())
            .as("trùng biến hệ thống").isEqualTo(400);
        assertThat(api.put(c.adminToken, url, bands(band("gio chieu", "Sai", 7, 17, 1))).status())
            .as("tên biến sai định dạng").isEqualTo(400);
        assertThat(api.put(c.adminToken, url, bands(band("A", "Một", 7, 10, 1), band("A", "Hai", 12, 15, 1))).status())
            .as("trùng mã trong bậc").isEqualTo(400);
        assertThat(api.put(c.adminToken, url, bands(band("A", "Giờ sai", 25, 30, 1))).status())
            .as("giờ bắt đầu > 23").isEqualTo(400);
        assertThat(api.put(c.adminToken, url, bands(band("KPI_X", "Tiền tố KPI", 7, 10, 1))).status())
            .as("tiền tố KPI_ dành cho KPI").isEqualTo(400);
        assertThat(api.get(c.adminToken, url).expectOk().body()).as("lỗi không làm mất dữ liệu cũ").hasSize(2);
    }

    @Test
    @DisplayName("Ca 07:00–23:00: ô giờ 7..22 đủ 60'; lương theo khung của bậc ra 640.000; khung bỏ trống tính vào BAND_OUTSIDE_HOURS")
    @SuppressWarnings("unchecked")
    void hourSlotsAndPay() {
        var c = fixture.standardCompany();
        long grade = c.salaryGrades.get("NGAY300");
        jdbc.update("UPDATE salary_grades SET pay_type = 'HOURLY' WHERE id = ?", grade);
        String url = "/api/v1/salary-grades/" + grade + "/bands";

        long shiftId = api.post(c.adminToken, "/api/v1/shifts", new HashMap<>(Map.of(
            "code", "DAI", "name", "Ca dài", "startTime", "07:00", "endTime", "23:00"))).expectOk().id();
        c.shifts.put("DAI", shiftId);
        var e = c.emp(6);
        long sa = c.assign(e, "DAI", DAY);
        String token = c.tokenOf(e);
        clock.set(DAY.atTime(7, 0));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(DAY.atTime(23, 0));
        api.post(token, "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e.id(), "date", DAY.toString(), "shiftAssignmentId", sa)).expectOk();

        var att = attendanceRepository.findByEmployeeIdAndDate(e.id(), DAY).get(0);
        var h = att.readHourMinutes();
        assertThat(h).hasSize(16);
        for (int slot = 7; slot <= 22; slot++) assertThat(h.get(Integer.toString(slot))).as("ô " + slot).containsExactly(60, 0);

        api.put(c.adminToken, url, bands(band("GIO_NGAY", "Ngày", 7, 17, 30000), band("GIO_CHIEU", "Chiều tối", 17, 22, 50000),
            band("GIO_DEM", "Đêm", 22, 5, 90000))).expectOk();
        Payroll byTotal = payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T1").expressionGross("BAND_PAY").expressionNet("GROSS").build());
        assertThat(byTotal.getGrossSalary()).isEqualByComparingTo("640000");
        payrollRepository.deleteById(byTotal.getId());

        Payroll byVars = payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T2")
                .expressionGross("GIO_NGAY*GIO_NGAY_RATE + GIO_CHIEU*GIO_CHIEU_RATE + GIO_DEM*GIO_DEM_RATE + BAND_OUTSIDE_HOURS")
                .expressionNet("GROSS").build());
        assertThat(byVars.getGrossSalary()).isEqualByComparingTo("640000");
        payrollRepository.deleteById(byVars.getId());

        // bỏ khung đêm: giờ 22–23 nằm ngoài mọi khung → BAND_OUTSIDE_HOURS = 1, BAND_PAY chỉ còn 550.000
        api.put(c.adminToken, url, bands(band("GIO_NGAY", "Ngày", 7, 17, 30000), band("GIO_CHIEU", "Chiều tối", 17, 22, 50000))).expectOk();
        Payroll outside = payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T3").expressionGross("BAND_PAY + BAND_OUTSIDE_HOURS * 1000").expressionNet("GROSS").build());
        assertThat(outside.getGrossSalary()).isEqualByComparingTo("551000");
    }

    @Test
    @DisplayName("Đơn OT theo khoảng giờ: ô giờ tách đúng thường / OT từng giờ (07–16 thường, 16–17 OT trong ca, 17–23:30 OT ngoài ca)")
    void overtimeRangeSlots() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        String token = c.tokenOf(e);
        var company = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(company, s -> s.setAttendanceDayNightMode(true));
        companyRepository.save(company);

        long shiftId = api.post(c.adminToken, "/api/v1/shifts", new HashMap<>(Map.of(
            "code", "CNB", "name", "Ca ngày", "startTime", "07:00", "endTime", "17:00"))).expectOk().id();
        c.shifts.put("CNB", shiftId);
        long sa = c.assign(e, "CNB", DAY);

        clock.set(DAY.atTime(7, 0));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(DAY.atTime(17, 0));
        api.post(token, "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        long attId = attendanceRepository.findByEmployeeIdAndDate(e.id(), DAY).get(0).getId();

        var outRes = api.post(token, "/api/v1/attendance-requests", new HashMap<>(Map.of(
            "requestDate", DAY.toString(), "requestType", "CHECK_OUT", "requestedCheckOut", "23:30", "shiftAssignmentId", sa))).expectOk();
        long outReqId = outRes.body().isArray() ? outRes.body().get(0).path("id").asLong() : outRes.id();
        api.put(c.tokenOf(c.emp(1)), "/api/v1/attendance-requests/" + outReqId + "/approve", Map.of()).expectOk();

        Map<String, Object> req = new HashMap<>(Map.of("requestDate", DAY.toString(), "requestType", "OT", "shiftAssignmentId", sa));
        req.put("requestedOvertimeFrom", "16:00");
        req.put("requestedOvertimeTo", "23:30");
        var created = api.post(token, "/api/v1/attendance-requests", req).expectOk();
        long reqId = created.body().isArray() ? created.body().get(0).path("id").asLong() : created.id();
        api.put(c.tokenOf(c.emp(1)), "/api/v1/attendance-requests/" + reqId + "/approve", Map.of()).expectOk();
        clock.set(DAY.plusDays(1).atTime(9, 0));
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of("attendanceId", attId)).expectOk();

        var h = attendanceRepository.findById(attId).orElseThrow().readHourMinutes();
        for (int slot = 7; slot <= 15; slot++) assertThat(h.get(Integer.toString(slot))).as("ô " + slot).containsExactly(60, 0);
        assertThat(h.get("16")).containsExactly(0, 60);
        for (int slot = 17; slot <= 22; slot++) assertThat(h.get(Integer.toString(slot))).as("ô " + slot).containsExactly(0, 60);
        assertThat(h.get("23")).containsExactly(0, 30);
        assertThat(h.values().stream().mapToInt(m -> m[0]).sum()).isEqualTo(540);
        assertThat(h.values().stream().mapToInt(m -> m[1]).sum()).isEqualTo(450);
    }

    @Test
    @DisplayName("Bù ô giờ cho công đã duyệt cũ: dry-run không ghi, chạy thật dựng lại đúng, chạy lại không đổi, nhân viên không có quyền")
    void backfill() {
        var c = fixture.standardCompany();
        long shiftId = api.post(c.adminToken, "/api/v1/shifts", new HashMap<>(Map.of(
            "code", "CN", "name", "Ca ngày", "startTime", "07:00", "endTime", "17:00"))).expectOk().id();
        c.shifts.put("CN", shiftId);
        var e = c.emp(6);
        c.assign(e, "CN", DAY);
        long attId = api.post(c.adminToken, "/api/v1/attendances/override",
            Map.of("employeeId", e.id(), "date", DAY.toString())).expectOk().body().path("attendanceId").asLong();
        api.patch(c.adminToken, "/api/v1/attendances/" + attId + "/override",
            new HashMap<>(Map.of("overrideCheckIn", "07:00", "overrideCheckOut", "17:00"))).expectOk();
        clock.set(DAY.plusDays(1).atTime(9, 0));
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of("attendanceId", attId)).expectOk();
        var original = attendanceRepository.findById(attId).orElseThrow().readHourMinutes();
        assertThat(original).as("giờ sửa tay vẫn chia ô").hasSize(10);

        jdbc.update("UPDATE attendances SET snap_hour_minutes = NULL WHERE id = ?", attId);   // giả lập công duyệt trước V95
        Map<String, Object> body = new HashMap<>(Map.of("from", DAY.toString(), "to", DAY.toString()));
        assertThat(api.post(c.tokenOf(e), "/api/v1/attendances/backfill-hour-minutes", body).status()).as("nhân viên không có quyền").isEqualTo(403);

        Map<String, Object> dry = new HashMap<>(body);
        dry.put("dryRun", true);
        var dryRes = api.post(c.adminToken, "/api/v1/attendances/backfill-hour-minutes", dry).expectOk().body();
        assertThat(dryRes.path("written").asInt()).isEqualTo(1);
        assertThat(attendanceRepository.findById(attId).orElseThrow().readHourMinutes()).as("dry-run không ghi").isEmpty();

        var real = api.post(c.adminToken, "/api/v1/attendances/backfill-hour-minutes", body).expectOk().body();
        assertThat(real.path("written").asInt()).isEqualTo(1);
        var rebuilt = attendanceRepository.findById(attId).orElseThrow().readHourMinutes();
        assertThat(rebuilt.keySet()).isEqualTo(original.keySet());
        rebuilt.forEach((k, v) -> assertThat(v).as("ô " + k).containsExactly(original.get(k)));

        var again = api.post(c.adminToken, "/api/v1/attendances/backfill-hour-minutes", body).expectOk().body();
        assertThat(again.path("written").asInt()).isZero();
        assertThat(again.path("alreadyHasHours").asInt()).isEqualTo(1);
    }
}
