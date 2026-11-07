package com.bosskin.it;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.support.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Màn Xuất / Nhập Excel chỉ hiện và chỉ cho xuất / nhập loại dữ liệu của tính năng đang bật (tính năng + công tắc công ty). */
class ExcelFeatureFilterTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    private static List<String> allExcept(String... off) {
        List<String> skip = List.of(off);
        return CompanyFeatures.ALL.stream().filter(c -> !skip.contains(c)).toList();
    }

    private JsonNode meta(String token) {
        return api.get(token, "/api/v1/excel/meta").expectOk().body();
    }

    @Test
    @DisplayName("Tắt tính năng → loại dữ liệu của nó biến khỏi meta, xuất và tải file mẫu bị từ chối; bật lại → có lại")
    void featureOffHidesTypes() {
        var c = fixture.standardCompany();
        String sys = sys();
        JsonNode on = meta(c.adminToken);
        assertThat(on.has("shift_rotation")).isTrue();
        assertThat(on.has("leave_accrual_rule")).isTrue();
        assertThat(on.has("salary_formula")).isTrue();

        api.put(sys, "/admin/companies/" + c.id,
            Map.of("features", allExcept("SHIFT_ROTATION", "LEAVE_ACCRUAL", "PAY_FORMULA", "TIME_BAND", "PIECE"))).expectOk();

        JsonNode off = meta(c.adminToken);
        assertThat(off.has("shift_rotation")).isFalse();
        assertThat(off.has("leave_accrual_rule")).isFalse();
        assertThat(off.has("salary_formula")).isFalse();
        assertThat(off.has("salary_grade")).isTrue();   // bậc lương thuộc PAY_BASIC (còn bật), không theo PAY_FORMULA
        assertThat(off.has("formula_variable")).isFalse();
        // loại lõi và tính năng còn bật vẫn có
        assertThat(off.has("employee")).isTrue();
        assertThat(off.has("shift")).isTrue();
        assertThat(off.has("leave_type")).isTrue();

        assertThat(api.post(c.adminToken, "/api/v1/excel/export", Map.of("types", List.of("shift_rotation"))).status()).isGreaterThanOrEqualTo(400);
        assertThat(api.get(c.adminToken, "/api/v1/excel/template?types=leave_accrual_rule").status()).isGreaterThanOrEqualTo(400);

        api.put(sys, "/admin/companies/" + c.id, Map.of("features", CompanyFeatures.ALL)).expectOk();
        assertThat(meta(c.adminToken).has("shift_rotation")).isTrue();
    }

    @Test
    @DisplayName("Công tắc công ty (KPI, sản phẩm, khung giờ…) tắt → loại dữ liệu ẩn dù tính năng còn bật")
    void companySwitchOffHidesTypes() {
        var c = fixture.standardCompany();
        jdbc.update("UPDATE companies SET kpi_enabled = 0, piece_enabled = 0, time_band_enabled = 0 WHERE id = ?", c.id);
        JsonNode off = meta(c.adminToken);
        for (String t : List.of("kpi_set", "kpi_assignment", "kpi_target", "kpi_entry", "piece_product", "piece_price", "piece_entry", "time_band", "salary_grade_band_rate")) {
            assertThat(off.has(t)).as(t).isFalse();
        }
        jdbc.update("UPDATE companies SET kpi_enabled = 1, piece_enabled = 1, time_band_enabled = 1 WHERE id = ?", c.id);
        JsonNode on = meta(c.adminToken);
        for (String t : List.of("kpi_set", "piece_product", "time_band")) assertThat(on.has(t)).as(t).isTrue();
    }
}
