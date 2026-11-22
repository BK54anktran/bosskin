package com.bosskin.service.shift;

import com.bosskin.entity.shift.FcmNotificationLog;
import com.bosskin.repository.shift.FcmNotificationLogRepository;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.ApsAlert;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import com.bosskin.service.notification.FcmService;

/**
 * Thông báo đẩy của nhân sự: nhắc ca và nhắc check-in / check-out (kèm nhật ký {@code fcm_notification_logs}).
 * Tách khỏi {@link FcmService} (lõi, dùng chung mọi module) — lõi chỉ còn gửi tin chung; lỗi token chết vẫn do {@link FcmService#dropIfDead}.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ShiftPushService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final FcmNotificationLogRepository logRepository;
    private final FcmService fcmService;

    /** {tiêu đề, nội dung} của nhắc check-in / check-out (dùng chung cho đẩy và hộp thư). */
    public static String[] checkInOutText(String language, String shiftName, LocalTime shiftTime, boolean isCheckIn) {
        var loc = com.bosskin.i18n.AppText.localeOf(language);
        return new String[] {
            com.bosskin.i18n.AppText.msgIn(loc, isCheckIn ? "push.checkin.title" : "push.checkout.title"),
            com.bosskin.i18n.AppText.msgIn(loc, isCheckIn ? "push.checkin.body" : "push.checkout.body", shiftName, shiftTime.format(TIME_FMT))
        };
    }

    /** {tiêu đề, nội dung} của nhắc ca; số phút còn lại tính theo giờ công ty của request / job hiện tại. */
    public static String[] shiftReminderText(String language, String shiftName, LocalTime startTime) {
        var loc = com.bosskin.i18n.AppText.localeOf(language);
        long actualMinutes = ChronoUnit.MINUTES.between(
            com.bosskin.core.CompanyZone.time().truncatedTo(ChronoUnit.MINUTES), startTime);
        return new String[] {
            com.bosskin.i18n.AppText.msgIn(loc, "push.reminder.title"),
            com.bosskin.i18n.AppText.msgIn(loc, "push.reminder.body", shiftName, startTime.format(TIME_FMT), String.valueOf(actualMinutes))
        };
    }

    public void sendCheckInOutNotif(String fcmToken, Long userId, String language, String shiftName,
                                    LocalTime shiftTime, LocalDate workDate, boolean isCheckIn) {
        if (FirebaseApp.getApps().isEmpty()) return;

        String[] text = checkInOutText(language, shiftName, shiftTime, isCheckIn);
        String title = text[0];
        String body  = text[1];

        FcmNotificationLog.FcmNotificationLogBuilder entry = FcmNotificationLog.builder()
            .userId(userId)
            .fcmToken(fcmToken)
            .shiftName(shiftName)
            .shiftStart(shiftTime)
            .workDate(workDate)
            .minutesBefore(0)
            .sentAt(com.bosskin.core.CompanyZone.now());

        try {
            Message message = Message.builder()
                .setToken(fcmToken)
                // Android: chỉ gửi dạng data (không kèm AndroidNotification). App tự hiện thông báo có nút Check-in / Check-out
                // (notification_service.dart); kèm notification thì khi app chạy nền hệ thống hiện thêm một cái không nút → 2 thông báo.
                .setAndroidConfig(AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH)
                    .build())
                .setApnsConfig(ApnsConfig.builder()
                    .setAps(Aps.builder()
                        .setAlert(ApsAlert.builder()
                            .setTitle(title)
                            .setBody(body)
                            .build())
                        .setSound("default")
                        .build())
                    .build())
                .putData("type", isCheckIn ? "CHECK_IN_REMINDER" : "CHECK_OUT_REMINDER")
                .putData("title", title)
                .putData("body", body)
                .putData("workDate", workDate.toString())
                .putData("shiftTime", shiftTime.format(TIME_FMT))
                .build();
            FirebaseMessaging.getInstance().send(message);
            logRepository.save(entry.status("SUCCESS").build());
        } catch (FirebaseMessagingException e) {
            logRepository.save(entry.status("FAILED").errorMessage(e.getMessage()).build());
            fcmService.dropIfDead(fcmToken, e);
        }
    }

    public void sendShiftReminder(String fcmToken, Long userId, String language, String shiftName,
                                  LocalTime startTime, LocalDate workDate, int minutesBefore) {
        if (FirebaseApp.getApps().isEmpty()) return;
        String[] text = shiftReminderText(language, shiftName, startTime);
        String reminderTitle = text[0];

        FcmNotificationLog.FcmNotificationLogBuilder entry = FcmNotificationLog.builder()
            .userId(userId)
            .fcmToken(fcmToken)
            .shiftName(shiftName)
            .shiftStart(startTime)
            .workDate(workDate)
            .minutesBefore(minutesBefore)
            .sentAt(com.bosskin.core.CompanyZone.now());

        try {
            String body = text[1];
            Message message = Message.builder()
                .setToken(fcmToken)
                .setAndroidConfig(AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH)
                    .setNotification(AndroidNotification.builder()
                        .setTitle(reminderTitle)
                        .setBody(body)
                        .build())
                    .build())
                .setApnsConfig(ApnsConfig.builder()
                    .setAps(Aps.builder()
                        .setAlert(ApsAlert.builder()
                            .setTitle(reminderTitle)
                            .setBody(body)
                            .build())
                        .setSound("default")
                        .build())
                    .build())
                .putData("type", "SHIFT_REMINDER")
                .putData("title", reminderTitle)
                .putData("body", body)
                .putData("workDate", workDate.toString())
                .putData("startTime", startTime.format(TIME_FMT))
                .build();
            String msgId = FirebaseMessaging.getInstance().send(message);
            log.info("FCM sent → token={}... shift='{}' start={} msgId={}",
                fcmToken.substring(0, 10), shiftName, startTime.format(TIME_FMT), msgId);
            logRepository.save(entry.status("SUCCESS").build());
        } catch (FirebaseMessagingException e) {
            log.warn("FCM failed → token={}... shift='{}': {}",
                fcmToken.substring(0, 10), shiftName, e.getMessage());
            logRepository.save(entry.status("FAILED").errorMessage(e.getMessage()).build());
            fcmService.dropIfDead(fcmToken, e);
        }
    }
}
