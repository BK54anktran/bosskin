package com.bosskin.entity.kpi;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Bộ KPI áp dụng cho một nhân viên trong khoảng ngày ({@code toDate} null = chưa kết thúc). */
@Entity
@Table(name = "kpi_assignments")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class KpiAssignment extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "set_id", nullable = false)
    private Long setId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date")
    private LocalDate toDate;
}
