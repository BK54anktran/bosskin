package com.bosskin.service.timeclock;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import com.bosskin.service.storage.DocumentStorageService;
import com.bosskin.service.JobClaimService;

/**
 * Xoá ảnh chấm công quá hạn (V91): hằng ngày 03:50 giờ VN, mỗi công ty theo {@code companies.punch_photo_days} (kể cả khi đã tắt công tắc,
 * ảnh cũ vẫn hết hạn). Xoá HẲN tệp khỏi kho, đánh dấu sổ tệp đã xoá, bỏ khoá ở dòng công (dòng công giữ nguyên). Chỉ một bản API chạy (chiếm lượt theo ngày).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PunchPhotoCleanup {

    private static final int BATCH = 500;

    private final DocumentStorageService storage;
    private final JobClaimService claims;
    private final TransactionTemplate tx;
    private final Clock clock;

    @PersistenceContext EntityManager em;

    @Scheduled(cron = "${app.punch-photo.cleanup-cron:0 50 3 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void run() {
        LocalDate today = LocalDate.now(clock.withZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")));
        if (!claims.tryClaim("punch-photo-cleanup", today.toString())) return;
        int total = purge(today);
        if (total > 0) log.info("Dọn ảnh chấm công: xoá {} tệp quá hạn", total);
    }

    @SuppressWarnings("unchecked")
    int purge(LocalDate today) {
        List<Object[]> companies = em.createNativeQuery("SELECT id, punch_photo_days FROM companies WHERE purged_at IS NULL").getResultList();
        int total = 0;
        for (Object[] c : companies) {
            long companyId = ((Number) c[0]).longValue();
            LocalDate cutoff = today.minusDays(Math.max(7, ((Number) c[1]).intValue()));
            int n;
            do {
                n = purgeBatch(companyId, cutoff);
                total += n;
            } while (n >= BATCH);
        }
        return total;
    }

    @SuppressWarnings("unchecked")
    private int purgeBatch(long companyId, LocalDate cutoff) {
        Integer n = tx.execute(st -> {
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT a.id, a.check_in_photo_key, a.check_out_photo_key FROM attendances a JOIN employees e ON e.id = a.employee_id "
                        + "WHERE e.company_id = :c AND a.date < :d AND (a.check_in_photo_key IS NOT NULL OR a.check_out_photo_key IS NOT NULL) LIMIT " + BATCH)
                .setParameter("c", companyId).setParameter("d", cutoff).getResultList();
            int files = 0;
            for (Object[] r : rows) {
                for (int i = 1; i <= 2; i++) {
                    if (r[i] == null) continue;
                    String key = (String) r[i];
                    try {
                        storage.delete(key);
                    } catch (RuntimeException e) {
                        log.warn("Không xoá được ảnh chấm công {}: {}", key, e.getClass().getSimpleName());
                        continue;
                    }
                    em.createNativeQuery("UPDATE storage_files SET deleted_at = NOW(6) WHERE storage_key = :k AND deleted_at IS NULL")
                        .setParameter("k", key).executeUpdate();
                    files++;
                }
                em.createNativeQuery("UPDATE attendances SET check_in_photo_key = NULL, check_out_photo_key = NULL WHERE id = :id")
                    .setParameter("id", ((Number) r[0]).longValue()).executeUpdate();
            }
            return rows.size();
        });
        return n == null ? 0 : n;
    }
}
