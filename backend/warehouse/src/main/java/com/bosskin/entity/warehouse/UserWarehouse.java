package com.bosskin.entity.warehouse;

import jakarta.persistence.*;
import lombok.*;

/** Người dùng được gán vào kho (phạm vi dữ liệu theo kho): bảng wh_user_warehouses. */
@Entity
@Table(name = "wh_user_warehouses")
@IdClass(UserWarehouseId.class)
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class UserWarehouse {

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Id @Column(name = "user_id")
    private Long userId;

    @Id @Column(name = "warehouse_id")
    private Long warehouseId;
}
