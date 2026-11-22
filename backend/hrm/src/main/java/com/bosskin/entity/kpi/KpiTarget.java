package com.bosskin.entity.kpi;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Mục tiêu của một người cho một chỉ tiêu ở một THÁNG TÍNH (năm + tháng có kết quả). */
@Entity
@Table(name = "kpi_targets")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class KpiTarget extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "set_id", nullable = false)
    private Long setId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "period_year", nullable = false)
    private int periodYear;

    @Column(name = "period_month", nullable = false)
    private int periodMonth;

    @Column(name = "indicator_code", nullable = false, length = 20)
    private String indicatorCode;

    @Column(nullable = false, precision = 20, scale = 4)
    private BigDecimal target;
}
