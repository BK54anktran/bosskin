package com.bosskin.entity.payroll;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Khung giờ tính lương của một bậc lương theo giờ (V96, V97): mã khung = tên biến công thức ({@code CODE}, {@code CODE_OT}, {@code CODE_RATE}),
 * giờ bắt đầu 0–23, giờ kết thúc = bắt đầu + 1..24 (&gt; 24 là qua nửa đêm), đơn giá mỗi giờ. Giờ làm ngoài mọi khung của bậc tính theo giá cơ bản.
 */
@Entity
@Table(name = "salary_grade_bands")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SalaryGradeBand {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salary_grade_id", nullable = false)
    private SalaryGrade salaryGrade;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "start_hour", nullable = false)
    private int startHour;

    @Column(name = "end_hour", nullable = false)
    private int endHour;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal rate;

    /** Đơn giá giờ tăng ca riêng của khung; null = dùng {@link #rate}. */
    @Column(name = "ot_rate", precision = 15, scale = 2)
    private BigDecimal otRate;
}
