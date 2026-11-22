package com.bosskin.it.shift;

import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Sinh ca theo mẫu xoay: tuỳ chọn bỏ qua ngày nghỉ theo lịch làm việc (T7, CN và ngày lễ không tính vào chuỗi). */
class ShiftRotationTest extends IntegrationTest {

    @Autowired ShiftAssignmentRepository assignRepo;

    private long rotation(Fixture.TestCompany c, String... codes) {
        List<List<Long>> days = new ArrayList<>();
        for (String code : codes) days.add(code.isEmpty() ? List.of() : List.of(c.shifts.get(code)));
        return api.post(c.adminToken, "/api/v1/shift-rotations", Map.of("name", "Xoay " + codes.length, "days", days)).expectOk().id();
    }

    private Map<String, Object> body(Fixture.Emp e, String from, String to, boolean skipRest) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeIds", List.of(e.id())); m.put("from", from); m.put("to", to);
        m.put("skipHolidays", false); m.put("skipRestDays", skipRest);
        return m;
    }

    private String shiftOn(Fixture.Emp e, LocalDate d) {
        var list = assignRepo.findByEmployeeIdAndWorkDate(e.id(), d);
        return list.isEmpty() ? "-" : list.get(0).getSnapshotCode();
    }

    @Test
    @DisplayName("Bỏ qua ngày nghỉ: 2 sáng - 2 chiều - 2 đêm chạy liên tục trên T2–T6, T7 / CN để trống và không tính vào chuỗi")
    void skipRestDays_sequenceSkipsWeekend() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        long id = rotation(c, "SANG", "SANG", "CHIEU", "CHIEU", "DEM", "DEM");
        // 02/11/2026 là thứ Hai; hai tuần = 10 ngày làm
        var res = api.post(c.adminToken, "/api/v1/shift-rotations/" + id + "/generate", body(e, "2026-11-02", "2026-11-15", true)).expectOk().body();
        assertThat(res.path("restDays").asInt()).isEqualTo(4);
        assertThat(res.path("conflicts")).isEmpty();
        List<String> got = new ArrayList<>();
        for (int d = 2; d <= 15; d++) got.add(shiftOn(e, LocalDate.of(2026, 11, d)));
        assertThat(got).containsExactly(
            "SANG", "SANG", "CHIEU", "CHIEU", "DEM", "-", "-",
            "DEM", "SANG", "SANG", "CHIEU", "CHIEU", "-", "-");
    }

    @Test
    @DisplayName("Không bật bỏ qua ngày nghỉ: chu kỳ chạy theo ngày lịch như cũ, T7 / CN vẫn được xếp ca")
    void withoutSkip_weekendStillAssigned() {
        var c = fixture.standardCompany();
        var e = c.emp(7);
        long id = rotation(c, "SANG", "SANG", "CHIEU", "CHIEU", "DEM", "DEM");
        var res = api.post(c.adminToken, "/api/v1/shift-rotations/" + id + "/generate", body(e, "2026-11-02", "2026-11-08", false)).expectOk().body();
        assertThat(res.path("restDays").asInt()).isZero();
        assertThat(shiftOn(e, LocalDate.of(2026, 11, 7))).isEqualTo("DEM");   // thứ Bảy
        assertThat(shiftOn(e, LocalDate.of(2026, 11, 8))).isEqualTo("SANG");  // Chủ nhật, sang vòng mới
    }

    @Test
    @DisplayName("Bỏ qua ngày nghỉ: ngày lễ nghỉ cũng không tính vào chuỗi; ngày bắt đầu và lệch giữa các người vẫn theo ngày làm")
    void skipRestDays_holidayAndOffsets() {
        var c = fixture.standardCompany();
        var a = c.emp(6); var b = c.emp(7);
        long id = rotation(c, "SANG", "CHIEU", "DEM");
        // 24/11/2026 (thứ Ba) nghỉ lễ có lương theo mẫu hệ thống; 23/11 là thứ Hai
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("employeeIds", List.of(a.id(), b.id())); req.put("from", "2026-11-23"); req.put("to", "2026-11-27");
        req.put("startOffset", 0); req.put("staggerPerEmployee", 1); req.put("skipHolidays", false); req.put("skipRestDays", true);
        api.post(c.adminToken, "/api/v1/shift-rotations/" + id + "/generate", req).expectOk();
        // người A: T2 SANG, (lễ T3), T4 CHIEU, T5 DEM, T6 SANG ; người B lệch 1: T2 CHIEU, (lễ), T4 DEM, T5 SANG, T6 CHIEU
        assertThat(List.of(shiftOn(a, LocalDate.of(2026, 11, 23)), shiftOn(a, LocalDate.of(2026, 11, 24)), shiftOn(a, LocalDate.of(2026, 11, 25)),
            shiftOn(a, LocalDate.of(2026, 11, 26)), shiftOn(a, LocalDate.of(2026, 11, 27))))
            .containsExactly("SANG", "-", "CHIEU", "DEM", "SANG");
        assertThat(List.of(shiftOn(b, LocalDate.of(2026, 11, 23)), shiftOn(b, LocalDate.of(2026, 11, 24)), shiftOn(b, LocalDate.of(2026, 11, 25)),
            shiftOn(b, LocalDate.of(2026, 11, 26)), shiftOn(b, LocalDate.of(2026, 11, 27))))
            .containsExactly("CHIEU", "-", "DEM", "SANG", "CHIEU");
    }
}
