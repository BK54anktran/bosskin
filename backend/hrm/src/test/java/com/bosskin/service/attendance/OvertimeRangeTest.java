package com.bosskin.service.attendance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import com.bosskin.service.attendance.AttendanceCalculationService;

/** V49: đơn OT theo khoảng giờ — tách phần trong ca / ngoài ca trên giờ có mặt. */
class OvertimeRangeTest {

    private static int m(int h) { return h * 60; }

    private static List<int[]> iv(int fromH, int toH) { return List.of(new int[]{m(fromH), m(toH)}); }

    private static int total(List<int[]> l) { return AttendanceCalculationService.sumMinutes(l); }

    @Test
    @DisplayName("Ca 07–17, có mặt tới 19: OT 16–19 = 1 giờ trong ca (16–17) + 2 giờ ngoài ca (17–19)")
    void inAndOutsideShift() {
        var p = AttendanceCalculationService.rangeOvertime(iv(7, 17), iv(17, 19), List.of(new int[]{m(16), m(19)}));
        assertThat(total(p.inShift())).isEqualTo(60);
        assertThat(total(p.outside())).isEqualTo(120);
    }

    @Test
    @DisplayName("OT chỉ tính phần có mặt: xin OT 17–21 nhưng chỉ ở lại tới 19 → 2 giờ")
    void cappedByPresence() {
        var p = AttendanceCalculationService.rangeOvertime(iv(7, 17), iv(17, 19), List.of(new int[]{m(17), m(21)}));
        assertThat(total(p.inShift())).isZero();
        assertThat(total(p.outside())).isEqualTo(120);
    }

    @Test
    @DisplayName("Ca đêm 22:00–06:00, ở lại tới 07:00: OT 05:00→07:00 đặt sang hôm sau = 1 giờ trong ca + 1 giờ ngoài ca")
    void overnightShiftNextDay() {
        var regular = List.of(new int[]{m(22), m(24 + 6)});
        var outside = List.of(new int[]{m(24 + 6), m(24 + 7)});
        var p = AttendanceCalculationService.rangeOvertime(regular, outside, List.of(new int[]{m(5), m(7)}));
        assertThat(total(p.inShift())).isEqualTo(60);
        assertThat(total(p.outside())).isEqualTo(60);
    }

    @Test
    @DisplayName("Khoảng OT qua nửa đêm 22:00→01:00 (đã cộng 1440) nằm đúng trong giờ có mặt")
    void rangeCrossingMidnight() {
        var p = AttendanceCalculationService.rangeOvertime(iv(14, 22), iv(22, 25), List.of(new int[]{m(22), m(25)}));
        assertThat(total(p.inShift())).isZero();
        assertThat(total(p.outside())).isEqualTo(180);
    }

    @Test
    @DisplayName("Hai đơn chồng giờ không cộng đôi: 16–18 và 17–19 = tổng 3 giờ")
    void overlappingRequestsNotDoubleCounted() {
        var p = AttendanceCalculationService.rangeOvertime(iv(7, 17), iv(17, 19),
            List.of(new int[]{m(16), m(18)}, new int[]{m(17), m(19)}));
        assertThat(total(p.inShift()) + total(p.outside())).isEqualTo(180);
    }
}
