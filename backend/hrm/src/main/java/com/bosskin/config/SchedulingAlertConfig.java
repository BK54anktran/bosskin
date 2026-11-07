package com.bosskin.config;

import com.bosskin.service.notify.AlertService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Bộ lập lịch cho {@code @Scheduled}: giữ hành vi mặc định của Spring Boot (một luồng, lỗi chỉ ghi log và việc lặp vẫn chạy tiếp)
 * nhưng việc nào ném lỗi ra ngoài thì còn báo cho đội BossKin qua {@link AlertService#jobFailed} (mỗi việc tối đa một tin mỗi giờ).
 * Việc tự bắt lỗi bên trong (chỉ {@code log.warn}) không qua đây.
 */
@Slf4j
@Configuration
public class SchedulingAlertConfig {

    @Bean(name = "taskScheduler")
    public ThreadPoolTaskScheduler taskScheduler(AlertService alerts) {
        ThreadPoolTaskScheduler s = new ThreadPoolTaskScheduler();
        s.setPoolSize(1);
        s.setThreadNamePrefix("scheduling-");
        s.setErrorHandler(t -> {
            log.error("Lỗi không xử lý trong việc nền", t);
            alerts.jobFailed(AlertService.firstAppFrame(t), t);
        });
        return s;
    }
}
