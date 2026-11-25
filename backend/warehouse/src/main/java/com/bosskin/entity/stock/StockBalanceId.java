package com.bosskin.entity.stock;

import lombok.*;

import java.io.Serializable;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
public class StockBalanceId implements Serializable {
    private Long warehouseId;
    private Long itemId;
}
