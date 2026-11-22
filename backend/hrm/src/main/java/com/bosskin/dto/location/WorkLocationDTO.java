package com.bosskin.dto.location;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

public class WorkLocationDTO {

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Response {
        private Long    id;
        private String  code;
        private String  name;
        private String  type;
        private String  address;
        private Double  latitude;
        private Double  longitude;
        private int     radiusMeters;
        private String  color;
        private String  note;
        private boolean active;
        /** Số phân ca đang dùng địa điểm này. */
        private long    assignmentCount;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Upsert {
        @NotBlank @Size(max = 20)  private String code;
        @NotBlank @Size(max = 100) private String name;
        private String type;                         // OFFICE | WAREHOUSE | SITE | HOME | OTHER (trống = OTHER)
        @Size(max = 255) private String address;
        private Double latitude;
        private Double longitude;
        /** Bán kính vùng chấm công (m), 10–5000; trống = 100 (giữ giá trị cũ khi sửa). */
        @jakarta.validation.constraints.Min(10) @jakarta.validation.constraints.Max(5000) private Integer radiusMeters;
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") private String color;
        @Size(max = 255) private String note;
        private Boolean active;                      // null = giữ nguyên (tạo mới: bật)
    }

    /** V83: địa điểm nhập trực tiếp tại ca (tên + vị trí + bán kính), không đưa vào danh mục. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class DirectLocation {
        @Size(max = 100) private String name;
        private Double latitude;
        private Double longitude;
        /** 10–5000 m; trống = 100. */
        private Integer radiusMeters;
    }

    /** Gán / bỏ địa điểm cho một phân ca (workLocationId null = bỏ; directLocation có giá trị = địa điểm nhập trực tiếp). */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SetLocationRequest {
        private Long workLocationId;
        private DirectLocation directLocation;
    }

    /** Gán / bỏ địa điểm cho các phân ca đã có của nhiều nhân viên trong một khoảng ngày. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class BulkSetLocationRequest {
        @jakarta.validation.constraints.NotEmpty private java.util.List<Long> employeeIds;
        @jakarta.validation.constraints.NotNull  private java.time.LocalDate startDate;
        @jakarta.validation.constraints.NotNull  private java.time.LocalDate endDate;
        private java.util.List<Integer> excludeWeekdays; // 1=Mon … 7=Sun
        private Long workLocationId;                     // null = bỏ địa điểm
        private DirectLocation directLocation;           // V83: địa điểm nhập trực tiếp (ưu tiên hơn workLocationId)
    }

    /** Bù địa điểm đã lưu cho lượt chấm cũ trong khoảng ngày. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class BackfillRequest {
        private java.time.LocalDate from;
        private java.time.LocalDate to;
    }

    /** Số lượt chấm vào / ra vừa được đánh dấu địa điểm. */
    @Getter @AllArgsConstructor
    public static class BackfillResult {
        private final int checkIn;
        private final int checkOut;
    }
}
