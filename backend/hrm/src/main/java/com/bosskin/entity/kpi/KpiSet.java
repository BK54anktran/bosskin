package com.bosskin.entity.kpi;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

/** Bộ KPI do công ty dựng (V65, docs/thiet-ke/kpi.md). Nội dung chi tiết (trường, chỉ tiêu, thang) ở {@link KpiSetVersion}. */
@Entity
@Table(name = "kpi_sets")
@SQLDelete(sql = "UPDATE kpi_sets SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class KpiSet extends BaseEntity {

    public static final String MONTHLY = "MONTHLY", QUARTERLY = "QUARTERLY", YEARLY = "YEARLY";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 20, updatable = false)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "period_type", nullable = false, length = 10)
    private String periodType;

    /** Các tháng tính kết quả, vd. "3,6,9,12". */
    @Column(name = "calc_months", nullable = false, length = 40)
    private String calcMonths;

    /** JSON mảng id vai trò được xem / được ghi; NULL hoặc rỗng = chỉ người có KPI_MANAGE. */
    @Column(name = "view_role_ids", length = 500)
    private String viewRoleIds;

    @Column(name = "write_role_ids", length = 500)
    private String writeRoleIds;

    /** Nhân viên được tự ghi bản ghi cho chính mình (nếu vai trò nằm trong danh sách ghi). */
    @Column(name = "self_entry", nullable = false)
    @Builder.Default
    private boolean selfEntry = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    @Builder.Default
    private int version = 1;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "created_by")
    private Long createdBy;
}
