package com.bosskin.service.attendance;

import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.setting.HrmUserPrefs;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import com.bosskin.service.notification.PushService;

/**
 * Báo quản lý trực tiếp khi nhân viên check-in trễ / check-out sớm (V33). Quản lý tự bật ở Thông báo → Cài đặt
 * (users.notif_late_alert / notif_early_leave_alert). Lỗi gửi không làm hỏng việc chấm công.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AttendanceAlertService {

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final UserRepository userRepository;
    private final PushService pushService;
    private final com.bosskin.repository.setting.HrmUserPrefsRepository prefsRepository;

    /** Trả true nếu đã gửi cho quản lý (để không gửi thêm thông báo check-in chung cho cùng lượt chấm). */
    public boolean lateCheckIn(Employee employee, LocalDateTime at, LocalDateTime shiftStart) {
        long minutes = Duration.between(shiftStart, at).toMinutes();
        return alert(employee, HrmUserPrefs::isNotifLateAlert, "ATTENDANCE_LATE", "push.late.title", "push.late.body",
            employee.getFullName(), at.format(HM), shiftStart.format(HM), String.valueOf(Math.max(minutes, 1)));
    }

    /** Trả true nếu đã gửi cho quản lý (để không gửi thêm thông báo check-out chung cho cùng lượt chấm). */
    public boolean earlyCheckOut(Employee employee, LocalDateTime at, LocalDateTime shiftEnd) {
        long minutes = Duration.between(at, shiftEnd).toMinutes();
        return alert(employee, HrmUserPrefs::isNotifEarlyLeaveAlert, "ATTENDANCE_EARLY", "push.early.title", "push.early.body",
            employee.getFullName(), at.format(HM), shiftEnd.format(HM), String.valueOf(Math.max(minutes, 1)));
    }

    /** Mỗi lần nhân viên check-in (V105): quản lý trực tiếp đã bật thì nhận báo. */
    public void checkIn(Employee employee, LocalDateTime at) {
        alert(employee, HrmUserPrefs::isNotifCheckInAlert, "ATTENDANCE_CHECK_IN", "push.checkin.title", "push.checkin.body",
            employee.getFullName(), at.format(HM));
    }

    /** Mỗi lần nhân viên check-out (V105): quản lý trực tiếp đã bật thì nhận báo. */
    public void checkOut(Employee employee, LocalDateTime at) {
        alert(employee, HrmUserPrefs::isNotifCheckOutAlert, "ATTENDANCE_CHECK_OUT", "push.checkout.title", "push.checkout.body",
            employee.getFullName(), at.format(HM));
    }

    private boolean alert(Employee employee, java.util.function.Predicate<HrmUserPrefs> wanted, String type, String titleKey, String bodyKey, Object... args) {
        try {
            Employee manager = employee.getManager();
            if (manager == null || manager.getStatus() == Employee.Status.INACTIVE) return false;
            var target = userRepository.findByEmployeeId(manager.getId())
                .filter(u -> u.isEnabled() && prefsRepository.findById(u.getId()).map(wanted::test).orElse(false));
            if (target.isEmpty()) return false;
            var u = target.get();
            var loc = com.bosskin.i18n.AppText.localeOf(u.getLanguage());
            pushService.notifyUser(u, type, com.bosskin.i18n.AppText.msgIn(loc, titleKey),
                com.bosskin.i18n.AppText.msgIn(loc, bodyKey, args),
                Map.of("employeeId", String.valueOf(employee.getId())));
            return true;
        } catch (RuntimeException ex) {
            log.warn("Không gửi được báo {} cho quản lý của NV {}: {}", type, employee.getId(), ex.getMessage());
            return false;
        }
    }
}
