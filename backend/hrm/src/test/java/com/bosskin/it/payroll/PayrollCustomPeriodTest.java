package com.bosskin.it.payroll;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V39: phiếu lương theo khoảng ngày tuỳ chọn. */
class PayrollCustomPeriodTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);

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

    private Map<String, Object> generate(Fixture.TestCompany c, Fixture.Emp e, long formula, String from, String to) {
        Map<String, Object> body = new HashMap<>();
        body.put("employeeId", e.id());
        body.put("from", from);
        body.put("to", to);
        body.put("formulaId", formula);
        return body;
    }

    @Test
    @DisplayName("Phiếu theo khoảng ngày: tính đúng công trong khoảng, công chuẩn theo lịch, không chồng ngày, tính lại giữ khoảng ngày")
    void customPeriod() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        String accountant = c.tokenOf(c.emp(2));
        workFullDay(c, e, MON);
        workFullDay(c, e, MON.plusDays(1));
        long formula = api.post(c.adminToken, "/api/v1/salary-formulas", Map.of(
            "salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Theo công",
            "effectiveDate", "2026-01-01",
            "expressionGross", "PRESENT_DAYS * 100000 + STANDARD_WORK_DAYS * 1000", "expressionNet", "GROSS")).expectOk().id();

        var created = api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-11-02", "2026-11-08")).expectOk();
        var p = created.body();
        assertThat(p.path("periodType").asString()).isEqualTo("CUSTOM");
        assertThat(p.path("periodFrom").asString()).isEqualTo("2026-11-02");
        assertThat(p.path("periodTo").asString()).isEqualTo("2026-11-08");
        assertThat(p.path("presentDays").asInt()).isEqualTo(2);
        assertThat(p.path("standardWorkDays").asDouble()).as("công chuẩn theo lịch T2–CN = 5 ngày, không phải 22 cố định").isEqualTo(5.0);
        assertThat(p.path("grossSalary").asDouble()).isEqualTo(205_000d);

        assertThat(api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-11-08", "2026-11-10")).status())
            .as("chồng ngày với phiếu đã có").isEqualTo(409);
        assertThat(api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-11-05", "2026-11-04")).status())
            .as("ngày cuối trước ngày đầu").isEqualTo(400);
        assertThat(api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-01-01", "2026-06-30")).status())
            .as("dài quá 93 ngày").isEqualTo(400);
        assertThat(api.post(accountant, "/api/v1/payrolls/generate", Map.of(
            "employeeId", e.id(), "year", 2026, "month", 11, "formulaId", formula)).status())
            .as("phiếu tháng 11 chồng ngày với phiếu khoảng ngày").isEqualTo(409);
        api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-11-09", "2026-11-15")).expectOk();

        var recalculated = api.post(accountant, "/api/v1/payrolls/" + created.id() + "/recalculate", Map.of("formulaId", formula)).expectOk();
        assertThat(recalculated.body().path("periodType").asString()).isEqualTo("CUSTOM");
        assertThat(recalculated.body().path("periodFrom").asString()).isEqualTo("2026-11-02");
        assertThat(recalculated.body().path("periodTo").asString()).isEqualTo("2026-11-08");
        assertThat(recalculated.body().path("grossSalary").asDouble()).isEqualTo(205_000d);
    }

    @Test
    @DisplayName("Phiếu theo tháng vẫn hoạt động và cùng tháng chỉ một phiếu; phiếu tháng ghi MONTHLY")
    void monthlyUnchanged() {
        var c = fixture.standardCompany();
        var e = c.emp(7);
        String accountant = c.tokenOf(c.emp(2));
        long formula = api.post(c.adminToken, "/api/v1/salary-formulas", Map.of(
            "salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Cố định",
            "effectiveDate", "2026-01-01", "expressionGross", "1000000", "expressionNet", "GROSS")).expectOk().id();
        var first = api.post(accountant, "/api/v1/payrolls/generate", Map.of(
            "employeeId", e.id(), "year", 2026, "month", 11, "formulaId", formula)).expectOk();
        assertThat(first.body().path("periodType").asString()).isEqualTo("MONTHLY");
        assertThat(api.post(accountant, "/api/v1/payrolls/generate", Map.of(
            "employeeId", e.id(), "year", 2026, "month", 11, "formulaId", formula)).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("Khối thông tin đầu phiếu (displayVars): lưu theo công thức, tính vào phiếu, không cộng vào lương, công thức không có thì rỗng")
    void displayVars() {
        var c = fixture.standardCompany();
        var e = c.emp(8);
        String accountant = c.tokenOf(c.emp(2));
        workFullDay(c, e, MON);
        Map<String, Object> body = new HashMap<>();
        body.put("salaryGradeId", c.salaryGrades.get("NGAY300"));
        body.put("name", "Có khối đầu");
        body.put("effectiveDate", "2026-01-01");
        body.put("expressionGross", "PRESENT_DAYS * 100000");
        body.put("expressionNet", "GROSS");
        body.put("displayVars", Map.of("SHOW_DAYS", Map.of("label", "Ngày làm", "expression", "PRESENT_DAYS", "sortOrder", 0)));
        var f = api.post(c.adminToken, "/api/v1/salary-formulas", body).expectOk();
        assertThat(f.body().path("displayVars").path("SHOW_DAYS").path("label").asString()).isEqualTo("Ngày làm");

        var p = api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, f.id(), "2026-11-02", "2026-11-08")).expectOk().body();
        assertThat(p.path("displayEntries").path("SHOW_DAYS").path("label").asString()).isEqualTo("Ngày làm");
        assertThat(p.path("displayEntries").path("SHOW_DAYS").path("amount").asDouble()).isEqualTo(1.0);
        assertThat(p.path("grossSalary").asDouble()).as("khối đầu không cộng vào lương").isEqualTo(100_000d);

        var other = c.emp(9);
        long plain = api.post(c.adminToken, "/api/v1/salary-formulas", Map.of(
            "salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Không khối đầu",
            "effectiveDate", "2026-01-01", "expressionGross", "1000", "expressionNet", "GROSS")).expectOk().id();
        var q = api.post(accountant, "/api/v1/payrolls/generate", generate(c, other, plain, "2026-11-02", "2026-11-08")).expectOk().body();
        assertThat(q.path("displayEntries").size()).isZero();

        // công thức nhập tay trên từng phiếu cũng có khối đầu phiếu
        Map<String, Object> inline = new HashMap<>();
        inline.put("name", "Sửa tay");
        inline.put("expressionGross", "2000");
        inline.put("expressionNet", "GROSS");
        inline.put("displayVars", Map.of("X", Map.of("label", "Giá trị X", "expression", "7", "sortOrder", 0)));
        var patched = api.patch(accountant, "/api/v1/payrolls/" + api.post(accountant, "/api/v1/payrolls/generate",
            generate(c, c.emp(5), plain, "2026-11-02", "2026-11-08")).expectOk().id(), Map.of("customFormula", inline)).expectOk().body();
        assertThat(patched.path("displayEntries").path("X").path("amount").asDouble()).isEqualTo(7.0);
        assertThat(patched.path("grossSalary").asDouble()).isEqualTo(2000d);
    }

    @Test
    @DisplayName("Hai yêu cầu tạo phiếu chồng ngày cùng lúc: chỉ một phiếu được tạo")
    void concurrentOverlapOnlyOne() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        String accountant = c.tokenOf(c.emp(2));
        long formula = api.post(c.adminToken, "/api/v1/salary-formulas", Map.of(
            "salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Cố định",
            "effectiveDate", "2026-01-01", "expressionGross", "1000", "expressionNet", "GROSS")).expectOk().id();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        var a = pool.submit(() -> { start.await(); return api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-12-01", "2026-12-10")).status(); });
        var b = pool.submit(() -> { start.await(); return api.post(accountant, "/api/v1/payrolls/generate", generate(c, e, formula, "2026-12-05", "2026-12-15")).status(); });
        start.countDown();
        int sa = a.get(), sb = b.get();
        pool.shutdown();
        assertThat(java.util.List.of(sa, sb)).as("một 201, một 409").containsExactlyInAnyOrder(201, 409);
    }
}
