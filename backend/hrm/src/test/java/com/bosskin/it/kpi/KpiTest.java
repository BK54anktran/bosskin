package com.bosskin.it.kpi;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V65 · KPI tuỳ biến: công tắc, bộ KPI + kiểm tra, phân công, mục tiêu, bản ghi, quyền theo vai trò từng bộ + phạm vi. */
class KpiTest extends IntegrationTest {

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private Map<String, Object> field(String code, String label, String type, String agg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code); m.put("label", label); m.put("type", type); m.put("agg", agg);
        return m;
    }

    private Map<String, Object> indicator(String code, String field, String agg, int weight) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code); m.put("label", code); m.put("field", field); m.put("agg", agg); m.put("weight", weight);
        return m;
    }

    private Map<String, Object> scale(int from, double factor, String label) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", from); m.put("factor", factor); m.put("label", label);
        return m;
    }

    /** Bộ "KD": doanh số (SUM, 70%) + hợp đồng (COUNT, 30%), kỳ quý, tháng tính 3/6/9/12. */
    Map<String, Object> setBody(String code, List<Long> viewRoles, List<Long> writeRoles) {
        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("fields", List.of(field("DOANHSO", "Doanh số", "MONEY", "SUM"), field("HOPDONG", "Số hợp đồng", "NUMBER", "COUNT"),
            field("GHICHU", "Ghi chú", "TEXT", "SUM")));
        spec.put("indicators", List.of(indicator("DS", "DOANHSO", "SUM", 70), indicator("HD", "HOPDONG", "COUNT", 30)));
        spec.put("scale", List.of(scale(100, 1.0, "A"), scale(90, 0.8, "B"), scale(70, 0.5, "C")));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code); m.put("name", "KPI kinh doanh"); m.put("periodType", "QUARTERLY");
        m.put("calcMonths", List.of(3, 6, 9, 12)); m.put("active", true); m.put("selfEntry", false);
        m.put("viewRoleIds", viewRoles); m.put("writeRoleIds", writeRoles); m.put("spec", spec);
        return m;
    }

    private void enable(Fixture.TestCompany c) {
        jdbc.update("UPDATE companies SET kpi_enabled = 1 WHERE id = ?", c.id);
    }

    private long role(Fixture.TestCompany c, String name, List<String> perms) {
        return api.post(c.adminToken, "/api/v1/roles", Map.of("name", name, "description", "t", "permissions", perms,
            "roleViewAllCompany", true)).expectOk().id();
    }

    private void give(Fixture.TestCompany c, Fixture.Emp e, long roleId) {
        api.put(c.adminToken, "/api/v1/users/" + e.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
    }

    private Map<String, Object> assignBody(Fixture.Emp e, String from) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeId", e.id()); m.put("fromDate", from);
        return m;
    }

    private Map<String, Object> entryBody(Fixture.Emp e, String date, Object doanhSo, Object hopDong) {
        Map<String, Object> vals = new LinkedHashMap<>();
        if (doanhSo != null) vals.put("DOANHSO", doanhSo);
        if (hopDong != null) vals.put("HOPDONG", hopDong);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeId", e.id()); m.put("entryDate", date); m.put("values", vals);
        return m;
    }

    @Test
    @DisplayName("Tắt KPI → mọi API 403 error.kpi.disabled; bật thì dùng được; bật / tắt cần KPI_MANAGE")
    void switchAndPermissions() {
        var c = fixture.standardCompany();
        var off = api.get(c.adminToken, "/api/v1/kpi/sets");
        assertThat(off.status()).isEqualTo(403);
        assertThat(off.raw()).contains("error.kpi.disabled");
        enable(c);
        assertThat(api.get(c.adminToken, "/api/v1/kpi/sets").status()).isEqualTo(200);
        // vai trò "Nhân viên" sinh sẵn: có KPI_SELF, KHÔNG có KPI_VIEW
        List<String> perms = jdbc.queryForList("""
            SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
            JOIN roles r ON r.id = rp.role_id WHERE r.company_id = ? AND r.name = 'Nhân viên' AND p.code LIKE 'KPI%'""", String.class, c.id);
        assertThat(perms).containsExactly("KPI_SELF");
        // lưu vai trò chỉ có KPI_SELF không kéo theo KPI_VIEW
        long r = role(c, "Chỉ tôi", List.of("KPI_SELF"));
        assertThat(jdbc.queryForList("SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id WHERE rp.role_id = ?",
            String.class, r)).containsExactly("KPI_SELF");
        // KPI_MANAGE lưu đúng như gửi, không tự thêm KPI_VIEW
        long m = role(c, "Quản lý KPI", List.of("KPI_MANAGE"));
        assertThat(jdbc.queryForList("SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id WHERE rp.role_id = ?",
            String.class, m)).containsExactly("KPI_MANAGE");
        // người chỉ có KPI_SELF không dựng bộ, không bật / tắt
        var e = c.emp(7);
        give(c, e, r);
        assertThat(api.post(c.tokenOf(e), "/api/v1/kpi/sets", setBody("KD", List.of(), List.of())).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Kiểm tra bộ KPI: trọng số, mã trùng, thang, kỳ, vai trò lạ, trùng tên biến; sửa tăng phiên bản; mã không đổi")
    void setValidation() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        var ok = api.post(t, "/api/v1/kpi/sets", setBody("KD", List.of(), List.of())).expectOk();
        long id = ok.id();
        assertThat(ok.body().get("version").asInt()).isEqualTo(1);

        assertThat(api.post(t, "/api/v1/kpi/sets", setBody("KD", List.of(), List.of())).raw()).contains("error.kpi.code_duplicate");
        assertThat(api.post(t, "/api/v1/kpi/sets", setBody("kd bad", List.of(), List.of())).raw()).contains("error.kpi.code_invalid");

        var w = setBody("W", List.of(), List.of());
        ((Map<String, Object>) w.get("spec")).put("indicators", List.of(indicator("DS", "DOANHSO", "SUM", 60), indicator("HD", "HOPDONG", "COUNT", 30)));
        assertThat(api.post(t, "/api/v1/kpi/sets", w).raw()).contains("error.kpi.weight_total");

        var s = setBody("S", List.of(), List.of());
        ((Map<String, Object>) s.get("spec")).put("scale", List.of(scale(90, 1, "A"), scale(90, 0.5, "B")));
        assertThat(api.post(t, "/api/v1/kpi/sets", s).raw()).contains("error.kpi.scale_invalid");

        var p = setBody("P", List.of(), List.of());
        p.put("calcMonths", List.of(1, 3));
        assertThat(api.post(t, "/api/v1/kpi/sets", p).raw()).contains("error.kpi.period_invalid");

        assertThat(api.post(t, "/api/v1/kpi/sets", setBody("R", List.of(999999999L), List.of())).raw()).contains("error.kpi.role_invalid");

        // chỉ tiêu trỏ vào trường văn bản
        var tx = setBody("T", List.of(), List.of());
        ((Map<String, Object>) tx.get("spec")).put("indicators", List.of(indicator("DS", "GHICHU", "SUM", 100)));
        assertThat(api.post(t, "/api/v1/kpi/sets", tx).raw()).contains("error.kpi.indicator_invalid");

        // trùng tên biến giữa hai bộ: bộ "A" + trường "B_DIEM"... → KPI_A_B_DIEM; bộ "A_B" có biến KPI_A_B_DIEM
        var ab = setBody("A_B", List.of(), List.of());
        api.post(t, "/api/v1/kpi/sets", ab).expectOk();
        var a = setBody("A", List.of(), List.of());
        ((Map<String, Object>) a.get("spec")).put("fields", List.of(field("B_DIEM", "x", "NUMBER", "SUM")));
        ((Map<String, Object>) a.get("spec")).put("indicators", List.of());
        ((Map<String, Object>) a.get("spec")).put("scale", List.of());
        assertThat(api.post(t, "/api/v1/kpi/sets", a).raw()).contains("error.kpi.variable_conflict");

        // sửa: tăng phiên bản; đổi mã bị từ chối
        var upd = setBody("KD", List.of(), List.of());
        upd.put("name", "KPI kinh doanh v2");
        assertThat(api.put(t, "/api/v1/kpi/sets/" + id, upd).expectOk().body().get("version").asInt()).isEqualTo(2);
        var other = setBody("KD2", List.of(), List.of());
        assertThat(api.put(t, "/api/v1/kpi/sets/" + id, other).raw()).contains("error.kpi.code_immutable");
    }

    @Test
    @DisplayName("Gán nhiều người một lượt: người trùng ngày bị bỏ qua và báo lại")
    void assignBulk() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        long id = api.post(t, "/api/v1/kpi/sets", setBody("KD", List.of(), List.of())).expectOk().id();
        var a = c.emp(6); var b = c.emp(7); var d = c.emp(8);
        api.post(t, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(a, "2026-01-01")).expectOk();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeIds", List.of(a.id(), b.id(), d.id(), b.id(), 999999999L)); body.put("fromDate", "2026-02-01");
        var r = api.post(t, "/api/v1/kpi/sets/" + id + "/assignments/bulk", body).expectOk().body();
        assertThat(r.path("created").asInt()).isEqualTo(2);
        assertThat(r.path("skipped")).hasSize(2);
        assertThat(r.path("skipped").toString()).contains("error.kpi.assignment_overlap").contains("error.employee.not_found");
        assertThat(api.get(t, "/api/v1/kpi/sets/" + id + "/assignments").expectOk().body().size()).isEqualTo(3);
        body.put("fromDate", "2026-05-01"); body.put("toDate", "2026-04-01");
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/assignments/bulk", body).raw()).contains("error.kpi.assignment_range_invalid");
        assertThat(api.post(c.tokenOf(c.emp(2)), "/api/v1/kpi/sets/" + id + "/assignments/bulk", Map.of("employeeIds", List.of(b.id()), "fromDate", "2026-09-01")).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Phân công không chồng ngày; mục tiêu chỉ ở tháng tính; ghi bản ghi cần được gán, đúng kiểu giá trị")
    void assignmentsTargetsEntries() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        long id = api.post(t, "/api/v1/kpi/sets", setBody("KD", List.of(), List.of())).expectOk().id();
        var a = c.emp(7);
        api.post(t, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(a, "2026-01-01")).expectOk();
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(a, "2026-02-01")).raw()).contains("error.kpi.assignment_overlap");
        assertThat(api.get(t, "/api/v1/kpi/sets/" + id + "/assignments").expectOk().body().size()).isEqualTo(1);

        // mục tiêu: tháng 3 ok, tháng 2 không phải tháng tính
        Map<String, Object> tg = new LinkedHashMap<>();
        tg.put("employeeId", a.id()); tg.put("year", 2026); tg.put("month", 3); tg.put("targets", Map.of("DS", 300000000, "HD", 10));
        assertThat(api.put(t, "/api/v1/kpi/sets/" + id + "/targets", tg).status()).isEqualTo(200);
        tg.put("month", 2);
        assertThat(api.put(t, "/api/v1/kpi/sets/" + id + "/targets", tg).raw()).contains("error.kpi.month_not_calc");
        assertThat(api.get(t, "/api/v1/kpi/sets/" + id + "/targets?year=2026&month=3").expectOk().body().size()).isEqualTo(1);

        // bản ghi
        var ok = api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2026-01-15", 50000000, 2));
        assertThat(ok.status()).isEqualTo(201);
        long entryId = ok.id();
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(c.emp(8), "2026-01-15", 1, 1)).raw()).contains("error.kpi.not_assigned");
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2025-12-31", 1, 1)).raw()).contains("error.kpi.not_assigned");
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2026-01-15", "abc", 1)).raw()).contains("error.kpi.value_invalid");
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2099-01-01", 1, 1)).raw()).contains("error.kpi.date_future");
        Map<String, Object> unknown = entryBody(a, "2026-01-16", 1, 1);
        ((Map<String, Object>) unknown.get("values")).put("LA", 1);
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", unknown).raw()).contains("error.kpi.field_unknown");

        assertThat(api.get(t, "/api/v1/kpi/sets/" + id + "/entries").expectOk().body().get("total").asInt()).isEqualTo(1);
        // sửa + xoá
        assertThat(api.put(t, "/api/v1/kpi/entries/" + entryId, entryBody(a, "2026-01-16", 60000000, 3)).status()).isEqualTo(200);
        assertThat(api.delete(t, "/api/v1/kpi/entries/" + entryId).status()).isBetween(200, 204);
        assertThat(api.get(t, "/api/v1/kpi/sets/" + id + "/entries").expectOk().body().get("total").asInt()).isZero();

        // bộ đã có bản ghi: không xoá, không bỏ trường
        api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2026-01-20", 1, 1)).expectOk();
        assertThat(api.delete(t, "/api/v1/kpi/sets/" + id).status()).isEqualTo(409);
        var drop = setBody("KD", List.of(), List.of());
        ((Map<String, Object>) drop.get("spec")).put("fields", List.of(field("DOANHSO", "Doanh số", "MONEY", "SUM")));
        ((Map<String, Object>) drop.get("spec")).put("indicators", List.of(indicator("DS", "DOANHSO", "SUM", 100)));
        assertThat(api.put(t, "/api/v1/kpi/sets/" + id, drop).raw()).contains("error.kpi.field_removed");
    }

    @Test
    @DisplayName("Quyền theo vai trò từng bộ: người ghi / người xem / người ngoài / chính mình; danh sách vai trò rỗng = chỉ KPI_MANAGE")
    void roleMatrix() {
        var c = fixture.standardCompany();
        enable(c);
        long rWrite = role(c, "Ghi KPI", List.of("KPI_VIEW"));
        long rView = role(c, "Xem KPI", List.of("KPI_VIEW"));
        long rOther = role(c, "Khác KPI", List.of("KPI_VIEW"));
        long rSelf = role(c, "Tự xem", List.of("KPI_SELF"));
        var writer = c.emp(1); var viewer = c.emp(2); var other = c.emp(3); var staff = c.emp(7); var self = c.emp(8);
        give(c, writer, rWrite); give(c, viewer, rView); give(c, other, rOther); give(c, staff, rSelf); give(c, self, rSelf);

        long id = api.post(c.adminToken, "/api/v1/kpi/sets", setBody("KD", List.of(rView), List.of(rWrite))).expectOk().id();
        api.post(c.adminToken, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(staff, "2026-01-01")).expectOk();
        api.post(c.adminToken, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(self, "2026-01-01")).expectOk();

        // người ghi: ghi được cho nhân viên, nhưng không dựng bộ / không gán
        long e1 = api.post(c.tokenOf(writer), "/api/v1/kpi/sets/" + id + "/entries", entryBody(staff, "2026-01-10", 5, 1)).expectOk().id();
        assertThat(api.post(c.tokenOf(writer), "/api/v1/kpi/sets", setBody("X", List.of(), List.of())).status()).isEqualTo(403);
        assertThat(api.post(c.tokenOf(writer), "/api/v1/kpi/sets/" + id + "/assignments", assignBody(c.emp(9), "2026-01-01")).status()).isEqualTo(403);
        // người chỉ có vai trò GHI vẫn thấy bộ và bản ghi của nhân viên trong phạm vi (để sửa bản ghi của mình)
        assertThat(api.get(c.tokenOf(writer), "/api/v1/kpi/sets").expectOk().body().size()).isEqualTo(1);
        assertThat(api.get(c.tokenOf(writer), "/api/v1/kpi/sets/" + id + "/entries").expectOk().body().get("total").asInt()).isGreaterThanOrEqualTo(1);
        // người xem: xem được nhưng không ghi
        assertThat(api.get(c.tokenOf(viewer), "/api/v1/kpi/sets/" + id + "/entries").expectOk().body().get("total").asInt()).isEqualTo(1);
        assertThat(api.post(c.tokenOf(viewer), "/api/v1/kpi/sets/" + id + "/entries", entryBody(staff, "2026-01-11", 1, 1)).status()).isEqualTo(403);
        // người ngoài vai trò: không thấy bộ, không xem, không ghi
        assertThat(api.get(c.tokenOf(other), "/api/v1/kpi/sets").expectOk().body().size()).isZero();
        assertThat(api.get(c.tokenOf(other), "/api/v1/kpi/sets/" + id).status()).isEqualTo(403);
        assertThat(api.post(c.tokenOf(other), "/api/v1/kpi/sets/" + id + "/entries", entryBody(staff, "2026-01-11", 1, 1)).status()).isEqualTo(403);
        // chính mình: chỉ thấy bản ghi của mình
        assertThat(api.get(c.tokenOf(staff), "/api/v1/kpi/sets/" + id + "/entries").expectOk().body().get("total").asInt()).isEqualTo(1);
        assertThat(api.get(c.tokenOf(self), "/api/v1/kpi/sets/" + id + "/entries").expectOk().body().get("total").asInt()).isZero();
        // nhân viên không tự sửa / xoá bản ghi
        assertThat(api.delete(c.tokenOf(staff), "/api/v1/kpi/entries/" + e1).status()).isEqualTo(403);
        // người viết sửa được bản ghi của mình; người xem thì không
        assertThat(api.put(c.tokenOf(writer), "/api/v1/kpi/entries/" + e1, entryBody(staff, "2026-01-10", 6, 1)).status()).isEqualTo(200);
        assertThat(api.put(c.tokenOf(viewer), "/api/v1/kpi/entries/" + e1, entryBody(staff, "2026-01-10", 7, 1)).status()).isEqualTo(403);

        // danh sách vai trò rỗng: chỉ KPI_MANAGE
        long empty = api.post(c.adminToken, "/api/v1/kpi/sets", setBody("EMPTY", List.of(), List.of())).expectOk().id();
        api.post(c.adminToken, "/api/v1/kpi/sets/" + empty + "/assignments", assignBody(staff, "2026-01-01")).expectOk();
        assertThat(api.post(c.tokenOf(writer), "/api/v1/kpi/sets/" + empty + "/entries", entryBody(staff, "2026-01-10", 1, 1)).status()).isEqualTo(403);
        assertThat(api.get(c.tokenOf(viewer), "/api/v1/kpi/sets/" + empty).status()).isEqualTo(403);

        // tự ghi: bật selfEntry + vai trò ghi chứa vai trò của mình
        var selfSet = setBody("SELF", List.of(), List.of(rSelf));
        selfSet.put("selfEntry", true);
        long sid = api.post(c.adminToken, "/api/v1/kpi/sets", selfSet).expectOk().id();
        api.post(c.adminToken, "/api/v1/kpi/sets/" + sid + "/assignments", assignBody(staff, "2026-01-01")).expectOk();
        assertThat(api.post(c.tokenOf(staff), "/api/v1/kpi/sets/" + sid + "/entries", entryBody(staff, "2026-01-12", 1, 1)).status()).isEqualTo(201);
        assertThat(api.post(c.tokenOf(staff), "/api/v1/kpi/sets/" + sid + "/entries", entryBody(self, "2026-01-12", 1, 1)).status()).isEqualTo(403);
    }

    private long formula(Fixture.TestCompany c, String name, String effective, String gross) {
        return api.post(c.adminToken, "/api/v1/salary-formulas", Map.of("salaryGradeId", c.salaryGrades.get("NGAY300"),
            "name", name, "effectiveDate", effective, "expressionGross", gross, "expressionNet", "GROSS")).expectOk().id();
    }

    private double gross(Fixture.TestCompany c, Fixture.Emp e, long formula, int month) {
        var r = api.post(c.tokenOf(c.emp(2)), "/api/v1/payrolls/generate",
            Map.of("employeeId", e.id(), "year", 2026, "month", month, "formulaId", formula)).expectOk();
        return r.body().path("grossSalary").asDouble();
    }

    @Test
    @DisplayName("Biến KPI vào công thức lương: tháng 3 ra hệ số 0,8 (ví dụ A), tháng 1–2 bằng 0, người khác / chưa gán không lẫn, snapshot lưu")
    void payrollVariables() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        long id = api.post(t, "/api/v1/kpi/sets", setBody("KD", List.of(), List.of())).expectOk().id();
        var a = c.emp(6); var b = c.emp(7); var none = c.emp(8);
        api.post(t, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(a, "2026-01-01")).expectOk();
        api.post(t, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(b, "2026-01-01")).expectOk();
        for (var e : List.of(a, b)) {
            Map<String, Object> tg = new LinkedHashMap<>();
            tg.put("employeeId", e.id()); tg.put("year", 2026); tg.put("month", 3);
            tg.put("targets", Map.of("DS", 300000000, "HD", 10));
            api.put(t, "/api/v1/kpi/sets/" + id + "/targets", tg).expectOk();
        }
        // A: doanh số 270 triệu (3 lần), 12 hợp đồng; B: chỉ 100 triệu, 5 hợp đồng
        for (String[] x : new String[][]{{"2026-01-15", "100000000"}, {"2026-02-20", "90000000"}, {"2026-03-10", "80000000"}}) {
            api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, x[0], x[1], 1)).expectOk();
        }
        for (int i = 1; i <= 9; i++) api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2026-03-0" + i, null, 1)).expectOk();
        api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(b, "2026-02-01", "100000000", 1)).expectOk();
        for (int i = 1; i <= 4; i++) api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(b, "2026-03-0" + i, null, 1)).expectOk();
        // bản ghi ngoài khoảng của quý 1 (tháng 4) không được tính vào phiếu tháng 3
        api.post(t, "/api/v1/kpi/sets/" + id + "/entries", entryBody(a, "2026-04-05", "999000000", 1)).expectOk();

        long heso = formula(c, "Thưởng KPI", "2026-01-01", "5000000 * KPI_KD_HESO");
        long diem = formula(c, "Điểm KPI", "2026-01-02", "KPI_KD_DIEM + KPI_KD_THUCTE_HD * 1000");
        assertThat(gross(c, a, heso, 3)).as("A: điểm 99 → hệ số 0,8 → 5 triệu × 0,8").isEqualTo(4_000_000d);
        assertThat(gross(c, a, heso, 1)).as("tháng 1 không phải tháng tính").isZero();
        assertThat(gross(c, a, heso, 2)).isZero();
        // B: DS 100/300 = 33,33% × 70% = 23,33; HD 5/10 = 50% × 30% = 15 → 38,33 < 70 → hệ số 0
        assertThat(gross(c, b, heso, 3)).as("B dưới mọi bậc thang").isZero();
        long bPayroll = jdbc.queryForObject("SELECT id FROM payrolls WHERE employee_id = ? AND month = 3", Long.class, b.id());
        var re = api.post(c.tokenOf(c.emp(2)), "/api/v1/payrolls/" + bPayroll + "/recalculate", Map.of("formulaId", diem)).expectOk();
        assertThat(re.body().path("grossSalary").asDouble()).as("điểm 38,3333 + 5 hợp đồng × 1000")
            .isEqualTo(5038.3333d, org.assertj.core.data.Offset.offset(0.01));
        // màn kết quả: cùng số với phiếu lương
        var results = api.get(t, "/api/v1/kpi/sets/" + id + "/results?year=2026&month=3").expectOk().body();
        assertThat(results.path("from").asString()).isEqualTo("2026-01-01");
        assertThat(results.path("to").asString()).isEqualTo("2026-03-31");
        assertThat(results.path("rows")).hasSize(2);
        for (var row : results.path("rows")) {
            double score = row.path("result").path("score").asDouble();
            if (row.path("employeeId").asLong() == a.id()) assertThat(score).isEqualTo(99.0);
            else assertThat(score).isEqualTo(38.3333, org.assertj.core.data.Offset.offset(0.01));
        }
        assertThat(api.get(t, "/api/v1/kpi/sets/" + id + "/results?year=2026&month=2").expectOk().body().path("rows")).isEmpty();
        // tổng hợp theo mức điểm + phân trang + lọc tên / mã / phòng ban
        assertThat(results.path("total").asInt()).isEqualTo(2);
        assertThat(results.path("high").asInt()).isZero();
        assertThat(results.path("mid").asInt()).as("A 99%").isEqualTo(1);
        assertThat(results.path("low").asInt()).as("B 38%").isEqualTo(1);
        var page1 = api.get(t, "/api/v1/kpi/sets/" + id + "/results?year=2026&month=3&size=1&page=1").expectOk().body();
        assertThat(page1.path("rows")).hasSize(1);
        assertThat(page1.path("total").asInt()).isEqualTo(2);
        String codeA = jdbc.queryForObject("SELECT employee_code FROM employees WHERE id = ?", String.class, a.id());
        var byCode = api.get(t, "/api/v1/kpi/sets/" + id + "/results?year=2026&month=3&keyword=" + codeA.toLowerCase()).expectOk().body();
        assertThat(byCode.path("rows")).hasSize(1);
        assertThat(byCode.path("rows").get(0).path("employeeId").asLong()).isEqualTo(a.id());
        long deptA = jdbc.queryForObject("SELECT department_id FROM employees WHERE id = ?", Long.class, a.id());
        long deptOther = jdbc.queryForObject("SELECT id FROM departments WHERE company_id = ? AND id <> ? ORDER BY id LIMIT 1", Long.class,
            jdbc.queryForObject("SELECT company_id FROM employees WHERE id = ?", Long.class, a.id()), deptA);
        long inDept = api.get(t, "/api/v1/kpi/sets/" + id + "/results?year=2026&month=3&departmentId=" + deptA).expectOk().body().path("rows").findValuesAsString("employeeId").size();
        assertThat(inDept).isGreaterThanOrEqualTo(1);
        for (var row : api.get(t, "/api/v1/kpi/sets/" + id + "/results?year=2026&month=3&departmentId=" + deptOther).expectOk().body().path("rows"))
            assertThat(row.path("employeeId").asLong()).isNotEqualTo(a.id());
        var entriesByCode = api.get(t, "/api/v1/kpi/sets/" + id + "/entries?from=2026-01-01&to=2026-03-31&keyword=" + codeA).expectOk().body();
        assertThat(entriesByCode.path("total").asInt()).isEqualTo(12);
        // người chưa được gán: mọi biến 0 nhưng công thức vẫn tính được
        assertThat(gross(c, none, heso, 3)).isZero();

        String snap = jdbc.queryForObject("SELECT kpi_snapshot FROM payrolls WHERE employee_id = ? AND month = 3", String.class, a.id());
        assertThat(snap).contains("\"KD\"").contains("\"version\":1").contains("2026-01-01").contains("2026-03-31").contains("KPI_KD_HESO");
        assertThat(jdbc.queryForObject("SELECT kpi_snapshot FROM payrolls WHERE employee_id = ? AND month = 1", String.class, a.id())).isNull();

        // công thức dùng biến KPI lạ bị từ chối; biến Global trùng tên biến KPI bị từ chối
        var bad = api.post(t, "/api/v1/salary-formulas", Map.of("salaryGradeId", c.salaryGrades.get("NGAY300"), "name", "Sai",
            "effectiveDate", "2026-01-03", "expressionGross", "KPI_KD_KHONGCO", "expressionNet", "GROSS"));
        assertThat(bad.status()).isEqualTo(400);
        // tắt KPI → mọi API KPI trả 403
        jdbc.update("UPDATE companies SET kpi_enabled = 0 WHERE id = ?", c.id);
        assertThat(api.get(c.tokenOf(c.emp(2)), "/api/v1/kpi/sets").status()).isEqualTo(403);
        // tắt KPI: công thức đã lưu dùng biến KPI vẫn tính được (biến = 0), không lỗi
        var off = api.post(c.tokenOf(c.emp(2)), "/api/v1/payrolls/generate",
            Map.of("employeeId", a.id(), "year", 2026, "month", 6, "formulaId", heso));
        assertThat(off.status()).isEqualTo(201);
        assertThat(off.body().path("grossSalary").asDouble()).isZero();
    }

    @Test
    @DisplayName("Trường FILE: tải lên → gắn vào bản ghi → người được xem mở được link; người ngoài không; tệp của người khác / bộ khác không gắn được")
    void fileField() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        var body = setBody("KD", List.of(), List.of());
        @SuppressWarnings("unchecked") var spec = (Map<String, Object>) body.get("spec");
        List<Map<String, Object>> fields = new ArrayList<>((List<Map<String, Object>>) spec.get("fields"));
        fields.add(field("ANH", "Ảnh hợp đồng", "FILE", "SUM"));
        spec.put("fields", fields);
        long id = api.post(t, "/api/v1/kpi/sets", body).expectOk().id();
        long id2 = api.post(t, "/api/v1/kpi/sets", setBody("KD2", List.of(), List.of())).expectOk().id();
        var staff = c.emp(7); var other = c.emp(9);
        api.post(t, "/api/v1/kpi/sets/" + id + "/assignments", assignBody(staff, "2026-01-01")).expectOk();
        byte[] pdf = "%PDF-1.4 kpi".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        long fid = api.uploadWith(t, "/api/v1/kpi/sets/" + id + "/files", "hd.pdf", "application/pdf", pdf, Map.of()).expectOk().id();
        long other2 = api.uploadWith(t, "/api/v1/kpi/sets/" + id2 + "/files", "x.pdf", "application/pdf", pdf, Map.of()).expectOk().id();

        Map<String, Object> e = entryBody(staff, "2026-01-10", 1, 1);
        ((Map<String, Object>) e.get("values")).put("ANH", List.of(other2));
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", e).raw()).as("tệp của bộ khác").contains("error.kpi.value_invalid");
        ((Map<String, Object>) e.get("values")).put("ANH", List.of(fid));
        var created = api.post(t, "/api/v1/kpi/sets/" + id + "/entries", e).expectOk();
        assertThat(created.body().get("files")).hasSize(1);
        assertThat(api.get(t, "/api/v1/kpi/files/" + fid + "/link").status()).isEqualTo(200);
        // nhân viên được ghi nhận xem được tệp của chính mình; người ngoài (không xem được bản ghi) thì không
        assertThat(api.get(c.tokenOf(staff), "/api/v1/kpi/files/" + fid + "/link").status()).as("chính nhân viên (KPI_SELF) mở được tệp của mình").isEqualTo(200);
        assertThat(api.get(c.tokenOf(other), "/api/v1/kpi/files/" + fid + "/link").status()).isEqualTo(403);
        // gắn lại tệp đã gắn vào bản ghi khác bị từ chối
        Map<String, Object> e2 = entryBody(staff, "2026-01-11", 1, 1);
        ((Map<String, Object>) e2.get("values")).put("ANH", List.of(fid));
        assertThat(api.post(t, "/api/v1/kpi/sets/" + id + "/entries", e2).raw()).contains("error.kpi.value_invalid");
        // sửa bản ghi bỏ tệp → tệp bị gỡ
        ((Map<String, Object>) e.get("values")).remove("ANH");
        assertThat(api.put(t, "/api/v1/kpi/entries/" + created.id(), e).expectOk().body().get("files")).isEmpty();
    }
}
