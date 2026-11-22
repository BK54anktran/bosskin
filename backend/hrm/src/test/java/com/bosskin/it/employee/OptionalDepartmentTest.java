package com.bosskin.it.employee;

import com.bosskin.support.IntegrationTest;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Tạo nhân viên không chọn phòng ban → vào phòng mặc định "Chưa phân phòng ban" (V46); chức vụ vẫn tuỳ chọn. */
class OptionalDepartmentTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    private Map<String, Object> newEmployee(String email, String name) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("fullName", name);
        b.put("email", email);
        b.put("password", "Test@12345");
        b.put("gender", "FEMALE");
        b.put("joinDate", "2026-10-01");
        return b;
    }

    @Test
    @DisplayName("Tạo nhân viên không chọn phòng ban/chức vụ: được vào phòng mặc định; tạo tiếp dùng lại cùng phòng đó")
    void createWithoutDepartment() {
        var c = fixture.standardCompany();
        var r1 = api.post(c.adminToken, "/api/v1/employees", newEmployee(c.email("khong1"), "Không Phòng Một")).expectOk();
        assertThat(r1.body().path("departmentName").asString()).isEqualTo("Chưa phân phòng ban");
        assertThat(r1.body().path("positionId").isNull()).isTrue();
        var r2 = api.post(c.adminToken, "/api/v1/employees", newEmployee(c.email("khong2"), "Không Phòng Hai")).expectOk();
        assertThat(r2.body().path("departmentId").asLong()).isEqualTo(r1.body().path("departmentId").asLong());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND is_unassigned = 1 AND deleted = 0",
            Long.class, c.id)).isEqualTo(1L);
    }

    @Test
    @DisplayName("Không chọn phòng ban thì chỉ nhận chức vụ chung, chức vụ của một phòng ban khác bị từ chối")
    void positionRulesWithoutDepartment() {
        var c = fixture.standardCompany();
        long kt = c.departments.get("KT");
        long ktPos = api.post(c.adminToken, "/api/v1/positions", Map.of("code", "KETOAN1", "name", "Kế toán viên", "departmentId", kt)).expectOk().id();
        long commonPos = api.post(c.adminToken, "/api/v1/positions", Map.of("code", "CHUNG1", "name", "Chuyên viên")).expectOk().id();

        Map<String, Object> bad = newEmployee(c.email("bad"), "Sai Chức Vụ");
        bad.put("positionId", ktPos);
        assertThat(api.post(c.adminToken, "/api/v1/employees", bad).status()).isEqualTo(400);

        Map<String, Object> ok = newEmployee(c.email("ok"), "Đúng Chức Vụ");
        ok.put("positionId", commonPos);
        assertThat(api.post(c.adminToken, "/api/v1/employees", ok).expectOk().body().path("positionId").asLong()).isEqualTo(commonPos);
    }

    @Test
    @DisplayName("Người chỉ xem được một phòng ban không tạo được nhân viên 'không phòng ban'")
    void scopedUserCannotCreateUnassigned() {
        var c = fixture.standardCompany();
        long kt = c.departments.get("KT");
        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Tạo NV KT", "description", "test",
            "permissions", List.of("EMPLOYEE_VIEW", "EMPLOYEE_CREATE"), "roleViewAllCompany", true,
            "deptScopes", Map.of("EMPLOYEE_VIEW", List.of(kt)))).expectOk().id();
        var u = c.emp(4);
        api.put(c.adminToken, "/api/v1/users/" + u.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
        String token = c.tokenOf(u);
        assertThat(api.post(token, "/api/v1/employees", newEmployee(c.email("scoped"), "Trong Phạm Vi")).status()).isEqualTo(403);
        Map<String, Object> inScope = newEmployee(c.email("scoped2"), "Trong Phòng");
        inScope.put("departmentId", kt);
        assertThat(api.post(token, "/api/v1/employees", inScope).status()).isBetween(200, 201);
    }

    @Test
    @DisplayName("Excel chung: dòng nhân viên để trống phòng ban được tạo vào phòng mặc định; đầu cột cũ \"Phòng ban (*)\" vẫn nhận")
    void excelBlankDepartmentAndLegacyHeader() throws Exception {
        var c = fixture.standardCompany();
        DataFormatter fmt = new DataFormatter();
        byte[] template = api.download(c.adminToken, "/api/v1/excel/template?types=employee", "vi");
        byte[] changed;
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(template))) {
            Sheet sh = wb.getSheetAt(0);
            Row h = sh.getRow(0);
            Row n = sh.getRow(1) != null ? sh.getRow(1) : sh.createRow(1);
            Row n2 = sh.getRow(2) != null ? sh.getRow(2) : sh.createRow(2);
            for (Cell cell : h) {
                String v = fmt.formatCellValue(cell).trim();
                if (v.equals("Phòng ban")) {                                           // đầu cột của bản trước: vẫn nhận, có giá trị thì dùng
                    cell.setCellValue("Phòng ban (*)");
                    n2.createCell(cell.getColumnIndex()).setCellValue("SX");
                }
                if (v.startsWith("Lệnh")) n2.createCell(cell.getColumnIndex()).setCellValue("MERGE");
                if (v.startsWith("Họ và tên")) n2.createCell(cell.getColumnIndex()).setCellValue("Trần Có Phòng");
                if (v.startsWith("Email")) n2.createCell(cell.getColumnIndex()).setCellValue(c.email("excel2"));
                if (v.startsWith("Lệnh")) n.createCell(cell.getColumnIndex()).setCellValue("MERGE");
                if (v.startsWith("Họ và tên")) n.createCell(cell.getColumnIndex()).setCellValue("Trần Không Phòng");
                if (v.startsWith("Email")) n.createCell(cell.getColumnIndex()).setCellValue(c.email("excel1"));
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            wb.write(bos);
            changed = bos.toByteArray();
        }
        var prev = api.upload(c.adminToken, "/api/v1/excel/preview-import", "f.xlsx", changed);
        assertThat(prev.status()).as(prev.raw()).isEqualTo(200);
        assertThat(prev.raw()).contains("MERGE").doesNotContain("\"ERROR\"");
        var imp = api.upload(c.adminToken, "/api/v1/excel/import", "f.xlsx", changed);
        assertThat(imp.status()).as(imp.raw()).isBetween(200, 299);
        assertThat(jdbc.queryForObject("""
            SELECT d.is_unassigned FROM employees e JOIN departments d ON d.id = e.department_id
            WHERE e.company_id = ? AND e.full_name = 'Trần Không Phòng' AND e.deleted = 0""", Integer.class, c.id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
            SELECT d.code FROM employees e JOIN departments d ON d.id = e.department_id
            WHERE e.company_id = ? AND e.full_name = 'Trần Có Phòng' AND e.deleted = 0""", String.class, c.id)).isEqualTo("SX");
    }
}
