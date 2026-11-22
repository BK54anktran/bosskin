package com.bosskin.dto.attendance;

import lombok.Data;

import java.time.LocalDateTime;

public class FaceDTO {

    /** Đăng ký / thay mẫu: vector do trình duyệt tính; {@code consent} bắt buộc true. */
    @Data
    public static class EnrollRequest {
        private double[] embedding;
        private String modelVersion;
        private Boolean consent;
    }

    /** Trạng thái mẫu của một người — không bao giờ có vector. */
    @Data
    public static class Status {
        private final boolean enabled;
        private final boolean enrolled;
        /** Công ty bắt buộc dùng khuôn mặt khi chấm công. */
        private final boolean required;
        /** Công ty lưu ảnh chụp lúc chấm công (V91): app gửi kèm ảnh khi chấm. */
        private final boolean photoEnabled;
        private final String modelVersion;
        private final LocalDateTime enrolledAt;
    }
}
