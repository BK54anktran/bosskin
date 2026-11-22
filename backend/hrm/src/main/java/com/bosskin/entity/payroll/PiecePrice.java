package com.bosskin.entity.payroll;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Mốc đơn giá của một sản phẩm từ {@code effectiveFrom} (V68). Xoá cứng có chủ ý: mốc giá không có tham chiếu, thay đổi ghi nhật ký. */
@Entity
@Table(name = "piece_prices")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PiecePrice extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal price;

    @Column(name = "created_by")
    private Long createdBy;
}
