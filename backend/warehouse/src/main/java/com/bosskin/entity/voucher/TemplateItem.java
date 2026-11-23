package com.bosskin.entity.voucher;

import jakarta.persistence.*;
import lombok.*;

/** Hàng có sẵn của mẫu phiếu: bảng wh_template_items. */
@Entity
@Table(name = "wh_template_items")
@IdClass(TemplateItemId.class)
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TemplateItem {

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Id @Column(name = "template_id")
    private Long templateId;

    @Id @Column(name = "item_id")
    private Long itemId;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private int sortOrder = 0;
}
