package com.bosskin.entity.warehouse;

import lombok.*;

import java.io.Serializable;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
public class UserWarehouseId implements Serializable {
    private Long userId;
    private Long warehouseId;
}
