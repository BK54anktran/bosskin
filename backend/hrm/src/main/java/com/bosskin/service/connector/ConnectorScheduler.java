package com.bosskin.service.connector;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import com.bosskin.service.timeclock.TimeclockSyncLogService;

/**
 * Việc nền của nền tảng kết nối (V62): mỗi 30 giây gọi các máy kiểu thăm dò tới hạn. Mỗi máy chạy trên một luồng riêng của nhóm luồng nhỏ ở đây — một máy
 * chậm không giữ luồng lập lịch chung (còn dùng cho báo vắng / quên check-out…). Tắt bằng {@code app.timeclock.pull.enabled=false}.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.timeclock.pull.enabled", havingValue = "true", matchIfMissing = true)
public class ConnectorScheduler {

    private final ConnectorRuntime runtime;
    private final StreamManager streams;
    private final com.bosskin.service.timeclock.TimeclockSyncLogService syncLog;
    private final AtomicInteger seq = new AtomicInteger();
    private final ExecutorService pool = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "timeclock-pull-" + seq.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    @Scheduled(fixedDelay = 30_000, initialDelay = 60_000)
    public void pollDue() {
        runtime.pollDue(pool);
    }

    @Scheduled(fixedDelay = StreamManager.TICK_SECONDS * 1000L, initialDelay = 45_000)
    public void streamTick() {
        streams.tick();
    }

    /** Dọn nhật ký đồng bộ quá hạn giữ (V63), mỗi ngày 03:20. */
    @Scheduled(cron = "0 20 3 * * *")
    public void purgeSyncLogs() {
        syncLog.purgeOld();
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }
}
