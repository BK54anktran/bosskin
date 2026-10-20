package com.bosskin.it;

import com.bosskin.entity.Attendance;
import com.bosskin.entity.Payroll;
import com.bosskin.entity.SalaryFormula;
import com.bosskin.repository.AttendanceRepository;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.service.PayrollService;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V38: khung giờ tính công, đơn giá theo khung ở bậc lương, biến công thức. */
class TimeBandTest extends IntegrationTest {

    @Autowired PayrollService payrollService;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired CompanyRepository companyRepository;
    @Autowired com.bosskin.repository.PayrollRepository payrollRepository;

    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    private Map<String, Object> band(String code, String name, String from, String to) {
        return new HashMap<>(Map.of("code", code, "name", name, "startTime", from, "endTime", to));
    }

    @Test
    @DisplayName("Tính năng tắt → 403; khung chồng giờ / trùng biến hệ thống bị từ chối; chỉ Admin quản lý")
    void gatingAndValidation() {
        var c = fixture.standardCompany();
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("GIO_NGAY", "Ngày", "07:00", "17:00")).status())
            .as("công tắc công ty tắt").isEqualTo(403);

        var company = companyRepository.findById(c.id).orElseThrow();
        company.setTimeBandEnabled(true);
        companyRepository.save(company);

        assertThat(api.post(c.tokenOf(c.emp(6)), "/api/v1/time-bands", band("GIO_NGAY", "Ngày", "07:00", "17:00")).status())
            .as("nhân viên không có quyền").isEqualTo(403);
        api.post(c.adminToken, "/api/v1/time-bands", band("GIO_NGAY", "Ngày", "07:00", "17:00")).expectOk();
        api.post(c.adminToken, "/api/v1/time-bands", band("GIO_DEM", "Đêm", "22:00", "05:00")).expectOk();

        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("TRUNG", "Chồng", "16:00", "18:00")).status())
            .as("chồng khung ngày").isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("RACH", "Chồng đêm", "03:00", "06:00")).status())
            .as("chồng khung qua nửa đêm").isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("DAY_HOURS", "Trùng", "18:00", "19:00")).status())
            .as("trùng biến hệ thống").isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("gio chieu", "Sai tên", "18:00", "19:00")).status())
            .as("tên biến sai định dạng").isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("GIO_NGAY", "Trùng mã", "18:00", "19:00")).status())
            .as("trùng mã").isEqualTo(409);
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("GIO_NGAY_OT", "Đụng biến dẫn xuất", "18:00", "19:00")).status())
            .as("trùng biến dẫn xuất").isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/time-bands", band("KHONG", "Rỗng", "18:00", "18:00")).status())
            .as("khung dài 0 phút").isEqualTo(400);
    }

    @Test
    @DisplayName("Ca 07:00–23:00: chia 10h / 5h / 1h theo 3 khung, đơn giá ở bậc lương, BAND_PAY và biến riêng ra 640.000")
    void splitApproveAndPay() {
        var c = fixture.standardCompany();
        var company = companyRepository.findById(c.id).orElseThrow();
        company.setTimeBandEnabled(true);
        companyRepository.save(company);

        long ngay = api.post(c.adminToken, "/api/v1/time-bands", band("GIO_NGAY", "Ngày", "07:00", "17:00")).expectOk().id();
        long chieu = api.post(c.adminToken, "/api/v1/time-bands", band("GIO_CHIEU", "Chiều tối", "17:00", "22:00")).expectOk().id();
        long dem = api.post(c.adminToken, "/api/v1/time-bands", band("GIO_DEM", "Đêm", "22:00", "05:00")).expectOk().id();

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

        Attendance a = attendanceRepository.findByEmployeeIdAndDate(e.id(), DAY).get(0);
        var m = a.readBandMinutes();
        assertThat(m.get("GIO_NGAY")).containsExactly(600, 0);
        assertThat(m.get("GIO_CHIEU")).containsExactly(300, 0);
        assertThat(m.get("GIO_DEM")).containsExactly(60, 0);

        long grade = c.salaryGrades.get("NGAY300");
        assertThat(api.get(c.adminToken, "/api/v1/salary-grades/" + grade + "/band-rates").expectOk().body()).hasSize(3);
        api.put(c.adminToken, "/api/v1/salary-grades/" + grade + "/band-rates", Map.of("rates", List.of(
            Map.of("bandId", ngay, "rate", 30000), Map.of("bandId", chieu, "rate", 50000), Map.of("bandId", dem, "rate", 90000))))
            .expectOk();

        Payroll byTotal = payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T1").expressionGross("BAND_PAY").expressionNet("GROSS").build());
        assertThat(byTotal.getGrossSalary()).isEqualByComparingTo("640000");
        payrollRepository.deleteById(byTotal.getId());   // một phiếu / NV / kỳ

        Payroll byVars = payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T2")
                .expressionGross("GIO_NGAY*GIO_NGAY_RATE + GIO_CHIEU*GIO_CHIEU_RATE + GIO_DEM*GIO_DEM_RATE + GIO_DEM_OT")
                .expressionNet("GROSS").build());
        assertThat(byVars.getGrossSalary()).isEqualByComparingTo("640000");
        payrollRepository.deleteById(byVars.getId());

        // Khung ngừng dùng: công đã duyệt giữ nguyên, biến vẫn có (công thức cũ không vỡ)
        api.put(c.adminToken, "/api/v1/time-bands/" + dem, new HashMap<>(Map.of(
            "name", "Đêm", "startTime", "22:00", "endTime", "05:00", "active", false))).expectOk();
        Payroll afterOff = payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T3").expressionGross("BAND_PAY + GIO_DEM").expressionNet("GROSS").build());
        assertThat(afterOff.getGrossSalary()).isEqualByComparingTo("640001"); // 640000 + 1 giờ khung đêm
    }

    @Test
    @DisplayName("Giờ sửa tay (không có chấm thật) vẫn chia khung; công duyệt TRƯỚC khi có khung thì không có giờ khung, 'Tính lại giờ theo khung' thì có")
    void overrideAndApprovedBeforeBands() {
        var c = fixture.standardCompany();
        var company = companyRepository.findById(c.id).orElseThrow();
        company.setTimeBandEnabled(true);
        companyRepository.save(company);

        long shiftId = api.post(c.adminToken, "/api/v1/shifts", new HashMap<>(Map.of(
            "code", "CN", "name", "Ca ngày", "startTime", "07:00", "endTime", "17:00"))).expectOk().id();
        c.shifts.put("CN", shiftId);
        var e = c.emp(6);
        c.assign(e, "CN", DAY);
        long attId = api.post(c.adminToken, "/api/v1/attendances/override",
            Map.of("employeeId", e.id(), "date", DAY.toString())).expectOk().body().path("attendanceId").asLong();
        api.patch(c.adminToken, "/api/v1/attendances/" + attId + "/override",
            new HashMap<>(Map.of("overrideCheckIn", "07:00", "overrideCheckOut", "17:00"))).expectOk();

        // duyệt khi CHƯA có khung nào → không có giờ theo khung
        clock.set(DAY.plusDays(1).atTime(9, 0));
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of("attendanceId", attId)).expectOk();
        assertThat(attendanceRepository.findById(attId).orElseThrow().isApproved()).isTrue();
        assertThat(attendanceRepository.findById(attId).orElseThrow().readBandMinutes()).isEmpty();

        // tạo khung rồi "Tính lại giờ theo khung" cho công đã duyệt → có giờ khung (kể cả khi chỉ có giờ sửa tay)
        long ngay = api.post(c.adminToken, "/api/v1/time-bands", band("GIO_NGAY", "Ngày", "07:00", "17:00")).expectOk().id();
        var recalc = api.post(c.adminToken, "/api/v1/attendances/recalculate-bands", Map.of(
            "from", DAY.toString(), "to", DAY.toString())).expectOk().body();
        assertThat(recalc.path("recalculated").asInt()).isEqualTo(1);
        assertThat(api.post(c.tokenOf(c.emp(6)), "/api/v1/attendances/recalculate-bands", Map.of(
            "from", DAY.toString(), "to", DAY.toString())).status()).as("nhân viên không có quyền").isEqualTo(403);
        var att2 = attendanceRepository.findById(attId).orElseThrow();
        var m = att2.readBandMinutes();
        assertThat(m.get("GIO_NGAY")).containsExactly(600, 0);
    }
}
