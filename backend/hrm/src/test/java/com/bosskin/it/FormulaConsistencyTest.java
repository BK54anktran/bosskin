package com.bosskin.it;

import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.EmployeeRepository;
import com.bosskin.repository.SalaryGradeRepository;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Công thức lương dùng chung một cách kiểm tra / một danh mục biến / một cách tính công chuẩn. */
class FormulaConsistencyTest extends IntegrationTest {

    @Autowired CompanyRepository companyRepository;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired SalaryGradeRepository gradeRepository;

    // biểu đồ 90 ngày của Tổng quan tính theo ngày THẬT của máy → chọn ngày trong quá khứ; 08/2026 có 21 ngày làm việc theo lịch (không lễ), khác 22 cố định
    private static final LocalDate DAY = LocalDate.of(2026, 8, 10);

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
            assertThat(r.body().path("message").asText()).as(n).startsWith("error.variable.name_system");
        }

        var all = api.get(c.adminToken, "/api/v1/formula-variables/all").expectOk().body();
        int systemShown = 0;
        for (var v : all) if (v.path("name").asText().equals("PAID_LEAVE_DAYS") && v.path("scope").asText().equals("SYSTEM")) systemShown++;
        assertThat(systemShown).as("PAID_LEAVE_DAYS hiện ở danh sách biến hệ thống").isEqualTo(1);

        api.post(c.adminToken, "/api/v1/formula-variables", variable("PIT", "123")).expectOk();   // công ty tự định nghĩa lại thuế
        all = api.get(c.adminToken, "/api/v1/formula-variables/all").expectOk().body();
        int pit = 0;
        String scope = "";
        for (var v : all) if (v.path("name").asText().equals("PIT")) { pit++; scope = v.path("scope").asText(); }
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
        String gross = check.path("errorsGross").get(0).asText();
        assertThat(gross).contains("BIEN_LA");

        Map<String, Object> save = new HashMap<>(Map.of("salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Sai",
            "effectiveDate", "2026-01-01", "expressionGross", "BIEN_LA + 1", "expressionNet", "GROSS"));
        var saved = api.post(c.adminToken, "/api/v1/salary-formulas", save);
        assertThat(saved.status()).isEqualTo(400);
        assertThat(saved.body().path("message").asText()).startsWith("error.formula.invalid|").contains(gross);

        // biến Global: cùng một cách kiểm tra ở "kiểm tra" và lúc lưu
        var checkVar = api.post(c.adminToken, "/api/v1/formula-variables/validate", new HashMap<>(Map.of("name", "HE_SO", "expression", "KHONG_CO + 1"))).expectOk().body();
        assertThat(checkVar.path("valid").asBoolean()).isFalse();
        var savedVar = api.post(c.adminToken, "/api/v1/formula-variables", variable("HE_SO", "KHONG_CO + 1"));
        assertThat(savedVar.status()).isEqualTo(400);
        assertThat(savedVar.body().path("message").asText()).contains(checkVar.path("errors").get(0).asText());
    }

    @Test
    @DisplayName("Tổng quan ước tính chi phí bậc lương tháng theo CÙNG công chuẩn với phiếu lương (08/2026 theo lịch = 21 ngày, không phải 22 cố định)")
    void dashboardUsesPayrollStandardDays() {
        var c = fixture.standardCompany();
        var company = companyRepository.findById(c.id).orElseThrow();
        com.bosskin.core.HrmCompany.update(company, s -> s.setStandardDaysFromCalendar(true));
        companyRepository.save(company);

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

        var dash = api.get(c.adminToken, "/api/v1/dashboard/analytics?year=2026").expectOk().body();
        double hours = 0, cost = -1;
        for (var day : dash.path("attendanceTrend")) {
            if (!day.path("date").asText().equals(DAY.toString())) continue;
            for (var g : day.path("gradeBreakdown")) {
                if (g.path("salaryGradeId").asLong() == gradeId) { hours = g.path("totalHours").asDouble(); cost = g.path("estimatedCost").asDouble(); }
            }
        }
        assertThat(hours).as("giờ công đã duyệt của bậc lương tháng").isGreaterThan(0);
        assertThat(cost).isEqualTo(Math.round(21000000.0 / 21 / 8 * hours));
        assertThat(cost).as("không còn dùng 22 ngày cố định").isNotEqualTo(Math.round(21000000.0 / 22 / 8 * hours));
    }
}
