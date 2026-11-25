package com.bosskin.i18n;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Chuỗi riêng của module Kho (messages-warehouse_*) phải nạp được ở backend Kho chạy riêng — không thì phiếu in và thông báo hiện ra khoá thô. */
class WarehouseMessagesTest {

    @Test
    @DisplayName("Khoá của Kho có bản dịch vi và en, không trả lại chính khoá")
    void moduleBundleIsLoaded() {
        for (String key : new String[]{"warehouse.print.no", "warehouse.push.low.title", "warehouse.module.label"}) {
            assertThat(AppText.msgIn(AppText.localeOf("vi"), key)).as("vi " + key).isNotEqualTo(key);
            assertThat(AppText.msgIn(AppText.localeOf("en"), key)).as("en " + key).isNotEqualTo(key);
        }
        assertThat(AppText.msgIn(AppText.localeOf("vi"), "warehouse.push.low.one", "Gỗ", "G1", "K1", "7", "cái", "10")).contains("Gỗ").contains("7");
    }
}
