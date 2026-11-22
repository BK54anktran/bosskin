package com.bosskin.it.payroll;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Biến tổng của ba mục trong công thức lương: TOTAL_INCOME, TOTAL_ALLOWANCE, TOTAL_DEDUCTION_ITEMS. */
class PayrollGroupTotalsTest extends IntegrationTest {

    private static Map<String, Object> item(String label, String expr, int order) {
        return Map.of("label", label, "expression", expr, "sortOrder", order);
    }

    private Map<String, Object> body(Fixture c, String gross, String net, Map<String, Object> income, Map<String, Object> allowance, Map<String, Object> deduction) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("salaryGradeId", c.grade());
        b.put("name", "Tổng mục " + System.nanoTime());
        b.put("effectiveDate", "2026-01-01");
        b.put("expressionGross", gross);
        b.put("expressionNet", net);
        b.put("incomeVars", income);
        b.put("allowanceVars", allowance);
        b.put("deductionVars", deduction);
        return b;
    }

    private record Fixture(com.bosskin.support.Fixture.TestCompany c) {
        long grade() { return c.salaryGrades.get("NGAY300"); }
    }

    @Test
    @DisplayName("TOTAL_INCOME / TOTAL_ALLOWANCE cộng vào GROSS, TOTAL_DEDUCTION_ITEMS trừ ở NET; thêm dòng không phải sửa công thức")
    void totalsAreUsableInFormulas() {
        var c = fixture.standardCompany();
        var f = new Fixture(c);
        var e = c.emp(6);
        String accountant = c.tokenOf(c.emp(2));
        Map<String, Object> income = Map.of("INC_A", item("Thu nhập A", "1000000", 0), "INC_B", item("Thu nhập B", "500000", 1));
        Map<String, Object> allowance = Map.of("ALW_X", item("Trợ cấp X", "300000", 0));
        Map<String, Object> deduction = Map.of("DED_1", item("Khấu trừ 1", "200000", 0), "DED_2", item("Khấu trừ 2", "50000", 1));

        long id = api.post(c.adminToken, "/api/v1/salary-formulas", body(f,
            "10000000 + TOTAL_INCOME + TOTAL_ALLOWANCE", "GROSS - TOTAL_DEDUCTION_ITEMS", income, allowance, deduction)).expectOk().id();
        api.post(accountant, "/api/v1/payrolls/generate", Map.of(
            "employeeId", e.id(), "year", 2026, "month", 11, "formulaId", id)).expectOk();
        var p = api.get(accountant, "/api/v1/payrolls/by-employee/" + e.id()).expectOk().body().get(0);
        assertThat(p.path("grossSalary").asDouble()).isEqualTo(11_800_000d);
        assertThat(p.path("netSalary").asDouble()).isEqualTo(11_550_000d);
    }

    @Test
    @DisplayName("Mục rỗng cho tổng 0; TOTAL_DEDUCTION_ITEMS dùng ở GROSS / dòng thu nhập bị từ chối khi lưu")
    void emptyGroupsAndInvalidUsage() {
        var c = fixture.standardCompany();
        var f = new Fixture(c);
        var e = c.emp(7);
        String accountant = c.tokenOf(c.emp(2));
        long ok = api.post(c.adminToken, "/api/v1/salary-formulas", body(f,
            "5000000 + TOTAL_INCOME + TOTAL_ALLOWANCE", "GROSS - TOTAL_DEDUCTION_ITEMS", Map.of(), Map.of(), Map.of())).expectOk().id();
        api.post(accountant, "/api/v1/payrolls/generate", Map.of(
            "employeeId", e.id(), "year", 2026, "month", 11, "formulaId", ok)).expectOk();
        var p = api.get(accountant, "/api/v1/payrolls/by-employee/" + e.id()).expectOk().body().get(0);
        assertThat(p.path("grossSalary").asDouble()).isEqualTo(5_000_000d);
        assertThat(p.path("netSalary").asDouble()).isEqualTo(5_000_000d);

        var inGross = api.post(c.adminToken, "/api/v1/salary-formulas", body(f,
            "5000000 + TOTAL_DEDUCTION_ITEMS", "GROSS", Map.of(), Map.of(), Map.of()));
        assertThat(inGross.status()).isEqualTo(400);

        var inIncome = api.post(c.adminToken, "/api/v1/salary-formulas", body(f,
            "5000000", "GROSS", Map.of("INC_A", item("A", "TOTAL_INCOME * 2", 0)), Map.of(), Map.of()));
        assertThat(inIncome.status()).isEqualTo(400);

        // khoản khấu trừ được dùng TOTAL_INCOME (tính % thu nhập)
        long pct = api.post(c.adminToken, "/api/v1/salary-formulas", body(f,
            "5000000 + TOTAL_INCOME", "GROSS - TOTAL_DEDUCTION_ITEMS", Map.of("INC_A", item("A", "1000000", 0)), Map.of(),
            Map.of("DED_PCT", item("Quỹ 10% thu nhập", "TOTAL_INCOME * 0.1", 0)))).expectOk().id();
        api.post(accountant, "/api/v1/payrolls/generate", Map.of(
            "employeeId", c.emp(8).id(), "year", 2026, "month", 11, "formulaId", pct)).expectOk();
        var q = api.get(accountant, "/api/v1/payrolls/by-employee/" + c.emp(8).id()).expectOk().body().get(0);
        assertThat(q.path("grossSalary").asDouble()).isEqualTo(6_000_000d);
        assertThat(q.path("netSalary").asDouble()).isEqualTo(5_900_000d);
        assertThat(List.of(1)).hasSize(1);
    }

    @Test
    @DisplayName("Thêm nhanh khoản vào một phiếu nháp: chỉ phiếu đó đổi, cộng vào biến tổng, giữ khi tính lại, xoá được; phiếu đã duyệt bị chặn")
    void manualItemsOnSinglePayslip() {
        var c = fixture.standardCompany();
        var f = new Fixture(c);
        String accountant = c.tokenOf(c.emp(2));
        long id = api.post(c.adminToken, "/api/v1/salary-formulas", body(f,
            "10000000 + TOTAL_INCOME + TOTAL_ALLOWANCE", "GROSS - TOTAL_DEDUCTION_ITEMS",
            Map.of(), Map.of("ALW_X", item("Trợ cấp X", "300000", 0)), Map.of())).expectOk().id();
        var a = c.emp(6);
        var b = c.emp(7);
        for (var e : List.of(a, b)) {
            api.post(accountant, "/api/v1/payrolls/generate", Map.of(
                "employeeId", e.id(), "year", 2026, "month", 11, "formulaId", id)).expectOk();
        }
        long pa = api.get(accountant, "/api/v1/payrolls/by-employee/" + a.id()).expectOk().body().get(0).path("id").asLong();
        long pb = api.get(accountant, "/api/v1/payrolls/by-employee/" + b.id()).expectOk().body().get(0).path("id").asLong();

        // Trợ cấp +500.000 và khấu trừ 120.000 chỉ cho phiếu của A
        var r1 = api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "ALLOWANCE", "name", "CTN", "label", "Chi tiêu ngoài", "amount", 500000)).expectOk().body();
        assertThat(r1.path("grossSalary").asDouble()).isEqualTo(10_800_000d);
        var r2 = api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "DEDUCTION", "name", "TAM_UNG", "label", "Tạm ứng", "amount", 120000)).expectOk().body();
        assertThat(r2.path("netSalary").asDouble()).isEqualTo(10_680_000d);
        assertThat(r2.path("allowanceEntries").path("CTN").path("label").asString()).isEqualTo("Chi tiêu ngoài");
        assertThat(r2.path("customDeductions").path("TAM_UNG").path("amount").asDouble()).isEqualTo(120_000d);
        assertThat(r2.path("manualItems").size()).isEqualTo(2);

        // Phiếu B (cùng công thức) không đổi
        var pbBody = api.get(accountant, "/api/v1/payrolls/by-employee/" + b.id()).expectOk().body().get(0);
        assertThat(pbBody.path("grossSalary").asDouble()).isEqualTo(10_300_000d);
        assertThat(pbBody.path("manualItems").size()).isZero();

        // Tính lại giữ khoản thêm nhanh
        var rc = api.post(accountant, "/api/v1/payrolls/" + pa + "/recalculate", Map.of()).expectOk().body();
        assertThat(rc.path("grossSalary").asDouble()).isEqualTo(10_800_000d);
        assertThat(rc.path("netSalary").asDouble()).isEqualTo(10_680_000d);

        // Ghi đè cùng tên, xoá
        var r3 = api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "ALLOWANCE", "name", "CTN", "label", "Chi tiêu ngoài", "amount", 700000)).expectOk().body();
        assertThat(r3.path("grossSalary").asDouble()).isEqualTo(11_000_000d);
        assertThat(r3.path("manualItems").size()).isEqualTo(2);
        var r4 = api.delete(accountant, "/api/v1/payrolls/" + pa + "/manual-items/CTN").expectOk().body();
        assertThat(r4.path("grossSalary").asDouble()).isEqualTo(10_300_000d);

        // Tên trùng biến của công thức / hệ thống, tên sai định dạng, nhóm sai
        assertThat(api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "INCOME", "name", "ALW_X", "label", "x", "amount", 1)).status()).isEqualTo(400);
        assertThat(api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "INCOME", "name", "GROSS", "label", "x", "amount", 1)).status()).isEqualTo(400);
        assertThat(api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "INCOME", "name", "1ABC", "label", "x", "amount", 1)).status()).isEqualTo(400);
        assertThat(api.post(accountant, "/api/v1/payrolls/" + pa + "/manual-items", Map.of(
            "group", "KHAC", "name", "ABC", "label", "x", "amount", 1)).status()).isEqualTo(400);
        // lỗi tên trùng không để lại khoản nào
        assertThat(api.get(accountant, "/api/v1/payrolls/by-employee/" + a.id()).expectOk().body().get(0).path("manualItems").size()).isEqualTo(1);

        // Phiếu đã duyệt: khoá
        api.post(c.adminToken, "/api/v1/payrolls/" + pb + "/approve", null).expectOk();
        assertThat(api.post(accountant, "/api/v1/payrolls/" + pb + "/manual-items", Map.of(
            "group", "ALLOWANCE", "name", "CTN", "label", "x", "amount", 1)).status()).isEqualTo(400);
    }
}
