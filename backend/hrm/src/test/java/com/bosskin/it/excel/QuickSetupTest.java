package com.bosskin.it.excel;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Thiết lập nhanh: dòng nhập tại chỗ đi qua đúng đường nhập file; tiến độ tính từ dữ liệu thật. */
class QuickSetupTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    /** Khoá cột nhập được của một module, tìm theo đầu cột tiếng Anh. */
    private String key(Fixture.TestCompany c, String type, String labelStartsWith) {
        JsonNode cols = api.get(c.adminToken, "/api/v1/excel/meta").expectOk().body().path(type).path("columns");
        for (JsonNode col : cols) if (col.path("label").asString().startsWith(labelStartsWith)) return col.path("key").asString();
        throw new AssertionError("không có cột " + labelStartsWith + " trong " + type);
    }

    private Map<String, Object> req(String type, List<Map<String, String>> rows) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("rows", rows);
        return m;
    }

    @Test
    @DisplayName("Tiến độ: công ty mới chỉ xong bước Công ty; nhập phòng ban qua bảng thì bước Phòng ban xong")
    void progressFollowsData() {
        var c = fixture.newCompany();
        var before = api.get(c.adminToken, "/api/v1/setup/progress").expectOk().body();
        assertThat(before.path("done").asInt()).isEqualTo(1);
        assertThat(before.path("total").asInt()).isEqualTo(5);

        String code = key(c, "department", "Mã phòng ban");
        String name = key(c, "department", "Tên phòng ban");
        var rows = List.of(Map.of(code, "KT", name, "Kế toán"), Map.of(code, "SX", name, "Sản xuất"));
        JsonNode prev = api.post(c.adminToken, "/api/v1/excel/rows/preview", req("department", rows)).expectOk().body();
        assertThat(prev.path("department")).hasSize(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND deleted = 0", Long.class, c.id))
            .as("xem trước không ghi").isZero();

        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/import", req("department", rows)).status()).isBetween(200, 299);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND deleted = 0", Long.class, c.id)).isEqualTo(2L);
        var after = api.get(c.adminToken, "/api/v1/setup/progress").expectOk().body();
        assertThat(after.path("steps").get(1).path("done").asBoolean()).isTrue();
        assertThat(after.path("done").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("Nhân viên nhập qua bảng: để trống phòng ban thì vào phòng mặc định; dòng sai đuôi email báo lỗi ở xem trước")
    void employeesRows() {
        var c = fixture.standardCompany();
        String full = key(c, "employee", "Họ và tên");
        String email = key(c, "employee", "Email");
        var rows = new ArrayList<Map<String, String>>();
        rows.add(Map.of(full, "Trần Bảng Một", email, c.email("bang1")));
        rows.add(Map.of(full, "Trần Bảng Hai", email, "bang2@khac.test"));
        JsonNode prev = api.post(c.adminToken, "/api/v1/excel/rows/preview", req("employee", rows)).expectOk().body();
        assertThat(prev.toString()).contains("error.email.domain_mismatch");

        var ok = List.of(Map.of(full, "Trần Bảng Một", email, c.email("bang1")));
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", ok)).status()).isBetween(200, 299);
        assertThat(jdbc.queryForObject("""
            SELECT d.is_unassigned FROM employees e JOIN departments d ON d.id = e.department_id
            WHERE e.company_id = ? AND e.full_name = 'Trần Bảng Một' AND e.deleted = 0""", Integer.class, c.id)).isEqualTo(1);
    }

    @Test
    @DisplayName("Quyền và giới hạn: không có EXCEL_IMPORT bị 403, quá 500 dòng và danh sách rỗng bị 400")
    void guards() {
        var c = fixture.standardCompany();
        String code = key(c, "department", "Mã phòng ban");
        var plain = c.tokenOf(c.emp(5));
        assertThat(api.post(plain, "/api/v1/excel/rows/preview", req("department", List.of(Map.of(code, "X1")))).status()).isEqualTo(403);
        assertThat(api.get(plain, "/api/v1/setup/progress").status()).isEqualTo(403);

        var many = new ArrayList<Map<String, String>>();
        for (int i = 0; i < 501; i++) many.add(Map.of(code, "D" + i));
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/preview", req("department", many)).status()).isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/preview", req("department", List.of())).status()).isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/preview", req("department", List.of(Map.of(code, " ")))).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("Cột + số dòng đã có: /setup/columns trả nhãn cho 5 loại, /setup/progress trả counts")
    void columnsAndCounts() {
        var c = fixture.newCompany();
        JsonNode cols = api.get(c.adminToken, "/api/v1/setup/columns").expectOk().body();
        for (String type : List.of("department", "position", "salary_grade", "shift", "employee")) {
            assertThat(cols.path(type)).as(type).isNotEmpty();
            assertThat(cols.path(type).get(0).path("label").asString()).as("nhãn " + type).isNotBlank().doesNotContain(".");
        }
        var p = api.get(c.adminToken, "/api/v1/setup/progress").expectOk().body();
        assertThat(p.path("counts").path("department").asLong()).isZero();
        assertThat(p.path("counts").has("employee")).isTrue();
    }
}
