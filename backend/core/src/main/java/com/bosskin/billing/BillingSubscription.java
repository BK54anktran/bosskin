package com.bosskin.billing;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Gói của một công ty (V78, mỗi công ty một dòng): số người, kỳ, các mục đã chọn (JSON chép tên + giá). Chỉ để theo dõi — không tự khoá công ty khi hết kỳ. */
@Entity
@Table(name = "billing_subscriptions")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class BillingSubscription extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "seats", nullable = false)
    @Builder.Default
    private int seats = 1;

    @Column(name = "period_from")
    private LocalDate periodFrom;

    @Column(name = "period_to")
    private LocalDate periodTo;

    /** JSON: [{"code","name","unitPrice"}]. */
    @Column(name = "items_json", nullable = false, columnDefinition = "text")
    private String itemsJson;

    @Column(name = "note", length = 500)
    private String note;
}
