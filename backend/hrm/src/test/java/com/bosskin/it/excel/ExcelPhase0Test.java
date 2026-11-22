package com.bosskin.it.excel;

import com.bosskin.service.descriptor.FormulaVariableDescriptor;
import com.bosskin.service.descriptor.SalaryFormulaDescriptor;
import com.bosskin.util.ExcelEntityDescriptor.RowWithCommand;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Giai đoạn 0 của "gói cho AI": kiểm tra biểu thức khi nhập, bảng nhập không xoá cột chưa gõ, cột quản lý trực tiếp. */
class ExcelPhase0Test extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired SalaryFormulaDescriptor formulaDescriptor;
    @Autowired FormulaVariableDescriptor variableDescriptor;

    private String key(com.bosskin.support.Fixture.TestCompany c, String type, String labelStartsWith) {
        JsonNode cols = api.get(c.adminToken, "/api/v1/excel/meta").expectOk().body().path(type).path("columns");
        for (JsonNode col : cols) if (col.path("label").asString().startsWith(labelStartsWith)) return col.path("key").asString();
        throw new AssertionError("không có cột " + labelStartsWith);
    }

    private Map<String, Object> req(String type, List<Map<String, String>> rows) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("rows", rows);
        return m;
    }

    @Test
    @DisplayName("Bảng nhập: gõ trùng mã nhân viên chỉ kèm tên thì KHÔNG xoá điện thoại / địa chỉ đang lưu")
    void gridDoesNotWipeUntypedColumns() {
        var c = fixture.standardCompany();
        var e = c.emp(4);
        jdbc.update("UPDATE employees SET phone = '0901234567', address = 'Số 1 Hà Nội' WHERE id = ?", e.id());
        String code = key(c, "employee", "Mã NV");
        String full = key(c, "employee", "Họ và tên");

        api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", List.of(Map.of(code, e.code(), full, "Tên Đã Đổi")))).expectOk();

        Map<String, Object> row = jdbc.queryForMap("SELECT full_name, phone, address FROM employees WHERE id = ?", e.id());
        assertThat(row.get("full_name")).isEqualTo("Tên Đã Đổi");
        assertThat(row.get("phone")).as("điện thoại giữ nguyên").isEqualTo("0901234567");
        assertThat(row.get("address")).as("địa chỉ giữ nguyên").isEqualTo("Số 1 Hà Nội");
    }

    @Test
    @DisplayName("Quản lý trực tiếp qua Excel: gán theo mã, quản lý nằm ở dòng sau cùng file, chặn tự quản lý / vòng / mã lạ; xuất có cột mã")
    void managerColumn() throws Exception {
        var c = fixture.standardCompany();
        String code = key(c, "employee", "Mã NV");
        String full = key(c, "employee", "Họ và tên");
        String email = key(c, "employee", "Email");
        String mgr = key(c, "employee", "Mã quản lý trực tiếp");

        var boss = c.emp(4);
        var worker = c.emp(5);

        // 1. Gán cho nhân viên đã có
        api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", List.of(Map.of(code, worker.code(), mgr, boss.code())))).expectOk();
        assertThat(jdbc.queryForObject("SELECT manager_id FROM employees WHERE id = ?", Long.class, worker.id())).isEqualTo(boss.id());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employee_job_histories WHERE employee_id = ? AND change_type = 'MANAGER_CHANGE'",
            Long.class, worker.id())).as("ghi quá trình công tác").isGreaterThanOrEqualTo(1L);

        // 2. Quản lý là người ở dòng SAU trong cùng file (cả hai đều mới)
        String aCode = c.code + "9001", bCode = c.code + "9002";
        var rows = new ArrayList<Map<String, String>>();
        rows.add(Map.of(code, aCode, full, "Nhân Viên A", email, c.email("nva"), mgr, bCode));
        rows.add(Map.of(code, bCode, full, "Nhân Viên B", email, c.email("nvb")));
        JsonNode prev = api.post(c.adminToken, "/api/v1/excel/rows/preview", req("employee", rows)).expectOk().body();
        assertThat(prev.toString()).as("xem trước không báo lỗi quản lý").doesNotContain("manager_not_found");
        api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", rows)).expectOk();
        assertThat(jdbc.queryForObject("SELECT m.employee_code FROM employees e JOIN employees m ON m.id = e.manager_id WHERE e.employee_code = ? AND e.company_id = ?",
            String.class, aCode, c.id)).isEqualTo(bCode);

        // 3. Mã lạ / tự quản lý / vòng
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/preview", req("employee",
            List.of(Map.of(code, worker.code(), mgr, "KHONGCO999")))).expectOk().body().toString()).contains("error.import.manager_not_found|KHONGCO999");
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/preview", req("employee",
            List.of(Map.of(code, worker.code(), mgr, worker.code())))).expectOk().body().toString()).contains("error.employee.manager_self");
        // boss → worker đang là cấp dưới của boss: tạo vòng. Xem trước báo ngay; nhập thật không đổi gì
        var cycleRows = List.of(Map.of(code, boss.code(), mgr, worker.code()));
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/preview", req("employee", cycleRows)).expectOk().body().toString())
            .contains("error.employee.manager_cycle");
        api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", cycleRows));
        assertThat(jdbc.queryForObject("SELECT manager_id FROM employees WHERE id = ?", Long.class, boss.id())).isNull();

        // 3b. Dòng tạo mới KHÔNG có mã NV nhưng có mã quản lý: nhân viên vẫn được tạo, không lỗi hệ thống (trước đây NPE ở lượt 2)
        var noCode = List.of(Map.of(full, "Không Mã", email, c.email("khongma"), mgr, boss.code()));
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", noCode)).status()).isBetween(200, 299);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employees WHERE company_id = ? AND full_name = 'Không Mã' AND deleted = 0",
            Long.class, c.id)).isEqualTo(1L);

        // 3c. Hai người quản lý chéo nhau trong cùng file: một chiều được gán, chiều còn lại bị chặn (không vòng), cả hai nhân viên vẫn được lưu
        String xCode = c.code + "9101", yCode = c.code + "9102";
        var cross = new ArrayList<Map<String, String>>();
        cross.add(Map.of(code, xCode, full, "Chéo X", email, c.email("cx"), mgr, yCode));
        cross.add(Map.of(code, yCode, full, "Chéo Y", email, c.email("cy"), mgr, xCode));
        assertThat(api.post(c.adminToken, "/api/v1/excel/rows/import", req("employee", cross)).status()).isBetween(200, 299);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employees WHERE company_id = ? AND employee_code IN (?, ?) AND deleted = 0",
            Long.class, c.id, xCode, yCode)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employees WHERE company_id = ? AND employee_code IN (?, ?) AND manager_id IS NOT NULL",
            Long.class, c.id, xCode, yCode)).as("chỉ một chiều được gán").isEqualTo(1L);

        // 4. File xuất có cột mã quản lý và giá trị
        byte[] xlsx = api.downloadPost(c.adminToken, "/api/v1/excel/export", Map.of("types", List.of("employee")), "vi");
        var fmt = new DataFormatter();
        try (var wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sh = null;
            int col = -1;
            for (Sheet s : wb) {
                for (var cell : s.getRow(0)) if (fmt.formatCellValue(cell).startsWith("Mã quản lý trực tiếp")) { sh = s; col = cell.getColumnIndex(); }
            }
            assertThat(sh).as("sheet nhân viên có cột mã quản lý").isNotNull();
            assertThat(col).as("có cột mã quản lý").isGreaterThanOrEqualTo(0);
            boolean found = false;
            for (int r = 1; r <= sh.getLastRowNum(); r++)
                if (sh.getRow(r) != null && fmt.formatCellValue(sh.getRow(r).getCell(col)).equals(boss.code())) found = true;
            assertThat(found).as("dòng của cấp dưới ghi mã " + boss.code()).isTrue();
        }
    }

    private SheetImportResult.RowResult formulaRow(com.bosskin.support.Fixture.TestCompany c, String gross, String net) {
        var r = new SalaryFormulaDescriptor.Row();
        r.setGradeCode("NGAY300");
        r.setFormulaName("Công thức thử");
        r.setEffectiveDate("2099-01-01");
        r.setExpressionGross(gross);
        r.setExpressionNet(net);
        var rw = new RowWithCommand<>(r, ImportCommand.MERGE, 2, Set.of("grade.code"));
        return formulaDescriptor.importRows(c.id, 1L, List.of(rw), true).get(0);
    }

    @Test
    @DisplayName("Nhập công thức: biến lạ bị chặn như màn công thức; biến Global tạo cùng file được coi là hợp lệ khi xem trước")
    void formulaImportIsValidated() {
        var c = fixture.standardCompany();

        assertThat(formulaRow(c, "BASE_RATE", "BASE_RATE").status()).as("công thức đúng").isEqualTo("OK");

        var bad = formulaRow(c, "BASE_RATE * BIEN_BIA_RA", "BASE_RATE");
        assertThat(bad.status()).isEqualTo("ERROR");
        assertThat(bad.message()).startsWith("error.formula.invalid|");

        // Biến Global chưa có trong CSDL nhưng sheet Biến số của cùng file sẽ tạo
        assertThat(formulaRow(c, "BASE_RATE + THUONG_MOI", "BASE_RATE").status()).isEqualTo("ERROR");
        com.bosskin.util.ImportContext.setPending(java.util.Map.of("excel.sheet.formula_variable.list", Set.of("THUONG_MOI")));
        try {
            assertThat(formulaRow(c, "BASE_RATE + THUONG_MOI", "BASE_RATE").status()).isEqualTo("OK");
        } finally {
            com.bosskin.util.ImportContext.clear();
        }
    }

    @Test
    @DisplayName("Nhập biến Global: biểu thức dùng biến lạ hoặc vòng tham chiếu bị chặn đúng dòng, dòng hợp lệ vẫn qua")
    void variableImportIsValidated() {
        var c = fixture.standardCompany();
        var ok = new FormulaVariableDescriptor.Row(); ok.setName("HE_SO_A"); ok.setExpression("BASE_RATE * 2");
        var unknown = new FormulaVariableDescriptor.Row(); unknown.setName("HE_SO_B"); unknown.setExpression("KHONG_TON_TAI + 1");
        var loop1 = new FormulaVariableDescriptor.Row(); loop1.setName("VONG_X"); loop1.setExpression("VONG_Y + 1");
        var loop2 = new FormulaVariableDescriptor.Row(); loop2.setName("VONG_Y"); loop2.setExpression("VONG_X + 1");
        List<RowWithCommand<FormulaVariableDescriptor.Row>> rows = new ArrayList<>();
        int n = 2;
        for (var r : List.of(ok, unknown, loop1, loop2))
            rows.add(new RowWithCommand<>(r, ImportCommand.MERGE, n++, Set.of("variable.name", "variable.expression")));

        var results = variableDescriptor.importRows(c.id, 1L, rows, true);
        assertThat(results.get(0).status()).as("biến hợp lệ").isEqualTo("OK");
        assertThat(results.get(1).status()).as("biến lạ").isEqualTo("ERROR");
        assertThat(results.get(2).status()).as("vòng X→Y").isEqualTo("ERROR");
        assertThat(results.get(3).status()).as("vòng Y→X").isEqualTo("ERROR");
    }
}
