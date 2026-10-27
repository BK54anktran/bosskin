package com.bosskin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Máy chấm công và lượt quẹt (V59). */
public class TimeclockDTO {

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DeviceResponse {
        private Long id;
        private String vendor;
        private String serialNo;
        private String name;
        private boolean active;
        private LocalDate acceptFrom;
        private LocalDateTime lastSeenAt;
        private String lastIp;
        private LocalDateTime lastPunchAt;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class DeviceUpsert {
        /** Chỉ dùng khi tạo; không đổi được sau đó. */
        @Size(max = 40)
        private String serialNo;
        @NotBlank @Size(max = 100)
        private String name;
        /** Trống = bật. */
        private Boolean active;
        /** Trống = hôm nay (lúc tạo) / giữ nguyên (lúc sửa). */
        private LocalDate acceptFrom;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PunchResponse {
        private Long id;
        private Long deviceId;
        private String deviceName;
        private String code;
        private LocalDateTime punchedAt;
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private String status;
        /** Mã lỗi {@code error.timeclock.*} khi bị từ chối. */
        private String reason;
        private Long attendanceId;
        private LocalDateTime receivedAt;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UnmappedResponse {
        private String code;
        private long punchCount;
        private LocalDateTime lastPunchAt;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AssignRequest {
        @NotNull
        private Long employeeId;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ReprocessRequest {
        @NotNull
        private LocalDate from;
        @NotNull
        private LocalDate to;
    }

    /** Kết quả xử lý lại: số lượt theo trạng thái mới. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ReprocessResult {
        private int applied;
        private int duplicate;
        private int unmapped;
        private int rejected;
    }
}
