package com.bosskin.service;

import com.bosskin.service.TimeBandSplitter.Band;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Chia giờ công theo khung giờ (V38): ba khung 7–17, 17–22, 22–05 qua nửa đêm. */
class TimeBandSplitterTest {

    private static int m(int h) { return h * 60; }

    private static final List<Band> BANDS = List.of(
        new Band("NGAY", m(7), m(17)),
        new Band("CHIEU", m(17), m(22)),
        new Band("DEM", m(22), m(24 + 5)));

    private static List<int[]> iv(int fromH, int toH) { return List.of(new int[]{m(fromH), m(toH)}); }

    @Test
    @DisplayName("Ca 07–23 làm đủ: 600 / 300 / 60 phút, không OT")
    void fullDay() {
        var r = TimeBandSplitter.split(BANDS, iv(7, 23), List.of(), 960, 0);
        assertThat(r.get("NGAY").regular()).isEqualTo(600);
        assertThat(r.get("CHIEU").regular()).isEqualTo(300);
        assertThat(r.get("DEM").regular()).isEqualTo(60);
        assertThat(r.values().stream().mapToInt(TimeBandSplitter.Minutes::ot).sum()).isZero();
    }

    @Test
    @DisplayName("Ca đêm 22:00–06:00 qua nửa đêm: 420 phút trong khung đêm 22–05; 1 giờ 05–06 ngoài mọi khung bị bỏ")
    void overnightShift() {
        var r = TimeBandSplitter.split(BANDS, iv(22, 30), List.of(), 480, 0);
        assertThat(r.get("DEM").regular()).isEqualTo(480); // tổng nhóm 480, chỉ khung đêm chồng → nhận đủ theo tỉ trọng
        assertThat(r.get("NGAY").regular()).isZero();
    }

    @Test
    @DisplayName("OT ngoài ca 17:00–19:00 nằm khung chiều; giờ thường 07–17 nằm khung ngày")
    void outsideOvertime() {
        var r = TimeBandSplitter.split(BANDS, iv(7, 17), iv(17, 19), 600, 120);
        assertThat(r.get("NGAY").regular()).isEqualTo(600);
        assertThat(r.get("CHIEU").ot()).isEqualTo(120);
        assertThat(r.get("NGAY").ot()).isZero();
    }

    @Test
    @DisplayName("OT chuyển từ giờ thường lấy từ cuối ca: ca 14–23, OT 2 giờ → 21–23 (1 giờ chiều + 1 giờ đêm)")
    void inShiftOvertimeFromTail() {
        var r = TimeBandSplitter.split(BANDS, iv(14, 23), List.of(), 420, 120);
        assertThat(r.get("CHIEU").ot()).isEqualTo(60);
        assertThat(r.get("DEM").ot()).isEqualTo(60);
        assertThat(r.get("NGAY").regular()).isEqualTo(180);   // 14–17
        assertThat(r.get("CHIEU").regular()).isEqualTo(240);  // 17–21
        assertThat(r.get("DEM").regular()).isZero();
    }

    @Test
    @DisplayName("Tổng nhóm đã bị làm tròn / giới hạn: phút khung cộng lại đúng bằng tổng, dùng phần dư lớn nhất")
    void scalesToFinalTotals() {
        var r = TimeBandSplitter.split(BANDS, iv(7, 23), List.of(), 955, 0);
        assertThat(r.values().stream().mapToInt(TimeBandSplitter.Minutes::regular).sum()).isEqualTo(955);
    }

    @Test
    @DisplayName("Không có khoảng giờ thật (sửa tay không giờ vào / ra): không phân vào khung nào")
    void noIntervals() {
        var r = TimeBandSplitter.split(BANDS, List.of(), List.of(), 480, 0);
        assertThat(r.values().stream().mapToInt(TimeBandSplitter.Minutes::regular).sum()).isZero();
    }
}
