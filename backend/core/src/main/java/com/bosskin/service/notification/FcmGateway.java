package com.bosskin.service.notification;

import com.bosskin.entity.notification.FcmNotificationLog;
import com.bosskin.repository.notification.FcmTokenRepository;
import com.bosskin.util.AppJson;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Cửa DUY NHẤT từ máy chủ lên FCM. Mọi lượt gửi — thành công, lỗi, hay bị bỏ qua (chưa cấu hình Firebase, không có token) — đều được
 * ghi vào {@code fcm_notification_logs} NGAY TRONG cổng này, độc lập với chức năng gọi: chức năng chỉ dựng tin rồi nhờ cổng gửi,
 * không có đường nào gửi mà không để lại dấu vết. Nhờ đó thêm loại thông báo mới không phải nhớ ghi log.
 * <p>
 * Cổng không bao giờ ném lỗi ra ngoài (lỗi FCM trả về trong {@link Result}), và ghi log trong giao dịch riêng nên
 * giao dịch của chức năng gọi có hoàn lại cũng không mất dấu vết. FCM báo token chết thì gỡ token khỏi {@code fcm_tokens}.
 * Chỉ lớp này được gọi {@code FirebaseMessaging} (CI {@code tools/ci/check_fcm_gateway.py} chặn nơi khác).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FcmGateway {

    public static final String NOT_CONFIGURED = "NOT_CONFIGURED";
    public static final String NO_TOKEN = "NO_TOKEN";

    private final FcmTokenRepository tokenRepository;
    private final FcmLogWriter logWriter;

    /** Kết quả một lượt gửi. {@code errorCode}: mã FCM (UNREGISTERED…), {@code NOT_CONFIGURED}, {@code NO_TOKEN} hoặc {@code ERROR}. */
    public record Result(String status, String messageId, String errorCode) {
        public boolean ok() { return FcmNotificationLog.SUCCESS.equals(status); }
        public boolean skipped() { return FcmNotificationLog.SKIPPED.equals(status); }
    }

    /**
     * Gửi một tin tới MỘT thiết bị và ghi nhật ký.
     *
     * @param userId  chủ thiết bị (có thể null)
     * @param token   FCM token; trống thì không gọi FCM (ghi {@code SKIPPED / NO_TOKEN})
     * @param type    loại thông báo (khớp {@code type} trong hộp thư), tối đa 40 ký tự
     * @param title   tiêu đề, chỉ để ghi nhật ký
     * @param data    dữ liệu đi kèm, chỉ để ghi nhật ký (JSON, bỏ nếu quá dài)
     * @param message dựng tin, chỉ gọi khi thật sự gửi (token hợp lệ, Firebase đã cấu hình)
     */
    public Result send(Long userId, String token, String type, String title, Map<String, String> data, Supplier<Message> message) {
        LocalDateTime at = com.bosskin.core.CompanyZone.now();
        FcmNotificationLog.FcmNotificationLogBuilder entry = FcmNotificationLog.builder()
            .userId(userId).type(cut(type, 40)).title(cut(title, 200)).data(json(data))
            .tokenTail(token == null || token.isBlank() ? null : token.substring(Math.max(0, token.length() - 16)))
            .sentAt(at);

        if (!configured()) return finish(entry.status(FcmNotificationLog.SKIPPED).errorCode(NOT_CONFIGURED).build());
        if (token == null || token.isBlank()) return finish(entry.status(FcmNotificationLog.SKIPPED).errorCode(NO_TOKEN).build());

        long t0 = System.nanoTime();
        try {
            String id = transmit(message.get());
            return finish(entry.status(FcmNotificationLog.SUCCESS).messageId(cut(id, 200)).durationMs(ms(t0)).build());
        } catch (FirebaseMessagingException e) {
            MessagingErrorCode code = e.getMessagingErrorCode();
            boolean dropped = dropIfDead(token, code);
            return finish(entry.status(FcmNotificationLog.FAILED).errorCode(code != null ? code.name() : "ERROR")
                .errorMessage(cut(e.getMessage(), 500)).tokenDropped(dropped).durationMs(ms(t0)).build());
        } catch (RuntimeException e) { // dựng tin lỗi, mạng… — không để ném ra làm hỏng chức năng gọi
            return finish(entry.status(FcmNotificationLog.FAILED).errorCode("ERROR")
                .errorMessage(cut(e.getClass().getSimpleName() + ": " + e.getMessage(), 500)).durationMs(ms(t0)).build());
        }
    }

    /** Gọi FCM thật. Tách ra để test thay bằng bản giả. */
    protected String transmit(Message message) throws FirebaseMessagingException {
        return FirebaseMessaging.getInstance().send(message);
    }

    /** Máy chủ đã cấu hình Firebase chưa ({@code FIREBASE_SERVICE_ACCOUNT_JSON}). */
    protected boolean configured() {
        return !FirebaseApp.getApps().isEmpty();
    }

    /** FCM báo token không còn dùng được (gỡ app, đổi máy…) → gỡ khỏi DB để khỏi gửi mãi. */
    private boolean dropIfDead(String fcmToken, MessagingErrorCode code) {
        if (code != MessagingErrorCode.UNREGISTERED && code != MessagingErrorCode.SENDER_ID_MISMATCH) return false;
        try {
            int n = tokenRepository.deleteByToken(fcmToken);
            log.info("FCM token hết hiệu lực ({}), đã gỡ {} thiết bị", code, n);
            return n > 0;
        } catch (RuntimeException e) {
            log.warn("Không gỡ được token FCM hết hiệu lực: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private Result finish(FcmNotificationLog row) {
        try {
            logWriter.write(row);
        } catch (RuntimeException e) { // ví dụ giao dịch ghi bị đánh dấu hoàn lại — việc gửi đã xong, đừng làm hỏng chức năng gọi
            log.warn("Không ghi được nhật ký gửi FCM: {}", e.getClass().getSimpleName());
        }
        if (!FcmNotificationLog.SUCCESS.equals(row.getStatus()))
            log.info("FCM {} type={} user={} code={} {}", row.getStatus(), row.getType(), row.getUserId(), row.getErrorCode(),
                row.getErrorMessage() != null ? row.getErrorMessage() : "");
        return new Result(row.getStatus(), row.getMessageId(), row.getErrorCode());
    }

    private static String json(Map<String, String> data) {
        if (data == null || data.isEmpty()) return null;
        try {
            String s = AppJson.MAPPER.writeValueAsString(data);
            return s.length() <= 1000 ? s : null;
        } catch (JacksonException e) {
            return null;
        }
    }

    private static int ms(long t0) {
        return (int) ((System.nanoTime() - t0) / 1_000_000L);
    }

    private static String cut(String s, int max) {
        return s == null ? null : s.length() <= max ? s : s.substring(0, max);
    }
}
