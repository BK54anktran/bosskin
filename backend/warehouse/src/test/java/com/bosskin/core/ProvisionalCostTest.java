package com.bosskin.core;

import com.bosskin.core.ProvisionalCost.Layer;
import com.bosskin.core.ProvisionalCost.Settlement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProvisionalCostTest {

    private static BigDecimal d(String s) { return new BigDecimal(s); }

    private static Layer layer(long id, long doc, String rem, String cost) {
        return new Layer(id, id * 10, doc, -1, d(rem), d(cost));
    }

    @Test
    @DisplayName("Phần vượt tồn: tồn đủ → 0; tồn thiếu → phần thiếu; tồn âm / 0 → cả lượng xuất")
    void beyondStock() {
        assertThat(ProvisionalCost.beyondStock(d("10"), d("4"))).isEqualByComparingTo("0");
        assertThat(ProvisionalCost.beyondStock(d("3"), d("5"))).isEqualByComparingTo("2");
        assertThat(ProvisionalCost.beyondStock(d("0"), d("5"))).isEqualByComparingTo("5");
        assertThat(ProvisionalCost.beyondStock(d("-2"), d("5"))).isEqualByComparingTo("5");
    }

    @Test
    @DisplayName("Nhập bù một phần: điều chỉnh = (giá thật − giá tạm) × số lượng, lớp còn lại giảm")
    void partialSettle() {
        List<Layer> ls = new ArrayList<>(List.of(layer(1, 100, "10", "50")));
        List<Settlement> s = ProvisionalCost.consume(ls, d("4"), null, null, d("70"));
        assertThat(s).hasSize(1);
        assertThat(s.get(0).delta()).isEqualByComparingTo("80.00");   // (70−50)×4
        assertThat(ls.get(0).remaining).isEqualByComparingTo("6");
    }

    @Test
    @DisplayName("Nhiều lớp: dùng lớp cũ trước, giá tạm khác nhau cho điều chỉnh riêng; nhập dư không sinh gì thêm")
    void fifoAcrossLayers() {
        List<Layer> ls = new ArrayList<>(List.of(layer(1, 100, "3", "50"), layer(2, 101, "5", "60")));
        List<Settlement> s = ProvisionalCost.consume(ls, d("10"), null, null, d("55"));
        assertThat(s).hasSize(2);
        assertThat(s.get(0).delta()).isEqualByComparingTo("15.00");    // (55−50)×3
        assertThat(s.get(1).delta()).isEqualByComparingTo("-25.00");   // (55−60)×5
        assertThat(ls).allSatisfy(l -> assertThat(l.remaining).isEqualByComparingTo("0"));
    }

    @Test
    @DisplayName("Giá thật bằng giá tạm → không sinh điều chỉnh nhưng lớp vẫn được dùng")
    void sameCostNoAdjustment() {
        List<Layer> ls = new ArrayList<>(List.of(layer(1, 100, "5", "50")));
        assertThat(ProvisionalCost.consume(ls, d("5"), null, null, d("50"))).isEmpty();
        assertThat(ls.get(0).remaining).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Nhập không có giá thật (null): dùng lớp, không điều chỉnh")
    void noActualCost() {
        List<Layer> ls = new ArrayList<>(List.of(layer(1, 100, "5", "50")));
        assertThat(ProvisionalCost.consume(ls, d("2"), null, null, null)).isEmpty();
        assertThat(ls.get(0).remaining).isEqualByComparingTo("3");
    }

    @Test
    @DisplayName("Nhập đảo của phiếu xuất: dùng lớp của chính phiếu đó trước, không điều chỉnh; phần còn lại dùng lớp khác không điều chỉnh")
    void reversalPrefersOwnDocument() {
        List<Layer> ls = new ArrayList<>(List.of(layer(1, 100, "4", "50"), layer(2, 101, "6", "60")));
        assertThat(ProvisionalCost.consume(ls, d("8"), 101L, null, null)).isEmpty();
        assertThat(ls.get(1).remaining).isEqualByComparingTo("0");   // lớp của phiếu 101 hết trước (6)
        assertThat(ls.get(0).remaining).isEqualByComparingTo("2");   // phần dư 2 lấy từ lớp phiếu 100
    }

    @Test
    @DisplayName("Giữ bất biến: tổng lớp còn không vượt max(0, −tồn); bớt từ lớp mới nhất")
    void clampKeepsInvariant() {
        List<Layer> ls = new ArrayList<>(List.of(layer(1, 100, "3", "50"), layer(2, 101, "5", "60")));
        ProvisionalCost.clamp(ls, d("-4"));
        assertThat(ls.get(0).remaining).isEqualByComparingTo("3");
        assertThat(ls.get(1).remaining).isEqualByComparingTo("1");
        ProvisionalCost.clamp(ls, d("2"));
        assertThat(ls).allSatisfy(l -> assertThat(l.remaining).isEqualByComparingTo("0"));
    }

    @Test
    @DisplayName("Chuỗi đối chiếu: xuất 5 khi tồn 2 (giá 50) → tạm 3; nhập 10 giá 70 → điều chỉnh 3×20, tồn còn 7 giá 70")
    void endToEnd() {
        StockMath.State s = new StockMath.State(d("2.000"), d("50.0000"), true);
        BigDecimal pq = ProvisionalCost.beyondStock(s.quantity(), d("5"));
        assertThat(pq).isEqualByComparingTo("3");
        List<Layer> ls = new ArrayList<>(List.of(new Layer(null, null, 1L, 0, pq, StockMath.issueCost(s, null))));
        s = StockMath.issue(s, d("5"));
        assertThat(s.quantity()).isEqualByComparingTo("-3");
        List<Settlement> st = ProvisionalCost.consume(ls, d("10"), null, null, d("70"));
        s = StockMath.receive(s, d("10"), d("70"));
        assertThat(st).hasSize(1);
        assertThat(st.get(0).delta()).isEqualByComparingTo("60.00");
        assertThat(s.quantity()).isEqualByComparingTo("7");
        assertThat(s.avgCost()).isEqualByComparingTo("70");
        ProvisionalCost.clamp(ls, s.quantity());
        assertThat(ls.get(0).remaining).isEqualByComparingTo("0");
    }
}
