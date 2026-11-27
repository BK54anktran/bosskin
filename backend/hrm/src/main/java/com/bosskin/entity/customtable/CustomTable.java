package com.bosskin.entity.customtable;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/** Một bảng dữ liệu tuỳ biến của công ty (V115). Xoá mềm; mã bảng không đổi. */
@Entity
@Table(name = "custom_tables")
@SQLDelete(sql = "UPDATE custom_tables SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class CustomTable extends BaseEntity {

    /** Nhân viên tự nhập dòng của mình: không / chỉ xem / xem và nhập. */
    public enum SelfEntry { NONE, VIEW, ENTER }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String icon = "table";

    @Column(name = "show_in_menu", nullable = false)
    private boolean showInMenu;

    @Column(name = "menu_order", nullable = false)
    private int menuOrder;

    /** Danh sách mã vai trò (cách nhau bằng dấu phẩy) được vào bảng để xem; trống = ai có quyền cũng vào. */
    @Column(name = "view_role_ids", length = 300)
    private String viewRoleIds;

    @Column(name = "edit_role_ids", length = 300)
    private String editRoleIds;

    /** Chữ trên nút thêm dòng; trống = chữ mặc định. */
    @Column(name = "add_label", length = 40)
    private String addLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "self_entry", nullable = false, length = 10)
    @Builder.Default
    private SelfEntry selfEntry = SelfEntry.NONE;

    @Column(nullable = false)
    private boolean deleted;
}
