package com.bosskin.it.payroll;

import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import com.bosskin.service.payroll.FormulaValidationService;
import com.bosskin.service.calendar.WorkCalendarService;

import static org.assertj.core.api.Assertions.assertThat;

/** Công thức lương dùng chung một cách kiểm tra / một danh mục biến / một cách tính công chuẩn. */
class FormulaConsistencyTest extends IntegrationTest {

    @Autowired CompanyRepository companyRepository;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired SalaryGradeRepository gradeRepository;

    @Autowired com.bosskin.service.calendar.WorkCalendarService workCalendarService;

    /**
     * Biểu đồ 90 ngày của Tổng quan tính theo ngày THẬT của máy (CompanyZone.today()), không theo clock giả của test
     * → ngày công phải luôn nằm trong 89 ngày gần nhất: ngày làm việc đầu tiên (T2–T6, không lễ) từ mùng 10 của tháng trước (cách ~20–60 ngày).
     */
    private LocalDate recentWorkday(Long companyId) {
        LocalDate d = com.bosskin.core.CompanyZone.today().minusMonths(1).withDayOfMonth(10);
        var cal = workCalendarService.view(companyId, d, d.plusDays(14));
        while (d.getDayOfWeek().getValue() > 5 || cal.isOff(null, d)) d = d.plusDays(1);
        return d;
    }

    private Map<String, Object> variable(String name, String expression) {
        return new HashMap<>(Map.of("name", name, "label", name, "expression", expression));
    }

    @Test
    @DisplayName("Tên biến hệ thống bị chặn (kể cả biến trước đây 'ẩn'); bảo hiểm / thuế được định nghĩa lại và chỉ hiện một dòng")
    void variableNames() {
        var c = fixture.standardCompany();
        for (String n : new String[]{"BONUS", "OTHER_DEDUCTIONS", "ALLOWANCE_MANUAL", "PAID_LEAVE_DAYS", "UNPAID_LEAVE_DAYS", "DAY_HOURS"}) {
            var r = api.post(c.adminToken, "/api/v1/formula-variables", variable(n, "1000"));
            assertThat(r.status()).as(n).isEqualTo(400);
            assertThat(r.body().path("message").asString()).as(n).startsWith("error.variable.name_system");
        }

        var all = api.get(c.adminToken, "/api/v1/formula-variables/all").expectOk().body();
        int systemShown = 0;
        for (var v : all) if (v.path("name").asString().equals("PAID_LEAVE_DAYS") && v.path("scope").asString().equals("SYSTEM")) systemShown++;
        assertThat(systemShown).as("PAID_LEAVE_DAYS hiện ở danh sách biến hệ thống").isEqualTo(1);

        api.post(c.adminToken, "/api/v1/formula-variables", variable("PIT", "123")).expectOk();   // công ty tự định nghĩa lại thuế
        all = api.get(c.adminToken, "/api/v1/formula-variables/all").expectOk().body();
        int pit = 0;
        String scope = "";
        for (var v : all) if (v.path("name").asString().equals("PIT")) { pit++; scope = v.path("scope").asString(); }
        assertThat(pit).as("PIT chỉ còn bản của công ty").isEqualTo(1);
        assertThat(scope).isEqualTo("GLOBAL");
    }

    @Test
    @DisplayName("Kiểm tra công thức: màn 'kiểm tra' và lúc lưu cho cùng một lỗi (một FormulaValidationService)")
    void validateAndSaveAgree() {
        var c = fixture.standardCompany();
        Map<String, Object> bad = new HashMap<>(Map.of("expressionGross", "BIEN_LA + 1", "expressionNet", "GROSS"));
        var check = api.post(c.adminToken, "/api/v1/salary-formulas/validate", bad).expectOk().body();
        assertThat(check.path("valid").asBoolean()).isFalse();
        String gross = check.path("errorsGross").get(0).asString();
        assertThat(gross).contains("BIEN_LA");

        Map<String, Object> save = new HashMap<>(Map.of("salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Sai",
            "effectiveDate", "2026-01-01", "expressionGross", "BIEN_LA + 1", "expressionNet", "GROSS"));
        var saved = api.post(c.adminToken, "/api/v1/salary-formulas", save);
        assertThat(saved.status()).isEqualTo(400);
        assertThat(saved.body().path("message").asString()).startsWith("error.formula.invalid|").contains(gross);

        // biến Global: cùng một cách kiểm tra ở "kiểm tra" và lúc lưu
        var checkVar = api.post(c.adminToken, "/api/v1/formula-variables/validate", new HashMap<>(Map.of("name", "HE_SO", "expression", "KHONG_CO + 1"))).expectOk().body();
        assertThat(checkVar.path("valid").asBoolean()).isFalse();
        var savedVar = api.post(c.adminToken, "/api/v1/formula-variables", variable("HE_SO", "KHONG_CO + 1"));
        assertThat(savedVar.status()).isEqualTo(400);
        assertThat(savedVar.body().path("message").asString()).contains(checkVar.path("errors").get(0).asString());
    }

    @Test
    @DisplayName("Tổng quan ước tính chi phí bậc lương tháng theo CÙNG công chuẩn với phiếu lương (công chuẩn của kỳ tính theo lịch, không phải 22 cố định)")
    void dashboardUsesPayrollStandardDays() {
        var c = fixture.standardCompany();
        var company = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(company, s -> s.setStandardDaysFromCalendar(true));
        companyRepository.save(company);
        final LocalDate DAY = recentWorkday(c.id);
        // công chuẩn kỳ lương chứa DAY theo lịch làm việc của công ty (cùng hàm với phiếu lương)
        var period = com.bosskin.core.PayrollPeriod.containing(DAY, com.bosskin.core.HrmCompany.of(company).getPayrollCutoffDay());
        double stdDays = com.bosskin.service.calendar.WorkCalendarService.standardDaysOf(company,
            workCalendarService.view(c.id, period.from(), period.to()), null, period.from(), period.to(), false).doubleValue();
        assertThat(stdDays).as("công chuẩn theo lịch của kỳ").isGreaterThan(0);

        long gradeId = api.post(c.adminToken, "/api/v1/salary-grades", new HashMap<>(Map.of(
            "code", "THANG21", "name", "Lương tháng", "payType", "MONTHLY", "baseRate", 21000000))).expectOk().id();
        var e = c.emp(6);
        var emp = employeeRepository.findById(e.id()).orElseThrow();
        emp.setSalaryGrade(gradeRepository.findById(gradeId).orElseThrow());
        employeeRepository.save(emp);

        long sa = c.assign(e, "HC", DAY);
        clock.set(DAY.atTime(7, 55));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(DAY.atTime(17, 5));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of("employeeId", e.id(), "date", DAY.toString(), "shiftAssignmentId", sa)).expectOk();

        var dash = api.get(c.adminToken, "/api/v1/dashboard/analytics?from=" + DAY + "&to=" + DAY).expectOk().body();
        double hours = 0, cost = -1;
        for (var day : dash.path("attendanceTrend")) {
            if (!day.path("date").asString().equals(DAY.toString())) continue;
            for (var g : day.path("gradeBreakdown")) {
                if (g.path("salaryGradeId").asLong() == gradeId) { hours = g.path("totalHours").asDouble(); cost = g.path("estimatedCost").asDouble(); }
            }
        }
        assertThat(hours).as("giờ công đã duyệt của bậc lương tháng").isGreaterThan(0);
        assertThat(cost).isEqualTo(Math.round(21000000.0 / stdDays / 8 * hours));
        if (stdDays != 22) assertThat(cost).as("không còn dùng 22 ngày cố định").isNotEqualTo(Math.round(21000000.0 / 22 / 8 * hours));
    }

    @Test
    @DisplayName("Tổng quan: chi phí theo ngày chạy ĐÚNG công thức lương của bậc (lương theo ngày công), phần cố định theo kỳ không bị tính lặp mỗi ngày")
    void dashboardCostFollowsPayrollFormula() {
        var c = fixture.standardCompany();
        final LocalDate DAY = recentWorkday(c.id);
        long gradeId = api.post(c.adminToken, "/api/v1/salary-grades", new HashMap<>(Map.of(
            "code", "THANG30", "name", "Lương tháng 30", "payType", "MONTHLY", "baseRate", 6000000))).expectOk().id();
        // công thức chia 30, cộng thêm khoản cố định 1.000.000 / kỳ — khoản cố định không được vào chi phí của từng ngày
        api.post(c.adminToken, "/api/v1/salary-formulas", new HashMap<>(Map.of(
            "salaryGradeId", gradeId, "name", "Theo ngày công", "effectiveDate", "2026-01-01",
            "expressionGross", "PRESENT_DAYS * (BASE_RATE / 30) + 1000000", "expressionNet", "GROSS"))).expectOk();
        var e = c.emp(6);
        var emp = employeeRepository.findById(e.id()).orElseThrow();
        emp.setSalaryGrade(gradeRepository.findById(gradeId).orElseThrow());
        employeeRepository.save(emp);

        long sa = c.assign(e, "HC", DAY);
        clock.set(DAY.atTime(7, 55));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(DAY.atTime(17, 5));
        api.post(c.tokenOf(e), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of("employeeId", e.id(), "date", DAY.toString(), "shiftAssignmentId", sa)).expectOk();

        var dash = api.get(c.adminToken, "/api/v1/dashboard/analytics?from=" + DAY + "&to=" + DAY).expectOk().body();
        double cost = -1;
        for (var day : dash.path("attendanceTrend")) {
            if (!day.path("date").asString().equals(DAY.toString())) continue;
            for (var g : day.path("gradeBreakdown")) {
                if (g.path("salaryGradeId").asLong() == gradeId) cost = g.path("estimatedCost").asDouble();
            }
        }
        assertThat(cost).as("6.000.000 / 30 cho một ngày có mặt, không cộng khoản cố định 1.000.000").isEqualTo(200_000d);
    }

    @Test
    @DisplayName("Tổng quan → Phân tích theo khoảng ngày: trả đúng khoảng đã chọn, quá 93 ngày / ngược ngày bị từ chối")
    void analyticsRange() {
        var c = fixture.newCompany();
        var ok = api.get(c.adminToken, "/api/v1/dashboard/analytics?from=2026-11-01&to=2026-11-07").expectOk().body();
        assertThat(ok.path("from").asString()).isEqualTo("2026-11-01");
        assertThat(ok.path("to").asString()).isEqualTo("2026-11-07");
        var tooLong = api.get(c.adminToken, "/api/v1/dashboard/analytics?from=2026-01-01&to=2026-12-31");
        assertThat(tooLong.status()).isEqualTo(400);
        assertThat(tooLong.raw()).contains("error.dashboard.range_too_long|93");
        var reversed = api.get(c.adminToken, "/api/v1/dashboard/analytics?from=2026-11-07&to=2026-11-01");
        assertThat(reversed.status()).isEqualTo(400);
        assertThat(reversed.raw()).contains("error.dashboard.invalid_range");
    }
}
