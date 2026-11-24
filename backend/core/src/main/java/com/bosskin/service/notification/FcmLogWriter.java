package com.bosskin.service.notification;

import com.bosskin.entity.notification.FcmNotificationLog;
import com.bosskin.repository.notification.FcmNotificationLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ghi {@code fcm_notification_logs} cho {@link FcmGateway}. Giao dịch RIÊNG (REQUIRES_NEW): giao dịch của chức năng gọi có hoàn lại
 * thì nhật ký gửi vẫn còn — tin đã đi lên FCM rồi thì không rút lại được. Lỗi ghi nhật ký chỉ cảnh báo, không làm hỏng việc gửi.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FcmLogWriter {

    /** Nhật ký giữ tối đa chừng này ngày. */
    private static final int KEEP_DAYS = 90;

    private final FcmNotificationLogRepository logs;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(FcmNotificationLog row) {
        try {
            logs.save(row);
        } catch (RuntimeException e) {
            log.warn("Không ghi được nhật ký gửi FCM: {}", e.getClass().getSimpleName());
        }
    }

    /** Dọn nhật ký cũ hơn {@value #KEEP_DAYS} ngày (xoá theo mốc thời gian nên chạy nhiều bản API cùng lúc vẫn an toàn). */
    @Scheduled(cron = "0 25 3 * * *")
    public void purgeOld() {
        int n = logs.deleteOlderThan(com.bosskin.core.CompanyZone.now().minusDays(KEEP_DAYS));
        if (n > 0) log.info("Đã dọn {} dòng nhật ký gửi FCM cũ", n);
    }
}
