package com.bosskin.entity.stock;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Sổ kho (nguồn sự thật, chỉ thêm): bảng wh_stock_movements. */
@Entity
@Table(name = "wh_stock_movements")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class StockMovement {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "document_id", nullable = false)
    private Long documentId;

    @Column(name = "line_id")
    private Long lineId;

    @Column(name = "part_id")
    private Long partId;

    @Column(name = "quantity_delta", nullable = false, precision = 18, scale = 3)
    private BigDecimal quantityDelta;

    @Column(name = "unit_cost", nullable = false, precision = 18, scale = 4)
    private BigDecimal unitCost;

    @Column(name = "balance_after", nullable = false, precision = 18, scale = 3)
    private BigDecimal balanceAfter;

    @Column(name = "moved_at", nullable = false)
    private LocalDateTime movedAt;

    @Column(name = "created_by")
    private Long createdBy;
}
