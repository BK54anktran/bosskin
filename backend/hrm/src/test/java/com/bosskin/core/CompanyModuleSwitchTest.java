package com.bosskin.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** V74: công tắc cấp module (không cần DB; dùng hai module giả để thử trường hợp có nhiều module). */
class CompanyModuleSwitchTest {

    private static final List<CompanyFeatures.ModuleInfo> MODULES = List.of(
        new CompanyFeatures.ModuleInfo("HRM", true, List.of("A1", "A2")),
        new CompanyFeatures.ModuleInfo("SALES", false, List.of("S1", "S2")),
        new CompanyFeatures.ModuleInfo("WAREHOUSE", false, List.of("W1")));

    @Test
    @DisplayName("Chưa chọn gì (NULL / rỗng) = chỉ module bật mặc định (HRM)")
    void defaultIsOnlyHrm() {
        assertThat(CompanyFeatures.enabledModuleIds(null, MODULES)).containsExactly("HRM");
        assertThat(CompanyFeatures.enabledModuleIds("  ", MODULES)).containsExactly("HRM");
    }

    @Test
    @DisplayName("Danh sách lưu: đọc đúng, bỏ mã lạ")
    void parseStored() {
        assertThat(CompanyFeatures.enabledModuleIds("HRM,SALES", MODULES)).containsExactlyInAnyOrder("HRM", "SALES");
        assertThat(CompanyFeatures.enabledModuleIds("SALES,KHONGCO", MODULES)).containsExactly("SALES");
    }

    @Test
    @DisplayName("Tính năng của module đang tắt coi như tắt hết")
    void featuresOfDisabledModules() {
        assertThat(CompanyFeatures.featuresOfDisabledModules(Set.of("HRM"), MODULES)).containsExactlyInAnyOrder("S1", "S2", "W1");
        assertThat(CompanyFeatures.featuresOfDisabledModules(Set.of("HRM", "SALES", "WAREHOUSE"), MODULES)).isEmpty();
        assertThat(CompanyFeatures.featuresOfDisabledModules(Set.of(), MODULES)).hasSize(5);
    }

    @Test
    @DisplayName("Lưu: theo thứ tự module, chuẩn hoá chữ hoa, mã lạ → 400 module_invalid")
    void format() {
        assertThat(CompanyFeatures.formatModules(List.of("sales", "hrm"), MODULES)).isEqualTo("HRM,SALES");
        assertThat(CompanyFeatures.formatModules(List.of(), MODULES)).isEqualTo("-");
        assertThat(CompanyFeatures.enabledModuleIds("-", MODULES)).isEmpty();
        assertThatThrownBy(() -> CompanyFeatures.formatModules(List.of("HRM", "KHO"), MODULES))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("error.company.module_invalid|KHO");
    }

    @Test
    @DisplayName("Module thật: chỉ HRM, mặc định bật, có đủ 44 tính năng")
    void realModules() {
        assertThat(CompanyFeatures.modules()).extracting(CompanyFeatures.ModuleInfo::id).contains("HRM");
        CompanyFeatures.ModuleInfo hrm = CompanyFeatures.modules().stream().filter(m -> m.id().equals("HRM")).findFirst().orElseThrow();
        assertThat(hrm.defaultEnabled()).isTrue();
        assertThat(hrm.features()).hasSize(47);
        assertThat(CompanyFeatures.enabledModuleIds(null)).contains("HRM");
    }
}
