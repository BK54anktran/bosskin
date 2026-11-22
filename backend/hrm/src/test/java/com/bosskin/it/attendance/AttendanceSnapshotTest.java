package com.bosskin.it.attendance;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ảnh chụp đầu ra các API đọc của Chấm công (bảng công, theo ngày, ghi chú, danh sách, tự chấm) sau một chuỗi thao tác cố định.
 * Dùng khi tái cấu trúc {@code AttendanceController}: đặt biến môi trường {@code SNAPSHOT_OUT=/đường/dẫn.txt} để ghi ảnh chụp,
 * chạy trước và sau khi sửa rồi so hai tệp. Không đặt biến thì chỉ kiểm các API trả dữ liệu.
 */
class AttendanceSnapshotTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);

    private static void step(String label, com.bosskin.support.Api.Res res) {
        if (res.status() >= 400) throw new AssertionError("bước " + label + ": HTTP " + res.status() + " " + res.raw());
    }

    @Test
    @DisplayName("Ảnh chụp: bảng công / theo ngày / ghi chú / tự chấm sau chuỗi thao tác cố định")
    void snapshot() throws IOException {
        var c = fixture.standardCompany();
        var e6 = c.emp(6);
        var e7 = c.emp(7);
        var e8 = c.emp(8);
        long sa6 = c.assign(e6, "HC", MON);
        long sa7 = c.assign(e7, "HC", MON);
        c.assign(e8, "DEM", MON);
        c.assign(e6, "SANG", MON.plusDays(1));
        String t6 = c.tokenOf(e6), t7 = c.tokenOf(e7), t8 = c.tokenOf(e8);

        clock.set(MON.atTime(7, 58));
        step("1", api.post(t6, "/api/v1/attendances/self/check-in", Map.of("note", "vào đúng giờ")));
        clock.set(MON.atTime(8, 20));
        step("2", api.post(t7, "/api/v1/attendances/self/check-in", Map.of()));
        clock.set(MON.atTime(17, 5));
        step("3", api.post(t6, "/api/v1/attendances/self/check-out", Map.of("note", "về")));
        step("4", api.post(t7, "/api/v1/attendances/self/check-out", Map.of()));
        clock.set(MON.atTime(22, 0));
        step("5", api.post(t8, "/api/v1/attendances/self/check-in", Map.of()));
        clock.set(MON.plusDays(1).atTime(6, 5));
        step("6", api.post(t8, "/api/v1/attendances/self/check-out", Map.of()));

        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e6.id(), "date", MON.toString(), "shiftAssignmentId", sa6)).expectOk();
        // sửa giờ tay công của e7 (chưa duyệt) rồi duyệt
        long att7 = api.post(c.adminToken, "/api/v1/attendances/override", Map.of(
            "employeeId", e7.id(), "date", MON.toString())).expectOk().body().path("attendanceId").asLong();
        api.patch(c.adminToken, "/api/v1/attendances/" + att7 + "/override", Map.of(
            "overrideCheckIn", "08:00", "overrideCheckOut", "17:00", "overrideNote", "sửa tay")).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e7.id(), "date", MON.toString(), "shiftAssignmentId", sa7)).expectOk();

        clock.set(MON.plusDays(3).atTime(9, 0));
        Map<String, String> out = new LinkedHashMap<>();
        out.put("approve-bulk", api.post(c.adminToken, "/api/v1/attendances/approve-bulk", Map.of(
            "from", MON.toString(), "to", MON.plusDays(2).toString())).expectOk().raw());
        out.put("backfill-dry", api.post(c.adminToken, "/api/v1/attendances/backfill-hour-minutes", Map.of(
            "from", MON.toString(), "to", MON.plusDays(2).toString(), "dryRun", true)).expectOk().raw());
        out.put("unapprove", String.valueOf(api.post(c.adminToken, "/api/v1/attendances/unapprove",
            Map.of("attendanceId", att7)).expectOk().status()));
        out.put("by-month", api.get(c.adminToken, "/api/v1/attendances?year=2026&month=11&size=100").expectOk().raw());
        out.put("timesheet-6", api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e6.id() + "&year=2026&month=11").expectOk().raw());
        out.put("timesheet-7", api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e7.id() + "&year=2026&month=11").expectOk().raw());
        out.put("timesheet-range-8", api.get(c.adminToken, "/api/v1/attendances/timesheet-range?employeeId=" + e8.id()
            + "&from=2026-11-01&to=2026-11-07").expectOk().raw());
        out.put("day-view-mon", api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + MON).expectOk().raw());
        out.put("day-view-tue", api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + MON.plusDays(1)).expectOk().raw());
        out.put("notes", api.get(c.adminToken, "/api/v1/attendances/notes?from=2026-11-01&to=2026-11-30").expectOk().raw());
        out.put("picker", api.get(c.adminToken, "/api/v1/attendances/employees").expectOk().raw());
        out.put("self-today-6", api.get(t6, "/api/v1/attendances/self/today?date=" + MON).expectOk().raw());
        out.put("self-history-6", api.get(t6, "/api/v1/attendances/self/history?year=2026&month=11").expectOk().raw());
        out.put("self-timesheet-pdf", String.valueOf(api.get(t6,
            "/api/v1/attendances/self/timesheet-pdf?from=2026-11-01&to=2026-11-07").expectOk().status()));

        for (var v : out.values()) assertThat(v).isNotBlank();
        String path = System.getenv("SNAPSHOT_OUT");
        if (path != null && !path.isBlank()) {
            StringBuilder sb = new StringBuilder();
            out.forEach((k, v) -> sb.append("### ").append(k).append('\n').append(v).append('\n'));
            String text = sb.toString().replace(c.code, "{CODE}").replace(c.code.toLowerCase(), "{code}");
            Files.writeString(Path.of(path), text, StandardCharsets.UTF_8);
        }
    }
}
