package com.bosskin.entity.timeclock;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import com.bosskin.service.timeclock.TimeclockPullService;

/**
 * Một dòng nhật ký đồng bộ máy chấm công (V63). Chỉ thêm, không sửa. {@code at} theo giờ cố định của lịch gọi
 * ({@code TimeclockPullService.sysNow}), cùng hệ với {@code pull_last_at}. Không chứa bí mật hay mã nhân viên.
 */
@Entity
@Table(name = "timeclock_sync_logs")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TimeclockSyncLog {

    /** POLL: server gọi vào máy; STREAM: đổi trạng thái của phiên nghe liên tục. */
    public static final String KIND_POLL = "POLL";
    public static final String KIND_STREAM = "STREAM";
    /** AUTO: việc nền; MANUAL: người dùng bấm "Gọi ngay". */
    public static final String RUN_AUTO = "AUTO";
    public static final String RUN_MANUAL = "MANUAL";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    @Column(nullable = false)
    private LocalDateTime at;

    @Column(nullable = false, length = 10)
    private String kind;

    @Column(name = "run_by", nullable = false, length = 10)
    private String runBy;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private boolean ok;

    @Column(name = "error_code", length = 100)
    private String errorCode;

    /** Ghi chú ngắn: {@code truncated}, {@code SESSION_OPENED}, {@code SESSION_CLOSED}, {@code CONNECTED}… */
    @Column(length = 100)
    private String note;

    @Column(nullable = false) private int received;
    @Column(nullable = false) private int applied;
    @Column(nullable = false) private int duplicate;
    @Column(nullable = false) private int unmapped;
    @Column(nullable = false) private int rejected;
    @Column(nullable = false) private int existing;
    @Column(nullable = false) private int invalid;

    @Column(name = "duration_ms", nullable = false)
    private int durationMs;
}
