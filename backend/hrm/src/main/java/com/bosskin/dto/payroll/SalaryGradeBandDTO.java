package com.bosskin.dto.payroll;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/** Khung giờ tính lương của bậc lương theo giờ (V97). */
public class SalaryGradeBandDTO {

    /** Giờ bắt đầu 0–23, giờ kết thúc bắt đầu+1..24 (&gt; 24 qua nửa đêm), đơn giá một giờ. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Band {
        private String code;
        private String name;
        private Integer startHour;
        private Integer endHour;
        private BigDecimal rate;
        /** Đơn giá giờ tăng ca của khung; null = dùng đơn giá thường. */
        private BigDecimal otRate;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SaveRequest {
        private List<Band> bands;
    }
}
