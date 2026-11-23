package com.bosskin.entity.item;

import jakarta.persistence.*;
import lombok.*;

/** Mã phụ của hàng (mã nhà cung cấp, mã vạch): bảng wh_item_codes. Xoá cứng, thay cả danh sách. */
@Entity
@Table(name = "wh_item_codes")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ItemCode {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "code_type", nullable = false, length = 10)
    private CodeType codeType;

    @Column(nullable = false, length = 64)
    private String code;

    @Column(length = 120)
    private String supplier;

    @Column(length = 255)
    private String note;

    @Column(name = "search_text", nullable = false, length = 200)
    @Builder.Default
    private String searchText = "";
}
