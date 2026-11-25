package com.bosskin.entity.voucher;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Giá trị trường tuỳ chọn đã nhập (đầu phiếu: lineId NULL): bảng wh_document_field_values. */
@Entity
@Table(name = "wh_document_field_values")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class VoucherFieldValue {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "line_id")
    private Long lineId;

    @Column(name = "field_id", nullable = false)
    private Long fieldId;

    @Column(name = "value_text", length = 255)
    private String valueText;

    @Column(name = "value_number", precision = 18, scale = 4)
    private BigDecimal valueNumber;

    @Column(name = "value_date")
    private LocalDate valueDate;

    @Column(name = "value_bool")
    private Boolean valueBool;
}
