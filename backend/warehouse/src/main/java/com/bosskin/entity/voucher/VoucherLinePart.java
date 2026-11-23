package com.bosskin.entity.voucher;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Vật tư đã trừ của một dòng xuất sản phẩm có BOM, chụp lúc ghi sổ: bảng wh_document_line_parts. */
@Entity
@Table(name = "wh_document_line_parts")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class VoucherLinePart {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "line_id", nullable = false)
    private Long lineId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(nullable = false, precision = 18, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal unitCost = BigDecimal.ZERO;
}
