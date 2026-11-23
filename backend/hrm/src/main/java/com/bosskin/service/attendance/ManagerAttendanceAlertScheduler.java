package com.bosskin.service.attendance;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.CompanyZone;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.leave.LeaveRequestRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.repository.employee.UserHrmRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.bosskin.service.attendance.AttendanceCalculationService;
import com.bosskin.service.notification.PushService;
import com.bosskin.service.calendar.WorkCalendarService;

/**
 * Việc nền báo quản lý trực tiếp về chấm công của nhân viên mà nhân viên không tự bấm gì (quản lý tự bật ở Thông báo → Cài đặt):
 * <ul>
 *   <li><b>Vắng</b> (V41, {@code ATTENDANCE_ABSENT}): quá giờ vào ca N phút mà chưa check-in.</li>
 *   <li><b>Quên check-out</b> (V42, {@code ATTENDANCE_MISSED_CHECKOUT}): đã check-in nhưng quá giờ ra ca N phút vẫn chưa check-out.</li>
 * </ul>
 * N riêng cho từng loại ({@code users.notif_absent_minutes} / {@code notif_missed_checkout_minutes}, 5–120, mặc định 15).
 *
 * <p>Mỗi phân ca được báo mỗi loại đúng MỘT lần: việc nền "chiếm" phân ca bằng {@code UPDATE … WHERE <cột đã báo> IS NULL}
 * (mỗi lần chiếm là một giao dịch riêng, commit ngay; hai loại dùng hai cột độc lập) và chỉ gửi khi chiếm được — nên khởi động lại
 * hay chạy nhiều instance cũng không gửi trùng. Đổi lại là "tối đa một lần": gửi lỗi sau khi đã chiếm thì không gửi bù.
 *
 * <p>Cố ý KHÔNG đặt {@code @Transactional} cho cả vòng quét: nếu giao dịch ngoài bị huỷ sau khi đã đẩy FCM thì dấu "đã báo"
 * bị mất và instance khác gửi lại; và cũng không nên giữ khoá dòng trong lúc gọi mạng.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ManagerAttendanceAlertScheduler {

    /** Chỉ báo trong khoảng này sau mốc "giờ + N" — khởi động lại hay bật công tắc muộn không báo dồn các ca đã quá lâu. */
    static final long WINDOW_MINUTES = 60;

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final UserHrmRepository userRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final AttendanceCalculationService calcSvc;
    private final WorkCalendarService workCalendarService;
    private final PushService pushService;
    private final com.bosskin.repository.setting.HrmUserPrefsRepository prefsRepository;
    private final Clock clock;

    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduledRun() {
        run();
    }

    /** Quét mọi quản lý đã bật báo vắng / quên check-out; trả số thông báo đã gửi. */
    public int run() {
        int sent = 0;
        for (User manager : userRepository.findAlertManagers()) {
            try {
                sent += alertManager(manager);
            } catch (RuntimeException ex) {
                log.warn("Không quét được báo chấm công cho quản lý (user {}): {}", manager.getId(), ex.getMessage());
            }
        }
        return sent;
    }

    private int alertManager(User manager) {
        Company company = manager.getCompany();
        if (company == null) return 0;
        var prefs = prefsRepository.findById(manager.getId()).orElse(null);
        if (prefs == null) return 0;
        // Công ty không cho nhân viên tự chấm công (nhập từ máy chấm công…) hoặc không dùng ca → ai cũng "chưa check-in / check-out", không được báo
        if (!company.hasFeature(CompanyFeatures.ATT_SELF) || !company.hasFeature(CompanyFeatures.SHIFT_BASIC)) return 0;

        ZoneId zone = CompanyZone.parseOrDefault(company.getTimezone());
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), zone);
        LocalDate today = now.toLocalDate();
        Locale loc = AppText.localeOf(manager.getLanguage());

        // Ca qua đêm / báo sau nửa đêm: phân ca của hôm qua vẫn có thể đang tới hạn
        List<ShiftAssignment> candidates = shiftAssignmentRepository
            .findManagedAssignments(manager.getEmployeeId(), today.minusDays(1), today);
        if (candidates.isEmpty()) return 0;
        WorkCalendarService.CalendarView calendar = workCalendarService.view(company.getId(), today.minusDays(1), today);

        int sent = 0;
        CompanyZone.set(zone); // PushService.record đóng dấu giờ theo múi giờ công ty
        try {
            for (ShiftAssignment sa : candidates) {
                if (sa.isFlexible()) continue;
                if (prefs.isNotifAbsentAlert() && sa.getAbsentAlertSentAt() == null) {
                    sent += tryAbsent(manager, loc, sa, now, calendar, prefs.effectiveAbsentMinutes());
                }
                if (prefs.isNotifMissedCheckoutAlert() && sa.getMissedCheckoutAlertSentAt() == null) {
                    sent += tryMissedCheckout(manager, loc, sa, now, prefs.effectiveMissedCheckoutMinutes());
                }
            }
        } finally {
            CompanyZone.clear();
        }
        return sent;
    }

    private int tryAbsent(User manager, Locale loc, ShiftAssignment sa, LocalDateTime now, WorkCalendarService.CalendarView calendar, int waitMinutes) {
        try {
            if (!isAbsent(sa, now, waitMinutes, calendar)) return 0;
            if (shiftAssignmentRepository.claimAbsentAlert(sa.getId(), now) != 1) return 0; // instance khác đã báo
            LocalDateTime start = sa.getWorkDate().atTime(sa.effectiveStartTime());
            send(manager, loc, sa, "ATTENDANCE_ABSENT", "push.absent.title", "push.absent.body", start, now);
            return 1;
        } catch (RuntimeException ex) {
            log.warn("Không gửi được báo vắng cho phân ca {}: {}", sa.getId(), ex.getMessage());
            return 0;
        }
    }

    private int tryMissedCheckout(User manager, Locale loc, ShiftAssignment sa, LocalDateTime now, int waitMinutes) {
        try {
            if (!isMissedCheckout(sa, now, waitMinutes)) return 0;
            if (shiftAssignmentRepository.claimMissedCheckoutAlert(sa.getId(), now) != 1) return 0;
            send(manager, loc, sa, "ATTENDANCE_MISSED_CHECKOUT", "push.missedout.title", "push.missedout.body", shiftEnd(sa), now);
            return 1;
        } catch (RuntimeException ex) {
            log.warn("Không gửi được báo quên check-out cho phân ca {}: {}", sa.getId(), ex.getMessage());
            return 0;
        }
    }

    /** Phân ca cố định đã quá giờ vào ca {@code waitMinutes} phút (trong cửa sổ báo), chưa check-in, không nghỉ lễ / phép. */
    private boolean isAbsent(ShiftAssignment sa, LocalDateTime now, int waitMinutes, WorkCalendarService.CalendarView calendar) {
        LocalTime startT = sa.effectiveStartTime();
        if (startT == null) return false;
        LocalDate date = sa.getWorkDate();
        LocalDateTime start = date.atTime(startT);
        LocalDateTime due = start.plusMinutes(waitMinutes);
        if (now.isBefore(due) || !now.isBefore(due.plusMinutes(WINDOW_MINUTES))) return false;
        LocalDateTime end = shiftEnd(sa);
        if (end != null && !now.isBefore(end)) return false; // hết ca rồi thì báo vắng không còn ý nghĩa
        if (calendar.isHolidayOff(date)) return false;
        if (onLeave(sa, startT, due.toLocalTime())) return false;
        return !checkedIn(sa);
    }

    /**
     * Phân ca cố định đã quá giờ ra ca {@code waitMinutes} phút (trong cửa sổ báo) mà có check-in chưa check-out.
     * Xét theo dữ liệu thô của các dòng công (chưa duyệt): có giờ vào (chấm hoặc sửa tay) và chưa có giờ ra. Không có check-in
     * nào thì đó là ca vắng, không phải quên check-out. Công đã duyệt thì quản lý đã xử lý nên không báo.
     */
    private boolean isMissedCheckout(ShiftAssignment sa, LocalDateTime now, int waitMinutes) {
        LocalDateTime end = shiftEnd(sa);
        if (end == null) return false;
        LocalDateTime due = end.plusMinutes(waitMinutes);
        if (now.isBefore(due) || !now.isBefore(due.plusMinutes(WINDOW_MINUTES))) return false;
        boolean open = false;
        for (Attendance a : attendanceRepository.findLiveByShiftAssignmentId(sa.getId())) {
            if (a.isApproved()) return false;
            boolean in = a.getCheckIn() != null || a.getOverrideCheckIn() != null;
            boolean out = a.getCheckOut() != null || a.getOverrideCheckOut() != null;
            if (out) return false;
            if (in) open = true;
        }
        return open;
    }

    /** Giờ kết thúc ca (ca qua đêm kết thúc vào ngày hôm sau); null nếu phân ca không có giờ ra. */
    private static LocalDateTime shiftEnd(ShiftAssignment sa) {
        LocalTime startT = sa.effectiveStartTime();
        LocalTime endT = sa.effectiveEndTime();
        if (startT == null || endT == null) return null;
        LocalDate date = sa.getWorkDate();
        return endT.isAfter(startT) ? date.atTime(endT) : date.plusDays(1).atTime(endT);
    }

    private boolean checkedIn(ShiftAssignment sa) {
        for (Attendance a : attendanceRepository.findLiveByShiftAssignmentId(sa.getId())) {
            if (calcSvc.isActuallyPresent(a)) return true;
        }
        return false;
    }

    /** Có đơn nghỉ đã duyệt phủ phân ca: nghỉ theo ngày; nghỉ theo giờ thì khung giờ nghỉ chạm [giờ vào ca, giờ vào ca + N]. */
    private boolean onLeave(ShiftAssignment sa, LocalTime shiftStart, LocalTime dueTime) {
        LocalDate date = sa.getWorkDate();
        for (LeaveRequest l : leaveRequestRepository.findApprovedByEmployeeAndDateRange(sa.getEmployee().getId(), date, date)) {
            if (l.getMode() != LeaveRequest.Mode.HOUR_RANGE) return true;
            if (l.getFromTime() == null || l.getToTime() == null) return true;
            if (l.getFromTime().isBefore(dueTime) || l.getFromTime().equals(dueTime)) {
                if (l.getToTime().isAfter(shiftStart)) return true;
            }
        }
        return false;
    }

    /** Gửi thông báo; {@code ref} là giờ ghi trong nội dung (giờ vào ca hoặc giờ ra ca), phút = quá {@code ref} bao lâu. */
    private void send(User manager, Locale loc, ShiftAssignment sa, String type, String titleKey, String bodyKey,
                      LocalDateTime ref, LocalDateTime now) {
        long minutes = Math.max(Duration.between(ref, now).toMinutes(), 1);
        String shiftName = sa.getSnapshotName() != null ? sa.getSnapshotName() : AppText.msgIn(loc, "shift.customName");
        pushService.notifyUser(manager, type,
            AppText.msgIn(loc, titleKey),
            AppText.msgIn(loc, bodyKey, sa.getEmployee().getFullName(), shiftName, ref.format(HM), String.valueOf(minutes)),
            com.bosskin.hrm.NotificationRoutes.withRoute(
                Map.of("employeeId", String.valueOf(sa.getEmployee().getId()), "workDate", sa.getWorkDate().toString()),
                com.bosskin.hrm.NotificationRoutes.attendance(sa.getEmployee().getId(), sa.getWorkDate(), null)));
    }
}
