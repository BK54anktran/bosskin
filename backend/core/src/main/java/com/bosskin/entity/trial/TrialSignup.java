package com.bosskin.entity.trial;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** V57: đăng ký dùng thử chờ xác nhận email. Token chỉ lưu dạng băm SHA-256. */
@Entity
@Table(name = "trial_signups")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TrialSignup {

    public enum Status { PENDING, COMPLETED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(length = 30)
    private String phone;

    @Column(nullable = false, length = 5)
    @Builder.Default
    private String language = "vi";

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "company_id")
    private Long companyId;

    @Column(length = 64)
    private String ip;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** V72: thời điểm khách tích đồng ý Điều khoản dịch vụ + phiên bản điều khoản lúc đó. NULL = dòng trước V72. */
    @Column(name = "terms_accepted_at")
    private LocalDateTime termsAcceptedAt;

    @Column(name = "terms_version", length = 20)
    private String termsVersion;
}
