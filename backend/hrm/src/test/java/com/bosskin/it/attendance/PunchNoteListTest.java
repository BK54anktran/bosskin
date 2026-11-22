package com.bosskin.it.attendance;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V37 + V50: danh sách ghi chú lúc chấm (tab "Ghi chú") và công tắc bật / tắt theo công ty. */
class PunchNoteListTest extends IntegrationTest {

    private static final LocalDate D1 = LocalDate.of(2026, 11, 2);
    private static final LocalDate D2 = LocalDate.of(2026, 11, 4);

    private void punch(com.bosskin.support.Fixture.TestCompany c, com.bosskin.support.Fixture.Emp e, LocalDate day,
                       String inNote, String outNote) {
        c.assign(e, "HC", day);
        String token = c.tokenOf(e);
        clock.set(day.atTime(8, 0));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of("note", inNote)).expectOk();
        clock.set(day.atTime(17, 0));
        api.post(token, "/api/v1/attendances/self/check-out", Map.of("note", outNote)).expectOk();
    }

    @Test
    @DisplayName("Danh sách ghi chú: lọc theo khoảng ngày và tên / mã nhân viên, mỗi lượt vào / ra một dòng, mới nhất trước")
    void listFiltersByRangeAndEmployee() {
        var c = fixture.standardCompany();
        var a = c.emp(6);
        var b = c.emp(7);
        punch(c, a, D1, "Vào A1", "Ra A1");
        punch(c, b, D2, "Vào B2", "Ra B2");

        var all = api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30").expectOk();
        assertThat(all.body().path("content")).hasSize(4);
        assertThat(all.body().path("content").get(0).path("date").asString()).isEqualTo(D2.toString());
        assertThat(all.raw()).contains("Vào A1", "Ra A1", "Vào B2", "Ra B2").contains("CHECK_IN").contains("CHECK_OUT");

        // chỉ ngày D1 → chỉ nhân viên A
        var day1 = api.get(c.adminToken, "/api/v1/attendances/notes?from=" + D1 + "&to=" + D1).expectOk();
        assertThat(day1.body().path("content")).hasSize(2);
        assertThat(day1.raw()).contains("Vào A1").doesNotContain("Vào B2");

        // lọc theo mã nhân viên (không phân biệt hoa thường)
        var byCode = api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30&keyword="
            + b.code().toLowerCase()).expectOk();
        assertThat(byCode.raw()).contains("Vào B2").doesNotContain("Vào A1");

        // ngoài khoảng → rỗng; khoảng ngược → 400
        assertThat(api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-12-01&to=2026-12-31").expectOk()
            .body().path("content")).isEmpty();
        assertThat(api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-11-30&to=2026-11-01").status()).isEqualTo(400);
    }

    @Test
    @DisplayName("Phạm vi chỉ bản thân: nhân viên chỉ thấy ghi chú của chính mình, không thấy của người khác")
    void selfScopeSeesOnlyOwnNotes() {
        var c = fixture.standardCompany();
        var a = c.emp(6);
        var b = c.emp(7);
        punch(c, a, D1, "Vào của A", "Ra của A");
        punch(c, b, D1, "Vào của B", "Ra của B");

        var asA = api.get(c.tokenOf(a), "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30").expectOk();
        assertThat(asA.body().path("content")).hasSize(2);
        assertThat(asA.raw()).contains("Vào của A").doesNotContain("Vào của B");
        // cố lọc theo mã người khác vẫn không thấy
        var peek = api.get(c.tokenOf(a), "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30&keyword="
            + b.code().toLowerCase()).expectOk();
        assertThat(peek.body().path("content")).isEmpty();
    }

    @Test
    @DisplayName("Công ty tắt ghi chú: ghi chú gửi lên bị bỏ qua, danh sách trả 403; bật lại thì dùng được")
    void companyCanTurnNotesOff() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        String setUrl = "/api/v1/company-settings";
        assertThat(api.get(c.adminToken, setUrl).expectOk().body().path("attendance").path("punchNoteEnabled").asBoolean(false))
            .as("mặc định bật").isTrue();

        api.put(c.adminToken, setUrl, Map.of("attendance",
            Map.of("dayNightMode", false, "otEnabled", true, "punchNoteEnabled", false), "leaves", Map.of("hoursPerDay", 8))).expectOk();
        assertThat(api.get(c.adminToken, setUrl).expectOk().body().path("attendance").path("punchNoteEnabled").asBoolean(true)).isFalse();

        c.assign(e, "HC", D1);
        String token = c.tokenOf(e);
        clock.set(D1.atTime(8, 0));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of("note", "Không được lưu")).expectOk();
        assertThat(api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + D1).expectOk().raw()).doesNotContain("Không được lưu");
        var off = api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30");
        assertThat(off.status()).isEqualTo(403);
        assertThat(off.raw()).contains("error.punch_note.disabled");

        api.put(c.adminToken, setUrl, Map.of("attendance",
            Map.of("dayNightMode", false, "otEnabled", true, "punchNoteEnabled", true), "leaves", Map.of("hoursPerDay", 8))).expectOk();
        assertThat(api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30").status()).isEqualTo(200);
    }
}
