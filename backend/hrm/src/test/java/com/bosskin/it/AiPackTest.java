package com.bosskin.it;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Gói cho AI (giai đoạn 1): tạo gói, xem trước qua đường nhập Excel, nhập thật, tính năng tắt, ngày hiệu lực công thức. */
class AiPackTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    private Map<String, Object> pack(String fingerprint, Map<String, Object> data) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bosskinPack", "1");
        m.put("packFingerprint", fingerprint);
        m.put("data", data);
        m.put("assumptions", List.of("giả định thử"));
        return m;
    }

    private Map<String, Object> importReq(Map<String, Object> json, String effective) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("json", new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(json));
        if (effective != null) m.put("formulaEffectiveDate", effective);
        return m;
    }

    @Test
    @DisplayName("Tạo gói: có đủ khung, cột, dữ liệu hiện có, danh mục biến; không có dữ liệu cá nhân của nhân viên")
    void buildPack() {
        var c = fixture.standardCompany();
        var sections = api.get(c.adminToken, "/api/v1/ai-pack/sections").expectOk().body();
        assertThat(sections.toString()).contains("department", "salary_formula", "formula_catalog", "employee");

        var res = api.post(c.adminToken, "/api/v1/ai-pack/build",
            Map.of("mode", "SETUP", "need", "Tạo công thức lương cho thợ may", "includeMoney", true)).expectOk();
        String md = res.text("markdown");
        assertThat(res.text("fingerprint")).hasSize(12);
        assertThat(md).contains("packFingerprint").contains(res.text("fingerprint"))
            .contains("Tạo công thức lương cho thợ may")
            .contains("`department.code`").contains("STANDARD_WORK_DAYS").contains("IF")
            .contains("NGAY300")                       // bậc lương hiện có
            .contains("assumptions");
        // nhân viên: chỉ cấu trúc cột, không email / tên thật
        assertThat(md).doesNotContain(c.emp(1).email());
        assertThat(md).contains("`employee`");
    }

    @Test
    @DisplayName("Tắt tiền: gói không chứa mức lương; giới hạn phạm vi theo phần")
    void moneyAndScope() {
        var c = fixture.standardCompany();
        String md = api.post(c.adminToken, "/api/v1/ai-pack/build",
            Map.of("mode", "ADJUST", "scope", List.of("salary_grade"), "includeMoney", false)).expectOk().text("markdown");
        assertThat(md).contains("NGAY300").doesNotContain("`department.code`").doesNotContain("formula_catalog");
        assertThat(md).doesNotContain("\"grade.baseRate\":\"300000");
        String withMoney = api.post(c.adminToken, "/api/v1/ai-pack/build",
            Map.of("mode", "ADJUST", "scope", List.of("salary_grade"), "includeMoney", true)).expectOk().text("markdown");
        assertThat(withMoney).contains("\"grade.baseRate\":\"300000");
    }

    @Test
    @DisplayName("Xem trước → nhập: tạo phòng ban + chức vụ; nhập lại cùng JSON = không đổi")
    void previewApply() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", List.of(Map.of("department.code", "MKT9", "department.name", "Marketing 9")));
        data.put("position", List.of(Map.of("position.code", "TP9", "position.name", "Trưởng phòng 9", "position.departmentCode", "MKT9")));
        var req = importReq(pack("abc", data), null);

        var pv = api.post(c.adminToken, "/api/v1/ai-pack/preview", req).expectOk().body();
        assertThat(pv.path("diffs").path("department").toString()).contains("MKT9").doesNotContain("\"error\":\"");
        assertThat(pv.path("assumptions").toString()).contains("giả định thử");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'MKT9'", Integer.class, c.id))
            .as("xem trước không ghi gì").isZero();

        api.post(c.adminToken, "/api/v1/ai-pack/apply", req).expectOk();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'MKT9'", Integer.class, c.id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM positions WHERE company_id = ? AND code = 'TP9'", Integer.class, c.id)).isEqualTo(1);

        var again = api.post(c.adminToken, "/api/v1/ai-pack/preview", req).expectOk().body();
        assertThat(again.path("diffs").toString()).doesNotContain("MKT9");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE company_id = ? AND action = 'AI_PACK_IMPORT'", Integer.class, c.id)).isEqualTo(1);
    }

    @Test
    @DisplayName("Loại nghỉ phép: có cột Trừ quỹ phép; để trống thì tạo mới theo Có lương (nghỉ không lương không đòi số dư), sửa giữ nguyên; xuất ra đủ cột")
    void leaveTypeRequiresBalance() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("leave_type", List.of(
            Map.of("leaveType.code", "KLUONG9", "leaveType.name", "Nghỉ không lương 9", "leaveType.paid", "false"),
            Map.of("leaveType.code", "PHEP9", "leaveType.name", "Phép 9", "leaveType.paid", "true"),
            Map.of("leaveType.code", "VIEC9", "leaveType.name", "Việc riêng 9", "leaveType.paid", "true", "leaveType.requiresBalance", "false")));
        api.post(c.adminToken, "/api/v1/ai-pack/apply", importReq(pack("abc", data), null)).expectOk();
        String q = "SELECT requires_balance FROM leave_types WHERE company_id = ? AND code = ?";
        assertThat(jdbc.queryForObject(q, Integer.class, c.id, "KLUONG9")).as("không lương -> không trừ quỹ").isZero();
        assertThat(jdbc.queryForObject(q, Integer.class, c.id, "PHEP9")).as("có lương -> trừ quỹ").isEqualTo(1);
        assertThat(jdbc.queryForObject(q, Integer.class, c.id, "VIEC9")).as("ghi rõ false").isZero();

        // sửa, bỏ trống cột: giữ nguyên giá trị đang có
        Map<String, Object> edit = new LinkedHashMap<>();
        edit.put("leave_type", List.of(Map.of("leaveType.code", "VIEC9", "leaveType.name", "Việc riêng 9 (sửa)", "leaveType.paid", "true")));
        api.post(c.adminToken, "/api/v1/ai-pack/apply", importReq(pack("abc", edit), null)).expectOk();
        assertThat(jdbc.queryForObject(q, Integer.class, c.id, "VIEC9")).isZero();

        String md = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("leave_type"))).expectOk().text("markdown");
        assertThat(md).contains("`leaveType.requiresBalance`");
    }

    @Test
    @DisplayName("Lỗi xem trước chặn nhập: biến lạ trong công thức, khoá lạ, loại lạ, JSON hỏng; nhập thật bị từ chối và không ghi gì")
    void errorsBlockApply() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", List.of(Map.of("department.code", "LOI1", "department.name", "Phòng lỗi", "department.khongCo", "x")));
        data.put("salary_formula", List.of(Map.of("formula.gradeCode", "NGAY300", "formula.formulaName", "AI thử",
            "formula.expressionGross", "BASE_RATE * BIEN_AI_BIA", "formula.expressionNet", "BASE_RATE")));
        data.put("khong_co_loai", List.of(Map.of("a", "b")));
        var req = importReq(pack("abc", data), "2099-01-01");

        var pv = api.post(c.adminToken, "/api/v1/ai-pack/preview", req).expectOk().body();
        assertThat(pv.path("diffs").path("salary_formula").toString()).contains("error.formula.invalid");
        assertThat(pv.path("diffs").path("department").toString()).contains("error.aipack.column_unknown|department|department.khongCo");
        assertThat(pv.path("diffs").path("khong_co_loai").toString()).contains("error.aipack.type_unknown|khong_co_loai");

        var apply = api.post(c.adminToken, "/api/v1/ai-pack/apply", req);
        assertThat(apply.status()).isEqualTo(400);
        assertThat(apply.raw()).contains("error.aipack.has_errors");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'LOI1'", Integer.class, c.id)).isZero();

        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", "không phải json")).raw()).contains("error.aipack.json_invalid");
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", "{\"bosskinPack\":\"2\",\"data\":{}}")).raw())
            .contains("error.aipack.version_unsupported");
        // Lỗi cụ thể thay cho "File trống": dán thiếu khối ngoài cùng, thiếu phiên bản / mã nhận dạng, data rỗng, dòng không khớp khoá nào
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        String inner = "\"data\": { \"department\": [ { \"department.code\": \"X1\" } ] }";
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", "  " + inner + "\n}")).raw())
            .contains("error.aipack.json_no_data");
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", "{\"data\":{\"department\":[]}}")).raw())
            .contains("error.aipack.version_missing");
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview",
            Map.of("json", "{\"bosskinPack\":\"1\",\"data\":{\"department\":[{\"department.code\":\"X1\"}]}}")).raw())
            .contains("error.aipack.fingerprint_missing");
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", mapper.writeValueAsString(pack("fp", Map.of())))).raw())
            .contains("error.aipack.data_empty");
        Map<String, Object> wrongKeys = new LinkedHashMap<>();
        wrongKeys.put("department", List.of(Map.of("Mã phòng ban", "SAI1", "Tên phòng ban", "Sai khoá")));
        var wrongPv = api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", mapper.writeValueAsString(pack("fp", wrongKeys))));
        assertThat(wrongPv.status()).isEqualTo(200);
        assertThat(wrongPv.raw()).contains("error.aipack.row_empty|department|1|").doesNotContain("error.excel.file_empty");
        var wrongApply = api.post(c.adminToken, "/api/v1/ai-pack/apply", Map.of("json", mapper.writeValueAsString(pack("fp", wrongKeys))));
        assertThat(wrongApply.status()).isEqualTo(400);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'SAI1'", Integer.class, c.id)).isZero();
        // bỏ rào ```json
        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("department", List.of(Map.of("department.code", "RAO1", "department.name", "Có rào")));
        String fenced = "Đây là kết quả:\n```json\n" + new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(pack("x", ok)) + "\n```\nHết.";
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", Map.of("json", fenced)).expectOk().body().path("diffs").toString())
            .contains("RAO1");
    }

    @Test
    @DisplayName("Công thức: ngày hiệu lực do người dùng chọn ghi đè giá trị AI; biến Global tạo cùng JSON dùng được")
    void formulaWithEffectiveDate() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("formula_variable", List.of(Map.of("variable.name", "THUONG_AI", "variable.label", "Thưởng AI", "variable.expression", "1000")));
        data.put("salary_formula", List.of(Map.of("formula.gradeCode", "NGAY300", "formula.formulaName", "Công thức AI",
            "formula.effectiveDate", "1999-01-01", "formula.expressionGross", "BASE_RATE * PRESENT_DAYS + THUONG_AI",
            "formula.expressionNet", "BASE_RATE * PRESENT_DAYS + THUONG_AI")));
        var req = importReq(pack("abc", data), "2099-03-01");
        var pv = api.post(c.adminToken, "/api/v1/ai-pack/preview", req).expectOk().body();
        assertThat(pv.path("hasFormula").asBoolean()).isTrue();
        assertThat(pv.path("diffs").toString()).doesNotContain("\"error\":\"");
        api.post(c.adminToken, "/api/v1/ai-pack/apply", req).expectOk();
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM salary_formulas f JOIN salary_grades g ON g.id = f.salary_grade_id WHERE g.company_id = ? AND f.effective_date = '2099-03-01'", Integer.class, c.id)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM salary_formulas f JOIN salary_grades g ON g.id = f.salary_grade_id WHERE g.company_id = ? AND f.effective_date = '1999-01-01'", Integer.class, c.id)).isZero();
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", importReq(pack("abc", data), "31/12/2099")).raw())
            .contains("error.aipack.effective_date_invalid");
    }

    @Test
    @DisplayName("Tính năng AI_PACK tắt → 403; thiếu quyền nhập → 403; tắt tính năng lương → phần lương vắng mặt")
    void featuresAndPermissions() {
        var c = fixture.standardCompany();
        String sys = sys();
        String plain = c.tokenOf(c.emp(1));
        assertThat(api.get(plain, "/api/v1/ai-pack/sections").status()).isEqualTo(403);

        List<String> noPay = CompanyFeatures.ALL.stream().filter(f -> !List.of("PAY_FORMULA", "TIME_BAND", "PIECE").contains(f)).toList();
        api.put(sys, "/admin/companies/" + c.id, Map.of("features", noPay)).expectOk();
        JsonNode s = api.get(c.adminToken, "/api/v1/ai-pack/sections").expectOk().body();
        assertThat(s.toString()).contains("department").doesNotContain("salary_formula")
            .contains("salary_grade")                 // bậc lương thuộc PAY_BASIC (còn bật), không theo PAY_FORMULA
            .doesNotContain("formula_catalog");

        List<String> noAi = CompanyFeatures.ALL.stream().filter(f -> !f.equals("AI_PACK")).toList();
        api.put(sys, "/admin/companies/" + c.id, Map.of("features", noAi)).expectOk();
        var off = api.get(c.adminToken, "/api/v1/ai-pack/sections");
        assertThat(off.status()).isEqualTo(403);
        assertThat(off.raw()).contains("error.company.feature_disabled");
    }

    @Test
    @DisplayName("Đường nhập chung: tải file .json của AI lên /excel/preview-import và /excel/import thì đi qua gói AI")
    void jsonThroughCommonImport() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", List.of(Map.of("department.code", "CHUNG1", "department.name", "Nhập chung")));
        byte[] bytes = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(pack("x", data));

        var pv = api.upload(c.adminToken, "/api/v1/excel/preview-import", "ai.json", bytes).expectOk().body();
        assertThat(pv.path("department").toString()).contains("CHUNG1");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'CHUNG1'", Integer.class, c.id)).isZero();

        api.upload(c.adminToken, "/api/v1/excel/import", "ai.json", bytes).expectOk();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'CHUNG1'", Integer.class, c.id)).isEqualTo(1);
    }

    @Test
    @DisplayName("JSON từ AI quá 500 dòng một loại bị từ chối ở bước xem trước; vai trò / người dùng không nhận từ AI")
    void rowCapAndNoAccessTypes() throws Exception {
        var c = fixture.standardCompany();
        List<Map<String, String>> many = new java.util.ArrayList<>();
        for (int i = 0; i < 501; i++) many.add(Map.of("department.code", "D" + i, "department.name", "P" + i));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", many);
        byte[] bytes = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(pack("x", data));
        var pv = api.upload(c.adminToken, "/api/v1/excel/preview-import", "ai.json", bytes);
        assertThat(pv.raw()).contains("error.aipack.too_many_rows");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM departments WHERE company_id = ? AND code = 'D0'", Integer.class, c.id)).isZero();

        Map<String, Object> access = new LinkedHashMap<>();
        access.put("role", List.of(Map.of("role.name", "Leo", "role.permissions", "PAYROLL_VIEW")));
        byte[] b2 = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsBytes(pack("x", access));
        var p2 = api.upload(c.adminToken, "/api/v1/excel/preview-import", "ai.json", b2);
        assertThat(p2.raw()).contains("error.aipack.type_not_allowed");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM roles WHERE company_id = ? AND name = 'Leo'", Integer.class, c.id)).isZero();
    }

    @Test
    @DisplayName("Mẫu xoay ca: gói AI có hướng dẫn bỏ qua ngày nghỉ / lễ là lựa chọn lúc áp dụng mẫu, cách viết chu kỳ theo ngày làm việc")
    void rotationGuide() {
        var c = fixture.standardCompany();
        String md = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("shift_rotation"))).expectOk().text("markdown");
        // ngôn ngữ request mặc định của test là vi (hoặc en tuỳ cấu hình): hướng dẫn phải có bằng đúng ngôn ngữ đó
        assertThat(md.contains("không tính vào chu kỳ") || md.contains("not counted in the cycle")).isTrue();
        assertThat(md).contains("CA1,CA2").contains("`0`");
    }

    @Test
    @DisplayName("Chọn công thức / biến thì gói tự kèm danh mục biến và hàm; loại ngoài gói (chấm công) bị bỏ qua")
    void scopeFromExportTypes() {
        var c = fixture.standardCompany();
        String md = api.post(c.adminToken, "/api/v1/ai-pack/build",
            Map.of("mode", "ADJUST", "scope", List.of("salary_formula", "attendance"))).expectOk().text("markdown");
        assertThat(md).contains("STANDARD_WORK_DAYS").contains("`formula.expressionGross`").doesNotContain("`department.code`");
    }

    @Test
    @DisplayName("Kèm dữ liệu cá nhân: có nhân viên / phân ca / chấm công / bảng lương như Excel; mặc định tắt thì chỉ có cấu trúc cột")
    void includePersonal() {
        var c = fixture.standardCompany();
        String off = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST")).expectOk().text("markdown");
        assertThat(off).contains("`attendance`").contains("`payroll`").contains("`shift_assignment`").contains("`leave_grant`")
            .doesNotContain(c.emp(1).email());
        String on = api.post(c.adminToken, "/api/v1/ai-pack/build",
            Map.of("mode", "ADJUST", "scope", List.of("employee", "payroll"), "includePersonal", true)).expectOk().text("markdown");
        assertThat(on).contains(c.emp(1).email()).contains("`payroll`");
        // payroll chỉ để tham khảo: không nằm trong loại nhập lại
        assertThat(on).contains("không nhập lại được");
    }

    @Test
    @DisplayName("Ngày hiệu lực công thức trong quá khứ bị từ chối; nhập nhiều loại một JSON (phòng ban mới + nhân viên thuộc phòng đó) thành công")
    void pastDateAndMultiType() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("salary_formula", List.of(Map.of("formula.gradeCode", "NGAY300", "formula.formulaName", "Cũ",
            "formula.expressionGross", "BASE_RATE", "formula.expressionNet", "BASE_RATE")));
        var past = api.post(c.adminToken, "/api/v1/ai-pack/preview", importReq(pack("x", f), "2000-01-01")).expectOk().body();
        assertThat(past.path("diffs").toString()).contains("error.aipack.effective_date_past");
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/apply", importReq(pack("x", f), "2000-01-01")).status()).isEqualTo(400);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", List.of(Map.of("department.code", "DA1", "department.name", "Phòng nhiều loại")));
        data.put("employee", List.of(Map.of("employee.fullName", "Nguyễn Nhiều Loại", "employee.email", c.email("nhieuloai"),
            "employee.departmentCode", "DA1")));
        var req = importReq(pack("x", data), null);
        var pv = api.post(c.adminToken, "/api/v1/ai-pack/preview", req).expectOk().body();
        assertThat(pv.path("diffs").toString()).doesNotContain("\"error\":\"");
        api.post(c.adminToken, "/api/v1/ai-pack/apply", req).expectOk();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employees e JOIN departments d ON d.id = e.department_id WHERE e.company_id = ? AND d.code = 'DA1'",
            Integer.class, c.id)).isEqualTo(1);
    }

    @Test
    @DisplayName("Cài đặt công ty qua AI: gói liệt kê khoá + mô tả; khoá nhạy cảm (ngày chốt lương) bị từ chối, khoá thường (dung sai) xem trước được")
    void companySettingsViaAi() throws Exception {
        var c = fixture.standardCompany();
        String md = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("company_setting"))).expectOk().text("markdown");
        assertThat(md).contains("attendance.checkInToleranceMinutes").contains("payroll.payrollCutoffDay");

        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("company_setting", List.of(Map.of("setting.key", "payroll.payrollCutoffDay", "setting.value", "20")));
        var pv = api.post(c.adminToken, "/api/v1/ai-pack/preview", importReq(pack("x", bad), null)).expectOk().body();
        assertThat(pv.path("diffs").toString()).contains("error.aipack.setting_not_ai_writable|payroll.payrollCutoffDay");
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/apply", importReq(pack("x", bad), null)).status()).isEqualTo(400);

        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("company_setting", List.of(Map.of("setting.key", "attendance.checkInToleranceMinutes", "setting.value", "7")));
        var req = importReq(pack("x", ok), null);
        assertThat(api.post(c.adminToken, "/api/v1/ai-pack/preview", req).expectOk().body().path("diffs").toString()).doesNotContain("\"error\":\"");
        api.post(c.adminToken, "/api/v1/ai-pack/apply", req).expectOk();
        assertThat(api.get(c.adminToken, "/api/v1/company-settings").expectOk().body().path("attendance").path("checkInToleranceMinutes").asInt()).isEqualTo(7);
    }
}
