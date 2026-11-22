package com.bosskin.it.workflow;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V52 · Quy trình tự tạo: mẫu đơn do công ty dựng (ô + tệp) + chuỗi duyệt tuần tự, thông báo, quyền, tệp đính kèm. */
class WorkflowTest extends IntegrationTest {

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private static final byte[] PDF = "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8);

    private Map<String, Object> field(String key, String label, String type, boolean required) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key); m.put("label", label); m.put("type", type); m.put("required", required);
        return m;
    }

    private Map<String, Object> step(String name, String kind, Map<String, Object> extra) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name); m.put("kind", kind);
        m.putAll(extra);
        return m;
    }

    private long template(Fixture.TestCompany c, Long hrUserId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Thanh toán chi phí");
        body.put("description", "Hoàn ứng kèm hoá đơn");
        body.put("fields", List.of(field("reason", "Lý do", "TEXTAREA", true), field("amount", "Số tiền", "MONEY", true),
            field("bill", "Hoá đơn", "FILE", false)));
        body.put("steps", List.of(step("Quản lý trực tiếp", "DIRECT_MANAGER", Map.of()),
            step("Kế toán", "USER", Map.of("userId", hrUserId))));
        return api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();
    }

    private void setManager(Fixture.TestCompany c, Fixture.Emp staff, Fixture.Emp lead) {
        api.put(c.adminToken, "/api/v1/employees/" + staff.id(), Map.of("managerId", lead.id())).expectOk();
    }

    private List<String> types(long userId) {
        return jdbc.queryForList("SELECT type FROM user_notifications WHERE user_id = ? ORDER BY id", String.class, userId);
    }

    @Test
    @DisplayName("Gửi đơn → quản lý duyệt → kế toán duyệt → xong; người gửi và người duyệt đều được báo; tệp đính kèm xem được")
    void happyPath_twoSteps_withFile() {
        var c = fixture.standardCompany();
        var staff = c.emp(7); var lead = c.emp(5); var acc = c.emp(1);
        setManager(c, staff, lead);
        long tpl = template(c, acc.userId());
        String sTok = c.tokenOf(staff), lTok = c.tokenOf(lead), aTok = c.tokenOf(acc);

        long fileId = api.uploadWith(sTok, "/api/v1/workflows/files", "hoadon.pdf", "application/pdf", PDF, Map.of()).expectOk().id();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("reason", "Mua văn phòng phẩm"); values.put("amount", 1250000); values.put("bill", List.of(fileId));
        var created = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", values)).expectOk();
        long id = created.id();
        assertThat(created.text("status")).isEqualTo("PENDING");
        assertThat(created.body().get("files")).hasSize(1);
        assertThat(types(lead.userId())).containsExactly("WORKFLOW");
        // tìm kiếm / lọc danh sách
        assertThat(api.get(sTok, "/api/v1/workflows/requests?scope=mine&keyword=chi").expectOk().body().get("total").asInt()).isEqualTo(1);
        assertThat(api.get(sTok, "/api/v1/workflows/requests?scope=mine&keyword=zzzkhongco").expectOk().body().get("total").asInt()).isZero();
        assertThat(api.get(sTok, "/api/v1/workflows/requests?scope=mine&status=REJECTED").expectOk().body().get("total").asInt()).isZero();
        assertThat(api.get(sTok, "/api/v1/workflows/requests?scope=mine&templateId=" + tpl).expectOk().body().get("total").asInt()).isEqualTo(1);

        // người ngoài / người gửi không duyệt được; kế toán chưa tới lượt
        assertThat(api.post(sTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).status()).isEqualTo(403);
        assertThat(api.post(aTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).status()).isEqualTo(403);
        assertThat(api.get(lTok, "/api/v1/workflows/requests/pending-count").expectOk().body().get("count").asInt()).isEqualTo(1);
        assertThat(api.get(aTok, "/api/v1/workflows/requests/pending-count").expectOk().body().get("count").asInt()).isZero();
        assertThat(api.get(lTok, "/api/v1/workflows/files/" + fileId + "/link").status()).isEqualTo(200);
        assertThat(api.get(c.tokenOf(c.emp(8)), "/api/v1/workflows/files/" + fileId + "/link").status()).isEqualTo(403);

        var step1 = api.post(lTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of("note", "Đồng ý")).expectOk();
        assertThat(step1.text("status")).isEqualTo("PENDING");
        assertThat(step1.body().get("currentStep").asInt()).isEqualTo(1);
        assertThat(types(acc.userId())).containsExactly("WORKFLOW");

        var done = api.post(aTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).expectOk();
        assertThat(done.text("status")).isEqualTo("APPROVED");
        assertThat(types(staff.userId())).containsExactly("WORKFLOW");
        assertThat(done.body().get("actions")).hasSize(3);   // SUBMIT + 2 × APPROVE
        assertThat(api.get(sTok, "/api/v1/workflows/requests?scope=mine").expectOk().body().get("total").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Thiếu ô bắt buộc → 400; từ chối; yêu cầu bổ sung → gửi lại → duyệt tiếp; huỷ")
    void validation_reject_needsInfo_cancel() {
        var c = fixture.standardCompany();
        var staff = c.emp(7); var lead = c.emp(5); var acc = c.emp(1);
        setManager(c, staff, lead);
        long tpl = template(c, acc.userId());
        String sTok = c.tokenOf(staff), lTok = c.tokenOf(lead);

        var missing = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", Map.of("reason", "x")));
        assertThat(missing.status()).isEqualTo(400);
        assertThat(missing.raw()).contains("error.workflow.field_required");

        Map<String, Object> ok = Map.of("reason", "Công tác", "amount", 500000);
        long a = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", ok)).expectOk().id();
        assertThat(api.post(lTok, "/api/v1/workflows/requests/" + a + "/request-info", Map.of()).raw()).contains("error.workflow.note_required");
        var info = api.post(lTok, "/api/v1/workflows/requests/" + a + "/request-info", Map.of("note", "Cần hoá đơn")).expectOk();
        assertThat(info.text("status")).isEqualTo("NEEDS_INFO");
        assertThat(info.body().get("canResubmit").asBoolean()).isFalse();
        assertThat(api.get(sTok, "/api/v1/workflows/requests/" + a).expectOk().body().get("canResubmit").asBoolean()).isTrue();
        assertThat(api.post(lTok, "/api/v1/workflows/requests/" + a + "/approve", Map.of()).status()).isEqualTo(409);

        var again = api.put(sTok, "/api/v1/workflows/requests/" + a, Map.of("values", Map.of("reason", "Công tác", "amount", 600000))).expectOk();
        assertThat(again.text("status")).isEqualTo("PENDING");
        assertThat(again.body().get("values").get("amount").decimalValue().intValue()).isEqualTo(600000);
        var rej = api.post(lTok, "/api/v1/workflows/requests/" + a + "/reject", Map.of("note", "Vượt ngân sách")).expectOk();
        assertThat(rej.text("status")).isEqualTo("REJECTED");

        long b = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", ok)).expectOk().id();
        assertThat(api.post(sTok, "/api/v1/workflows/requests/" + b + "/cancel", Map.of()).expectOk().text("status")).isEqualTo("CANCELLED");
        assertThat(api.post(lTok, "/api/v1/workflows/requests/" + b + "/approve", Map.of()).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("Phân quyền: chỉ WORKFLOW_MANAGE dựng mẫu; nhân viên thường thấy mẫu đang dùng; người gửi không có quản lý → 409 no_approver")
    void permissions_and_noApprover() {
        var c = fixture.standardCompany();
        var staff = c.emp(7); var acc = c.emp(1);
        long tpl = template(c, acc.userId());
        String sTok = c.tokenOf(staff);

        Map<String, Object> valid = new LinkedHashMap<>();
        valid.put("name", "x"); valid.put("fields", List.of(field("a", "A", "TEXT", false)));
        valid.put("steps", List.of(step("Bước", "DIRECT_MANAGER", Map.of())));
        assertThat(api.post(sTok, "/api/v1/workflows/templates", valid).status()).isEqualTo(403);
        assertThat(api.put(sTok, "/api/v1/workflows/templates/" + tpl, valid).status()).isEqualTo(403);
        assertThat(api.delete(sTok, "/api/v1/workflows/templates/" + tpl).status()).isEqualTo(403);
        assertThat(api.get(sTok, "/api/v1/workflows/templates").expectOk().body()).hasSize(1);
        var approvers = api.get(c.adminToken, "/api/v1/workflows/approver-options").expectOk().body().get("users");
        assertThat(approvers.toString()).contains(" · " + staff.code() + " · ");   // tên · mã · phòng ban
        assertThat(api.get(sTok, "/api/v1/workflows/requests?scope=all").status()).isEqualTo(403);

        // staff chưa có quản lý trực tiếp → bước 1 không có người duyệt
        var res = api.post(sTok, "/api/v1/workflows/requests",
            Map.of("templateId", tpl, "values", Map.of("reason", "x", "amount", 1)));
        assertThat(res.status()).isEqualTo(409);
        assertThat(res.raw()).contains("error.workflow.no_approver");

        // ô lạ / bước thiếu người duyệt khi dựng mẫu → 400
        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("name", "Lỗi"); bad.put("fields", List.of(field("a", "A", "NOPE", false)));
        bad.put("steps", List.of(step("Bước", "DIRECT_MANAGER", Map.of())));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", bad).raw()).contains("error.workflow.field_invalid");
        bad.put("fields", List.of(field("a", "A", "TEXT", false)));
        bad.put("steps", List.of(step("Bước", "USER", Map.of())));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", bad).raw()).contains("error.workflow.step_invalid");

        // đổi mẫu không ảnh hưởng đơn đã gửi (chụp bản mẫu lúc gửi)
        var lead = c.emp(5);
        setManager(c, staff, lead);
        long id = api.post(sTok, "/api/v1/workflows/requests",
            Map.of("templateId", tpl, "values", Map.of("reason", "x", "amount", 1))).expectOk().id();
        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("name", "Đổi tên mẫu"); upd.put("fields", List.of(field("only", "Chỉ một ô", "TEXT", false)));
        upd.put("steps", List.of(step("Kế toán", "USER", Map.of("userId", acc.userId()))));
        api.put(c.adminToken, "/api/v1/workflows/templates/" + tpl, upd).expectOk();
        var d = api.get(sTok, "/api/v1/workflows/requests/" + id).expectOk().body();
        assertThat(d.get("templateName").asString()).isEqualTo("Thanh toán chi phí");
        assertThat(d.get("steps")).hasSize(2);
        assertThat(api.get(c.adminToken, "/api/v1/workflows/requests?scope=all").expectOk().body().get("total").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Ô chọn một lấy từ danh sách có sẵn (phòng ban): lưu id, hiện tên; id lạ → 400; nguồn lạ → 400")
    void selectFromSource_department() {
        var c = fixture.standardCompany();
        var staff = c.emp(7); var lead = c.emp(5);
        setManager(c, staff, lead);
        Map<String, Object> dept = field("dept", "Phòng ban", "SELECT", true);
        dept.put("source", "DEPARTMENT");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Điều chuyển"); body.put("fields", List.of(dept));
        body.put("steps", List.of(step("Quản lý", "DIRECT_MANAGER", Map.of())));
        long tpl = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();

        String sTok = c.tokenOf(staff);
        var opts = api.get(sTok, "/api/v1/workflows/source-options?source=DEPARTMENT").expectOk().body();
        assertThat(opts.size()).isGreaterThan(0);
        long deptId = opts.get(0).get("id").asLong();
        String deptName = opts.get(0).get("name").asString();
        assertThat(api.get(sTok, "/api/v1/workflows/source-options?source=NOPE").status()).isEqualTo(400);

        assertThat(api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", Map.of("dept", 999999))).status()).isEqualTo(400);
        var created = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", Map.of("dept", deptId))).expectOk();
        assertThat(created.body().get("values").get("dept").asLong()).isEqualTo(deptId);
        assertThat(created.body().get("valueLabels").get("dept").asString()).isEqualTo(deptName);

        Map<String, Object> badSrc = new LinkedHashMap<>(body);
        Map<String, Object> f2 = field("x", "X", "SELECT", false);
        f2.put("source", "SALARY");
        badSrc.put("fields", List.of(f2));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", badSrc).raw()).contains("error.workflow.field_invalid");
    }

    @Test
    @DisplayName("Ô chọn nhân viên: không có quyền xem nhân viên thì chỉ chọn được mình + cấp dưới trực tiếp; người khác → 400")
    void employeeField_limitedToSelfAndReports() {
        var c = fixture.standardCompany();
        var lead = c.emp(5); var staff = c.emp(7); var other = c.emp(8);
        setManager(c, staff, lead);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Đề xuất"); body.put("fields", List.of(field("who", "Nhân viên", "EMPLOYEE", true)));
        body.put("steps", List.of(step("Kế toán", "USER", Map.of("userId", c.emp(1).userId()))));
        long tpl = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();

        String lTok = c.tokenOf(lead);
        var opts = api.get(lTok, "/api/v1/workflows/source-options?source=EMPLOYEE").expectOk().body();
        java.util.Set<Long> ids = new java.util.HashSet<>();
        opts.forEach(o -> ids.add(o.get("id").asLong()));
        assertThat(ids).contains(lead.id(), staff.id()).doesNotContain(other.id());

        assertThat(api.post(lTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", Map.of("who", other.id()))).status()).isEqualTo(400);
        assertThat(api.post(lTok, "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", Map.of("who", staff.id()))).status()).isEqualTo(201);
    }

    private Map<String, Object> actionStep(String name, String action, String emp, String value, String date) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name); m.put("type", "ACTION"); m.put("action", action);
        m.put("params", Map.of("employee", emp, "value", value, "date", date));
        return m;
    }

    @Test
    @DisplayName("Bước hành động: duyệt xong tự đổi bậc lương (ghi mốc công tác); ngày hiệu lực trước ngày vào làm → ACTION_FAILED, chỉ WORKFLOW_MANAGE được thực thi lại")
    void actionStep_setsSalaryGrade_orFails() {
        var c = fixture.standardCompany();
        var lead = c.emp(5); var staff = c.emp(7);
        setManager(c, staff, lead);
        Long gradeId = jdbc.queryForObject("SELECT id FROM salary_grades WHERE company_id = ? AND deleted = 0 LIMIT 1", Long.class, c.id);
        Map<String, Object> grade = field("grade", "Bậc mới", "SELECT", true);
        grade.put("source", "SALARY_GRADE");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Nâng bậc");
        body.put("fields", List.of(field("emp", "Nhân viên", "EMPLOYEE", true), grade, field("from", "Ngày hiệu lực", "DATE", true)));
        body.put("steps", List.of(step("Quản lý", "DIRECT_MANAGER", Map.of()), actionStep("Đổi bậc", "SET_SALARY_GRADE", "emp", "grade", "from")));
        long tpl = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();

        String sTok = c.tokenOf(staff), lTok = c.tokenOf(lead);
        jdbc.update("UPDATE employees SET salary_grade_id = NULL WHERE id = ?", staff.id());
        long ok = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl,
            "values", Map.of("emp", staff.id(), "grade", gradeId, "from", java.time.LocalDate.now().toString()))).expectOk().id();
        var done = api.post(lTok, "/api/v1/workflows/requests/" + ok + "/approve", Map.of()).expectOk();
        assertThat(done.text("status")).isEqualTo("APPROVED");
        assertThat(jdbc.queryForObject("SELECT salary_grade_id FROM employees WHERE id = ?", Long.class, staff.id())).isEqualTo(gradeId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employee_job_histories WHERE employee_id = ? AND change_type = 'SALARY_CHANGE' AND note LIKE 'Nâng bậc #%'", Long.class, staff.id())).isEqualTo(1L);
        assertThat(done.body().get("actions").toString()).contains("ACTION_DONE");

        long bad = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl,
            "values", Map.of("emp", staff.id(), "grade", gradeId, "from", "2020-01-01"))).expectOk().id();
        var failed = api.post(lTok, "/api/v1/workflows/requests/" + bad + "/approve", Map.of()).expectOk();
        assertThat(failed.text("status")).isEqualTo("ACTION_FAILED");
        assertThat(failed.body().get("canRetry").asBoolean()).isFalse();
        assertThat(api.get(c.adminToken, "/api/v1/workflows/requests/" + bad).expectOk().body().get("canRetry").asBoolean()).isTrue();
        assertThat(api.post(lTok, "/api/v1/workflows/requests/" + bad + "/retry-action", Map.of()).status()).isEqualTo(403);
        assertThat(api.post(c.adminToken, "/api/v1/workflows/requests/" + bad + "/retry-action", Map.of()).expectOk().text("status")).isEqualTo("ACTION_FAILED");
    }

    @Test
    @DisplayName("Dựng mẫu: bước hành động đứng đầu / ô tham chiếu sai loại hoặc không bắt buộc → 400")
    void actionStep_validation() {
        var c = fixture.standardCompany();
        Map<String, Object> grade = field("grade", "Bậc mới", "SELECT", true);
        grade.put("source", "SALARY_GRADE");
        List<Object> fields = List.of(field("emp", "Nhân viên", "EMPLOYEE", true), grade, field("from", "Ngày", "DATE", true));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "X"); body.put("fields", fields);
        body.put("steps", List.of(actionStep("Đổi bậc", "SET_SALARY_GRADE", "emp", "grade", "from"), step("Quản lý", "DIRECT_MANAGER", Map.of())));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", body).raw()).contains("error.workflow.action_invalid");
        body.put("steps", List.of(step("Quản lý", "DIRECT_MANAGER", Map.of()), actionStep("Đổi chức vụ", "SET_POSITION", "emp", "grade", "from")));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", body).raw()).contains("error.workflow.action_invalid");
        body.put("steps", List.of(step("Quản lý", "DIRECT_MANAGER", Map.of()), actionStep("Đổi bậc", "SET_SALARY_GRADE", "emp", "grade", "from")));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", body).status()).isEqualTo(201);
    }

    private long actionTemplate(Fixture.TestCompany c, Long hrUserId) {
        Map<String, Object> grade = field("grade", "Bậc mới", "SELECT", true);
        grade.put("source", "SALARY_GRADE");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Nâng bậc");
        body.put("fields", List.of(field("emp", "Nhân viên", "EMPLOYEE", true), grade, field("from", "Ngày hiệu lực", "DATE", true)));
        List<Object> steps = new java.util.ArrayList<>(List.of(step("Quản lý", "DIRECT_MANAGER", Map.of())));
        if (hrUserId != null) steps.add(step("Nhân sự", "USER", Map.of("userId", hrUserId)));
        steps.add(actionStep("Đổi bậc", "SET_SALARY_GRADE", "emp", "grade", "from"));
        body.put("steps", steps);
        return api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();
    }

    @Test
    @DisplayName("Duyệt hai lần cùng lúc: hành động chỉ chạy một lần (khoá dòng đơn)")
    void concurrentApproveRunsActionOnce() throws Exception {
        var c = fixture.standardCompany();
        var lead = c.emp(5); var staff = c.emp(7);
        setManager(c, staff, lead);
        Long gradeId = jdbc.queryForObject("SELECT id FROM salary_grades WHERE company_id = ? AND deleted = 0 LIMIT 1", Long.class, c.id);
        long tpl = actionTemplate(c, null);
        String sTok = c.tokenOf(staff), lTok = c.tokenOf(lead);
        long id = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl,
            "values", Map.of("emp", staff.id(), "grade", gradeId, "from", java.time.LocalDate.now().toString()))).expectOk().id();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        var a = pool.submit(() -> { start.await(); return api.post(lTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).status(); });
        var b = pool.submit(() -> { start.await(); return api.post(lTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).status(); });
        start.countDown();
        int sa = a.get(), sb = b.get();
        pool.shutdown();
        assertThat(java.util.List.of(sa, sb)).as("một 200, một 409").containsExactlyInAnyOrder(200, 409);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employee_job_histories WHERE employee_id = ? AND change_type = 'SALARY_CHANGE' AND note LIKE 'Nâng bậc #%'", Long.class, staff.id())).isEqualTo(1L);
    }

    @Test
    @DisplayName("Gửi lại sau khi bị yêu cầu bổ sung mà đổi ô của bước hành động → duyệt lại từ bước đầu")
    void resubmitChangingActionInputRestartsApproval() {
        var c = fixture.standardCompany();
        var lead = c.emp(5); var staff = c.emp(7); var acc = c.emp(2);
        setManager(c, staff, lead);
        Long gradeId = jdbc.queryForObject("SELECT id FROM salary_grades WHERE company_id = ? AND deleted = 0 LIMIT 1", Long.class, c.id);
        long tpl = actionTemplate(c, acc.userId());
        String sTok = c.tokenOf(staff), lTok = c.tokenOf(lead), aTok = c.tokenOf(acc);
        long id = api.post(sTok, "/api/v1/workflows/requests", Map.of("templateId", tpl,
            "values", Map.of("emp", staff.id(), "grade", gradeId, "from", java.time.LocalDate.now().toString()))).expectOk().id();
        api.post(lTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).expectOk();
        api.post(aTok, "/api/v1/workflows/requests/" + id + "/request-info", Map.of("note", "Cần xác nhận")).expectOk();
        // đổi ngày hiệu lực → quay lại bước quản lý
        api.put(sTok, "/api/v1/workflows/requests/" + id, Map.of("values",
            Map.of("emp", staff.id(), "grade", gradeId, "from", java.time.LocalDate.now().minusDays(1).toString()))).expectOk();
        assertThat(api.post(aTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).status()).isEqualTo(403);
        api.post(lTok, "/api/v1/workflows/requests/" + id + "/approve", Map.of()).expectOk();
    }

    @Test
    @DisplayName("WORKFLOW_VIEW theo phạm vi phòng ban: chỉ thấy đơn / tệp của phòng được chỉ định; người duyệt phải có WORKFLOW_SUBMIT")
    void manageScope_and_approverNeedsSubmit() {
        var c = fixture.standardCompany();
        long kt = c.departments.get("KT"), sx = c.departments.get("SX");
        var ktEmp = c.employees.stream().filter(x -> x.departmentId() == kt).findFirst().orElseThrow();
        var sxEmp = c.employees.stream().filter(x -> x.departmentId() == sx).findFirst().orElseThrow();
        var lead = c.employees.stream().filter(x -> x.departmentId() == sx && x.id() != sxEmp.id()).findFirst().orElseThrow();
        setManager(c, sxEmp, lead);
        setManager(c, ktEmp, c.employees.stream().filter(x -> x.departmentId() == kt && x.id() != ktEmp.id()).findFirst().orElseThrow());

        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Quản lý quy trình KT", "description", "test",
            "permissions", List.of("WORKFLOW_SUBMIT", "WORKFLOW_VIEW"), "roleViewAllCompany", true,
            "deptScopes", Map.of("WORKFLOW_VIEW", List.of(kt)))).expectOk().id();
        api.put(c.adminToken, "/api/v1/users/" + ktEmp.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
        String mgr = c.tokenOf(ktEmp);

        var approver = c.employees.stream().filter(x -> x.departmentId() != kt && x.departmentId() != sx).findFirst().orElseThrow();
        long tpl = template(c, approver.userId());
        Map<String, Object> vals = Map.of("reason", "Công tác", "amount", 500000);
        long fromSx = api.post(c.tokenOf(sxEmp), "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", vals)).expectOk().id();
        long fromKt = api.post(c.tokenOf(ktEmp), "/api/v1/workflows/requests", Map.of("templateId", tpl, "values", vals)).expectOk().id();

        var all = api.get(mgr, "/api/v1/workflows/requests?scope=all").expectOk().body().get("content");
        List<Long> ids = new java.util.ArrayList<>();
        all.forEach(n -> ids.add(n.path("id").asLong()));
        assertThat(ids).contains(fromKt).doesNotContain(fromSx);
        assertThat(api.get(mgr, "/api/v1/workflows/requests/" + fromSx).status()).isEqualTo(403);
        // admin (không giới hạn) thấy cả hai
        var adminAll = api.get(c.adminToken, "/api/v1/workflows/requests?scope=all").expectOk().body().get("content");
        List<Long> adminIds = new java.util.ArrayList<>();
        adminAll.forEach(n -> adminIds.add(n.path("id").asLong()));
        assertThat(adminIds).contains(fromKt, fromSx);

        // người duyệt không có WORKFLOW_SUBMIT: không hiện trong danh sách chọn, không chọn được
        long noSub = api.post(c.adminToken, "/api/v1/roles", Map.of("name", "Chỉ xem NV", "description", "test",
            "permissions", List.of("EMPLOYEE_VIEW"), "roleViewAllCompany", true)).expectOk().id();
        var other = c.employees.stream().filter(x -> x.id() != ktEmp.id() && x.id() != sxEmp.id() && x.id() != lead.id() && x.id() != approver.id()).findFirst().orElseThrow();
        api.put(c.adminToken, "/api/v1/users/" + other.userId() + "/roles", Map.of("roleIds", List.of(noSub))).expectOk();
        var opts = api.get(c.adminToken, "/api/v1/workflows/approver-options").expectOk().body();
        assertThat(opts.get("users").toString()).doesNotContain(other.code());
        assertThat(opts.get("roles").toString()).doesNotContain("Chỉ xem NV");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "X"); body.put("fields", List.of(field("a", "A", "TEXT", true)));
        body.put("steps", List.of(step("Duyệt", "USER", Map.of("userId", other.userId()))));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", body).raw()).contains("error.workflow.step_invalid");
    }

    @Test
    @DisplayName("Lưu vai trò có WORKFLOW_MANAGE mà thiếu WORKFLOW_VIEW → không tự thêm Xem (quyền phụ thuộc bị vô hiệu hoá khi tính quyền hiệu lực)")
    void manageImpliesView_submitDoesNot() {
        var c = fixture.standardCompany();
        long r1 = api.post(c.adminToken, "/api/v1/roles", Map.of("name", "Dựng mẫu", "description", "t",
            "permissions", List.of("WORKFLOW_SUBMIT", "WORKFLOW_MANAGE"), "roleViewAllCompany", true)).expectOk().id();
        long r2 = api.post(c.adminToken, "/api/v1/roles", Map.of("name", "Chỉ gửi", "description", "t",
            "permissions", List.of("WORKFLOW_SUBMIT"), "roleViewAllCompany", true)).expectOk().id();
        assertThat(jdbc.queryForList("SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id WHERE rp.role_id = ?", String.class, r1))
            .containsExactlyInAnyOrder("WORKFLOW_SUBMIT", "WORKFLOW_MANAGE");
        assertThat(jdbc.queryForList("SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id WHERE rp.role_id = ?", String.class, r2))
            .containsExactly("WORKFLOW_SUBMIT");
    }

    @Test
    @DisplayName("Công ty tắt quy trình (companies.workflow_enabled) → API quy trình 403 error.workflow.disabled; bật lại dùng được")
    void companySwitch_disablesApi() {
        var c = fixture.standardCompany();
        assertThat(api.get(c.adminToken, "/api/v1/workflows/templates").status()).isEqualTo(200);
        jdbc.update("UPDATE companies SET workflow_enabled = 0 WHERE id = ?", c.id);
        var off = api.get(c.adminToken, "/api/v1/workflows/templates");
        assertThat(off.status()).isEqualTo(403);
        assertThat(off.raw()).contains("error.workflow.disabled");
        jdbc.update("UPDATE companies SET workflow_enabled = 1 WHERE id = ?", c.id);
        assertThat(api.get(c.adminToken, "/api/v1/workflows/templates").status()).isEqualTo(200);
    }

    private long roleWith(Fixture.TestCompany c, String name, List<String> perms) {
        return api.post(c.adminToken, "/api/v1/roles", Map.of("name", name, "description", "t",
            "permissions", perms, "roleViewAllCompany", true)).expectOk().id();
    }

    private void giveRole(Fixture.TestCompany c, Fixture.Emp e, long roleId) {
        api.put(c.adminToken, "/api/v1/users/" + e.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
    }

    private Map<String, Object> templateBody(Long approverUserId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Mẫu vai trò");
        body.put("fields", List.of(field("reason", "Lý do", "TEXT", true)));
        body.put("steps", List.of(step("Duyệt", "USER", Map.of("userId", approverUserId))));
        return body;
    }

    @Test
    @DisplayName("Mẫu giới hạn vai trò được gửi: người ngoài vai trò không thấy mẫu ở hộp chọn và gửi bị 403; vai trò lạ công ty bị từ chối")
    void submitRoles_restrictSubmitters() {
        var c = fixture.standardCompany();
        var approver = c.emp(1); var inRole = c.emp(7); var outRole = c.emp(8);
        long rIn = roleWith(c, "Được gửi", List.of("WORKFLOW_SUBMIT"));
        long rOut = roleWith(c, "Không được gửi", List.of("WORKFLOW_SUBMIT"));
        giveRole(c, inRole, rIn); giveRole(c, outRole, rOut); giveRole(c, approver, rOut);

        var body = templateBody(approver.userId());
        body.put("submitRoleIds", List.of(rIn));
        long tpl = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();
        Map<String, Object> req = Map.of("templateId", tpl, "values", Map.of("reason", "x"));

        assertThat(api.get(c.tokenOf(inRole), "/api/v1/workflows/templates?forSubmit=true").expectOk().raw()).contains("Mẫu vai trò");
        assertThat(api.get(c.tokenOf(outRole), "/api/v1/workflows/templates?forSubmit=true").expectOk().raw()).doesNotContain("Mẫu vai trò");
        var denied = api.post(c.tokenOf(outRole), "/api/v1/workflows/requests", req);
        assertThat(denied.status()).isEqualTo(403);
        assertThat(denied.raw()).contains("error.workflow.submit_role_denied");
        assertThat(api.post(c.tokenOf(inRole), "/api/v1/workflows/requests", req).status()).isEqualTo(201);

        // không giới hạn (danh sách rỗng) = như cũ
        body.put("submitRoleIds", List.of());
        long open = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();
        assertThat(api.post(c.tokenOf(outRole), "/api/v1/workflows/requests",
            Map.of("templateId", open, "values", Map.of("reason", "x"))).status()).isEqualTo(201);

        body.put("submitRoleIds", List.of(999999999L));
        assertThat(api.post(c.adminToken, "/api/v1/workflows/templates", body).raw()).contains("error.workflow.role_invalid");
    }

    @Test
    @DisplayName("Mẫu giới hạn vai trò được xem: người có WORKFLOW_VIEW nhưng ngoài vai trò không thấy đơn; người gửi, người duyệt, WORKFLOW_MANAGE vẫn thấy")
    void viewRoles_restrictViewers() {
        var c = fixture.standardCompany();
        var approver = c.emp(1); var sender = c.emp(7); var viewerIn = c.emp(8); var viewerOut = c.emp(9);
        long rSend = roleWith(c, "Gửi", List.of("WORKFLOW_SUBMIT"));
        long rIn = roleWith(c, "Xem trong", List.of("WORKFLOW_SUBMIT", "WORKFLOW_VIEW"));
        long rOut = roleWith(c, "Xem ngoài", List.of("WORKFLOW_SUBMIT", "WORKFLOW_VIEW"));
        giveRole(c, sender, rSend); giveRole(c, viewerIn, rIn); giveRole(c, viewerOut, rOut); giveRole(c, approver, rSend);

        var body = templateBody(approver.userId());
        body.put("viewRoleIds", List.of(rIn));
        long tpl = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();
        long id = api.post(c.tokenOf(sender), "/api/v1/workflows/requests",
            Map.of("templateId", tpl, "values", Map.of("reason", "x"))).expectOk().id();

        assertThat(api.get(c.tokenOf(viewerIn), "/api/v1/workflows/requests?scope=all").expectOk().body().get("total").asInt()).isEqualTo(1);
        assertThat(api.get(c.tokenOf(viewerIn), "/api/v1/workflows/requests/" + id).status()).isEqualTo(200);
        assertThat(api.get(c.tokenOf(viewerOut), "/api/v1/workflows/requests?scope=all").expectOk().body().get("total").asInt()).isZero();
        assertThat(api.get(c.tokenOf(viewerOut), "/api/v1/workflows/requests/" + id).status()).isEqualTo(403);
        // người gửi, người duyệt, quản lý quy trình luôn thấy
        assertThat(api.get(c.tokenOf(sender), "/api/v1/workflows/requests/" + id).status()).isEqualTo(200);
        assertThat(api.get(c.tokenOf(approver), "/api/v1/workflows/requests/" + id).status()).isEqualTo(200);
        assertThat(api.get(c.adminToken, "/api/v1/workflows/requests/" + id).status()).isEqualTo(200);
        assertThat(api.get(c.adminToken, "/api/v1/workflows/requests?scope=all").expectOk().body().get("total").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Xoá mẫu có giới hạn xem vẫn che đơn cũ; xoá vai trò đã chọn thì sửa lại mẫu vẫn lưu được")
    void deletedTemplateKeepsViewRestriction_deletedRoleDoesNotLockTemplate() {
        var c = fixture.standardCompany();
        var approver = c.emp(1); var sender = c.emp(7); var viewerOut = c.emp(9);
        long rSend = roleWith(c, "Gửi", List.of("WORKFLOW_SUBMIT"));
        long rIn = roleWith(c, "Xem trong", List.of("WORKFLOW_SUBMIT", "WORKFLOW_VIEW"));
        long rOut = roleWith(c, "Xem ngoài", List.of("WORKFLOW_SUBMIT", "WORKFLOW_VIEW"));
        giveRole(c, sender, rSend); giveRole(c, viewerOut, rOut); giveRole(c, approver, rSend);

        var body = templateBody(approver.userId());
        body.put("viewRoleIds", List.of(rIn));
        long tpl = api.post(c.adminToken, "/api/v1/workflows/templates", body).expectOk().id();
        long id = api.post(c.tokenOf(sender), "/api/v1/workflows/requests",
            Map.of("templateId", tpl, "values", Map.of("reason", "x"))).expectOk().id();
        assertThat(api.delete(c.adminToken, "/api/v1/workflows/templates/" + tpl).status()).isBetween(200, 204);
        assertThat(api.get(c.tokenOf(viewerOut), "/api/v1/workflows/requests?scope=all").expectOk().body().get("total").asInt()).isZero();
        assertThat(api.get(c.tokenOf(viewerOut), "/api/v1/workflows/requests/" + id).status()).isEqualTo(403);

        // xoá vai trò đang được chọn → mẫu vẫn đọc và lưu lại được
        var b2 = templateBody(approver.userId());
        b2.put("name", "Mẫu 2"); b2.put("submitRoleIds", List.of(rSend, rIn));
        long t2 = api.post(c.adminToken, "/api/v1/workflows/templates", b2).expectOk().id();
        assertThat(api.delete(c.adminToken, "/api/v1/roles/" + rIn).status()).isBetween(200, 204);
        var got = api.get(c.adminToken, "/api/v1/workflows/templates/" + t2).expectOk();
        assertThat(got.body().get("submitRoleIds").toString()).isEqualTo("[" + rSend + "]");
        var put = templateBody(approver.userId());
        put.put("name", "Mẫu 2"); put.put("submitRoleIds", List.of(rSend));
        assertThat(api.put(c.adminToken, "/api/v1/workflows/templates/" + t2, put).status()).isEqualTo(200);
    }
}
