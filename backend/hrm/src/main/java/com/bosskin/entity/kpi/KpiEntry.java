package com.bosskin.entity.kpi;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;

/** Một lần ghi KPI của một nhân viên tại một ngày; giá trị các trường ở {@code valuesJson} (mã trường → giá trị). */
@Entity
@Table(name = "kpi_entries")
@SQLDelete(sql = "UPDATE kpi_entries SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class KpiEntry extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "set_id", nullable = false)
    private Long setId;

    @Column(name = "set_version", nullable = false)
    private int setVersion;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "values_json", nullable = false, columnDefinition = "mediumtext")
    private String valuesJson;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;
}
