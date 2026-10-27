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

    /** Giao thức / hãng. Hiện chỉ có ZK_ADMS (máy họ ZKTeco tự đẩy dữ liệu). */
    public static final String VENDOR_ZK_ADMS = "ZK_ADMS";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String vendor = VENDOR_ZK_ADMS;

    @Column(name = "serial_no", nullable = false, length = 40)
    private String serialNo;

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
}
