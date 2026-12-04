package com.bosskin.service.payroll;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Lỗi biến khi kiểm công thức: một biến một dòng lỗi; biến chỉ dùng ở NET được nói rõ. */
class FormulaValidateMessagesTest {

    private final FormulaEngine engine = new FormulaEngine();

    @Test
    @DisplayName("TOTAL_DEDUCTION_ITEMS ở công thức không cho dùng: đúng 1 lỗi, nói rõ chỉ dùng ở công thức Net")
    void netOnlyVariableReportedOnce() {
        var errors = engine.validate("TOTAL_DEDUCTION_ITEMS", Set.of("GROSS"));
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).contains("TOTAL_DEDUCTION_ITEMS").contains("Net");
    }

    @Test
    @DisplayName("Biến lạ thường: đúng 1 lỗi 'không hợp lệ', không kèm 'chưa được gán giá trị'; lỗi cú pháp vẫn báo")
    void unknownVariableReportedOnce() {
        assertThat(engine.validate("ABC + 1", Set.of("GROSS"))).hasSize(1);
        assertThat(engine.validate("ABC + ABC", Set.of("GROSS"))).hasSize(1);
        assertThat(engine.validate("ABC +", Set.of("GROSS"))).hasSizeGreaterThanOrEqualTo(2);
    }
}
