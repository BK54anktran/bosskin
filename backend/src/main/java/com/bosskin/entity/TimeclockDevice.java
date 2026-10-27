package com.bosskin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Máy chấm công của công ty (V59). Nhận biết bằng số serial duy nhất toàn hệ thống; chưa khai báo thì máy bị bỏ qua. */
@Entity
@Table(name = "timeclock_devices")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TimeclockDevice extends BaseEntity {

    /** Máy họ ZKTeco tự đẩy dữ liệu theo giao thức ADMS / iClock (nhận biết bằng số serial). */
    public static final String VENDOR_ZK_ADMS = "ZK_ADMS";
    /** Máy / phần mềm bất kỳ đẩy dữ liệu qua HTTP (mã bí mật trong địa chỉ) hoặc nhập file; cách đọc do công ty khai báo ({@code mappingJson}). */
    public static final String VENDOR_GENERIC = "GENERIC";

    /** Server định kỳ gọi HTTP vào máy / phần mềm hãng để lấy lượt quẹt (cấu hình ở {@code pullJson}). */
    public static final String VENDOR_HTTP_PULL = "HTTP_PULL";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String vendor = VENDOR_ZK_ADMS;

    /** Bắt buộc với máy ZK_ADMS; máy GENERIC có thể không có. */
    @Column(name = "serial_no", length = 40)
    private String serialNo;

    /** Băm SHA-256 (hex) của mã bí mật nhận dữ liệu — chỉ máy GENERIC. */
    @Column(name = "ingest_token_hash", length = 64)
    private String ingestTokenHash;

    /** Cách đọc dữ liệu: JSON của {@link com.bosskin.dto.TimeclockMapping}. */
    @Column(name = "mapping_json", columnDefinition = "text")
    private String mappingJson;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** Chỉ nhận lượt quẹt từ ngày này trở đi (máy mới có thể đẩy cả lịch sử cũ). */
    @Column(name = "accept_from", nullable = false)
    private LocalDate acceptFrom;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "last_ip", length = 45)
    private String lastIp;

    @Column(name = "last_punch_at")
    private LocalDateTime lastPunchAt;

    /** Cấu hình gọi vào máy: JSON của {@link com.bosskin.dto.TimeclockPull} (không có mật khẩu). */
    @Column(name = "pull_json", columnDefinition = "text")
    private String pullJson;

    /** Mật khẩu / token đã mã hoá ({@link com.bosskin.core.SecretBox}). */
    @Column(name = "pull_secret", length = 500)
    private String pullSecret;

    @Column(name = "pull_next_at")
    private LocalDateTime pullNextAt;

    @Column(name = "pull_last_at")
    private LocalDateTime pullLastAt;

    /** Mốc đã lấy tới (giờ địa phương công ty); lần gọi sau lấy gối từ mốc này. */
    @Column(name = "pull_cursor")
    private LocalDateTime pullCursor;

    /** Mã lỗi ngắn của lần gọi gần nhất; null = thành công. */
    @Column(name = "pull_last_error", length = 100)
    private String pullLastError;
}
