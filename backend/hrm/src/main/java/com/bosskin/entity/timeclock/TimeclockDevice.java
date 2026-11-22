package com.bosskin.entity.timeclock;
import com.bosskin.entity.BaseEntity;
import com.bosskin.entity.company.Company;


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

    /** Loại máy có thể nhận lượt quẹt đẩy lên bằng mã bí mật: máy loại chung, và máy gọi vào (HYBRID). */
    public static boolean pushCapable(String vendor) {
        return VENDOR_GENERIC.equals(vendor) || VENDOR_HTTP_PULL.equals(vendor);
    }

    /** Server định kỳ gọi HTTP vào máy / phần mềm hãng để lấy lượt quẹt (cấu hình ở {@code pullJson}). */
    public static final String VENDOR_HTTP_PULL = "HTTP_PULL";
    /** V62: ZKTeco giao thức nhị phân TCP cổng 4370 (server gọi vào máy theo chu kỳ). */
    public static final String VENDOR_ZK_TCP = "ZK_TCP";
    /** V62: nghe sự kiện JSON qua WebSocket. */
    public static final String VENDOR_WEBSOCKET = "WEBSOCKET";
    /** V62: nghe sự kiện JSON qua MQTT. */
    public static final String VENDOR_MQTT = "MQTT";
    /** Gọi ra qua TCP / UDP thô (gửi một lệnh văn bản / hex, đọc phản hồi, đọc bằng cách đọc dữ liệu của máy). */
    public static final String VENDOR_SOCKET = "SOCKET";

    /** Loại máy kiểu thăm dò: server gọi theo chu kỳ (lịch ở {@code pull_next_at}). */
    public static final java.util.Set<String> POLLING_VENDORS = java.util.Set.of(VENDOR_HTTP_PULL, VENDOR_ZK_TCP, VENDOR_SOCKET);
    /** Loại máy kiểu streaming: server giữ kết nối / đăng ký và nhận sự kiện liên tục. */
    public static final java.util.Set<String> STREAMING_VENDORS = java.util.Set.of(VENDOR_WEBSOCKET, VENDOR_MQTT);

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

    /** Cách đọc dữ liệu: JSON của {@link com.bosskin.dto.timeclock.TimeclockMapping}. */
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

    /** Cấu hình gọi vào máy: JSON của {@link com.bosskin.dto.timeclock.TimeclockPull} (không có mật khẩu). */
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

    /** Số lần đồng bộ lỗi liên tiếp (V70); 0 = lần gần nhất thành công. */
    @Column(name = "pull_fail_count", nullable = false)
    private int pullFailCount;

    // ── V62: nền tảng kết nối đa giao thức ──

    /** Cấu hình riêng của driver mới (WEBSOCKET / MQTT / ZK_TCP) dạng JSON, không chứa bí mật. */
    @Column(name = "driver_json", columnDefinition = "text")
    private String driverJson;

    /** Map "tên bí mật → bản mã" (JSON); xem {@link com.bosskin.core.SecretBox}. */
    @Column(name = "secrets_json", columnDefinition = "text")
    private String secretsJson;

    @Column(name = "config_version", nullable = false)
    @Builder.Default
    private int configVersion = 1;

    @Column(name = "config_updated_by")
    private Long configUpdatedBy;

    @Column(name = "config_updated_at")
    private LocalDateTime configUpdatedAt;

    /** Lần đồng bộ thành công gần nhất (giờ cố định của lịch gọi, như {@code pull_*}). */
    @Column(name = "last_sync_ok_at")
    private LocalDateTime lastSyncOkAt;

    @Column(name = "last_error_at")
    private LocalDateTime lastErrorAt;

    /** Streaming: tin sự kiện gần nhất nhận được. */
    @Column(name = "last_event_at")
    private LocalDateTime lastEventAt;

    @Column(name = "stream_owner", length = 64)
    private String streamOwner;

    @Column(name = "stream_lease_until")
    private LocalDateTime streamLeaseUntil;
}
