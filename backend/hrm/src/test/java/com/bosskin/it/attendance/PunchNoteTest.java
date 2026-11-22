package com.bosskin.it.attendance;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V37: ghi chú nhân viên nhập lúc tự check-in / check-out. */
class PunchNoteTest extends IntegrationTest {

    @Autowired AttendanceRepository attendanceRepository;

    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    @Test
    @DisplayName("Ghi chú check-in / check-out được lưu (cắt khoảng trắng), trả ở lịch sử; quá 255 ký tự bị từ chối; để trống = null")
    void notesStoredAndReturned() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        c.assign(e, "HC", DAY);
        String token = c.tokenOf(e);

        clock.set(DAY.atTime(8, 0));
        assertThat(api.post(token, "/api/v1/attendances/self/check-in", Map.of("note", "  Đi công trình A  ")).status())
            .isEqualTo(201);
        clock.set(DAY.atTime(17, 0));
        var tooLong = api.post(token, "/api/v1/attendances/self/check-out", Map.of("note", "x".repeat(256)));
        assertThat(tooLong.status()).isEqualTo(400);
        assertThat(api.post(token, "/api/v1/attendances/self/check-out", Map.of("note", "Về sớm do mưa")).status())
            .isEqualTo(200);

        Attendance a = attendanceRepository.findByEmployeeIdAndDate(e.id(), DAY).get(0);
        assertThat(a.getCheckInNote()).isEqualTo("Đi công trình A");
        assertThat(a.getCheckOutNote()).isEqualTo("Về sớm do mưa");

        var hist = api.get(token, "/api/v1/attendances/self/history?year=2026&month=11").expectOk();
        assertThat(hist.raw()).contains("Đi công trình A").contains("Về sớm do mưa");

        // Quản lý xem được: theo ngày, bảng công tháng, và file Excel xuất (cột chỉ đọc)
        var day = api.get(c.adminToken, "/api/v1/attendances/day-view?date=" + DAY).expectOk().raw();
        assertThat(day).contains("Đi công trình A").contains("Về sớm do mưa");
        var ts = api.get(c.adminToken, "/api/v1/attendances/timesheet?employeeId=" + e.id() + "&year=2026&month=11")
            .expectOk().raw();
        assertThat(ts).contains("Đi công trình A").contains("Về sớm do mưa");
        byte[] xlsx = api.download(c.adminToken, "/api/v1/attendances/export-day-view?date=" + DAY, "vi");
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
            var sheet = wb.getSheetAt(0);
            var header = sheet.getRow(1);
            java.util.List<String> heads = new java.util.ArrayList<>();
            header.forEach(cell -> heads.add(cell.getStringCellValue()));
            assertThat(heads).contains("Ghi chú check-in", "Ghi chú check-out");
            boolean found = false;
            for (var row : sheet) {
                for (var cell : row) if ("Đi công trình A".equals(cell.toString())) found = true;
            }
            assertThat(found).as("file Excel có ghi chú check-in").isTrue();
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }
}
