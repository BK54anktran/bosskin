package com.bosskin.service.notify;

import com.bosskin.i18n.AppText;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 * Cảnh báo vận hành cho đội BossKin (lỗi hệ thống, việc nền lỗi, sức khoẻ hệ thống, máy chấm công mất kết nối) qua {@link NotifyService}
 * (Discord / email theo định tuyến). Không bao giờ ném lỗi ra nơi gọi, có chống spam ({@link AlertThrottle}).
 * <p>
 * Nội dung cố ý chỉ gồm mã / đường dẫn / loại lỗi / mã request — <b>không</b> gửi thông điệp lỗi hay tham số truy vấn vì có thể
 * chứa dữ liệu khách (email, lương…). Chi tiết đầy đủ tra theo mã request ở log.
 */
@Service
public class AlertService {

    static final Duration ERROR_WINDOW = Duration.ofMinutes(5);
    static final Duration JOB_WINDOW = Duration.ofMinutes(60);

    private final NotifyService notify;
    private final AlertThrottle throttle;
    private final boolean enabled;
    private final String envLabel;

    public AlertService(NotifyService notify, AlertThrottle throttle,
                        @Value("${app.alerts.enabled:true}") boolean enabled,
                        @Value("${app.alerts.env-label:dev}") String envLabel) {
        this.notify = notify;
        this.throttle = throttle;
        this.enabled = enabled;
        this.envLabel = envLabel;
    }

    private static Locale vi() { return AppText.localeOf("vi"); }

    private static String t(String key, Object... args) { return AppText.msgIn(vi(), key, args); }

    /** Lỗi 500 chưa xử lý ở API. Gộp theo (loại lỗi, đường dẫn) trong 5 phút. */
    public void unhandledError(String method, String path, String requestId, Throwable ex) {
        if (!enabled) return;
        try {
            String type = ex.getClass().getName();
            int repeated = throttle.tryAcquire("err|" + type + "|" + method + " " + path, ERROR_WINDOW);
            if (repeated < 0) return;
            NotifyMessage.Builder b = NotifyMessage.of(NotifyTopics.SYSTEM_ERROR, "[" + envLabel + "] " + t("alert.error.title", method, path))
                .severity(NotifyMessage.Severity.ERROR)
                .field(t("alert.field.exception"), type)
                .field(t("alert.field.where"), firstAppFrame(ex))
                .field(t("alert.field.request_id"), requestId);
            if (repeated > 0) b.field(t("alert.field.repeated"), String.valueOf(repeated));
            notify.publish(b.build());
        } catch (RuntimeException ignored) {
            // cảnh báo không bao giờ được làm hỏng luồng xử lý lỗi
        }
    }

    /** Việc nền ném lỗi ra ngoài. Mỗi việc tối đa một tin mỗi giờ. */
    public void jobFailed(String job, Throwable ex) {
        if (!enabled) return;
        try {
            int repeated = throttle.tryAcquire("job|" + job, JOB_WINDOW);
            if (repeated < 0) return;
            NotifyMessage.Builder b = NotifyMessage.of(NotifyTopics.JOB_FAILED, "[" + envLabel + "] " + t("alert.job.title", job))
                .severity(NotifyMessage.Severity.ERROR)
                .field(t("alert.field.exception"), ex.getClass().getName())
                .field(t("alert.field.where"), firstAppFrame(ex));
            if (repeated > 0) b.field(t("alert.field.repeated"), String.valueOf(repeated));
            notify.publish(b.build());
        } catch (RuntimeException ignored) {
        }
    }

    /** Sức khoẻ hệ thống đổi trạng thái (gọi khi đã chắc: DOWN liên tiếp, hoặc hồi phục). */
    public void healthChanged(boolean up, String components, long downMinutes) {
        if (!enabled) return;
        try {
            NotifyMessage.Builder b = up
                ? NotifyMessage.of(NotifyTopics.OPS_HEALTH, "[" + envLabel + "] " + t("alert.health.up.title"))
                    .severity(NotifyMessage.Severity.INFO).field(t("alert.field.down_minutes"), String.valueOf(downMinutes))
                : NotifyMessage.of(NotifyTopics.OPS_HEALTH, "[" + envLabel + "] " + t("alert.health.down.title"))
                    .severity(NotifyMessage.Severity.ERROR).field(t("alert.field.components"), components);
            notify.publish(b.build());
        } catch (RuntimeException ignored) {
        }
    }

    /** Máy chấm công mất kết nối (OFFLINE / ERROR) hoặc đã kết nối lại. */
    public void timeclockChanged(boolean online, String company, String device, String status, long offlineMinutes) {
        if (!enabled) return;
        try {
            NotifyMessage.Builder b = NotifyMessage.of(NotifyTopics.TIMECLOCK_OFFLINE,
                    "[" + envLabel + "] " + t(online ? "alert.timeclock.back.title" : "alert.timeclock.offline.title", device))
                .severity(online ? NotifyMessage.Severity.INFO : NotifyMessage.Severity.WARN)
                .field(t("alert.field.company"), company)
                .field(t("alert.field.device"), device)
                .field(t("alert.field.status"), status);
            if (online) b.field(t("alert.field.down_minutes"), String.valueOf(offlineMinutes));
            notify.publish(b.build());
        } catch (RuntimeException ignored) {
        }
    }

    /** Dòng đầu tiên của stack thuộc mã BossKin (hoặc dòng đầu nếu không có), dạng {@code Lớp.phươngThức(File:dòng)}. */
    public static String firstAppFrame(Throwable ex) {
        StackTraceElement[] st = ex.getStackTrace();
        for (StackTraceElement e : st) {
            if (e.getClassName().startsWith("com.bosskin.")) return e.getClassName().substring("com.bosskin.".length()) + "." + e.getMethodName() + "(" + e.getFileName() + ":" + e.getLineNumber() + ")";
        }
        return st.length > 0 ? st[0].getClassName() + "." + st[0].getMethodName() : "?";
    }
}
