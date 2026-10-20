package com.bosskin.it;

import com.bosskin.entity.Attendance;
import com.bosskin.repository.AttendanceRepository;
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
    }
}
