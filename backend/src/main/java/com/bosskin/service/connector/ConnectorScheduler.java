package com.bosskin.service.connector;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Việc nền của nền tảng kết nối (V62): mỗi 30 giây gọi các máy kiểu thăm dò tới hạn. Mỗi máy chạy trên một luồng riêng của nhóm luồng nhỏ ở đây — một máy
 * chậm không giữ luồng lập lịch chung (còn dùng cho báo vắng / quên check-out…). Tắt bằng {@code app.timeclock.pull.enabled=false}.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.timeclock.pull.enabled", havingValue = "true", matchIfMissing = true)
public class ConnectorScheduler {

    private final ConnectorRuntime runtime;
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

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }
}
