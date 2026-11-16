package com.bosskin.billing;

import com.bosskin.print.VnMoneyWords;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tính tiền phiếu: thành tiền dòng, thuế một lần trên tổng (làm tròn nửa lên), giới hạn đầu vào. */
class BillingMathTest {

    @Test
    void ownerExample_230k_plus_10pct_is_253k() {
        // 10 người: ghi chú 5k, chấm công 5k, tính lương 13k, 1 tháng
        long a = BillingMath.lineAmount(10, 5_000, 1), b = BillingMath.lineAmount(10, 5_000, 1), c = BillingMath.lineAmount(10, 13_000, 1);
        assertThat(List.of(a, b, c)).containsExactly(50_000L, 50_000L, 130_000L);
        var t = BillingMath.totals(List.of(a, b, c), 10);
        assertThat(t.subtotal()).isEqualTo(230_000);
        assertThat(t.tax()).isEqualTo(23_000);
        assertThat(t.total()).isEqualTo(253_000);
    }

    @Test
    void taxRoundsHalfUpOnce() {
        assertThat(BillingMath.tax(1_005, 5)).isEqualTo(50);      // 50,25 → 50
        assertThat(BillingMath.tax(1_010, 5)).isEqualTo(51);      // 50,5 → 51 (nửa lên)
        assertThat(BillingMath.tax(0, 10)).isZero();
        assertThat(BillingMath.tax(100_000, 0)).isZero();
        // tính một lần trên tổng: ba dòng 333 đ, thuế 8% trên 999 = 79,92 → 80 (cộng thuế từng dòng sẽ ra 3 × 27 = 81)
        assertThat(BillingMath.totals(List.of(333L, 333L, 333L), 8).tax()).isEqualTo(80);
    }

    @Test
    void rejectsBadInput() {
        assertThatThrownBy(() -> BillingMath.tax(1000, 7)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("tax_invalid");
        assertThatThrownBy(() -> BillingMath.lineAmount(0, 1000, 1)).hasMessageContaining("line_invalid");
        assertThatThrownBy(() -> BillingMath.lineAmount(1, -1, 1)).hasMessageContaining("line_invalid");
        assertThatThrownBy(() -> BillingMath.lineAmount(1, 1000, 0)).hasMessageContaining("line_invalid");
        assertThatThrownBy(() -> BillingMath.lineAmount(BillingMath.MAX_SEATS + 1, 1000, 1)).hasMessageContaining("line_invalid");
        assertThatThrownBy(() -> BillingMath.lineAmount(1, BillingMath.MAX_UNIT_PRICE + 1, 1)).hasMessageContaining("line_invalid");
    }

    @Test
    void totalMustBeReadableInWords() {
        long big = BillingMath.lineAmount(BillingMath.MAX_SEATS, BillingMath.MAX_UNIT_PRICE, BillingMath.MAX_MONTHS);   // 1,2e18
        assertThatThrownBy(() -> BillingMath.totals(List.of(big), 0)).hasMessageContaining("line_invalid");
        assertThat(BillingMath.totals(List.of(VnMoneyWords.MAX), 0).total()).isEqualTo(VnMoneyWords.MAX);
    }
}
