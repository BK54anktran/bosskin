package com.bosskin.it.report;

import com.bosskin.support.IntegrationTest;
import org.apache.poi.ss.usermodel.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Tổng hợp chấm công / tăng ca theo khoảng ngày (from–to); năm + tháng cũ vẫn chạy; khoảng sai thì 400. */
class ReportRangeTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);

    private static String sheetName(byte[] xlsx) throws IOException {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsx))) {
            return wb.getSheetAt(0).getSheetName();
        }
    }

    /** Số ngày "có mặt" ở dòng của nhân viên theo mã (cột 1 = mã NV, cột 4 = có mặt). */
    private static int presentOf(byte[] xlsx, String employeeCode) throws IOException {
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsx))) {
            for (Row r : wb.getSheetAt(0)) {
                Cell code = r.getCell(1);
                if (code != null && employeeCode.equals(fmt.formatCellValue(code))) {
                    return Integer.parseInt(fmt.formatCellValue(r.getCell(4)).trim());
                }
            }
        }
        throw new AssertionError("không thấy nhân viên " + employeeCode);
    }

    @Test
    @DisplayName("Tổng hợp chấm công: khoảng ngày chỉ tính ngày trong khoảng; năm/tháng cũ vẫn dùng được; tên sheet theo khoảng")
    void attendanceSummary_byDateRange() throws IOException {
        var c = fixture.standardCompany();
        var e6 = c.emp(6);
        long sa6 = c.assign(e6, "HC", MON);
        clock.set(MON.atTime(7, 58));
        api.post(c.tokenOf(e6), "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        clock.set(MON.atTime(17, 5));
        api.post(c.tokenOf(e6), "/api/v1/attendances/self/check-out", Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/attendances/approve", Map.of(
            "employeeId", e6.id(), "date", MON.toString(), "shiftAssignmentId", sa6)).expectOk();
        clock.set(MON.plusDays(10).atTime(9, 0));

        String a = c.adminToken, base = "/api/v1/reports/attendance-summary";
        byte[] inRange = api.download(a, base + "?from=2026-11-02&to=2026-11-02", "vi");
        byte[] before = api.download(a, base + "?from=2026-11-01&to=2026-11-01", "vi");
        byte[] after = api.download(a, base + "?from=2026-11-03&to=2026-11-20", "vi");
        assertThat(presentOf(inRange, e6.code())).as("ngày có công").isEqualTo(1);
        assertThat(presentOf(before, e6.code())).as("ngày trước").isZero();
        assertThat(presentOf(after, e6.code())).as("khoảng sau").isZero();

        assertThat(sheetName(inRange)).endsWith(" 02.11-02.11").hasSizeLessThanOrEqualTo(31);
        byte[] wholeByRange = api.download(a, base + "?from=2026-11-01&to=2026-11-30", "vi");
        byte[] wholeByMonth = api.download(a, base + "?year=2026&month=11", "vi");
        assertThat(sheetName(wholeByRange)).endsWith(" 11-2026");
        assertThat(sheetName(wholeByMonth)).endsWith(" 11-2026");
        assertThat(presentOf(wholeByRange, e6.code())).isEqualTo(1);
        assertThat(presentOf(wholeByMonth, e6.code())).isEqualTo(1);
        // khoảng bắc qua hai tháng
        assertThat(presentOf(api.download(a, base + "?from=2026-10-20&to=2026-11-05", "vi"), e6.code())).isEqualTo(1);
    }

    @Test
    @DisplayName("Tổng hợp tăng ca: khoảng ngày + năm/tháng cũ; khoảng sai (thiếu đầu, ngược, > 92 ngày, không tham số) trả 400 cho cả hai báo cáo")
    void overtimeSummary_range_and_validation() throws IOException {
        var c = fixture.newCompany();
        String a = c.adminToken;
        byte[] ot = api.download(a, "/api/v1/reports/overtime-summary?from=2026-11-05&to=2026-11-20", "vi");
        assertThat(sheetName(ot)).endsWith(" 05.11-20.11").hasSizeLessThanOrEqualTo(31);
        assertThat(sheetName(api.download(a, "/api/v1/reports/overtime-summary?year=2026&month=11", "vi"))).endsWith(" 11-2026");

        for (String report : new String[]{"attendance-summary", "overtime-summary"}) {
            String u = "/api/v1/reports/" + report;
            assertThat(api.get(a, u + "?from=2026-11-20&to=2026-11-05").status()).as(report + " ngược").isEqualTo(400);
            assertThat(api.get(a, u + "?from=2026-11-01").status()).as(report + " thiếu đến ngày").isEqualTo(400);
            assertThat(api.get(a, u + "?to=2026-11-30").status()).as(report + " thiếu từ ngày").isEqualTo(400);
            assertThat(api.get(a, u + "?from=2026-01-01&to=2026-12-31").status()).as(report + " quá 92 ngày").isEqualTo(400);
            assertThat(api.get(a, u).status()).as(report + " không tham số").isEqualTo(400);
            assertThat(api.get(a, u + "?year=2026&month=13").status()).as(report + " tháng sai").isEqualTo(400);
            assertThat(api.get(a, u + "?from=hôm-qua&to=2026-11-30").status()).as(report + " sai định dạng").isEqualTo(400);
        }
    }
}
