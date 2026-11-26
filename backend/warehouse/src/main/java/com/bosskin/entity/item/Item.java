package com.bosskin.entity.item;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;

/** Hàng hoá (sản phẩm hoặc vật tư): bảng wh_items. Xoá mềm; mã duy nhất theo công ty. */
@Entity
@Table(name = "wh_items")
@SQLDelete(sql = "UPDATE wh_items SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Item extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(name = "item_group", length = 60)
    private String itemGroup;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private ItemKind kind = ItemKind.ITEM;

    /** Chỉ có nghĩa với sản phẩm có định mức: true = có tồn riêng (xuất thiếu tồn riêng thì phần thiếu trừ vật tư theo định mức). */
    @Column(name = "own_stock", nullable = false)
    @Builder.Default
    private boolean ownStock = false;

    @Column(name = "min_stock", precision = 18, scale = 3)
    private BigDecimal minStock;

    /** Giá nhập mặc định: chỉ điền sẵn khi lập phiếu nhập, KHÔNG phải giá vốn. */
    @Column(name = "purchase_price", precision = 18, scale = 2)
    private BigDecimal purchasePrice;

    @Column(length = 255)
    private String description;

    @Column(name = "image_url", length = 255)
    private String imageUrl;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    /** Chữ thường, bỏ dấu, ghép mã + tên: tìm không phân biệt hoa thường / dấu. */
    @Column(name = "search_text", nullable = false, length = 300)
    @Builder.Default
    private String searchText = "";
}
