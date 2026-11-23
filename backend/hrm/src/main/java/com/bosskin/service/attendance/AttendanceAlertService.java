package com.bosskin.service.attendance;

import com.bosskin.entity.attendance.Attendance;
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
    public boolean lateCheckIn(Employee employee, Attendance attendance, LocalDateTime at, LocalDateTime shiftStart) {
        long minutes = Duration.between(shiftStart, at).toMinutes();
        return alert(employee, attendance, true, HrmUserPrefs::isNotifLateAlert, "ATTENDANCE_LATE", "push.late.title", "push.late.body",
            employee.getFullName(), at.format(HM), shiftStart.format(HM), String.valueOf(Math.max(minutes, 1)));
    }

    /** Trả true nếu đã gửi cho quản lý (để không gửi thêm thông báo check-out chung cho cùng lượt chấm). */
    public boolean earlyCheckOut(Employee employee, Attendance attendance, LocalDateTime at, LocalDateTime shiftEnd) {
        long minutes = Duration.between(at, shiftEnd).toMinutes();
        return alert(employee, attendance, false, HrmUserPrefs::isNotifEarlyLeaveAlert, "ATTENDANCE_EARLY", "push.early.title", "push.early.body",
            employee.getFullName(), at.format(HM), shiftEnd.format(HM), String.valueOf(Math.max(minutes, 1)));
    }

    /** Mỗi lần nhân viên check-in (V105): quản lý trực tiếp đã bật thì nhận báo. */
    public void checkIn(Employee employee, Attendance attendance, LocalDateTime at) {
        alert(employee, attendance, true, HrmUserPrefs::isNotifCheckInAlert, "ATTENDANCE_CHECK_IN", "push.checkin.title", "push.checkin.body",
            employee.getFullName(), at.format(HM), locationSuffix(employee, attendance, true));
    }

    /** Mỗi lần nhân viên check-out (V105): quản lý trực tiếp đã bật thì nhận báo. */
    public void checkOut(Employee employee, Attendance attendance, LocalDateTime at) {
        alert(employee, attendance, false, HrmUserPrefs::isNotifCheckOutAlert, "ATTENDANCE_CHECK_OUT", "push.checkout.title", "push.checkout.body",
            employee.getFullName(), at.format(HM), locationSuffix(employee, attendance, false));
    }

    /**
     * Vị trí lúc chấm để ghép vào nội dung: " · tại <địa điểm đã lưu>" hoặc " · <vĩ độ, kinh độ>"; rỗng khi chấm tay / không có toạ độ
     * hoặc công ty tắt "Hiện vị trí lúc chấm" (cùng quy tắc với bảng công).
     */
    static String locationSuffix(Employee employee, Attendance attendance, boolean in) {
        if (attendance == null || !com.bosskin.core.HrmCompany.of(employee.getCompany()).isShowPunchLocation()) return "";
        Double lat = in ? attendance.getCheckInLatitude() : attendance.getCheckOutLatitude();
        Double lng = in ? attendance.getCheckInLongitude() : attendance.getCheckOutLongitude();
        if (lat == null || lng == null) return "";
        var saved = in ? attendance.getCheckInLocation() : attendance.getCheckOutLocation();
        if (saved != null && saved.getName() != null && !saved.getName().isBlank()) return " · " + saved.getName();
        return String.format(java.util.Locale.ROOT, " · %.5f, %.5f", lat, lng);
    }

    /** Dữ liệu kèm thông báo để bấm vào mở đúng chi tiết lượt chấm: nhân viên, ngày công, vào / ra, mã dòng công. */
    private static Map<String, String> data(Employee employee, Attendance attendance, boolean in) {
        var m = new java.util.LinkedHashMap<String, String>();
        m.put("employeeId", String.valueOf(employee.getId()));
        m.put("kind", in ? "in" : "out");
        if (attendance != null) {
            if (attendance.getDate() != null) m.put("date", attendance.getDate().toString());
            if (attendance.getId() != null) m.put("attendanceId", String.valueOf(attendance.getId()));
            if (attendance.getDate() != null) m.put(com.bosskin.hrm.NotificationRoutes.KEY,
                com.bosskin.hrm.NotificationRoutes.attendance(employee.getId(), attendance.getDate(), in ? "in" : "out"));
        }
        return m;
    }

    private boolean alert(Employee employee, Attendance attendance, boolean in, java.util.function.Predicate<HrmUserPrefs> wanted, String type, String titleKey, String bodyKey, Object... args) {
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
                data(employee, attendance, in));
            return true;
        } catch (RuntimeException ex) {
            log.warn("Không gửi được báo {} cho quản lý của NV {}: {}", type, employee.getId(), ex.getMessage());
            return false;
        }
    }
}
