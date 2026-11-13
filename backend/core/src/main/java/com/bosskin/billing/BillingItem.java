package com.bosskin.billing;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/** Bảng giá (V78): một mục dịch vụ + đơn giá đồng / người / tháng. Giá được chép vào dòng phiếu / gói khi dùng nên đổi giá không đổi phiếu cũ. */
@Entity
@Table(name = "billing_items")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class BillingItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "unit_price", nullable = false)
    @Builder.Default
    private long unitPrice = 0;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;
}
