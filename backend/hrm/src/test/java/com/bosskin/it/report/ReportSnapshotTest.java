package com.bosskin.it.report;

import com.bosskin.support.IntegrationTest;
import org.apache.poi.ss.usermodel.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ảnh chụp nội dung ô của mọi báo cáo Excel (/api/v1/reports/**). Dùng khi tái cấu trúc {@code ReportService}:
 * đặt {@code SNAPSHOT_OUT=/đường/dẫn.txt}, chạy trước và sau khi sửa rồi so hai tệp.
 */
class ReportSnapshotTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);

    private static String dump(byte[] xlsx) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsx))) {
            DataFormatter fmt = new DataFormatter();
            for (Sheet s : wb) {
                sb.append("## sheet ").append(s.getSheetName()).append('\n');
                for (Row r : s) {
                    StringBuilder line = new StringBuilder();
                    for (Cell c : r) line.append(c.getColumnIndex()).append('=').append(fmt.formatCellValue(c)).append('|');
                    sb.append(line).append('\n');
                }
            }
        }
        return sb.toString();
    }

    @Test
    @DisplayName("Ảnh chụp: nội dung báo cáo và file xuất Excel (bảng công, theo ngày, phân ca)")
    void snapshot() throws IOException {
        var c = fixture.standardCompany();
        var e6 = c.emp(6);
        var e7 = c.emp(7);
        long sa6 = c.assign(e6, "HC", MON);
        c.assign(e7, "HC", MON);
        clock.set(MON.atTime(7, 58));
        api.post(c.tokenOf(e6), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(MON.atTime(17, 5));
        api.post(c.tokenOf(e6), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e6.id(), "date", MON.toString(), "shiftAssignmentId", sa6)).expectOk();
        clock.set(MON.plusDays(10).atTime(9, 0));

        String a = c.adminToken;
        String[] urls = {
            "employee-headcount", "new-hires?from=2026-01-01&to=2026-12-31", "resigned?from=2026-01-01&to=2026-12-31",
            "attendance-summary?year=2026&month=11",
            "overtime-summary?year=2026&month=11", "insured-employees", "dependents",
            "payroll-summary?year=2026&month=11", "yearly-overview?year=2026", "leave-balance",
            "leave-usage?from=2026-01-01&to=2026-12-31"};
        Map<String, String> out = new LinkedHashMap<>();
        for (String u : urls) {
            byte[] x = api.download(a, "/api/v1/reports/" + u, "vi");
            out.put(u, dump(x));
        }
        out.put("export-timesheet", dump(api.download(a, "/api/v1/attendances/export-timesheet?employeeId=" + e6.id()
            + "&from=2026-11-01&to=2026-11-30", "vi")));
        out.put("export-day-view", dump(api.download(a, "/api/v1/attendances/export-day-view?date=" + MON, "vi")));
        out.put("shifts-export", dump(api.download(a, "/api/v1/shifts/export?year=2026&month=11", "vi")));
        out.values().forEach(v -> assertThat(v).isNotBlank());
        String path = System.getenv("SNAPSHOT_OUT");
        if (path != null && !path.isBlank()) {
            StringBuilder sb = new StringBuilder();
            out.forEach((k, v) -> sb.append("### ").append(k).append('\n').append(v));
            Files.writeString(Path.of(path), sb.toString().replace(c.code, "{CODE}").replace(c.code.toLowerCase(), "{code}"), StandardCharsets.UTF_8);
        }
    }
}
