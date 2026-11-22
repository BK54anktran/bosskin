package com.bosskin.service.payroll;

import com.bosskin.core.PayrollPeriod;
import com.bosskin.entity.payroll.SalaryGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Properties;
import com.bosskin.service.dashboard.DashboardService;
import com.bosskin.service.payroll.FormulaEngine;

import static org.assertj.core.api.Assertions.assertThat;

/** Danh mục biến công thức thống nhất: biến dùng được = biến hiển thị = có mô tả vi + en; kiểm tên dùng một hàm; công chuẩn dùng chung. */
class FormulaCatalogTest {

    private static Properties load(String name) throws Exception {
        Properties p = new Properties();
        try (var in = FormulaCatalogTest.class.getResourceAsStream("/" + name)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    @Test
    @DisplayName("Mọi biến dùng được trong công thức đều nằm trong danh sách biến hệ thống (không còn biến 'ẩn')")
    void everyAllowedVariableIsListed() {
        assertThat(FormulaEngine.SYSTEM_VARS.keySet()).containsAll(FormulaEngine.ALLOWED_VARIABLES);
    }

    @Test
    @DisplayName("Mọi biến trong danh sách hệ thống có mô tả tiếng Việt và tiếng Anh")
    void everyListedVariableHasDescriptions() throws Exception {
        var vi = load("messages_vi.properties");
        var en = load("messages_en.properties");
        for (String name : FormulaEngine.SYSTEM_VARS.keySet()) {
            assertThat(vi.getProperty("var.desc." + name)).as("vi " + name).isNotBlank();
            assertThat(en.getProperty("var.desc." + name)).as("en " + name).isNotBlank();
        }
    }

    @Test
    @DisplayName("Kiểm tên biến Global: biến hệ thống bị chặn, trừ bảo hiểm / thuế được định nghĩa lại")
    void systemNames() {
        for (String n : new String[]{"BONUS", "OTHER_DEDUCTIONS", "ALLOWANCE_MANUAL", "PAID_LEAVE_DAYS", "UNPAID_LEAVE_DAYS", "DAY_HOURS", "GROSS"}) {
            assertThat(FormulaEngine.isSystemName(n)).as(n).isTrue();
        }
        for (String n : new String[]{"SOCIAL_INS", "HEALTH_INS", "UNEMPLOYMENT_INS", "TOTAL_INSURANCE", "PIT", "HE_SO_OT"}) {
            assertThat(FormulaEngine.isSystemName(n)).as(n).isFalse();
        }
    }

    @Test
    @DisplayName("Kỳ lương chứa một ngày: ngày chốt 1 → theo tháng; ngày chốt 25 → từ ngày 25 thuộc kỳ tháng sau")
    void payrollPeriodContaining() {
        assertThat(PayrollPeriod.containing(LocalDate.of(2026, 11, 20), 1)).isEqualTo(PayrollPeriod.of(2026, 11, 1));
        var p = PayrollPeriod.containing(LocalDate.of(2026, 11, 25), 25);
        assertThat(p.from()).isEqualTo(LocalDate.of(2026, 11, 25));
        assertThat(p.to()).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(PayrollPeriod.containing(LocalDate.of(2026, 11, 24), 25).from()).isEqualTo(LocalDate.of(2026, 10, 25));
    }

    @Test
    @DisplayName("Đơn giá giờ ước tính của bậc lương tháng chia theo công chuẩn truyền vào: 21.000.000 / 21 / 8 = 125.000 (22 ngày → 119.318)")
    void monthlyHourlyRateUsesGivenStandardDays() {
        SalaryGrade monthly = SalaryGrade.builder().payType(SalaryGrade.PayType.MONTHLY).baseRate(new BigDecimal("21000000")).build();
        assertThat(DashboardService.hourlyRateOf(monthly, new BigDecimal("21"), BigDecimal.valueOf(8)).setScale(0, java.math.RoundingMode.HALF_UP))
            .isEqualByComparingTo("125000");
        assertThat(DashboardService.hourlyRateOf(monthly, new BigDecimal("22"), BigDecimal.valueOf(8)).setScale(0, java.math.RoundingMode.HALF_UP))
            .isEqualByComparingTo("119318");
    }
}
