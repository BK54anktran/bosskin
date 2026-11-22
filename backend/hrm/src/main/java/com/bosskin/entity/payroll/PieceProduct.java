package com.bosskin.entity.payroll;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/** Sản phẩm / công đoạn tính lương theo sản phẩm (V68). Mã không đổi — thành phần của tên biến công thức {@code PIECE_<MÃ>_QTY|PAY}. */
@Entity
@Table(name = "piece_products")
@SQLDelete(sql = "UPDATE piece_products SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PieceProduct extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;
}
