package com.bosskin.service.attendance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.bosskin.service.attendance.HourSlotBands;

import static org.assertj.core.api.Assertions.assertThat;

/** Ô giờ thuộc khung giờ của bậc lương (V96). */
class HourSlotBandsTest {

    @Test
    @DisplayName("Khung 7–17: ô 7..16 thuộc khung, ô 6 và 17 không; ô hôm sau (31) cũng là 7h")
    void dayBand() {
        assertThat(HourSlotBands.covers(7, 17, 7)).isTrue();
        assertThat(HourSlotBands.covers(7, 17, 16)).isTrue();
        assertThat(HourSlotBands.covers(7, 17, 6)).isFalse();
        assertThat(HourSlotBands.covers(7, 17, 17)).isFalse();
        assertThat(HourSlotBands.covers(7, 17, 31)).isTrue();
    }

    @Test
    @DisplayName("Khung đêm 22–29 qua nửa đêm: ô 22, 23, 24 (0h hôm sau), 28 thuộc; ô 29 (5h) và 21 không; ô 2 buổi sáng cùng ngày công cũng thuộc")
    void overnightBand() {
        assertThat(HourSlotBands.covers(22, 29, 22)).isTrue();
        assertThat(HourSlotBands.covers(22, 29, 24)).isTrue();
        assertThat(HourSlotBands.covers(22, 29, 28)).isTrue();
        assertThat(HourSlotBands.covers(22, 29, 29)).isFalse();
        assertThat(HourSlotBands.covers(22, 29, 21)).isFalse();
        assertThat(HourSlotBands.covers(22, 29, 2)).isTrue();
    }

    @Test
    @DisplayName("Khung 0–5 và 22–24 không chồng nhau; 0–5 chồng với 22–29 (qua nửa đêm)")
    void overlap() {
        assertThat(HourSlotBands.overlaps(0, 5, 22, 24)).isFalse();
        assertThat(HourSlotBands.overlaps(7, 17, 17, 24)).isFalse();
        assertThat(HourSlotBands.overlaps(0, 5, 22, 29)).isTrue();
        assertThat(HourSlotBands.overlaps(7, 17, 16, 20)).isTrue();
    }

    @Test
    @DisplayName("bandOf: ô giờ → mã khung của bậc; ô ngoài khung / ô x / khoá hỏng → null (tính theo giá cơ bản)")
    void bandOfSlot() {
        var defs = java.util.List.of(new HourSlotBands.Def("NGAY", 7, 17), new HourSlotBands.Def("DEM", 22, 29));
        assertThat(HourSlotBands.bandOf(defs, "9")).isEqualTo("NGAY");
        assertThat(HourSlotBands.bandOf(defs, "17")).isNull();      // 17–22 không có trong bậc → giá cơ bản
        assertThat(HourSlotBands.bandOf(defs, "5")).isNull();       // 5–7h không có trong bậc
        assertThat(HourSlotBands.bandOf(defs, "24")).isEqualTo("DEM");
        assertThat(HourSlotBands.bandOf(defs, "x")).isNull();
        assertThat(HourSlotBands.bandOf(defs, "abc")).isNull();
        assertThat(HourSlotBands.bandOf(java.util.List.of(), "9")).isNull();
    }
}
