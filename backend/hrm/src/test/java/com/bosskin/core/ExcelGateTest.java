package com.bosskin.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Cổng khung Excel chung theo module (không cần DB): công ty chỉ dùng module khác không bị mất Excel khi tắt tính năng Excel của nhân sự. */
class ExcelGateTest {

    private static FeatureModule module(String id, String gate, boolean hasExcelTypes) {
        return new FeatureModule() {
            @Override public String id() { return id; }
            @Override public List<CompanyFeatures.Feature> features() { return List.of(); }
            @Override public String excelGateFeature() { return gate; }
            @Override public List<ExcelType> excelTypes() {
                return hasExcelTypes ? List.of(new ExcelType("x_" + id, "A", "B", null)) : List.of();
            }
        };
    }

    @Test
    @DisplayName("Nhân sự (có cổng DATA_EXCEL): bật → dùng được; tắt DATA_EXCEL → không; không bật module nào → không")
    void hrmOnly() {
        List<FeatureModule> mods = List.of(module("HRM", "DATA_EXCEL", true));
        assertThat(CompanyFeatures.excelAccessible(mods, Set.of("HRM"), f -> false)).isTrue();
        assertThat(CompanyFeatures.excelAccessible(mods, Set.of("HRM"), "DATA_EXCEL"::equals)).isFalse();
        assertThat(CompanyFeatures.excelAccessible(mods, Set.of(), f -> false)).isFalse();
    }

    @Test
    @DisplayName("Công ty chỉ bật module khác (không cổng): vẫn dùng được Excel dù nhân sự tắt; module không có loại Excel không tính")
    void otherModule() {
        List<FeatureModule> mods = List.of(module("HRM", "DATA_EXCEL", true), module("WAREHOUSE", null, true), module("SKELETON", null, false));
        assertThat(CompanyFeatures.excelAccessible(mods, Set.of("WAREHOUSE"), "DATA_EXCEL"::equals)).isTrue();
        assertThat(CompanyFeatures.excelAccessible(mods, Set.of("SKELETON"), f -> false)).isFalse();   // chưa có loại Excel nào
        assertThat(CompanyFeatures.excelAccessible(mods, Set.of("HRM"), "DATA_EXCEL"::equals)).isFalse();
    }

    @Test
    @DisplayName("Module thật: nhân sự có cổng DATA_EXCEL và bảng /api/v1/excel/** không còn trong bảng đường dẫn tính năng")
    void realModules() {
        assertThat(CompanyFeatures.excelAccessible(Set.of("HRM"), f -> false)).isTrue();
        assertThat(CompanyFeatures.excelAccessible(Set.of("HRM"), CompanyFeatures.DATA_EXCEL::equals)).isFalse();
        assertThat(FeatureRoutes.featureOf("GET", "/api/v1/excel/meta")).isNull();   // do FeatureRouteInterceptor + excelAccessible chặn
    }

    @Test
    @DisplayName("Loại của module có cổng bị đóng khi cổng tắt, kể cả khi công ty còn module khác dùng Excel; kiểm bảng đăng ký không ném lỗi")
    void typeFollowsOwningModuleGate() {
        assertThat(CompanyFeatures.excelGateOf("employee")).isEqualTo(CompanyFeatures.DATA_EXCEL);
        assertThat(CompanyFeatures.excelGateOf("payroll")).isEqualTo(CompanyFeatures.DATA_EXCEL);
        assertThat(CompanyFeatures.excelGateOf("no_such_type")).isNull();
        CompanyFeatures.checkModuleRegistry();
    }
}
