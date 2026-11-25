package com.bosskin.entity.voucher;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Trường tuỳ chọn của mẫu phiếu (đầu phiếu hoặc dòng hàng): bảng wh_template_fields. */
@Entity
@Table(name = "wh_template_fields")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TemplateField {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FieldScope scope;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false, length = 60)
    private String label;

    @Column(name = "label_en", length = 60)
    private String labelEn;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 10)
    @Builder.Default
    private FieldType fieldType = FieldType.TEXT;

    @Column(nullable = false)
    private boolean required;

    /** JSON cho kiểu SELECT: [{"value":"a","label":"Tốt","labelEn":"Good"}]. */
    @Column(columnDefinition = "text")
    private String options;

    @Column(name = "min_value", precision = 18, scale = 4)
    private BigDecimal minValue;

    @Column(name = "max_value", precision = 18, scale = 4)
    private BigDecimal maxValue;

    @Column(name = "show_in_print", nullable = false)
    @Builder.Default
    private boolean showInPrint = true;

    @Column(name = "filter_enabled", nullable = false)
    private boolean filterEnabled;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;
}
