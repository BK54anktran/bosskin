package com.bosskin.service.shift;

import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.account.User;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.repository.employee.UserHrmRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import com.bosskin.service.notification.FcmService;
import com.bosskin.service.notification.PushService;

@Component
@RequiredArgsConstructor
@Slf4j
public class ShiftReminderScheduler {

    private final UserHrmRepository userRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final ShiftPushService shiftPushService;
    private final PushService pushService;
    private final com.bosskin.repository.setting.HrmUserPrefsRepository prefsRepository;
    private final java.time.Clock clock;

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void sendShiftReminders() {
        List<User> users = userRepository.findAllWithDeviceAndShiftReminder();
        if (users.isEmpty()) return;

        try {
        for (User user : users) {
            if (user.getEmployeeId() == null) continue;
            // V32: giờ nhắc theo múi giờ của công ty người nhận
            java.time.ZoneId zone = com.bosskin.core.CompanyZone.parseOrDefault(
                user.getCompany() != null ? user.getCompany().getTimezone() : null);
            java.time.Clock zoneClock = clock.withZone(zone); // bean Clock: prod = đồng hồ hệ thống, test = đồng hồ giả
            com.bosskin.core.CompanyZone.set(zone); // FcmService tính số phút còn lại theo cùng múi giờ
            LocalDate today = LocalDate.now(zoneClock);
            LocalTime nowMinute = LocalTime.now(zoneClock).truncatedTo(ChronoUnit.MINUTES);
            if (user.getCompany() != null && !user.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.SHIFT_REMINDER)) continue;
            Integer minutesPref = prefsRepository.findById(user.getId()).map(com.bosskin.entity.setting.HrmUserPrefs::getShiftReminderMinutes).orElse(null);
            if (minutesPref == null) continue;
            int minutes = minutesPref;
            LocalTime targetShiftStart = nowMinute.plusMinutes(minutes);

            List<ShiftAssignment> assignments = shiftAssignmentRepository
                .findForReminder(user.getEmployeeId(), today, nowMinute, targetShiftStart);

            for (ShiftAssignment sa : assignments) {
                LocalTime effectiveStart = sa.getCustomStartTime() != null
                    ? sa.getCustomStartTime()
                    : sa.getSnapshotStartTime();
                if (effectiveStart == null) continue;

                // Nhiều bản API: chỉ bản chiếm được dấu "đã nhắc" mới gửi (giao dịch riêng, xem claimShiftReminder)
                if (shiftAssignmentRepository.claimShiftReminder(sa.getId(), com.bosskin.core.CompanyZone.now()) != 1) continue;

                String shiftName = sa.getSnapshotName() != null
                    ? sa.getSnapshotName()
                    : com.bosskin.i18n.AppText.msgIn(com.bosskin.i18n.AppText.localeOf(user.getLanguage()), "shift.customName");

                String[] text = ShiftPushService.shiftReminderText(user.getLanguage(), shiftName, effectiveStart);
                final LocalTime start = effectiveStart;
                // Hộp thư + đẩy đi cùng một cửa; tin cho từng thiết bị do nhân sự dựng (kèm nhật ký fcm_notification_logs)
                pushService.send(user.getId(), "SHIFT_REMINDER", text[0], text[1],
                    com.bosskin.hrm.NotificationRoutes.withRoute("SHIFT_REMINDER", java.util.Map.of("workDate", today.toString(), "startTime", start.toString())),
                    token -> shiftPushService.sendShiftReminder(token, user.getId(), user.getLanguage(), shiftName, start, today, minutes));
            }
        }
        } finally {
            com.bosskin.core.CompanyZone.clear();
        }
    }
}
