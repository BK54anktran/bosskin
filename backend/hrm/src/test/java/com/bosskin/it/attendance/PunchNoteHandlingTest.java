package com.bosskin.it.attendance;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V101: xử lý ghi chú chấm công — tính năng do system admin bật, quyền riêng, đánh dấu / bỏ đánh dấu, lọc trạng thái. */
class PunchNoteHandlingTest extends IntegrationTest {

    private static final LocalDate D = LocalDate.of(2026, 11, 2);
    private static final String NOTES = "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30";

    @Autowired JdbcTemplate jdbc;

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    private Fixture.Emp punch(Fixture.TestCompany c, int idx, String inNote, String outNote) {
        var e = c.emp(idx);
        c.assign(e, "HC", D);
        String token = c.tokenOf(e);
        clock.set(D.atTime(8, 0));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of("note", inNote)).expectOk();
        clock.set(D.atTime(17, 0));
        api.post(token, "/api/v1/attendances/self/check-out", Map.of("note", outNote)).expectOk();
        return e;
    }

    private long attendanceId(Fixture.Emp e) {
        return jdbc.queryForObject("SELECT id FROM attendances WHERE employee_id = ? AND date = ?", Long.class, e.id(), D);
    }

    @Test
    @DisplayName("Mặc định tắt (system admin chưa bật): API xử lý 403, danh sách không có trạng thái")
    void offByDefault() {
        var c = fixture.standardCompany();
        var e = punch(c, 6, "Vào", "Ra");
        long id = attendanceId(e);
        var r = api.post(c.adminToken, "/api/v1/attendances/" + id + "/notes/CHECK_IN/handle", Map.of("note", "ok"));
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.raw()).contains("error.company.feature_disabled");
        var list = api.get(c.adminToken, NOTES + "&status=DONE").expectOk();
        assertThat(list.body().path("content")).as("trạng thái bị bỏ qua khi tính năng tắt").hasSize(2);
        assertThat(list.raw()).doesNotContain("\"handled\":true");
    }

    @Test
    @DisplayName("Bật tính năng: đánh dấu đã xử lý kèm ghi chú, lọc OPEN / DONE, bỏ đánh dấu, ghi chú đổi thì dấu mất")
    void handleFlow() {
        var c = fixture.standardCompany();
        api.put(sys(), "/admin/companies/" + c.id, Map.of("features", CompanyFeatures.ALL)).expectOk();
        var e = punch(c, 6, "Quên thẻ", "Về sớm");
        long id = attendanceId(e);
        String base = "/api/v1/attendances/" + id + "/notes/";

        assertThat(api.get(c.adminToken, NOTES + "&status=OPEN").expectOk().body().path("content")).hasSize(2);
        assertThat(api.get(c.adminToken, NOTES + "&status=DONE").expectOk().body().path("content")).isEmpty();

        assertThat(api.post(c.adminToken, base + "CHECK_IN/handle", Map.of("note", "Đã nhắc nhở")).status()).isEqualTo(204);
        var open = api.get(c.adminToken, NOTES + "&status=OPEN").expectOk();
        assertThat(open.body().path("content")).hasSize(1);
        assertThat(open.raw()).contains("Về sớm").doesNotContain("Quên thẻ");
        var done = api.get(c.adminToken, NOTES + "&status=DONE").expectOk();
        assertThat(done.body().path("content")).hasSize(1);
        assertThat(done.body().path("content").get(0).path("handled").asBoolean()).isTrue();
        assertThat(done.body().path("content").get(0).path("handleNote").asString()).isEqualTo("Đã nhắc nhở");
        assertThat(done.body().path("content").get(0).path("handledByName").asString()).isNotBlank();
        assertThat(api.get(c.adminToken, NOTES).expectOk().body().path("content")).as("ALL vẫn đủ 2 dòng").hasSize(2);

        // ghi chú bị đổi sau khi xử lý (chấm lại) → dấu không còn áp
        jdbc.update("UPDATE attendances SET check_in_note = ? WHERE id = ?", "Ghi chú mới", id);
        assertThat(api.get(c.adminToken, NOTES + "&status=DONE").expectOk().body().path("content")).isEmpty();
        assertThat(api.get(c.adminToken, NOTES + "&status=OPEN").expectOk().body().path("content")).hasSize(2);
        jdbc.update("UPDATE attendances SET check_in_note = ? WHERE id = ?", "Quên thẻ", id);
        assertThat(api.get(c.adminToken, NOTES + "&status=DONE").expectOk().body().path("content")).hasSize(1);

        // bỏ đánh dấu → quay về chưa xử lý; bỏ lần nữa không lỗi
        assertThat(api.delete(c.adminToken, base + "CHECK_IN/handle").status()).isEqualTo(204);
        assertThat(api.delete(c.adminToken, base + "CHECK_IN/handle").status()).isEqualTo(204);
        assertThat(api.get(c.adminToken, NOTES + "&status=DONE").expectOk().body().path("content")).isEmpty();

        // lượt không có ghi chú → 400; dòng công không tồn tại → 404
        jdbc.update("UPDATE attendances SET check_out_note = NULL WHERE id = ?", id);
        assertThat(api.post(c.adminToken, base + "CHECK_OUT/handle", Map.of("note", "x")).status()).isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/attendances/99999999/notes/CHECK_IN/handle", Map.of()).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Quyền riêng: người không có ATTENDANCE_NOTE_HANDLE 403; không tự xử lý ghi chú của mình; phạm vi phòng ban")
    void permissionAndScope() {
        var c = fixture.standardCompany();
        api.put(sys(), "/admin/companies/" + c.id, Map.of("features", CompanyFeatures.ALL)).expectOk();
        var worker = punch(c, 6, "Ghi chú của NV", "Ra");
        long id = attendanceId(worker);
        String url = "/api/v1/attendances/" + id + "/notes/CHECK_IN/handle";

        assertThat(api.post(c.tokenOf(worker), url, Map.of()).status()).as("vai trò Nhân viên không có quyền").isEqualTo(403);

        long roleId = api.post(c.adminToken, "/api/v1/roles", Map.of(
            "name", "Xử lý ghi chú", "description", "test",
            "permissions", List.of("ATTENDANCE_VIEW", "ATTENDANCE_SELF", "ATTENDANCE_NOTE_HANDLE"), "roleViewAllCompany", true)).expectOk().id();
        var handler = c.emp(4);
        api.put(c.adminToken, "/api/v1/users/" + handler.userId() + "/roles", Map.of("roleIds", List.of(roleId))).expectOk();
        assertThat(api.post(c.tokenOf(handler), url, Map.of("note", "Đã xem")).status()).isEqualTo(204);

        // người có quyền cũng bỏ đánh dấu của người khác được
        assertThat(api.delete(c.adminToken, url).status()).isEqualTo(204);

        // tự xử lý ghi chú của chính mình bị chặn
        var own = punchOwn(c, handler);
        var r = api.post(c.tokenOf(handler), "/api/v1/attendances/" + attendanceId(own) + "/notes/CHECK_IN/handle", Map.of());
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.raw()).contains("error.punch_note_handling.cannot_handle_own");
    }

    private Fixture.Emp punchOwn(Fixture.TestCompany c, Fixture.Emp e) {
        c.assign(e, "HC", D);
        String token = c.tokenOf(e);
        clock.set(D.atTime(8, 0));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of("note", "Của tôi")).expectOk();
        return e;
    }
}
