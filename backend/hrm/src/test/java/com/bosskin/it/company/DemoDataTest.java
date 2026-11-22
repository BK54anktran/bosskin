package com.bosskin.it.company;

import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Dữ liệu mẫu của công ty: sinh nền, đánh dấu, xoá đúng dòng mẫu, không đụng dữ liệu khách nhập cạnh dữ liệu mẫu. */
class DemoDataTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired com.bosskin.service.company.CompanyService companyService;

    private void awaitDone(String token) throws InterruptedException {
        for (int i = 0; i < 240; i++) {
            String st = api.get(token, "/api/v1/demo-data").expectOk().text("status");
            if ("DONE".equals(st) || "FAILED".equals(st)) return;
            Thread.sleep(500);
        }
        throw new AssertionError("dữ liệu mẫu không xong sau 120 giây");
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    @Test
    @DisplayName("Sinh dữ liệu mẫu → có nhân viên, phòng ban, ca, phân ca, tài khoản mẫu bị khoá; bấm lần hai = 409")
    void seed() throws Exception {
        var c = fixture.newCompany();
        assertThat(api.get(c.adminToken, "/api/v1/demo-data").expectOk().body().path("present").asBoolean()).isFalse();
        assertThat(api.post(c.adminToken, "/api/v1/demo-data", Map.of()).status()).isEqualTo(202);
        awaitDone(c.adminToken);

        JsonNode st = api.get(c.adminToken, "/api/v1/demo-data").expectOk().body();
        assertThat(st.path("present").asBoolean()).isTrue();
        assertThat(st.path("status").asString()).isEqualTo("DONE");
        assertThat(st.path("summary").path("created").path("employees").asInt()).isEqualTo(8);
        assertThat(count("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code LIKE 'M\\_%'", c.id)).isEqualTo(3);
        assertThat(count("SELECT COUNT(*) FROM employees WHERE company_id = ? AND deleted = 0", c.id)).isEqualTo(8);
        assertThat(count("SELECT COUNT(*) FROM users u JOIN employees e ON e.id = u.employee_id WHERE e.company_id = ? AND u.enabled = 1", c.id))
            .as("tài khoản của nhân viên mẫu phải bị khoá").isZero();
        assertThat(count("SELECT COUNT(*) FROM shift_assignments sa JOIN employees e ON e.id = sa.employee_id WHERE e.company_id = ?", c.id)).isGreaterThan(50);
        // mã nhân viên mẫu không lấy từ bộ đếm: nhân viên đầu tiên của khách vẫn là <MÃ>00001
        assertThat(count("SELECT COUNT(*) FROM employees WHERE company_id = ? AND employee_code LIKE '%M0__'", c.id)).isEqualTo(8);

        assertThat(api.post(c.adminToken, "/api/v1/demo-data", Map.of()).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("Xoá dữ liệu mẫu: dòng mẫu và mọi thứ treo dưới nhân viên mẫu bị xoá; phòng ban đã có nhân viên thật của khách được giữ")
    void clearKeepsCustomerData() throws Exception {
        var c = fixture.newCompany();
        api.post(c.adminToken, "/api/v1/demo-data", Map.of()).status();
        awaitDone(c.adminToken);

        long kd = jdbc.queryForObject("SELECT id FROM departments WHERE company_id = ? AND code = 'M_KD'", Long.class, c.id);
        var emp = api.post(c.adminToken, "/api/v1/employees", Map.of("fullName", "Khách Thật", "email", c.email("khach"),
            "password", "Khach2026pw", "gender", "MALE", "joinDate", "2026-10-01", "departmentId", kd)).expectOk();
        String realCode = emp.text("employeeCode");
        assertThat(realCode).endsWith("00001");

        JsonNode plan = api.get(c.adminToken, "/api/v1/demo-data/clear-preview").expectOk().body();
        assertThat(plan.path("delete").path("employees").asInt()).isEqualTo(8);

        JsonNode res = api.delete(c.adminToken, "/api/v1/demo-data").expectOk().body();
        assertThat(res.path("deleted").path("employees").asInt()).isEqualTo(8);
        assertThat(res.path("kept").toString()).contains("departments#" + kd);

        assertThat(count("SELECT COUNT(*) FROM employees WHERE company_id = ? AND deleted = 0", c.id)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'M_KD'", c.id)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code IN ('M_KT','M_SX')", c.id)).isZero();
        assertThat(count("SELECT COUNT(*) FROM work_shifts WHERE company_id = ?", c.id)).isZero();
        assertThat(count("SELECT COUNT(*) FROM demo_data_marks WHERE company_id = ?", c.id)).isZero();
        assertThat(api.get(c.adminToken, "/api/v1/demo-data").expectOk().body().path("present").asBoolean()).isFalse();

        // thêm lại được; mục đã có (phòng ban khách giữ) thì dùng lại, không tạo trùng
        api.post(c.adminToken, "/api/v1/demo-data", Map.of()).status();
        awaitDone(c.adminToken);
        assertThat(count("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'M_KD'", c.id)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM employees WHERE company_id = ? AND deleted = 0", c.id)).isEqualTo(9);
    }

    @Test
    @DisplayName("Chỉ người có quyền quản lý cài đặt công ty mới dùng được; xoá không đụng công ty khác")
    void permissionAndIsolation() throws Exception {
        var a = fixture.newCompany();
        var b = fixture.newCompany();
        // Chạy tuần tự: hai job sinh dữ liệu cùng lúc tranh khoá MySQL (CannotAcquireLockException) làm test chập chờn
        api.post(a.adminToken, "/api/v1/demo-data", Map.of()).status();
        awaitDone(a.adminToken);
        api.post(b.adminToken, "/api/v1/demo-data", Map.of()).status();
        awaitDone(b.adminToken);
        api.delete(a.adminToken, "/api/v1/demo-data").expectOk();
        assertThat(count("SELECT COUNT(*) FROM employees WHERE company_id = ? AND deleted = 0", b.id)).isEqualTo(8);
        assertThat(api.get(null, "/api/v1/demo-data").status()).isIn(401, 403);
    }

    @Test
    @DisplayName("Tạo công ty với sampleData=true: tự có đủ dữ liệu (kể cả KPI, lương sản phẩm, địa điểm, khung giờ, quy trình, máy chấm công); xoá sạch, không còn dấu")
    void sampleDataOnCreate() throws Exception {
        String code = "S" + Long.toString(System.nanoTime() % 1_000_000_000L, 36).toUpperCase();
        var req = new com.bosskin.dto.company.CreateCompanyRequest();
        req.setName("Cong ty mau " + code);
        req.setCode(code);
        req.setDomain(code.toLowerCase() + ".test");
        req.setAdminEmail("admin@" + code.toLowerCase() + ".test");
        req.setAdminPassword("Demo2026pass");
        req.setAdminPasswordChosen(true);
        req.setAdminFullName("Admin");
        req.setSampleData(true);
        long id = companyService.create(req).getId();
        String token = api.token(req.getAdminEmail(), "Demo2026pass");
        awaitDone(token);

        JsonNode st = api.get(token, "/api/v1/demo-data").expectOk().body();
        assertThat(st.path("status").asString()).isEqualTo("DONE");
        JsonNode created = st.path("summary").path("created");
        for (String k : new String[]{"employees", "contracts", "attendanceApproved", "payrolls", "leaveRequests", "workLocations",
            "kpiSets", "kpiEntries", "pieceProducts", "pieceEntries", "workflowTemplates", "timeclockDevices"}) {
            assertThat(created.path(k).asInt()).as("đã tạo " + k).isPositive();
        }
        for (JsonNode sk : st.path("summary").path("skipped")) assertThat(sk.asString()).as("phần bị bỏ qua").doesNotEndWith(": error");

        JsonNode res = api.delete(token, "/api/v1/demo-data").expectOk().body();
        assertThat(res.path("kept")).isEmpty();
        for (String t : new String[]{"employees", "kpi_sets", "piece_products", "work_locations", "workflow_templates", "timeclock_devices", "demo_data_marks"}) {
            assertThat(count("SELECT COUNT(*) FROM `" + t + "` WHERE company_id = ?", id)).as(t).isZero();
        }
    }
}
