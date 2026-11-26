package com.bosskin.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Phép tính thuần của Kho (không cần Docker / Spring). */
class StockMathTest {

    private static BigDecimal d(String s) { return new BigDecimal(s); }

    private static StockMath.State st(String q, String a, boolean known) { return new StockMath.State(d(q), d(a), known); }

    @Test
    @DisplayName("Nhập vào tồn dương: bình quân gia quyền di động, làm tròn 4 số lẻ")
    void receiveWeightedAverage() {
        var s = StockMath.receive(st("10", "100", true), d("5"), d("130"));
        assertThat(s.quantity()).isEqualByComparingTo("15");
        assertThat(s.avgCost()).isEqualByComparingTo("110.0000");           // (10·100 + 5·130) / 15
        assertThat(s.known()).isTrue();
        // lẻ: (3·10 + 4·20)/7 = 15.714285… → 15.7143
        assertThat(StockMath.receive(st("3", "10", true), d("4"), d("20")).avgCost()).isEqualByComparingTo("15.7143");
    }

    @Test
    @DisplayName("Nhập khi tồn = 0 hoặc đang âm: giá vốn = giá nhập mới, không bình quân với số âm")
    void receiveWhenStockNotPositive() {
        var zero = StockMath.receive(StockMath.State.empty(), d("8"), d("50"));
        assertThat(zero.quantity()).isEqualByComparingTo("8");
        assertThat(zero.avgCost()).isEqualByComparingTo("50");
        var neg = StockMath.receive(st("-3", "70", true), d("10"), d("90"));
        assertThat(neg.quantity()).isEqualByComparingTo("7");               // phần âm được bù
        assertThat(neg.avgCost()).isEqualByComparingTo("90");
        var back = StockMath.receive(st("-3", "70", true), d("3"), d("90"));
        assertThat(back.quantity()).isEqualByComparingTo("0");              // nhập vừa đủ bù về 0
        assertThat(back.avgCost()).isEqualByComparingTo("90");
    }

    @Test
    @DisplayName("Xuất lấy giá bình quân hiện tại, cho phép tồn âm; hàng chưa từng nhập lấy giá nhập mặc định hoặc 0")
    void issueAllowsNegativeAndFallbackCost() {
        var s = st("4", "100", true);
        assertThat(StockMath.issueCost(s, d("999"))).isEqualByComparingTo("100");
        var after = StockMath.issue(s, d("10"));
        assertThat(after.quantity()).isEqualByComparingTo("-6");
        assertThat(after.avgCost()).isEqualByComparingTo("100");            // giá vốn không đổi khi xuất
        assertThat(after.known()).isTrue();

        var fresh = StockMath.State.empty();
        assertThat(StockMath.issueCost(fresh, d("12.5"))).isEqualByComparingTo("12.5");
        assertThat(StockMath.issueCost(fresh, null)).isEqualByComparingTo("0");
        assertThat(StockMath.issue(fresh, d("2")).known()).isFalse();       // vẫn "chưa có giá vốn"
    }

    @Test
    @DisplayName("Chuyển kho: xuất kho đi theo giá kho đi, nhập kho đến cùng giá đó rồi bình quân với tồn kho đến")
    void transferKeepsCost() {
        var from = st("20", "100", true);
        var to = st("10", "160", true);
        BigDecimal cost = StockMath.issueCost(from, null);
        var fromAfter = StockMath.issue(from, d("5"));
        var toAfter = StockMath.receive(to, d("5"), cost);
        assertThat(fromAfter.quantity()).isEqualByComparingTo("15");
        assertThat(fromAfter.avgCost()).isEqualByComparingTo("100");
        assertThat(toAfter.quantity()).isEqualByComparingTo("15");
        assertThat(toAfter.avgCost()).isEqualByComparingTo("140.0000");      // (10·160 + 5·100) / 15 = 140
    }

    @Test
    @DisplayName("Tách định mức BOM: số lượng sản phẩm × định mức, làm tròn 3 số lẻ")
    void explodeBom() {
        var parts = StockMath.explodeBom(d("10"), List.of(
            new StockMath.BomEntry(1L, d("1.5")), new StockMath.BomEntry(2L, d("16")), new StockMath.BomEntry(3L, d("0.4"))));
        assertThat(parts.get(0).quantity()).isEqualByComparingTo("15");
        assertThat(parts.get(1).quantity()).isEqualByComparingTo("160");
        assertThat(parts.get(2).quantity()).isEqualByComparingTo("4");
        assertThat(StockMath.explodeBom(d("2.5"), List.of(new StockMath.BomEntry(9L, d("0.333")))).get(0).quantity())
            .isEqualByComparingTo("0.833");                                   // 0.8325 → 0.833
    }

    @Test
    @DisplayName("Xuất sản phẩm có tồn riêng: lấy tối đa tồn riêng, phần thiếu trừ theo định mức; tồn âm / chưa có coi như 0")
    void splitOwnStock() {
        assertSplit("3", "5", "3", "2");
        assertSplit("0", "5", "0", "5");
        assertSplit("-2", "5", "0", "5");
        assertSplit("7", "5", "5", "0");
        assertSplit("2.5", "5", "2.5", "2.5");
        var none = StockMath.splitOwnStock(null, d("4"));
        assertThat(none.own()).isEqualByComparingTo("0");
        assertThat(none.bom()).isEqualByComparingTo("4");
    }

    private static void assertSplit(String stock, String qty, String own, String bom) {
        var sp = StockMath.splitOwnStock(d(stock), d(qty));
        assertThat(sp.own()).isEqualByComparingTo(own);
        assertThat(sp.bom()).isEqualByComparingTo(bom);
        assertThat(sp.own().add(sp.bom())).isEqualByComparingTo(qty);
    }

    @Test
    @DisplayName("Mức dùng thực tế: dùng = C1 + nhập thêm − C2; chưa ghi nhận = dùng − xuất")
    void usage() {
        var u = StockMath.usage(d("178"), d("50"), d("210"), d("15"), d("30"));
        assertThat(u.actualUsage()).isEqualByComparingTo("18");
        assertThat(u.unrecorded()).isEqualByComparingTo("3");
        assertThat(u.warning()).isNull();                                     // 3/18 = 16,7% ≤ 30%
    }

    @Test
    @DisplayName("Cảnh báo mức dùng: tồn đếm tăng không có nhập → NEGATIVE_USAGE; chưa ghi nhận vượt ngưỡng → UNRECORDED_HIGH")
    void usageWarnings() {
        var neg = StockMath.usage(d("20"), d("0"), d("23"), d("0"), d("10"));
        assertThat(neg.actualUsage()).isEqualByComparingTo("-3");
        assertThat(neg.warning()).isEqualTo(StockMath.UsageWarning.NEGATIVE_USAGE);

        var high = StockMath.usage(d("3500"), d("0"), d("3200"), d("160"), d("10"));
        assertThat(high.actualUsage()).isEqualByComparingTo("300");
        assertThat(high.unrecorded()).isEqualByComparingTo("140");
        assertThat(high.warning()).isEqualTo(StockMath.UsageWarning.UNRECORDED_HIGH);

        var fine = StockMath.usage(d("100"), d("0"), d("50"), d("48"), d("10"));  // chưa ghi nhận 2 / 50 = 4%
        assertThat(fine.warning()).isNull();
    }

    @Test
    @DisplayName("Chia kỳ báo cáo: ngày / tuần / tháng / quý / năm, kỳ đầu cuối bị cắt theo khoảng chọn, nối tiếp không hở")
    void periods() {
        var from = LocalDate.of(2026, 11, 18);   // thứ tư
        var to = LocalDate.of(2026, 12, 8);
        assertThat(StockMath.periods(from, from.plusDays(2), StockMath.Group.DAY)).hasSize(3);
        var weeks = StockMath.periods(from, to, StockMath.Group.WEEK);
        assertThat(weeks.get(0)).isEqualTo(new StockMath.Period(from, LocalDate.of(2026, 11, 22)));   // đến chủ nhật
        assertThat(weeks.get(1).from()).isEqualTo(LocalDate.of(2026, 11, 23));
        assertThat(weeks.get(weeks.size() - 1).to()).isEqualTo(to);
        assertThat(StockMath.periods(from, to, StockMath.Group.MONTH)).containsExactly(
            new StockMath.Period(from, LocalDate.of(2026, 11, 30)), new StockMath.Period(LocalDate.of(2026, 12, 1), to));
        assertThat(StockMath.periods(LocalDate.of(2026, 2, 10), LocalDate.of(2026, 8, 20), StockMath.Group.QUARTER)).containsExactly(
            new StockMath.Period(LocalDate.of(2026, 2, 10), LocalDate.of(2026, 3, 31)),
            new StockMath.Period(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30)),
            new StockMath.Period(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 8, 20)));
        assertThat(StockMath.periods(LocalDate.of(2025, 11, 1), LocalDate.of(2026, 2, 1), StockMath.Group.YEAR)).containsExactly(
            new StockMath.Period(LocalDate.of(2025, 11, 1), LocalDate.of(2025, 12, 31)),
            new StockMath.Period(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1)));
    }
}
