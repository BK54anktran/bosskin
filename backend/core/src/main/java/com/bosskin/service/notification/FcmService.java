package com.bosskin.service.notification;

import com.bosskin.repository.notification.FcmTokenRepository;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.ApsAlert;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class FcmService {

    /** Kênh thông báo ưu tiên cao app tạo sẵn (notification_service.dart: _channelId) — không ghi thì Android xếp vào kênh mặc định, không hiện nổi. */
    private static final String ANDROID_CHANNEL = "shift_reminders"; // purity-ok: tên kênh Android đã đăng ký ở app, đổi sẽ làm mất thông báo

    private final FcmTokenRepository tokenRepository;

    /** FCM báo token không còn dùng được (gỡ app, đổi máy…) → gỡ khỏi DB để khỏi gửi mãi (F10). */
    public void dropIfDead(String fcmToken, FirebaseMessagingException e) {
        MessagingErrorCode code = e.getMessagingErrorCode();
        if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.SENDER_ID_MISMATCH) {
            int n = tokenRepository.deleteByToken(fcmToken);
            log.info("FCM token hết hiệu lực ({}), đã gỡ {} thiết bị", code, n);
        }
    }

    /** Thông báo chung (Bước K: đơn chờ quản lý trực tiếp duyệt). Không ghi FcmNotificationLog (bảng cho nhắc ca). */
    public void sendSimple(String fcmToken, String title, String body, java.util.Map<String, String> data) {
        if (FirebaseApp.getApps().isEmpty() || fcmToken == null || fcmToken.isBlank()) return;
        try {
            Message.Builder b = Message.builder()
                .setToken(fcmToken)
                .setAndroidConfig(AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH)
                    .setNotification(AndroidNotification.builder().setTitle(title).setBody(body)
                        .setChannelId(ANDROID_CHANNEL).build())
                    .build())
                .setApnsConfig(ApnsConfig.builder()
                    .setAps(Aps.builder()
                        .setAlert(ApsAlert.builder().setTitle(title).setBody(body).build())
                        .setSound("default")
                        .build())
                    .build())
                .putData("title", title)
                .putData("body", body);
            if (data != null) data.forEach(b::putData);
            FirebaseMessaging.getInstance().send(b.build());
        } catch (FirebaseMessagingException e) {
            log.info("FCM gửi thông báo thất bại: {}", e.getMessage());
            dropIfDead(fcmToken, e);
        }
    }

    /**
     * Thông báo thử do người dùng bấm ở Hồ sơ → Cài đặt thông báo. Khác {@link #sendSimple}: báo lỗi rõ cho người gọi
     * (máy chủ chưa cấu hình Firebase, tài khoản chưa gắn thiết bị, FCM từ chối) thay vì im lặng.
     */
    public void sendTest(String fcmToken, String title, String body) {
        if (FirebaseApp.getApps().isEmpty())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "error.notification.not_configured");
        if (fcmToken == null || fcmToken.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.notification.no_device");
        try {
            FirebaseMessaging.getInstance().send(Message.builder()
                .setToken(fcmToken)
                .setAndroidConfig(AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH)
                    .setNotification(AndroidNotification.builder().setTitle(title).setBody(body)
                        .setChannelId(ANDROID_CHANNEL).build())
                    .build())
                .setApnsConfig(ApnsConfig.builder()
                    .setAps(Aps.builder()
                        .setAlert(ApsAlert.builder().setTitle(title).setBody(body).build())
                        .setSound("default")
                        .build())
                    .build())
                .putData("type", "TEST")
                .putData("title", title)
                .putData("body", body)
                .build());
        } catch (FirebaseMessagingException e) {
            log.info("FCM gửi thông báo thử thất bại: {}", e.getMessage());
            dropIfDead(fcmToken, e);
            MessagingErrorCode code = e.getMessagingErrorCode();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "error.notification.send_failed|" + (code != null ? code.name() : "UNKNOWN"));
        }
    }
}
