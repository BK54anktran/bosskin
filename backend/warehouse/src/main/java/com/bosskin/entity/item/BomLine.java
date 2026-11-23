package com.bosskin.entity.item;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Dòng định mức một cấp: sản phẩm gồm vật tư kèm số lượng cho 1 đơn vị sản phẩm (bảng wh_bom_lines). */
@Entity
@Table(name = "wh_bom_lines")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class BomLine {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(nullable = false, precision = 18, scale = 3)
    private BigDecimal quantity;

    @Column(length = 255)
    private String note;
}
