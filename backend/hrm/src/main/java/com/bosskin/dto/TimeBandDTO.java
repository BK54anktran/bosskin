package com.bosskin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

public class TimeBandDTO {

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Response {
        private Long id;
        private String code;
        private String name;
        /** HH:mm */
        private String startTime;
        private String endTime;
        /** Khung qua nửa đêm (giờ kết thúc ≤ giờ bắt đầu). */
        private boolean overnight;
        private int sortOrder;
        private boolean active;
    }

    /** Tạo mới (code bắt buộc) hoặc sửa (code bỏ qua — không đổi tên biến). */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Upsert {
        @Size(max = 30) private String code;
        @NotBlank @Size(max = 100) private String name;
        @NotNull private String startTime;
        @NotNull private String endTime;
        private Integer sortOrder;
        private Boolean active;
    }

    /** Đơn giá của một bậc lương theo khung. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class GradeRate {
        private Long bandId;
        private String code;
        private String name;
        private BigDecimal rate;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class GradeRatesRequest {
        private List<GradeRate> rates;
    }
}
