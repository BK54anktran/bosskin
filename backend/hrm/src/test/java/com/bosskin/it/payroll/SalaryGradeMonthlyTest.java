package com.bosskin.it.payroll;

import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.service.payroll.PayrollService;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Bậc lương theo tháng (V47): BASE_RATE = lương cả tháng, đơn giá ngày = BASE_RATE / STANDARD_WORK_DAYS (22). */
class SalaryGradeMonthlyTest extends IntegrationTest {

    @Autowired PayrollService payrollService;

    private static final LocalDate NOV_2 = LocalDate.of(2026, 11, 2); // thứ Hai
    private static final String MONTHLY_GROSS =
        "ROUND(MIN(BASE_RATE, BASE_RATE / STANDARD_WORK_DAYS * (PRESENT_DAYS + PAID_LEAVE_DAYS)))";

    private void workFullDay(Fixture.TestCompany c, Fixture.Emp e, LocalDate day) {
        long sa = c.assign(e, "HC", day);
        String token = c.tokenOf(e);
        clock.set(day.atTime(7, 55));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(day.atTime(17, 2));
        api.post(token, "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e.id(), "date", day.toString(), "shiftAssignmentId", sa)).expectOk();
    }

    private String payTypeOf(Fixture.TestCompany c, long id) {
        for (var g : api.get(c.adminToken, "/api/v1/salary-grades").expectOk().body()) {
            if (g.path("id").asLong() == id) return g.path("payType").asString();
        }
        throw new AssertionError("Không thấy bậc lương " + id);
    }

    private SalaryFormula formula(String gross) {
        return SalaryFormula.builder().name("Tháng").expressionGross(gross).expressionNet("GROSS").build();
    }

    @Test
    @DisplayName("Tạo / sửa bậc MONTHLY; giá trị loại tính không hợp lệ bị từ chối")
    void createUpdateAndFilterMonthlyGrade() {
        var c = fixture.standardCompany();
        long id = c.createSalaryGrade("THANG1", "MONTHLY", 22_000_000);

        assertThat(payTypeOf(c, id)).isEqualTo("MONTHLY");

        api.put(c.adminToken, "/api/v1/salary-grades/" + id, Map.of("payType", "HOURLY")).expectOk();
        assertThat(payTypeOf(c, id)).isEqualTo("HOURLY");
        api.put(c.adminToken, "/api/v1/salary-grades/" + id, Map.of("payType", "MONTHLY")).expectOk();
        assertThat(payTypeOf(c, id)).isEqualTo("MONTHLY");

        assertThat(api.put(c.adminToken, "/api/v1/salary-grades/" + id, Map.of("payType", "YEARLY")).status())
            .isEqualTo(400);
    }

    @Test
    @DisplayName("Lương tháng: 3 ngày công / 22 công chuẩn → 3.000.000; không có công → 0; phiếu lưu payType MONTHLY")
    void monthlyGrade_proratesByStandardDays() {
        var c = fixture.standardCompany();
        c.createSalaryGrade("THANG1", "MONTHLY", 22_000_000);
        var e = c.emp(6);
        c.setSalaryGrade(e, "THANG1");
        for (int i = 0; i < 3; i++) workFullDay(c, e, NOV_2.plusDays(i));

        Payroll p = payrollService.generatePayrollWithFormula(e.id(), 2026, 11, formula(MONTHLY_GROSS));

        assertThat(p.getPayType()).isEqualTo("MONTHLY");
        assertThat(p.getPresentDays()).isEqualTo(3);
        assertThat(p.getGrossSalary()).isEqualByComparingTo("3000000");
    }

    @Test
    @DisplayName("Lương tháng: người không có công nào → 0, không vượt lương tháng")
    void monthlyGrade_noAttendanceIsZero() {
        var c = fixture.standardCompany();
        c.createSalaryGrade("THANG1", "MONTHLY", 22_000_000);
        var e = c.emp(7);
        c.setSalaryGrade(e, "THANG1");

        Payroll p = payrollService.generatePayrollWithFormula(e.id(), 2026, 11, formula(MONTHLY_GROSS));

        assertThat(p.getGrossSalary()).isEqualByComparingTo("0");
    }
}
