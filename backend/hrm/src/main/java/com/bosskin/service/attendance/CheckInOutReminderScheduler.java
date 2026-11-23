package com.bosskin.service.attendance;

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
import com.bosskin.service.shift.ShiftPushService;
import com.bosskin.service.notification.PushService;

@Component
@RequiredArgsConstructor
@Slf4j
public class CheckInOutReminderScheduler {

    private final UserHrmRepository userRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final ShiftPushService shiftPushService;
    private final PushService pushService;
    private final com.bosskin.repository.setting.HrmUserPrefsRepository prefsRepository;

    private final java.time.Clock clock;

    /** Nhắc check-out tối đa trong khoảng này sau mốc nhắc (tránh gửi bù hàng loạt khi khởi động lại). */
    private static final long CHECK_OUT_GRACE_MINUTES = 30;

    /**
     * Nhắc check-in trước giờ vào ca và nhắc check-out sau giờ ra ca (O2).
     * So theo KHOẢNG thời gian tuyệt đối thay vì so khớp đúng phút — vòng chạy trễ hay
     * bị bỏ lỡ một phút vẫn gửi được; ca qua đêm tính giờ ra ca vào ngày hôm sau.
     * Mỗi phân ca chỉ nhắc một lần nhờ checkIn/OutNotifSentAt, chiếm bằng UPDATE có điều kiện (an toàn khi chạy nhiều bản API).
     */
    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void sendCheckInOutReminders() {
        List<User> users = userRepository
                .findAllWithDeviceAndCheckInOutNotif();
        if (users.isEmpty()) return;

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        for (User user : users) {
            if (user.getEmployeeId() == null) continue;
            if (user.getCompany() != null && !user.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.SHIFT_REMINDER)) continue;
            Integer minutesPref = prefsRepository.findById(user.getId()).map(com.bosskin.entity.setting.HrmUserPrefs::getCheckInOutNotifMinutes).orElse(null);
            if (minutesPref == null) continue;
            int minutes = minutesPref;

            for (LocalDate day : List.of(today.minusDays(1), today, today.plusDays(1))) {
                for (ShiftAssignment sa : shiftAssignmentRepository.findByEmployeeIdAndWorkDate(user.getEmployeeId(), day)) {
                    if (sa.isDeleted()) continue;
                    LocalTime startT = sa.effectiveStartTime();
                    LocalTime endT = sa.effectiveEndTime();
                    if (startT == null || endT == null) continue;
                    LocalDateTime start = day.atTime(startT);
                    LocalDateTime end = endT.isAfter(startT) ? day.atTime(endT) : day.plusDays(1).atTime(endT);
                    String name = sa.getSnapshotName() != null ? sa.getSnapshotName() : com.bosskin.i18n.AppText.msgIn(com.bosskin.i18n.AppText.localeOf(user.getLanguage()), "shift.defaultName");

                    if (sa.getCheckInNotifSentAt() == null
                            && !now.isBefore(start.minusMinutes(minutes)) && now.isBefore(start)) {
                        if (shiftAssignmentRepository.claimCheckInNotif(sa.getId(), now) == 1) { // bản API khác đã nhắc thì bỏ qua
                            pushDevices(user, name, startT, day, true);
                        }
                    }
                    LocalDateTime remindOut = end.plusMinutes(minutes);
                    if (sa.getCheckOutNotifSentAt() == null
                            && !now.isBefore(remindOut) && now.isBefore(remindOut.plusMinutes(CHECK_OUT_GRACE_MINUTES))) {
                        if (shiftAssignmentRepository.claimCheckOutNotif(sa.getId(), now) == 1) {
                            pushDevices(user, name, endT, day, false);
                        }
                    }
                }
            }
        }
    }

    /** Ghi hộp thư một lần rồi đẩy tới thiết bị của tài khoản. */
    private void pushDevices(User user, String shiftName, LocalTime time, LocalDate day, boolean isCheckIn) {
        String[] text = ShiftPushService.checkInOutText(user.getLanguage(), shiftName, time, isCheckIn);
        pushService.send(user.getId(), isCheckIn ? "CHECK_IN_REMINDER" : "CHECK_OUT_REMINDER", text[0], text[1],
            com.bosskin.hrm.NotificationRoutes.withRoute(isCheckIn ? "CHECK_IN_REMINDER" : "CHECK_OUT_REMINDER", java.util.Map.of("workDate", day.toString(), "shiftTime", time.toString())),
            token -> shiftPushService.sendCheckInOutNotif(token, user.getId(), user.getLanguage(), shiftName, time, day, isCheckIn));
    }
}
