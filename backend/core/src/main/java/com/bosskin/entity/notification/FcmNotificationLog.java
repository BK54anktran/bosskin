package com.bosskin.entity.notification;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Nhật ký MỌI lượt máy chủ gửi lên FCM (V108). Chỉ {@code FcmGateway} ghi — không chức năng nào tự ghi, nên không thể gửi mà thiếu dấu vết.
 */
@Entity
@Table(name = "fcm_notification_logs")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class FcmNotificationLog {

    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";
    /** Không gọi FCM: máy chủ chưa cấu hình Firebase hoặc không có token. */
    public static final String SKIPPED = "SKIPPED";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "type", nullable = false, length = 40)
    private String type;

    @Column(name = "title", length = 200)
    private String title;

    /** JSON {khoá: giá trị} đi kèm; null nếu không có. */
    @Column(name = "data", length = 1000)
    private String data;

    /** 16 ký tự cuối của FCM token — không lưu token đầy đủ. */
    @Column(name = "token_tail", length = 16)
    private String tokenTail;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "error_code", length = 60)
    private String errorCode;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "message_id", length = 200)
    private String messageId;

    @Column(name = "token_dropped", nullable = false)
    private boolean tokenDropped;

    @Column(name = "duration_ms")
    private Integer durationMs;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;
}
