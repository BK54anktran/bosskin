package com.bosskin.entity.voucher;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Dòng hàng của phiếu: bảng wh_document_lines. quantity NULL = chưa nhập (chỉ khi còn nháp). */
@Entity
@Table(name = "wh_document_lines")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class VoucherLine {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(precision = 18, scale = 3)
    private BigDecimal quantity;

    /** Phiếu tồn: tồn sổ sách chụp lúc chốt (chỉ để đối chiếu). */
    @Column(name = "book_quantity", precision = 18, scale = 3)
    private BigDecimal bookQuantity;

    @Column(name = "unit_cost", precision = 18, scale = 2)
    private BigDecimal unitCost;

    @Column(length = 255)
    private String note;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;
}
