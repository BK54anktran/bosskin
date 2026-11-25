package com.bosskin.entity.stock;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Tồn hiện tại theo kho × hàng (bộ nhớ đệm của sổ kho): bảng wh_stock_balances. quantity có thể âm. */
@Entity
@Table(name = "wh_stock_balances")
@IdClass(StockBalanceId.class)
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class StockBalance {

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Id @Column(name = "warehouse_id")
    private Long warehouseId;

    @Id @Column(name = "item_id")
    private Long itemId;

    @Column(nullable = false, precision = 18, scale = 3)
    @Builder.Default
    private BigDecimal quantity = BigDecimal.ZERO;

    @Column(name = "avg_cost", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal avgCost = BigDecimal.ZERO;

    /** false = chưa có giá vốn (hàng chưa từng nhập, giá tạm). */
    @Column(name = "cost_known", nullable = false)
    private boolean costKnown;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
}
