package com.bosskin.entity.voucher;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/** Mẫu phiếu: danh sách hàng có sẵn + trường tuỳ chọn (bảng wh_voucher_templates). */
@Entity
@Table(name = "wh_voucher_templates")
@SQLDelete(sql = "UPDATE wh_voucher_templates SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class VoucherTemplate extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    /** Mã mẫu: duy nhất theo công ty, chữ hoa / số / - _ . tối đa 30 ký tự. */
    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 10)
    private DocType docType;

    @Column(length = 255)
    private String description;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;
}
