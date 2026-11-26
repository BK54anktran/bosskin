package com.bosskin.it.payroll;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V68 · Lương theo sản phẩm: công tắc, bậc lương PIECE, sản phẩm + đơn giá, ghi / duyệt sản lượng theo quyền, khoá kỳ, biến vào phiếu lương. */
class PieceTest extends IntegrationTest {

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private void enable(Fixture.TestCompany c) {
        jdbc.update("UPDATE companies SET piece_enabled = 1 WHERE id = ?", c.id);
    }

    private long role(Fixture.TestCompany c, String name, List<String> perms) {
        return api.post(c.adminToken, "/api/v1/roles", Map.of("name", name, "description", "t", "permissions", perms,
            "roleViewAllCompany", true)).expectOk().id();
    }

    private void give(Fixture.TestCompany c, Fixture.Emp e, long roleId) {
        api.put(c.adminToken, "/api/v1/users/" + e.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
    }

    private long product(Fixture.TestCompany c, String code, String name) {
        return api.post(c.adminToken, "/api/v1/piece/products", Map.of("code", code, "name", name, "unit", "chiếc")).expectOk().id();
    }

    private void price(Fixture.TestCompany c, long productId, String from, int price) {
        api.post(c.adminToken, "/api/v1/piece/products/" + productId + "/prices", Map.of("effectiveFrom", from, "price", price)).expectOk();
    }

    private Map<String, Object> entry(Fixture.Emp e, String date, long productId, int qty) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (e != null) m.put("employeeId", e.id());
        m.put("workDate", date); m.put("productId", productId); m.put("quantity", qty);
        return m;
    }

    /** Bậc PIECE hệ số 1,2 + nhân viên emp(6) vào bậc đó; emp(7) giữ bậc ngày. */
    private void pieceEmployee(Fixture.TestCompany c, Fixture.Emp e, double coef) {
        long g = c.createSalaryGrade("SP", "PIECE", 0);
        api.put(c.adminToken, "/api/v1/salary-grades/" + g, Map.of("pieceCoefficient", coef)).expectOk();
        c.setSalaryGrade(e, "SP");
    }

    @Test
    @DisplayName("Tắt → mọi API 403 error.piece.disabled, bậc PIECE không tạo được; bật thì dùng được; vai trò Nhân viên chỉ có PIECE_SELF")
    void switchAndGrades() {
        var c = fixture.standardCompany();
        var off = api.get(c.adminToken, "/api/v1/piece/products");
        assertThat(off.status()).isEqualTo(403);
        assertThat(off.raw()).contains("error.piece.disabled");
        var grade = api.post(c.adminToken, "/api/v1/salary-grades", Map.of("code", "SP", "name", "SP", "payType", "PIECE"));
        assertThat(grade.status()).isEqualTo(403);
        assertThat(grade.raw()).contains("error.piece.disabled");
        enable(c);
        assertThat(api.get(c.adminToken, "/api/v1/piece/products").status()).isEqualTo(200);
        var bad = api.post(c.adminToken, "/api/v1/salary-grades", Map.of("code", "SP", "name", "SP", "payType", "PIECE", "pieceCoefficient", 0));
        assertThat(bad.raw()).contains("error.grade.piece_coefficient_invalid");
        var ok = api.post(c.adminToken, "/api/v1/salary-grades", Map.of("code", "SP", "name", "SP", "payType", "PIECE", "pieceCoefficient", 1.2)).expectOk();
        assertThat(ok.body().path("payType").asString()).isEqualTo("PIECE");
        assertThat(ok.body().path("baseRate").asDouble()).isZero();
        assertThat(ok.body().path("pieceCoefficient").asDouble()).isEqualTo(1.2d);
        List<String> perms = jdbc.queryForList("""
            SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
            JOIN roles r ON r.id = rp.role_id WHERE r.company_id = ? AND r.name = 'Nhân viên' AND p.code LIKE 'PIECE%'""", String.class, c.id);
        assertThat(perms).containsExactly("PIECE_SELF");
        // PIECE_EDIT / PIECE_MANAGE lưu đúng như gửi, không tự thêm PIECE_VIEW (thiếu Xem thì chỉ bị vô hiệu hoá khi tính quyền hiệu lực)
        long m = role(c, "Quản lý sản lượng", List.of("PIECE_MANAGE", "PIECE_EDIT"));
        assertThat(jdbc.queryForList("SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id WHERE rp.role_id = ?",
            String.class, m)).containsExactlyInAnyOrder("PIECE_EDIT", "PIECE_MANAGE");
        // người chỉ có PIECE_SELF không dựng sản phẩm
        assertThat(api.post(c.tokenOf(c.emp(7)), "/api/v1/piece/products", Map.of("code", "X", "name", "X", "unit", "cái")).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Sản phẩm: mã hợp lệ / trùng, đơn giá theo ngày hiệu lực (giá hiện hành), mốc trùng, sản phẩm đã có sản lượng không xoá được")
    void productsAndPrices() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        long id = product(c, "GHE_A", "Ghế A");
        assertThat(api.post(t, "/api/v1/piece/products", Map.of("code", "GHE_A", "name", "x", "unit", "cái")).raw()).contains("error.piece.code_duplicate");
        assertThat(api.post(t, "/api/v1/piece/products", Map.of("code", "1 bad", "name", "x", "unit", "cái")).raw()).contains("error.piece.code_invalid");
        assertThat(api.post(t, "/api/v1/piece/products", Map.of("code", "OK1", "name", "", "unit", "cái")).raw()).contains("error.piece.name_invalid");
        price(c, id, "2026-01-01", 25000);
        price(c, id, "2099-01-01", 99000);
        assertThat(api.post(t, "/api/v1/piece/products/" + id + "/prices", Map.of("effectiveFrom", "2026-01-01", "price", 1)).raw()).contains("error.piece.price_duplicate");
        assertThat(api.post(t, "/api/v1/piece/products/" + id + "/prices", Map.of("effectiveFrom", "2026-02-01", "price", -5)).raw()).contains("error.piece.price_invalid");
        var list = api.get(t, "/api/v1/piece/products").expectOk().body();
        assertThat(list.get(0).path("currentPrice").asDouble()).as("mốc 2099 chưa hiệu lực").isEqualTo(25000d);
        assertThat(list.get(0).path("prices")).hasSize(2);
        // có sản lượng → không xoá được
        pieceEmployee(c, c.emp(6), 1.0);
        api.post(c.tokenOf(c.emp(6)), "/api/v1/piece/entries", entry(null, "2026-03-10", id, 3)).expectOk();
        assertThat(api.delete(t, "/api/v1/piece/products/" + id).raw()).contains("error.piece.product_in_use");
        long other = product(c, "BAN", "Bàn");
        assertThat(api.delete(t, "/api/v1/piece/products/" + other).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Sản lượng: tự ghi, chỉ nhân viên bậc PIECE, không ngày tương lai / số lượng sai; duyệt cần PIECE_EDIT, không tự duyệt; sửa bản đã duyệt → duyệt lại")
    void entryFlow() {
        var c = fixture.standardCompany();
        enable(c);
        long ghe = product(c, "GHE_A", "Ghế A");
        price(c, ghe, "2026-01-01", 25000);
        var a = c.emp(6); var plain = c.emp(7); var boss = c.emp(2);
        pieceEmployee(c, a, 1.0);
        String ta = c.tokenOf(a);
        // nhân viên không ở bậc PIECE không ghi được
        assertThat(api.post(c.tokenOf(plain), "/api/v1/piece/entries", entry(null, "2026-03-10", ghe, 5)).raw()).contains("error.piece.employee_not_piece");
        assertThat(api.post(ta, "/api/v1/piece/entries", entry(null, "2999-01-01", ghe, 5)).raw()).contains("error.piece.future_date");
        assertThat(api.post(ta, "/api/v1/piece/entries", entry(null, "2026-03-10", ghe, 0)).raw()).contains("error.piece.quantity_invalid");
        var made = api.post(ta, "/api/v1/piece/entries", entry(null, "2026-03-10", ghe, 10)).expectOk();
        long id = made.id();
        assertThat(made.text("status")).isEqualTo("PENDING");
        assertThat(made.body().path("amount").asDouble()).isEqualTo(250000d);
        // không tự ghi hộ người khác
        assertThat(api.post(ta, "/api/v1/piece/entries", entry(plain, "2026-03-10", ghe, 1)).status()).isEqualTo(403);
        // tự sửa khi còn chờ duyệt; không tự duyệt
        assertThat(api.put(ta, "/api/v1/piece/entries/" + id, entry(null, "2026-03-10", ghe, 12)).expectOk().body().path("quantity").asInt()).isEqualTo(12);
        assertThat(api.post(ta, "/api/v1/piece/entries/" + id + "/approve", Map.of()).status()).isEqualTo(403);
        // quản lý có PIECE_EDIT (kèm PIECE_VIEW: thiếu Xem thì quyền phụ thuộc bị vô hiệu hoá, không tự thêm) duyệt
        give(c, boss, role(c, "Duyệt sản lượng", List.of("PIECE_VIEW", "PIECE_EDIT")));
        String tb = c.tokenOf(boss);
        var approved = api.post(tb, "/api/v1/piece/entries/" + id + "/approve", Map.of()).expectOk();
        assertThat(approved.text("status")).isEqualTo("APPROVED");
        // chủ bản ghi không sửa / xoá được bản đã duyệt
        assertThat(api.put(ta, "/api/v1/piece/entries/" + id, entry(null, "2026-03-10", ghe, 99)).status()).isEqualTo(403);
        assertThat(api.delete(ta, "/api/v1/piece/entries/" + id).status()).isEqualTo(403);
        // quản lý sửa số liệu → về chờ duyệt
        assertThat(api.put(tb, "/api/v1/piece/entries/" + id, entry(a, "2026-03-10", ghe, 15)).expectOk().text("status")).isEqualTo("PENDING");
        // từ chối kèm lý do; chủ bản ghi không xoá được bản đã bị từ chối
        var rej = api.post(tb, "/api/v1/piece/entries/" + id + "/reject", Map.of("reason", "Sai số")).expectOk();
        assertThat(rej.text("status")).isEqualTo("REJECTED");
        assertThat(rej.text("rejectReason")).isEqualTo("Sai số");
        // quản lý ghi hộ + duyệt hàng loạt
        long b = api.post(tb, "/api/v1/piece/entries", entry(a, "2026-03-11", ghe, 4)).expectOk().id();
        long d = api.post(ta, "/api/v1/piece/entries", entry(null, "2026-03-12", ghe, 6)).expectOk().id();
        var bulk = api.post(tb, "/api/v1/piece/entries/approve-bulk", Map.of("from", "2026-03-01", "to", "2026-03-31")).expectOk().body();
        assertThat(bulk.path("approved").asInt()).isEqualTo(2);
        var page = api.get(tb, "/api/v1/piece/entries?from=2026-03-01&to=2026-03-31&status=APPROVED").expectOk().body();
        assertThat(page.path("total").asInt()).isEqualTo(2);
        // xoá bản chờ duyệt của mình
        long e2 = api.post(ta, "/api/v1/piece/entries", entry(null, "2026-03-13", ghe, 1)).expectOk().id();
        assertThat(api.delete(ta, "/api/v1/piece/entries/" + e2).status()).isEqualTo(200);
        assertThat(b).isNotEqualTo(d);
    }

    @Test
    @DisplayName("Biến vào phiếu lương: đơn giá theo ngày làm, hệ số bậc, chỉ bản đã duyệt; snapshot; phiếu đã duyệt khoá kỳ ghi sản lượng")
    void payrollVariables() {
        var c = fixture.standardCompany();
        enable(c);
        String t = c.adminToken;
        long ghe = product(c, "GHE_A", "Ghế A");
        long ban = product(c, "BAN", "Bàn");
        price(c, ghe, "2026-01-01", 25000);
        price(c, ghe, "2026-03-15", 27000);
        price(c, ban, "2026-01-01", 40000);
        var a = c.emp(6);
        pieceEmployee(c, a, 1.2);
        long grade = c.salaryGrades.get("SP");
        String ta = c.tokenOf(a);
        String tb = c.tokenOf(c.emp(3));   // người duyệt sản lượng; phiếu lương do admin tạo / duyệt
        give(c, c.emp(3), role(c, "Duyệt sản lượng", List.of("PIECE_VIEW", "PIECE_EDIT")));
        // 10 ghế × 25.000 (trước mốc giá) + 10 ghế × 27.000 + 5 bàn × 40.000, hệ số 1,2; một bản chưa duyệt không tính
        for (Object[] x : new Object[][]{{"2026-03-10", ghe, 10}, {"2026-03-20", ghe, 10}, {"2026-03-21", ban, 5}}) {
            long id = api.post(ta, "/api/v1/piece/entries", entry(null, (String) x[0], (long) x[1], (int) x[2])).expectOk().id();
            api.post(tb, "/api/v1/piece/entries/" + id + "/approve", Map.of()).expectOk();
        }
        api.post(ta, "/api/v1/piece/entries", entry(null, "2026-03-22", ghe, 100)).expectOk();   // chờ duyệt
        long f = api.post(t, "/api/v1/salary-formulas", Map.of("salaryGradeId", grade, "name", "Sản phẩm", "effectiveDate", "2026-01-01",
            "expressionGross", "PIECE_PAY + PIECE_GHE_A_QTY", "expressionNet", "GROSS")).expectOk().id();
        var r = api.post(t, "/api/v1/payrolls/generate", Map.of("employeeId", a.id(), "year", 2026, "month", 3, "formulaId", f)).expectOk();
        // (10×25.000 + 10×27.000 + 5×40.000) × 1,2 = 720.000 × 1,2 = 864.000; + 20 ghế
        assertThat(r.body().path("grossSalary").asDouble()).isEqualTo(864_020d);
        String snap = jdbc.queryForObject("SELECT piece_snapshot FROM payrolls WHERE employee_id = ? AND month = 3", String.class, a.id());
        assertThat(snap).contains("\"coef\":1.2").contains("GHE_A").contains("BAN");
        // tháng khác không có sản lượng → 0, không snapshot
        var other = api.post(t, "/api/v1/payrolls/generate", Map.of("employeeId", a.id(), "year", 2026, "month", 4, "formulaId", f)).expectOk();
        assertThat(other.body().path("grossSalary").asDouble()).isZero();
        // công thức dùng biến sản phẩm hợp lệ; biến lạ bị từ chối
        assertThat(api.post(t, "/api/v1/salary-formulas", Map.of("salaryGradeId", grade, "name", "Sai", "effectiveDate", "2026-01-02",
            "expressionGross", "PIECE_KHONGCO_PAY", "expressionNet", "GROSS")).status()).isEqualTo(400);
        // phiếu đã duyệt → khoá ghi / sửa / duyệt sản lượng trong kỳ
        long payroll = jdbc.queryForObject("SELECT id FROM payrolls WHERE employee_id = ? AND month = 3", Long.class, a.id());
        api.post(t, "/api/v1/payrolls/" + payroll + "/approve", Map.of()).expectOk();
        var locked = api.post(ta, "/api/v1/piece/entries", entry(null, "2026-03-25", ghe, 1));
        assertThat(locked.status()).isEqualTo(409);
        assertThat(locked.raw()).contains("error.period.locked");
        long pending = jdbc.queryForObject("SELECT id FROM piece_entries WHERE employee_id = ? AND status = 'PENDING'", Long.class, a.id());
        assertThat(api.post(tb, "/api/v1/piece/entries/" + pending + "/approve", Map.of()).status()).isEqualTo(409);
    }
}
