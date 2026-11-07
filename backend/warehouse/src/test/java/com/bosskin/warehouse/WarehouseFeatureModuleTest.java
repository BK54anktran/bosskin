package com.bosskin.warehouse;

import com.bosskin.core.CompanyFeatures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Module Kho tự đăng ký qua ServiceLoader, mặc định TẮT (không cần DB). */
class WarehouseFeatureModuleTest {

    @Test
    @DisplayName("WAREHOUSE có trong danh sách module, mặc định tắt; công ty chưa chọn gì không bật Kho")
    void registeredAndOffByDefault() {
        CompanyFeatures.ModuleInfo wh = CompanyFeatures.modules().stream()
            .filter(m -> m.id().equals("WAREHOUSE")).findFirst().orElseThrow();
        assertThat(wh.defaultEnabled()).isFalse();
        assertThat(CompanyFeatures.enabledModuleIds(null)).doesNotContain("WAREHOUSE");
        assertThat(CompanyFeatures.enabledModuleIds("WAREHOUSE")).containsExactly("WAREHOUSE");
    }
}
