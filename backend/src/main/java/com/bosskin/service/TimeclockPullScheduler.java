package com.bosskin.service;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Việc nền gọi vào các máy chấm công loại HTTP_PULL tới hạn (V61), mỗi 30 giây. Mỗi máy được gọi trên một luồng riêng của nhóm luồng nhỏ
 * ở đây — một máy chậm không giữ luồng lập lịch chung (còn dùng cho báo vắng / quên check-out…). Tắt bằng {@code app.timeclock.pull.enabled=false}.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.timeclock.pull.enabled", havingValue = "true", matchIfMissing = true)
public class TimeclockPullScheduler {

    private final TimeclockPullService pull;
    private final AtomicInteger seq = new AtomicInteger();
    private final ExecutorService pool = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "timeclock-pull-" + seq.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    @Scheduled(fixedDelay = 30_000, initialDelay = 60_000)
    public void run() {
        pull.pollDue(pool);
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }
}
