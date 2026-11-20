package com.bosskin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Khung giờ tính lương của một bậc lương theo giờ (V96): giờ bắt đầu 0–23, giờ kết thúc = bắt đầu + 1..24 (&gt; 24 là qua nửa đêm),
 * đơn giá mỗi giờ. Mã khung (tên biến công thức) lấy từ danh mục {@link TimeBand}. Giờ làm ngoài mọi khung của bậc tính theo giá cơ bản.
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "time_band_id", nullable = false)
    private TimeBand timeBand;

    @Column(name = "start_hour", nullable = false)
    private int startHour;

    @Column(name = "end_hour", nullable = false)
    private int endHour;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal rate;
}
