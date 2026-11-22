package com.bosskin.service.ops;

import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.notify.AlertService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.health.actuate.endpoint.CompositeHealthDescriptor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockService;
import com.bosskin.service.JobClaimService;

/**
 * Việc nền 60 giây báo cho đội BossKin (kênh "Lỗi vận hành"): sức khoẻ DB / ổ đĩa đổi trạng thái và máy chấm công mất kết nối.
 * Chỉ báo khi ĐỔI trạng thái (không lặp lại mỗi phút): sức khoẻ DOWN hai lần liên tiếp mới báo (tránh chập chờn), có tin hồi phục;
 * máy chấm công từ ONLINE sang OFFLINE / ERROR, có tin kết nối lại. Máy chưa từng kết nối (NEVER) và máy đã tắt không báo.
 * <p>Việc này không phát hiện được "cả ứng dụng chết" (chính nó cũng chết) — cần thêm giám sát bên ngoài gọi {@code /actuator/health}.
 */
@Slf4j
@Service
public class OpsWatchdog {

    private final HealthEndpoint health;
    private final TimeclockDeviceRepository devices;
    private final AlertService alerts;
    private final boolean enabled;

    private int downStreak;
    private boolean downAnnounced;
    private LocalDateTime downSince;
    /** id máy → (đang mất kết nối từ lúc). Chỉ giữ máy đã báo mất kết nối. */
    private final Map<Long, LocalDateTime> offline = new HashMap<>();
    private boolean devicesPrimed;
    /** id máy → mốc "lần đồng bộ thành công cuối" lúc bắt đầu mất kết nối: khoá chung giữa các bản API để báo mất / có lại kết nối đúng một lần. */
    private final Map<Long, String> offlineKey = new HashMap<>();
    private final JobClaimService jobClaims;

    public OpsWatchdog(HealthEndpoint health, TimeclockDeviceRepository devices, AlertService alerts, JobClaimService jobClaims,
                       @Value("${app.alerts.watchdog-enabled:true}") boolean enabled) {
        this.health = health;
        this.devices = devices;
        this.alerts = alerts;
        this.jobClaims = jobClaims;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${app.alerts.watchdog-interval-ms:60000}", initialDelayString = "${app.alerts.watchdog-initial-delay-ms:120000}")
    public void run() {
        if (!enabled) return;
        checkHealth();
        checkTimeclocks();
    }

    void checkHealth() {
        boolean up;
        String failing = "";
        try {
            HealthDescriptor h = health.health();
            up = Status.UP.equals(h.getStatus());
            if (!up && h instanceof CompositeHealthDescriptor c) {
                failing = c.getComponents().entrySet().stream()
                    .filter(e -> !Status.UP.equals(e.getValue().getStatus()))
                    .map(e -> e.getKey() + "=" + e.getValue().getStatus().getCode())
                    .collect(Collectors.joining(", "));
            }
        } catch (RuntimeException e) {
            up = false;
            failing = e.getClass().getSimpleName();
        }
        if (up) {
            if (downAnnounced) {
                alerts.healthChanged(true, "", Duration.between(downSince, LocalDateTime.now()).toMinutes());
            }
            downStreak = 0; downAnnounced = false; downSince = null;
            return;
        }
        if (downStreak == 0) downSince = LocalDateTime.now();
        downStreak++;
        if (downStreak >= 2 && !downAnnounced) {
            downAnnounced = true;
            alerts.healthChanged(false, failing.isBlank() ? "?" : failing, 0);
        }
    }

    @Transactional(readOnly = true)
    public void checkTimeclocks() {
        List<TimeclockDevice> all;
        try {
            all = devices.findAllActiveWithCompany();
        } catch (RuntimeException e) {
            log.warn("Không đọc được danh sách máy chấm công: {}", e.getClass().getSimpleName());
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime sysNow = TimeclockPullService.sysNow();
        Map<Long, Boolean> seen = new HashMap<>();
        for (TimeclockDevice d : all) {
            String status = TimeclockService.statusOf(d, sysNow);
            seen.put(d.getId(), true);
            boolean bad = "OFFLINE".equals(status) || "ERROR".equals(status);
            boolean wasBad = offline.containsKey(d.getId());
            if (bad && !wasBad) {
                offline.put(d.getId(), now);
                // Khoá phải giống nhau ở mọi bản API và khác nhau giữa các lần mất kết nối: lần đồng bộ OK cuối, không có (máy đẩy lên)
                // thì lần cuối thấy máy; chưa từng thấy thì theo giờ. Khoá cố định "null" khiến lần mất kết nối sau không báo được nữa.
                String key = d.getLastSyncOkAt() != null ? String.valueOf(d.getLastSyncOkAt())
                    : d.getLastSeenAt() != null ? "seen@" + d.getLastSeenAt()
                    : "never@" + now.truncatedTo(java.time.temporal.ChronoUnit.HOURS);
                offlineKey.put(d.getId(), key);
                // lượt chạy đầu sau khi khởi động chỉ ghi nhớ trạng thái, không báo dồn các máy vốn đã mất kết nối từ trước.
                // Nhiều bản API cùng quan sát một máy: chỉ bản chiếm được khoá (máy, lần đồng bộ OK cuối) mới báo.
                if (devicesPrimed && jobClaims.tryClaim("timeclock-offline", d.getId() + ":down:" + key)) alerts.timeclockChanged(false, d.getCompany().getName(), d.getName(), status, 0);
            } else if (!bad && wasBad && "ONLINE".equals(status)) {
                LocalDateTime since = offline.remove(d.getId());
                String key = offlineKey.remove(d.getId());
                if (key != null && !jobClaims.tryClaim("timeclock-offline", d.getId() + ":up:" + key)) continue;
                alerts.timeclockChanged(true, d.getCompany().getName(), d.getName(), status, Duration.between(since, now).toMinutes());
            }
        }
        offline.keySet().removeIf(id -> !seen.containsKey(id));
        offlineKey.keySet().removeIf(id -> !seen.containsKey(id));   // máy bị tắt / xoá thì quên
        devicesPrimed = true;
    }
}
