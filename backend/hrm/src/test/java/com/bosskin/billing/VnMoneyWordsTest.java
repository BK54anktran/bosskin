package com.bosskin.billing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Đọc số tiền thành chữ: các ca "lẻ", "mốt", "tư", "lăm", "không trăm" và hàng tỷ. */
class VnMoneyWordsTest {

    @Test
    void basics() {
        assertThat(VnMoneyWords.of(0)).isEqualTo("Không đồng");
        assertThat(VnMoneyWords.of(1)).isEqualTo("Một đồng");
        assertThat(VnMoneyWords.of(5)).isEqualTo("Năm đồng");
        assertThat(VnMoneyWords.of(10)).isEqualTo("Mười đồng");
        assertThat(VnMoneyWords.of(11)).isEqualTo("Mười một đồng");
        assertThat(VnMoneyWords.of(15)).isEqualTo("Mười lăm đồng");
    }

    @Test
    void tensAndUnits() {
        assertThat(VnMoneyWords.of(21)).isEqualTo("Hai mươi mốt đồng");
        assertThat(VnMoneyWords.of(24)).isEqualTo("Hai mươi tư đồng");
        assertThat(VnMoneyWords.of(14)).isEqualTo("Mười bốn đồng");
        assertThat(VnMoneyWords.of(25)).isEqualTo("Hai mươi lăm đồng");
        assertThat(VnMoneyWords.of(105)).isEqualTo("Một trăm lẻ năm đồng");
        assertThat(VnMoneyWords.of(110)).isEqualTo("Một trăm mười đồng");
        assertThat(VnMoneyWords.of(100)).isEqualTo("Một trăm đồng");
    }

    @Test
    void thousandsMillionsBillions() {
        assertThat(VnMoneyWords.of(253_000)).isEqualTo("Hai trăm năm mươi ba nghìn đồng");
        assertThat(VnMoneyWords.of(230_000)).isEqualTo("Hai trăm ba mươi nghìn đồng");
        assertThat(VnMoneyWords.of(1_500)).isEqualTo("Một nghìn năm trăm đồng");
        assertThat(VnMoneyWords.of(1_000_005)).isEqualTo("Một triệu không trăm lẻ năm đồng");
        assertThat(VnMoneyWords.of(1_010_000)).isEqualTo("Một triệu không trăm mười nghìn đồng");
        assertThat(VnMoneyWords.of(2_000_000_000L)).isEqualTo("Hai tỷ đồng");
        assertThat(VnMoneyWords.of(1_234_567_891L)).isEqualTo("Một tỷ hai trăm ba mươi tư triệu năm trăm sáu mươi bảy nghìn tám trăm chín mươi mốt đồng");
        assertThat(VnMoneyWords.of(1_000_000_001L)).isEqualTo("Một tỷ không trăm lẻ một đồng");
    }

    @Test
    void outOfRange() {
        assertThatThrownBy(() -> VnMoneyWords.of(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VnMoneyWords.of(VnMoneyWords.MAX + 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
