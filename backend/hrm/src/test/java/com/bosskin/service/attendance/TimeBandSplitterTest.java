package com.bosskin.service.attendance;

import com.bosskin.service.attendance.TimeBandSplitter.Band;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.List;
import com.bosskin.service.attendance.TimeBandSplitter;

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
    @DisplayName("Ca đêm 22:00–06:00 qua nửa đêm: khung đêm 22–05 nhận 420 phút; 1 giờ 05–06 ngoài mọi khung không dồn sang khung nào")
    void overnightShift() {
        var r = TimeBandSplitter.split(BANDS, iv(22, 30), List.of(), 480, 0);
        assertThat(r.get("DEM").regular()).isEqualTo(420);
        assertThat(r.get("NGAY").regular()).isZero();
    }

    @Test
    @DisplayName("Ca 05:00–13:00: 2 giờ 05–07 ngoài mọi khung không cộng vào khung ngày, khung ngày chỉ nhận 07–13 = 360 phút")
    void hoursOutsideBandsStayOutside() {
        var bands = List.of(new Band("DEM", 0, m(5)), new Band("NGAY", m(7), m(17)), new Band("CHIEU", m(17), m(24)));
        var r = TimeBandSplitter.split(bands, iv(5, 13), List.of(), 480, 0);
        assertThat(r.get("NGAY").regular()).isEqualTo(360);
        assertThat(r.get("DEM").regular()).isZero();
        assertThat(r.get("CHIEU").regular()).isZero();
    }

    @Test
    @DisplayName("Giờ ngoài khung + tổng đã làm tròn: phần khung nhận tỉ lệ theo toàn bộ khoảng giờ")
    void outsideBandsWithRoundedTotal() {
        var bands = List.of(new Band("NGAY", m(7), m(17)));
        var r = TimeBandSplitter.split(bands, iv(5, 17), List.of(), 690, 0);   // 12 giờ, làm tròn xuống 11h30; 10/12 trong khung
        assertThat(r.get("NGAY").regular()).isEqualTo(575);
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

    // ── Ô giờ (V95): mỗi ô 1 giờ trên trục phút tuyệt đối, không lặp theo ngày ─────────────────────

    private static List<Band> slots(int fromH, int toH) {
        var l = new java.util.ArrayList<Band>();
        for (int h = fromH; h < toH; h++) l.add(new Band(Integer.toString(h), m(h), m(h + 1)));
        return l;
    }

    @Test
    @DisplayName("Ô giờ: ca đêm 22:00–06:00 không đếm trùng ô 0–6 với ô 24–30; tổng ô = tổng phút")
    void hourSlotsOvernightNoDoubleCount() {
        var r = TimeBandSplitter.split(slots(22, 30), iv(22, 30), List.of(), 480, 0, false);
        assertThat(r.values().stream().mapToInt(TimeBandSplitter.Minutes::regular).sum()).isEqualTo(480);
        assertThat(r.get("22").regular()).isEqualTo(60);
        assertThat(r.get("29").regular()).isEqualTo(60);
    }

    @Test
    @DisplayName("Ô giờ: làm 07:30–10:00 → ô 7 có 30', ô 8 và 9 có 60'")
    void hourSlotsPartialHour() {
        var r = TimeBandSplitter.split(slots(7, 10), List.of(new int[]{m(7) + 30, m(10)}), List.of(), 150, 0, false);
        assertThat(r.get("7").regular()).isEqualTo(30);
        assertThat(r.get("8").regular()).isEqualTo(60);
        assertThat(r.get("9").regular()).isEqualTo(60);
    }

    @Test
    @DisplayName("Ô giờ: tổng đã làm tròn xuống (7h25 thay vì 7h30) vẫn cộng đúng bằng tổng, không mất phút")
    void hourSlotsRoundedTotalPreserved() {
        var r = TimeBandSplitter.split(slots(8, 17), iv(8, 16), List.of(), 475, 0, false);
        assertThat(r.values().stream().mapToInt(TimeBandSplitter.Minutes::regular).sum()).isEqualTo(475);
    }

    @Test
    @DisplayName("Ô giờ: OT ngoài ca 17:00–19:00 vào ô 17, 18; giờ thường 08–17 vào ô 8–16")
    void hourSlotsOtOutsideShift() {
        var r = TimeBandSplitter.split(slots(8, 19), iv(8, 17), iv(17, 19), 540, 120, false);
        assertThat(r.get("17").ot()).isEqualTo(60);
        assertThat(r.get("18").ot()).isEqualTo(60);
        assertThat(r.get("12").regular()).isEqualTo(60);
        assertThat(r.get("17").regular()).isZero();
    }
}
