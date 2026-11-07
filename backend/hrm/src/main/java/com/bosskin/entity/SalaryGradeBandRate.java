package com.bosskin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Đơn giá mỗi giờ của một bậc lương theo một khung giờ (V38). */
@Entity
@Table(name = "salary_grade_band_rates")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SalaryGradeBandRate {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salary_grade_id", nullable = false)
    private SalaryGrade salaryGrade;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "time_band_id", nullable = false)
    private TimeBand timeBand;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal rate;
}
