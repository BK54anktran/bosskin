package com.bosskin.audit;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Một dòng nhật ký đăng nhập / mật khẩu (chỉ ghi thêm). Xem {@link LoginEventService}. */
@Entity
@Table(name = "login_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginEvent {

    public enum AccountType { USER, SYSTEM_ADMIN }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false)
    private AccountType accountType;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    /** Người thao tác khi khác chủ tài khoản (quản trị đặt lại mật khẩu). */
    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Column(name = "reason", length = 60)
    private String reason;

    @Column(name = "detail", length = 500)
    private String detail;

    @Column(name = "ip", length = 64)
    private String ip;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "request_id", length = 64)
    private String requestId;
}
