package com.bosskin.entity.customtable;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

/** Một cột của bảng tuỳ biến. {@code colKey} (c1, c2…) không đổi; bỏ cột = {@code archived} (dữ liệu giữ nguyên). */
@Entity
@Table(name = "custom_table_columns")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class CustomTableColumn extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_id", nullable = false)
    private Long tableId;

    @Column(name = "col_key", nullable = false, length = 10)
    private String colKey;

    @Column(nullable = false, length = 100)
    private String label;

    /** TEXT, TEXTAREA, NUMBER, MONEY, DATE, TIME, BOOL, SELECT, EMPLOYEE, DEPARTMENT. */
    @Column(name = "col_type", nullable = false, length = 12)
    private String type;

    @Column(nullable = false)
    private boolean required;

    /** SELECT: các lựa chọn, mỗi dòng một lựa chọn. */
    @Column(columnDefinition = "text")
    private String options;

    @Column(nullable = false)
    private int decimals;

    @Column(name = "show_in_list", nullable = false)
    @Builder.Default
    private boolean showInList = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean archived;
}
