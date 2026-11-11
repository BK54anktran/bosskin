package com.bosskin.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * Chiếm lượt cho việc nền khi chạy NHIỀU bản API cùng lúc: mỗi cặp (job_key, run_key) chỉ MỘT bản chiếm được.
 * Dùng cho việc gửi thông báo / tác vụ không thể làm hai lần mà dữ liệu nghiệp vụ không có dấu "đã làm" riêng
 * (nếu có cột "đã gửi lúc" riêng trên bản ghi nghiệp vụ thì dùng {@code UPDATE … WHERE cột IS NULL} thay vì bảng này).
 *
 * <p>Chiếm = {@code INSERT IGNORE} vào {@code job_run_claims} trong giao dịch riêng, commit ngay (bản khác thấy liền,
 * không phụ thuộc giao dịch ngoài). Chiếm trước rồi mới làm: nếu bản chiếm được chết giữa chừng thì lượt đó không làm bù
 * (cùng đánh đổi với các lệnh {@code UPDATE … WHERE cột IS NULL} ở module nghiệp vụ) — vì vậy KHÔNG dùng cho việc đồng bộ trạng thái cần chạy lại.
 * {@code run_key} do nơi gọi chọn (thường kèm ngày / id công ty) và ≤ 160 ký tự.
 */
@Slf4j
@Service
public class JobClaimService {

    static final int KEEP_DAYS = 60;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public JobClaimService(JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** @return true nếu bản này chiếm được lượt (được làm), false nếu bản khác / lượt trước đã chiếm. */
    public boolean tryClaim(String jobKey, String runKey) {
        Integer n = tx.execute(s -> jdbc.update(
            "INSERT IGNORE INTO job_run_claims (job_key, run_key, claimed_at) VALUES (?, ?, ?)",
            jobKey, runKey, Timestamp.valueOf(LocalDateTime.now())));
        return n != null && n == 1;
    }

    /** Dọn dòng chiếm lượt cũ (idempotent, nhiều bản cùng chạy cũng không sao). */
    @Scheduled(cron = "0 50 3 * * *")
    public void purgeOld() {
        try {
            int n = jdbc.update("DELETE FROM job_run_claims WHERE claimed_at < ?",
                Timestamp.valueOf(LocalDateTime.now().minusDays(KEEP_DAYS)));
            if (n > 0) log.info("Đã dọn {} dòng chiếm lượt việc nền cũ", n);
        } catch (RuntimeException e) {
            log.warn("Không dọn được job_run_claims: {}", e.getClass().getSimpleName());
        }
    }
}
