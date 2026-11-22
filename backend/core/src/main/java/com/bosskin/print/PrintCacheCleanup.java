package com.bosskin.print;

import com.bosskin.service.storage.DocumentStorageService;
import com.bosskin.service.JobClaimService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;

/** Dọn bộ nhớ đệm PDF ({@link PrintCacheService}) hằng ngày 04:10 giờ VN: xoá tệp quá {@code app.print.cache-days} ngày (mặc định 30). Chỉ một bản API chạy (chiếm lượt theo ngày). */
@Slf4j
@Component
@RequiredArgsConstructor
public class PrintCacheCleanup {

    private final DocumentStorageService storage;
    private final JobClaimService claims;
    @Value("${app.print.cache-days:30}")
    private int days;

    @Scheduled(cron = "${app.print.cache-cleanup-cron:0 10 4 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        if (!claims.tryClaim("print-cache-cleanup", LocalDate.now().toString())) return;
        int n = storage.purgePrintCache(Duration.ofDays(Math.max(1, days)));
        if (n > 0) log.info("Dọn bộ nhớ đệm PDF: xoá {} tệp quá {} ngày", n, days);
    }
}
