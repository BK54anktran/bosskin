package com.bosskin.it.customtable;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Bảng dữ liệu tuỳ biến (V115): định nghĩa, kiểm dữ liệu từng kiểu cột, phạm vi / quyền theo bảng, tìm kiếm + phân trang + tổng. */
class CustomTableTest extends IntegrationTest {

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    private static Map<String, Object> col(String key, String label, String type, boolean required, List<String> options, Integer decimals) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (key != null) m.put("key", key);
        m.put("label", label);
        m.put("type", type);
        m.put("required", required);
        if (options != null) m.put("options", options);
        if (decimals != null) m.put("decimals", decimals);
        return m;
    }

    /** Bảng công kỹ thuật mẫu: c1 nhân viên, c2 ngày, c3 giờ, c4 km, c5 loại, c6 diễn giải. */
    private static Map<String, Object> congKt(String selfEntry) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "CONG_KT");
        body.put("name", "Bảng công kỹ thuật");
        body.put("icon", "build");
        body.put("showInMenu", true);
        body.put("selfEntry", selfEntry);
        body.put("columns", List.of(
            col(null, "Nhân viên", "EMPLOYEE", true, null, null),
            col(null, "Ngày làm", "DATE", true, null, null),
            col(null, "Giờ bắt đầu", "TIME", false, null, null),
            col(null, "Đi xe (km)", "NUMBER", false, null, 2),
            col(null, "Loại", "SELECT", false, List.of("Bảo hành", "Lắp đặt"), null),
            col(null, "Diễn giải", "TEXT", false, null, null)));
        return body;
    }

    /** Như {@link #congKt} nhưng các cột mang khoá cũ c1..c6 — dùng khi SỬA bảng đã có dòng (không có khoá = cột mới). */
    private static Map<String, Object> keyed(String selfEntry) {
        Map<String, Object> body = congKt(selfEntry);
        @SuppressWarnings("unchecked") List<Map<String, Object>> cols = (List<Map<String, Object>>) body.get("columns");
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (int i = 0; i < cols.size(); i++) { Map<String, Object> c = new LinkedHashMap<>(cols.get(i)); c.put("key", "c" + (i + 1)); out.add(c); }
        body.put("columns", out);
        return body;
    }

    private static Map<String, Object> rec(Object emp, String date, Object... more) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("c1", emp);
        v.put("c2", date);
        for (int i = 0; i + 1 < more.length; i += 2) v.put(String.valueOf(more[i]), more[i + 1]);
        return Map.of("values", v);
    }

    @Test
    @DisplayName("Định nghĩa bảng: tạo, kiểm mã / cột / lựa chọn, trùng mã, không đủ quyền; công ty khác không thấy")
    void definition_create_validate_isolate() {
        var a = fixture.standardCompany();
        var b = fixture.standardCompany();
        String t = a.adminToken;

        var created = api.post(t, "/api/v1/custom-tables", congKt("NONE")).expectOk();
        assertThat(created.body().path("columns")).hasSize(6);
        assertThat(created.body().path("hasEmployee").asBoolean()).isTrue();
        assertThat(created.body().path("hasDate").asBoolean()).isTrue();
        assertThat(created.body().path("hasDepartment").asBoolean()).isFalse();
        assertThat(created.body().path("columns").get(0).path("key").asString()).isEqualTo("c1");

        Map<String, Object> bad = congKt("NONE");
        bad.put("code", "viet thuong");
        assertThat(api.post(t, "/api/v1/custom-tables", bad).status()).as("mã sai").isEqualTo(400);
        assertThat(api.post(t, "/api/v1/custom-tables", congKt("NONE")).status()).as("trùng mã").isEqualTo(400);
        Map<String, Object> noCols = congKt("NONE"); noCols.put("code", "KHONG_COT"); noCols.put("columns", List.of());
        assertThat(api.post(t, "/api/v1/custom-tables", noCols).status()).as("không có cột").isEqualTo(400);
        Map<String, Object> noOpt = congKt("NONE"); noOpt.put("code", "THIEU_LC");
        noOpt.put("columns", List.of(col(null, "Loại", "SELECT", false, List.of(), null)));
        assertThat(api.post(t, "/api/v1/custom-tables", noOpt).status()).as("SELECT thiếu lựa chọn").isEqualTo(400);
        Map<String, Object> badType = congKt("NONE"); badType.put("code", "SAI_KIEU");
        badType.put("columns", List.of(col(null, "X", "KHONG_CO", false, null, null)));
        assertThat(api.post(t, "/api/v1/custom-tables", badType).status()).as("kiểu lạ").isEqualTo(400);
        Map<String, Object> badIcon = congKt("NONE"); badIcon.put("code", "SAI_ICON"); badIcon.put("icon", "<script>");
        assertThat(api.post(t, "/api/v1/custom-tables", badIcon).status()).as("icon ngoài danh sách").isEqualTo(400);

        // nhân viên thường không tạo được bảng
        assertThat(api.post(a.tokenOf(a.emp(1)), "/api/v1/custom-tables", noCols).status()).isEqualTo(403);

        // công ty khác: không thấy bảng, 404; được tạo bảng trùng mã của mình
        assertThat(api.get(b.adminToken, "/api/v1/custom-tables").body()).isEmpty();
        assertThat(api.get(b.adminToken, "/api/v1/custom-tables/CONG_KT").status()).isEqualTo(404);
        assertThat(api.post(b.adminToken, "/api/v1/custom-tables", congKt("NONE")).status()).isEqualTo(201);
        assertThat(api.get(a.adminToken, "/api/v1/custom-tables").body()).hasSize(1);
    }

    @Test
    @DisplayName("Dòng dữ liệu: kiểm từng kiểu cột, cột lạ, bắt buộc, lọc ngày / nhân viên, tìm kiếm không dấu, phân trang, dòng tổng, sửa / xoá")
    void records_validate_filter_page_total() {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", congKt("NONE")).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT/records";
        long e1 = c.emp(1).id(), e2 = c.emp(2).id();

        assertThat(api.post(t, u, rec(e1, "2026-11-02", "c3", "8", "c4", "24", "c5", "Bảo hành", "c6", "Máy trải vải tự động")).status()).isEqualTo(201);
        assertThat(api.post(t, u, rec(e1, "2026-11-10", "c4", "25,5", "c5", "Lắp đặt", "c6", "Bàn giao")).status()).isEqualTo(201);
        assertThat(api.post(t, u, rec(e2, "2026-11-12", "c4", 12.3, "c6", "Bảo trì")).status()).isEqualTo(201);

        // kiểm dữ liệu
        assertThat(api.post(t, u, rec(e1, null)).status()).as("thiếu ngày bắt buộc").isEqualTo(400);
        assertThat(api.post(t, u, rec(e1, "2026-13-45")).status()).as("ngày sai").isEqualTo(400);
        assertThat(api.post(t, u, rec(e1, "2026-11-02", "c3", "25:99")).status()).as("giờ sai").isEqualTo(400);
        assertThat(api.post(t, u, rec(e1, "2026-11-02", "c4", "abc")).status()).as("số sai").isEqualTo(400);
        assertThat(api.post(t, u, rec(e1, "2026-11-02", "c5", "Không có")).status()).as("lựa chọn lạ").isEqualTo(400);
        assertThat(api.post(t, u, rec(e1, "2026-11-02", "c9", "x")).status()).as("cột lạ").isEqualTo(400);
        assertThat(api.post(t, u, rec(999999999L, "2026-11-02")).status()).as("nhân viên không tồn tại").isEqualTo(400);
        assertThat(api.post(t, u, rec(e1, "2026-11-02", "c6", "x".repeat(300))).status()).as("chữ quá dài").isEqualTo(400);

        // danh sách
        JsonNode all = api.get(t, u).expectOk().body();
        assertThat(all.path("total").asLong()).isEqualTo(3);
        assertThat(all.path("items").get(0).path("values").path("c2").asString()).as("mới nhất trước").isEqualTo("2026-11-12");
        assertThat(all.path("items").get(0).path("employeeName").asString()).isNotBlank();
        assertThat(all.path("items").get(0).path("canEdit").asBoolean()).isTrue();

        // lọc
        assertThat(api.get(t, u + "?from=2026-11-05&to=2026-11-30").body().path("total").asLong()).isEqualTo(2);
        assertThat(api.get(t, u + "?employeeId=" + e2).body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(t, u + "?from=2026-11-30&to=2026-11-01").status()).isEqualTo(400);
        // tìm kiếm không dấu / không phân biệt hoa thường
        assertThat(api.get(t, u + "?keyword=TRAI VAI").body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(t, u + "?keyword=ban giao").body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(t, u + "?keyword=" + c.emp(2).code().toLowerCase()).body().path("total").asLong()).isEqualTo(1);
        // phân trang
        JsonNode p0 = api.get(t, u + "?size=2&page=0").body();
        JsonNode p1 = api.get(t, u + "?size=2&page=1").body();
        assertThat(p0.path("items")).hasSize(2);
        assertThat(p1.path("items")).hasSize(1);
        assertThat(p1.path("total").asLong()).isEqualTo(3);

        // sửa: giữ ô cũ, đổi ô khác; xoá
        long id = all.path("items").get(2).path("id").asLong();
        var upd = api.put(t, u + "/" + id, rec(e1, "2026-11-02", "c3", "8", "c4", "30", "c5", "Bảo hành", "c6", "Máy trải vải tự động")).expectOk();
        assertThat(upd.body().path("values").path("c4").decimalValue()).isEqualByComparingTo("30");
        assertThat(api.delete(t, u + "/" + id).status()).isEqualTo(204);
        assertThat(api.get(t, u).body().path("total").asLong()).isEqualTo(2);
        assertThat(api.delete(t, u + "/" + id).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Đổi định nghĩa khi đã có dòng: không đổi kiểu, không đổi cột chủ dòng / ngày đầu tiên; bỏ cột = ẩn; ô lựa chọn đã bỏ vẫn sửa được ô khác")
    void definition_locks_with_data() {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", congKt("NONE")).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT/records";
        api.post(t, u, rec(c.emp(1).id(), "2026-11-02", "c5", "Bảo hành", "c6", "Ghi chú")).expectOk();
        long id = api.get(t, u).body().path("items").get(0).path("id").asLong();

        // đổi kiểu cột c4 → 400
        Map<String, Object> body = congKt("NONE");
        List<Map<String, Object>> cols = new java.util.ArrayList<>();
        cols.add(col("c1", "Nhân viên", "EMPLOYEE", true, null, null));
        cols.add(col("c2", "Ngày làm", "DATE", true, null, null));
        cols.add(col("c4", "Đi xe (km)", "TEXT", false, null, null));
        body.put("columns", cols);
        assertThat(api.put(t, "/api/v1/custom-tables/CONG_KT", body).status()).as("đổi kiểu").isEqualTo(400);

        // đảo cột Ngày lên trước cột Nhân viên không ảnh hưởng (khác kiểu); nhưng ẩn cột Nhân viên → 400
        cols.set(2, col("c4", "Đi xe (km)", "NUMBER", false, null, 2));
        cols.remove(0);
        assertThat(api.put(t, "/api/v1/custom-tables/CONG_KT", body).status()).as("bỏ cột chủ dòng").isEqualTo(400);

        // bỏ cột Loại (c5) + đổi nhãn + thêm cột mới: được, dữ liệu cũ giữ nguyên (cột ẩn)
        List<Map<String, Object>> cols2 = new java.util.ArrayList<>();
        cols2.add(col("c1", "Kỹ thuật viên", "EMPLOYEE", true, null, null));
        cols2.add(col("c2", "Ngày làm", "DATE", true, null, null));
        cols2.add(col("c6", "Diễn giải", "TEXT", false, null, null));
        cols2.add(col(null, "Địa điểm", "TEXT", false, null, null));
        Map<String, Object> b2 = congKt("NONE"); b2.put("columns", cols2);
        var res = api.put(t, "/api/v1/custom-tables/CONG_KT", b2).expectOk();
        assertThat(res.body().path("columns").get(0).path("label").asString()).isEqualTo("Kỹ thuật viên");
        long archived = 0;
        for (JsonNode cn : res.body().path("columns")) if (cn.path("archived").asBoolean()) archived++;
        assertThat(archived).as("c3, c4, c5 chỉ bị ẩn, không xoá").isEqualTo(3);
        // cột mới có khoá c7 (không dùng lại khoá cũ)
        assertThat(res.body().path("columns").get(3).path("key").asString()).isEqualTo("c7");

        // sửa dòng cũ: đổi diễn giải, các ô khác giữ nguyên
        var upd = api.put(t, u + "/" + id, rec(c.emp(1).id(), "2026-11-02", "c6", "Ghi chú mới")).expectOk();
        assertThat(upd.body().path("values").path("c6").asString()).isEqualTo("Ghi chú mới");
    }

    @Test
    @DisplayName("Nhân viên tự nhập: chỉ thấy / sửa dòng của mình, ô Nhân viên mặc định là mình, không nhập hộ người khác; bảng NONE ẩn với nhân viên")
    void selfEntry_scopesToOwnRows() {
        var c = fixture.standardCompany();
        String admin = c.adminToken;
        api.post(admin, "/api/v1/custom-tables", congKt("ENTER")).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT/records";
        String me = c.tokenOf(c.emp(3)), other = c.tokenOf(c.emp(4));

        // bảng hiện trong danh sách + menu của nhân viên; không có quyền quản lý
        assertThat(api.get(me, "/api/v1/custom-tables").body()).hasSize(1);
        assertThat(api.get(me, "/api/v1/custom-tables/menu").body()).hasSize(1);
        assertThat(api.get(me, "/api/v1/custom-tables").body().get(0).path("canManage").asBoolean()).isFalse();
        assertThat(api.put(me, "/api/v1/custom-tables/CONG_KT", congKt("NONE")).status()).isEqualTo(403);

        // nhập không ghi ô Nhân viên → mặc định là mình
        var mine = api.post(me, u, Map.of("values", Map.of("c2", "2026-11-02", "c6", "của tôi"))).expectOk();
        assertThat(mine.body().path("employeeId").asLong()).isEqualTo(c.emp(3).id());
        // nhập hộ người khác → bị từ chối
        assertThat(api.post(me, u, rec(c.emp(4).id(), "2026-11-03")).status()).isIn(400, 403);
        // dòng của người khác (do admin nhập)
        api.post(admin, u, rec(c.emp(4).id(), "2026-11-04", "c6", "của người khác")).expectOk();

        JsonNode mineList = api.get(me, u).expectOk().body();
        assertThat(mineList.path("total").asLong()).as("chỉ thấy dòng của mình").isEqualTo(1);
        assertThat(api.get(other, u).body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(admin, u).body().path("total").asLong()).isEqualTo(2);

        long otherRow = api.get(admin, u + "?employeeId=" + c.emp(4).id()).body().path("items").get(0).path("id").asLong();
        assertThat(api.put(me, u + "/" + otherRow, rec(c.emp(4).id(), "2026-11-04")).status()).as("sửa dòng người khác").isEqualTo(404);
        assertThat(api.delete(me, u + "/" + otherRow).status()).isEqualTo(404);
        long mineRow = mineList.path("items").get(0).path("id").asLong();
        assertThat(api.put(me, u + "/" + mineRow, Map.of("values", Map.of("c2", "2026-11-02", "c6", "đã sửa"))).status()).isEqualTo(200);
        assertThat(api.delete(me, u + "/" + mineRow).status()).isEqualTo(204);

        // chỉ xem: nhân viên thấy nhưng không nhập được
        api.put(admin, "/api/v1/custom-tables/CONG_KT", keyed("VIEW")).expectOk();
        assertThat(api.post(me, u, rec(c.emp(3).id(), "2026-11-05")).status()).isEqualTo(403);
        assertThat(api.get(me, u).status()).isEqualTo(200);
        // tắt: bảng biến mất với nhân viên
        api.put(admin, "/api/v1/custom-tables/CONG_KT", keyed("NONE")).expectOk();
        assertThat(api.get(me, "/api/v1/custom-tables").body()).isEmpty();
        assertThat(api.get(me, "/api/v1/custom-tables/CONG_KT").status()).isEqualTo(404);
        assertThat(api.get(me, u).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Vai trò của bảng chỉ là cổng vào: người có CUSTOM_TABLE_VIEW nhưng không thuộc vai trò được liệt kê thì 404")
    void roleGate_limitsWhoCanEnter() {
        var c = fixture.standardCompany();
        String admin = c.adminToken;
        long viewer = c.createRole("Xem bảng", List.of("CUSTOM_TABLE_VIEW", "EMPLOYEE_VIEW"));
        long editor = c.createRole("Nhập bảng", List.of("CUSTOM_TABLE_VIEW", "CUSTOM_TABLE_EDIT", "EMPLOYEE_VIEW"));
        api.post(admin, "/api/v1/custom-tables", congKt("NONE")).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT/records";
        api.post(admin, u, rec(c.emp(1).id(), "2026-11-02")).expectOk();

        c.setRole(c.emp(3), "Xem bảng");
        c.setRole(c.emp(4), "Nhập bảng");
        String viewerTok = c.tokenOf(c.emp(3)), editorTok = c.tokenOf(c.emp(4));
        // chưa giới hạn vai trò: người xem thấy dòng, không sửa được; người nhập sửa được
        assertThat(api.get(viewerTok, u).body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(viewerTok, u).body().path("items").get(0).path("canEdit").asBoolean()).isFalse();
        assertThat(api.post(viewerTok, u, rec(c.emp(1).id(), "2026-11-03")).status()).isEqualTo(403);
        assertThat(api.post(editorTok, u, rec(c.emp(1).id(), "2026-11-03")).status()).isEqualTo(201);

        // giới hạn: chỉ vai trò "Nhập bảng" được vào để xem; chỉ "Nhập bảng" được nhập
        Map<String, Object> gate = keyed("NONE");
        gate.put("viewRoleIds", List.of(editor));
        gate.put("editRoleIds", List.of(editor));
        api.put(admin, "/api/v1/custom-tables/CONG_KT", gate).expectOk();
        assertThat(api.get(viewerTok, u).status()).as("không thuộc vai trò được vào").isEqualTo(404);
        assertThat(api.get(viewerTok, "/api/v1/custom-tables").body()).isEmpty();
        assertThat(api.get(editorTok, u).status()).isEqualTo(200);
        // vai trò không thuộc công ty → 400
        Map<String, Object> badRole = keyed("NONE");
        badRole.put("viewRoleIds", List.of(999999999L));
        assertThat(api.put(admin, "/api/v1/custom-tables/CONG_KT", badRole).status()).isEqualTo(400);
        // viewer không dùng vai trò editor
        assertThat(viewer).isNotEqualTo(editor);
    }

    @Test
    @DisplayName("Ô chọn nhân viên: phân trang + tìm kiếm không dấu phía server, lấy nhãn theo id; người không có quyền bảng bị từ chối")
    void employeeOptions_paged_searchable() {
        var c = fixture.standardCompany();
        String admin = c.adminToken;
        String o = "/api/v1/custom-tables/options/employees";
        JsonNode p0 = api.get(admin, o + "?size=4&page=0").expectOk().body();
        assertThat(p0.path("items")).hasSize(4);
        long total = p0.path("total").asLong();
        assertThat(total).isGreaterThanOrEqualTo(10);
        JsonNode p1 = api.get(admin, o + "?size=4&page=1").body();
        assertThat(p1.path("items").get(0).path("id").asLong()).isNotEqualTo(p0.path("items").get(0).path("id").asLong());
        // tìm theo mã nhân viên
        String code = c.emp(2).code();
        JsonNode found = api.get(admin, o + "?keyword=" + code.toLowerCase()).body();
        assertThat(found.path("total").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(found.path("items").get(0).path("code").asString()).isEqualToIgnoringCase(code);
        // nhãn theo id
        JsonNode byId = api.get(admin, o + "?ids=" + c.emp(2).id() + "&ids=" + c.emp(3).id()).body();
        assertThat(byId.path("items")).hasSize(2);
        // nhân viên thường (có CUSTOM_TABLE_SELF) gọi được, nhưng chỉ thấy chính mình + cấp dưới
        JsonNode mine = api.get(c.tokenOf(c.emp(3)), o).expectOk().body();
        assertThat(mine.path("total").asLong()).isLessThan(total);
    }

    @Test
    @DisplayName("Menu: chỉ bảng bật 'Hiện ở menu'; tối đa 8 bảng; xoá bảng ẩn khỏi danh sách và menu")
    void menu_limit_and_delete() {
        var c = fixture.standardCompany();
        String admin = c.adminToken;
        for (int i = 1; i <= 8; i++) {
            Map<String, Object> b = congKt("NONE"); b.put("code", "B" + i); b.put("name", "Bảng " + i);
            api.post(admin, "/api/v1/custom-tables", b).expectOk();
        }
        assertThat(api.get(admin, "/api/v1/custom-tables/menu").body()).hasSize(8);
        Map<String, Object> ninth = congKt("NONE"); ninth.put("code", "B9");
        assertThat(api.post(admin, "/api/v1/custom-tables", ninth).status()).as("bảng thứ 9 hiện ở menu").isEqualTo(400);
        ninth.put("showInMenu", false);
        assertThat(api.post(admin, "/api/v1/custom-tables", ninth).status()).isEqualTo(201);
        assertThat(api.get(admin, "/api/v1/custom-tables").body()).hasSize(9);
        assertThat(api.delete(admin, "/api/v1/custom-tables/B1").status()).isEqualTo(204);
        assertThat(api.get(admin, "/api/v1/custom-tables/menu").body()).hasSize(7);
        assertThat(api.get(admin, "/api/v1/custom-tables/B1").status()).isEqualTo(404);
        // mã của bảng đã xoá dùng lại được
        Map<String, Object> reuse = congKt("NONE"); reuse.put("code", "B1");
        assertThat(api.post(admin, "/api/v1/custom-tables", reuse).status()).isEqualTo(201);
        assertThat(Fixture.PASSWORD).isNotBlank();
    }

    @Test
    @DisplayName("Lọc theo cột: lựa chọn, chữ (chứa), nhân viên; cột lạ / kiểu không lọc được bị 400; kết hợp với ngày")
    void filterByColumn() {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        api.post(t, "/api/v1/custom-tables", congKt("NONE")).expectOk();
        String u = "/api/v1/custom-tables/CONG_KT/records";
        long e1 = c.emp(3).id(), e2 = c.emp(4).id();
        api.post(t, u, rec(e1, "2026-11-02", "c5", "Bảo hành", "c6", "Quận Một")).expectOk();
        api.post(t, u, rec(e2, "2026-11-02", "c5", "Lắp đặt", "c6", "Quận Hai")).expectOk();
        api.post(t, u, rec(e2, "2026-11-03", "c5", "Lắp đặt", "c6", "Bình Thạnh")).expectOk();

        assertThat(api.get(t, u + "?col.c5=Lắp đặt").body().path("total").asLong()).isEqualTo(2);
        assertThat(api.get(t, u + "?col.c5=Bảo hành").body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(t, u + "?col.c6=quận").body().path("total").asLong()).as("chứa, không phân biệt hoa thường").isEqualTo(2);
        assertThat(api.get(t, u + "?col.c1=" + e2).body().path("total").asLong()).isEqualTo(2);
        assertThat(api.get(t, u + "?col.c1=" + e2 + "&col.c5=Lắp đặt&from=2026-11-03&to=2026-11-03").body().path("total").asLong()).isEqualTo(1);
        assertThat(api.get(t, u + "?col.c9=x").status()).as("cột lạ").isEqualTo(400);
        assertThat(api.get(t, u + "?col.c4=5").status()).as("kiểu số không lọc được").isEqualTo(400);
        assertThat(api.get(t, u + "?col.c5=").body().path("total").asLong()).as("giá trị trống = bỏ lọc").isEqualTo(3);
    }

    @Test
    @DisplayName("Giới hạn số bảng theo công ty (system admin đặt, V117): vượt giới hạn bị chặn, nâng giới hạn thì tạo tiếp được, giá trị sai bị 400")
    void tableLimitPerCompany() {
        var c = fixture.standardCompany();
        String t = c.adminToken;
        assertThat(api.get(sys(), "/admin/companies/" + c.id).expectOk().body().path("customTableLimit").asInt()).as("mặc định").isEqualTo(20);
        api.put(sys(), "/admin/companies/" + c.id, Map.of("customTableLimit", 1)).expectOk();
        assertThat(api.get(sys(), "/admin/companies/" + c.id).expectOk().body().path("customTableLimit").asInt()).isEqualTo(1);

        api.post(t, "/api/v1/custom-tables", congKt("NONE")).expectOk();
        Map<String, Object> second = congKt("NONE");
        second.put("code", "BANG_HAI");
        second.put("name", "Bảng hai");
        var blocked = api.post(t, "/api/v1/custom-tables", second);
        assertThat(blocked.status()).isEqualTo(400);
        assertThat(blocked.raw()).contains("error.customtable.limit_tables|1");

        assertThat(api.put(sys(), "/admin/companies/" + c.id, Map.of("customTableLimit", 201)).status()).isEqualTo(400);
        assertThat(api.put(sys(), "/admin/companies/" + c.id, Map.of("customTableLimit", -1)).status()).isEqualTo(400);
        api.put(sys(), "/admin/companies/" + c.id, Map.of("customTableLimit", 2)).expectOk();
        api.post(t, "/api/v1/custom-tables", second).expectOk();
        assertThat(api.get(t, "/api/v1/custom-tables").expectOk().body()).hasSize(2);
    }
}
