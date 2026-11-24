package com.bosskin.service.notification;

import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.ApsAlert;
import com.google.firebase.messaging.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Dựng tin FCM dạng chung (có chữ hiện sẵn) rồi giao cho {@link FcmGateway} gửi — nhật ký gửi do cổng ghi, không phải nơi này.
 */
@Service
@RequiredArgsConstructor
public class FcmService {

    /** Kênh thông báo ưu tiên cao app tạo sẵn (notification_service.dart: _channelId) — không ghi thì Android xếp vào kênh mặc định, không hiện nổi. */
    private static final String ANDROID_CHANNEL = "shift_reminders"; // purity-ok: tên kênh Android đã đăng ký ở app, đổi sẽ làm mất thông báo

    private final FcmGateway gateway;

    /** Thông báo chung (vd. đơn chờ quản lý trực tiếp duyệt). Lỗi không ném ra — đã có trong nhật ký FCM. */
    public void sendSimple(Long userId, String fcmToken, String type, String title, String body, Map<String, String> data) {
        gateway.send(userId, fcmToken, type, title, data, () -> {
            Message.Builder b = base(fcmToken, title, body).putData("type", type);
            if (data != null) data.forEach(b::putData);
            return b.build();
        });
    }

    /**
     * Thông báo thử do người dùng bấm ở Hồ sơ → Cài đặt thông báo. Khác {@link #sendSimple}: báo lỗi rõ cho người gọi
     * (máy chủ chưa cấu hình Firebase, tài khoản chưa gắn thiết bị, FCM từ chối) thay vì im lặng.
     */
    public void sendTest(Long userId, String fcmToken, String title, String body) {
        FcmGateway.Result r = gateway.send(userId, fcmToken, "TEST", title, null, () -> base(fcmToken, title, body).putData("type", "TEST").build());
        if (r.ok()) return;
        if (FcmGateway.NOT_CONFIGURED.equals(r.errorCode()))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "error.notification.not_configured");
        if (FcmGateway.NO_TOKEN.equals(r.errorCode()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.notification.no_device");
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "error.notification.send_failed|" + r.errorCode());
    }

    private static Message.Builder base(String fcmToken, String title, String body) {
        return Message.builder()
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
    }
}
