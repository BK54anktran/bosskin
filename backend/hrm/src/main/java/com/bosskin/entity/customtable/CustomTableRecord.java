package com.bosskin.entity.customtable;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;

/**
 * Một dòng của bảng tuỳ biến. {@code data} là JSON theo khoá cột; ba trường chỉ mục (nhân viên, phòng ban, ngày) do server suy ra
 * từ cột kiểu Nhân viên / Phòng ban / Ngày ĐẦU TIÊN của bảng.
 */
@Entity
@Table(name = "custom_table_records")
@SQLDelete(sql = "UPDATE custom_table_records SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class CustomTableRecord extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "table_id", nullable = false)
    private Long tableId;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "department_id")
    private Long departmentId;

    @Column(name = "record_date")
    private LocalDate recordDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "json")
    private String data;

    /** Giá trị chữ của dòng, bỏ dấu + chữ thường, để tìm kiếm nhanh (không phải quét JSON). */
    @Column(name = "search_text", nullable = false, length = 2000)
    @Builder.Default
    private String searchText = "";

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(nullable = false)
    private boolean deleted;
}
