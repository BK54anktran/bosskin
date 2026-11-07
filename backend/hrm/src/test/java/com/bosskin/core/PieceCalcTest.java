package com.bosskin.core;

import com.bosskin.core.PieceCalc.DayKind;
import com.bosskin.core.PieceCalc.Line;
import com.bosskin.core.PieceCalc.PricePoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/** Tính lương sản phẩm thuần: đơn giá theo ngày hiệu lực, hệ số bậc, loại ngày, biến (docs/thiet-ke/luong-san-pham.md). */
class PieceCalcTest {

    private static BigDecimal d(String s) { return new BigDecimal(s); }
    private static LocalDate day(String s) { return LocalDate.parse(s); }

    private static final Map<String, List<PricePoint>> PRICES = Map.of(
        "GHE_A", List.of(new PricePoint(day("2026-09-01"), d("25000")), new PricePoint(day("2026-11-01"), d("27000"))),
        "GHE_B", List.of(new PricePoint(day("2026-09-01"), d("40000"))));
    private static final List<String> CODES = List.of("GHE_A", "GHE_B", "BAN");

    @Test
    @DisplayName("Ví dụ chủ dự án: 120 ghế A × 25.000 + 40 ghế B × 40.000 = 4.600.000")
    void example() {
        PieceCalc.Result r = PieceCalc.compute(List.of(
            new Line(day("2026-10-05"), "GHE_A", 120), new Line(day("2026-10-06"), "GHE_B", 40)),
            PRICES, CODES, BigDecimal.ONE, null);
        assertThat(r.vars().get("PIECE_PAY")).isEqualByComparingTo("4600000");
        assertThat(r.vars().get("PIECE_GHE_A_QTY")).isEqualByComparingTo("120");
        assertThat(r.vars().get("PIECE_GHE_A_PAY")).isEqualByComparingTo("3000000");
        assertThat(r.vars().get("PIECE_GHE_B_PAY")).isEqualByComparingTo("1600000");
        assertThat(r.missingPrices()).isEmpty();
    }

    @Test
    @DisplayName("Đổi giá giữa kỳ: ngày trước dùng giá cũ, ngày sau dùng giá mới, ngày đúng mốc dùng giá mới")
    void priceChangesMidPeriod() {
        PieceCalc.Result r = PieceCalc.compute(List.of(
            new Line(day("2026-10-31"), "GHE_A", 10), new Line(day("2026-11-01"), "GHE_A", 10), new Line(day("2026-11-05"), "GHE_A", 10)),
            PRICES, CODES, BigDecimal.ONE, null);
        assertThat(r.vars().get("PIECE_PAY")).isEqualByComparingTo("790000");   // 10×25.000 + 20×27.000
    }

    @Test
    @DisplayName("Hệ số bậc lương nhân vào đơn giá; hệ số null / ≤ 0 coi như 1")
    void coefficient() {
        List<Line> lines = List.of(new Line(day("2026-10-05"), "GHE_A", 100));
        assertThat(PieceCalc.compute(lines, PRICES, CODES, d("1.2"), null).vars().get("PIECE_PAY")).isEqualByComparingTo("3000000");
        assertThat(PieceCalc.compute(lines, PRICES, CODES, d("0.8"), null).vars().get("PIECE_PAY")).isEqualByComparingTo("2000000");
        assertThat(PieceCalc.compute(lines, PRICES, CODES, null, null).vars().get("PIECE_PAY")).isEqualByComparingTo("2500000");
        assertThat(PieceCalc.compute(lines, PRICES, CODES, BigDecimal.ZERO, null).vars().get("PIECE_COEF")).isEqualByComparingTo("1");
        assertThat(PieceCalc.compute(lines, PRICES, CODES, d("1.2"), null).vars().get("PIECE_COEF")).isEqualByComparingTo("1.2");
    }

    @Test
    @DisplayName("Tách phần làm ngày nghỉ hằng tuần / ngày lễ")
    void dayKinds() {
        PieceCalc.Result r = PieceCalc.compute(List.of(
            new Line(day("2026-10-05"), "GHE_A", 10), new Line(day("2026-10-10"), "GHE_A", 10), new Line(day("2026-09-02"), "GHE_A", 10)),
            PRICES, CODES, BigDecimal.ONE,
            dt -> dt.equals(day("2026-10-10")) ? DayKind.OFFDAY : dt.equals(day("2026-09-02")) ? DayKind.HOLIDAY : DayKind.NORMAL);
        assertThat(r.vars().get("PIECE_PAY")).isEqualByComparingTo("750000");
        assertThat(r.vars().get("PIECE_PAY_OFFDAY")).isEqualByComparingTo("250000");
        assertThat(r.vars().get("PIECE_PAY_HOLIDAY")).isEqualByComparingTo("250000");
    }

    @Test
    @DisplayName("Mọi biến luôn có mặt (= 0) kể cả sản phẩm không có sản lượng; không có dòng nào")
    void allVariablesPresent() {
        PieceCalc.Result r = PieceCalc.compute(List.of(), PRICES, CODES, BigDecimal.ONE, null);
        assertThat(r.vars().keySet()).containsExactlyInAnyOrderElementsOf(PieceCalc.variableNames(CODES));
        assertThat(r.vars().get("PIECE_BAN_PAY")).isEqualByComparingTo("0");
        assertThat(r.vars().get("PIECE_PAY")).isEqualByComparingTo("0");
        assertThat(r.products()).isEmpty();
    }

    @Test
    @DisplayName("Ngày làm trước mốc giá đầu tiên → báo thiếu giá, không tính vào tổng")
    void missingPrice() {
        PieceCalc.Result r = PieceCalc.compute(List.of(
            new Line(day("2026-08-31"), "GHE_A", 10), new Line(day("2026-10-01"), "BAN", 5), new Line(day("2026-10-02"), "GHE_B", 1)),
            PRICES, CODES, BigDecimal.ONE, null);
        assertThat(r.missingPrices()).containsExactly("GHE_A@2026-08-31", "BAN@2026-10-01");
        assertThat(r.vars().get("PIECE_PAY")).isEqualByComparingTo("40000");
    }

    @Test
    @DisplayName("Làm tròn 2 số lẻ ở tổng (đơn giá lẻ × hệ số lẻ)")
    void rounding() {
        Map<String, List<PricePoint>> p = Map.of("X", List.of(new PricePoint(day("2026-01-01"), d("333.33"))));
        PieceCalc.Result r = PieceCalc.compute(List.of(new Line(day("2026-10-05"), "X", 3)), p, List.of("X"), d("1.3333"), null);
        assertThat(r.vars().get("PIECE_PAY")).isEqualByComparingTo("1333.29");   // 333,33 × 3 × 1,3333 = 1333,2866…
    }

    @Test
    @DisplayName("Mã sản phẩm hợp lệ [A-Z][A-Z0-9_]{0,19}")
    void codePattern() {
        assertThat(PieceCalc.CODE.matcher("GHE_A1").matches()).isTrue();
        assertThat(PieceCalc.CODE.matcher("a").matches()).isFalse();
        assertThat(PieceCalc.CODE.matcher("1A").matches()).isFalse();
        assertThat(PieceCalc.CODE.matcher("A".repeat(21)).matches()).isFalse();
    }
}
