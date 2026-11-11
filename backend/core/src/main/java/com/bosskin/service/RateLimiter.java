package com.bosskin.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

/**
 * Giới hạn tần suất dùng chung giữa các bản API (cửa sổ trượt, lưu ở {@code rate_limit_hits}, V77).
 * Ghi trong giao dịch riêng nên giao dịch ngoài bị huỷ cũng không xoá dấu đã đếm. Đếm rồi mới ghi nên hai bản
 * cùng lúc có thể vượt ngưỡng đúng bằng số bản đang chạy — chấp nhận được cho chống lạm dụng (không dùng cho hạn mức tiền).
 */
@Slf4j
@Service
public class RateLimiter {

    private static final int KEEP_HOURS = 6;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public RateLimiter(JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** @return true nếu còn trong hạn mức (và đã ghi lượt này); false nếu {@code bucket} đã đủ {@code max} lượt trong {@code windowSeconds}. */
    public boolean tryAcquire(String bucket, int max, long windowSeconds) {
        String b = bucket.length() > 160 ? bucket.substring(0, 160) : bucket;
        Boolean ok = tx.execute(s -> {
            LocalDateTime now = LocalDateTime.now();
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM rate_limit_hits WHERE bucket = ? AND hit_at > ?",
                Integer.class, b, now.minusSeconds(windowSeconds));
            if (n != null && n >= max) return false;
            jdbc.update("INSERT INTO rate_limit_hits (bucket, hit_at) VALUES (?, ?)", b, now);
            return true;
        });
        return Boolean.TRUE.equals(ok);
    }

    /** Dọn lượt cũ (idempotent). */
    @Scheduled(cron = "0 55 3 * * *")
    public void purgeOld() {
        try {
            int n = jdbc.update("DELETE FROM rate_limit_hits WHERE hit_at < ?", LocalDateTime.now().minusHours(KEEP_HOURS));
            if (n > 0) log.info("Đã dọn {} lượt giới hạn tần suất cũ", n);
        } catch (RuntimeException e) {
            log.warn("Không dọn được rate_limit_hits: {}", e.getClass().getSimpleName());
        }
    }
}
