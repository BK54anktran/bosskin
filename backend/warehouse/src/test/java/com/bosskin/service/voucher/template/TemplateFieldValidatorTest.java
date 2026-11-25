package com.bosskin.service.voucher.template;

import com.bosskin.dto.voucher.TemplateDTO;
import com.bosskin.entity.voucher.FieldScope;
import com.bosskin.entity.voucher.FieldType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Kiểm hợp lệ trường tuỳ chọn của mẫu phiếu (thuần, không cần Docker). */
class TemplateFieldValidatorTest {

    private static TemplateDTO.FieldDef field(String code, FieldScope scope, FieldType type) {
        TemplateDTO.FieldDef f = new TemplateDTO.FieldDef();
        f.setCode(code);
        f.setScope(scope);
        f.setFieldType(type);
        f.setLabel("Nhãn " + code);
        return f;
    }

    private static TemplateDTO.Option opt(String value, String label) {
        TemplateDTO.Option o = new TemplateDTO.Option();
        o.setValue(value);
        o.setLabel(label);
        return o;
    }

    private static String key(Runnable r) {
        try {
            r.run();
            return null;
        } catch (ResponseStatusException e) {
            return e.getReason();
        }
    }

    @Test
    @DisplayName("Danh sách hợp lệ đủ kiểu: không lỗi")
    void validList() {
        TemplateDTO.FieldDef sel = field("ca_dem", FieldScope.HEADER, FieldType.SELECT);
        sel.setOptions(List.of(opt("sang", "Sáng"), opt("chieu", "Chiều")));
        sel.setRequired(true);
        sel.setFilterEnabled(true);
        TemplateDTO.FieldDef num = field("so_xe", FieldScope.LINE, FieldType.NUMBER);
        num.setMinValue(BigDecimal.ZERO);
        num.setMaxValue(BigDecimal.TEN);
        TemplateFieldValidator.validate(List.of(sel, field("nguoi_gs", FieldScope.HEADER, FieldType.TEXT), num,
            field("ngay_sx", FieldScope.LINE, FieldType.DATE), field("da_kiem", FieldScope.LINE, FieldType.BOOLEAN)));
        TemplateFieldValidator.validate(null);
        TemplateFieldValidator.validate(List.of());
    }

    @Test
    @DisplayName("Mã sai định dạng, thiếu nhãn hoặc thiếu phạm vi → template_field_invalid|mã")
    void invalidCode() {
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(field("Ca Dem", FieldScope.HEADER, FieldType.TEXT)))))
            .isEqualTo("error.warehouse.template_field_invalid|Ca Dem");
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(field("", FieldScope.HEADER, FieldType.TEXT)))))
            .isEqualTo("error.warehouse.template_field_invalid|");
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(field("a".repeat(31), FieldScope.HEADER, FieldType.TEXT)))))
            .startsWith("error.warehouse.template_field_invalid|");
        TemplateDTO.FieldDef noLabel = field("x", FieldScope.HEADER, FieldType.TEXT);
        noLabel.setLabel(" ");
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(noLabel)))).isEqualTo("error.warehouse.template_field_invalid|x");
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(field("y", null, FieldType.TEXT)))))
            .isEqualTo("error.warehouse.template_field_invalid|y");
    }

    @Test
    @DisplayName("Mã trùng trong mẫu (kể cả khác phạm vi) → template_field_code_exists|mã")
    void duplicateCode() {
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(
            field("ghi_chu", FieldScope.HEADER, FieldType.TEXT), field("ghi_chu", FieldScope.LINE, FieldType.TEXT)))))
            .isEqualTo("error.warehouse.template_field_code_exists|ghi_chu");
    }

    @Test
    @DisplayName("Tối đa 20 trường đầu phiếu và 6 trường dòng → template_too_many_fields")
    void tooMany() {
        List<TemplateDTO.FieldDef> header = new ArrayList<>();
        for (int i = 0; i < 20; i++) header.add(field("h" + i, FieldScope.HEADER, FieldType.TEXT));
        TemplateFieldValidator.validate(header);
        header.add(field("h20", FieldScope.HEADER, FieldType.TEXT));
        assertThat(key(() -> TemplateFieldValidator.validate(header))).isEqualTo("error.warehouse.template_too_many_fields");

        List<TemplateDTO.FieldDef> line = new ArrayList<>();
        for (int i = 0; i < 6; i++) line.add(field("l" + i, FieldScope.LINE, FieldType.TEXT));
        TemplateFieldValidator.validate(line);
        line.add(field("l6", FieldScope.LINE, FieldType.TEXT));
        assertThat(key(() -> TemplateFieldValidator.validate(line))).isEqualTo("error.warehouse.template_too_many_fields");
    }

    @Test
    @DisplayName("SELECT cần lựa chọn hợp lệ, không trùng giá trị; NUMBER min ≤ max; lọc chỉ cho trường đầu phiếu")
    void typeRules() {
        TemplateDTO.FieldDef noOptions = field("tt", FieldScope.LINE, FieldType.SELECT);
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(noOptions)))).isEqualTo("error.warehouse.template_field_invalid|tt");
        TemplateDTO.FieldDef dup = field("tt", FieldScope.LINE, FieldType.SELECT);
        dup.setOptions(List.of(opt("a", "A"), opt("a", "B")));
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(dup)))).isEqualTo("error.warehouse.template_field_invalid|tt");
        TemplateDTO.FieldDef badOpt = field("tt", FieldScope.LINE, FieldType.SELECT);
        badOpt.setOptions(List.of(opt("a", " ")));
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(badOpt)))).isEqualTo("error.warehouse.template_field_invalid|tt");

        TemplateDTO.FieldDef range = field("n", FieldScope.HEADER, FieldType.NUMBER);
        range.setMinValue(BigDecimal.TEN);
        range.setMaxValue(BigDecimal.ONE);
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(range)))).isEqualTo("error.warehouse.template_field_invalid|n");

        TemplateDTO.FieldDef lineFilter = field("f", FieldScope.LINE, FieldType.TEXT);
        lineFilter.setFilterEnabled(true);
        assertThat(key(() -> TemplateFieldValidator.validate(List.of(lineFilter)))).isEqualTo("error.warehouse.template_field_invalid|f");
    }

    @Test
    @DisplayName("Lựa chọn ↔ JSON: khứ hồi giữ giá trị, nhãn vi / en; JSON hỏng → rỗng")
    void optionsJson() {
        TemplateDTO.Option a = opt(" tot ", " Tốt ");
        a.setLabelEn("Good");
        String json = TemplateFieldValidator.optionsToJson(List.of(a, opt("hu", "Hư")));
        List<TemplateDTO.Option> back = TemplateFieldValidator.optionsFromJson(json);
        assertThat(back).hasSize(2);
        assertThat(back.get(0).getValue()).isEqualTo("tot");
        assertThat(back.get(0).getLabel()).isEqualTo("Tốt");
        assertThat(back.get(0).getLabelEn()).isEqualTo("Good");
        assertThat(back.get(1).getLabelEn()).isNull();
        assertThat(TemplateFieldValidator.optionsToJson(List.of())).isNull();
        assertThat(TemplateFieldValidator.optionsFromJson(null)).isEmpty();
        assertThat(TemplateFieldValidator.optionsFromJson("không phải json")).isEmpty();
        assertThatThrownBy(() -> TemplateFieldValidator.optionsToJson(List.of(opt(null, "x")))).isInstanceOf(NullPointerException.class);
    }
}
