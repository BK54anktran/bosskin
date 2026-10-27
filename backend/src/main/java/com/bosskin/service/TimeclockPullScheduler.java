package com.bosskin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Việc nền gọi vào các máy chấm công loại HTTP_PULL tới hạn (V61), mỗi 30 giây. Tắt bằng {@code app.timeclock.pull.enabled=false}. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.timeclock.pull.enabled", havingValue = "true", matchIfMissing = true)
public class TimeclockPullScheduler {

    private final TimeclockPullService pull;

    @Scheduled(fixedDelay = 30_000, initialDelay = 60_000)
    public void run() {
        pull.pollDue();
    }
}
