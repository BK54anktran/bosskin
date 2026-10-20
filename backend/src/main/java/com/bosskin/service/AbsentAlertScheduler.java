package com.bosskin.service;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.CompanyZone;
import com.bosskin.entity.Attendance;
import com.bosskin.entity.Company;
import com.bosskin.entity.LeaveRequest;
import com.bosskin.entity.ShiftAssignment;
import com.bosskin.entity.User;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.AttendanceRepository;
import com.bosskin.repository.LeaveRequestRepository;
import com.bosskin.repository.ShiftAssignmentRepository;
import com.bosskin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Báo quản lý trực tiếp khi nhân viên VẮNG (V41): quá giờ vào ca N phút mà chưa check-in. Quản lý tự bật và chọn N ở
 * Thông báo → Cài đặt ({@code users.notif_absent_alert / notif_absent_minutes}); khác báo đi trễ ở chỗ nhân viên không phải bấm gì.
 *
 * <p>Mỗi phân ca được báo đúng MỘT lần: việc nền "chiếm" phân ca bằng {@code UPDATE … WHERE absent_alert_sent_at IS NULL}
 * (mỗi lần chiếm là một giao dịch riêng, commit ngay) và chỉ gửi khi chiếm được — nên khởi động lại hay chạy nhiều instance
 * cũng không gửi trùng. Đổi lại là "tối đa một lần": gửi lỗi sau khi đã chiếm thì không gửi bù.
 *
 * <p>Cố ý KHÔNG đặt {@code @Transactional} cho cả vòng quét: nếu giao dịch ngoài bị huỷ sau khi đã đẩy FCM thì dấu "đã báo"
 * bị mất và instance khác gửi lại; và cũng không nên giữ khoá dòng trong lúc gọi mạng.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AbsentAlertScheduler {

    /** Chỉ báo trong khoảng này sau mốc "giờ vào ca + N" — khởi động lại hay bật công tắc muộn không báo dồn các ca đã quá lâu. */
    static final long WINDOW_MINUTES = 60;

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final UserRepository userRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final AttendanceCalculationService calcSvc;
    private final WorkCalendarService workCalendarService;
    private final PushService pushService;
    private final Clock clock;

    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Ho_Chi_Minh")
    public void scheduledRun() {
        run();
    }

    /** Quét mọi quản lý đã bật báo vắng; trả số thông báo đã gửi. */
    public int run() {
        int sent = 0;
        for (User manager : userRepository.findAbsentAlertManagers()) {
            try {
                sent += alertManager(manager);
            } catch (RuntimeException ex) {
                log.warn("Không quét được báo vắng cho quản lý (user {}): {}", manager.getId(), ex.getMessage());
            }
        }
        return sent;
    }

    private int alertManager(User manager) {
        Company company = manager.getCompany();
        if (company == null) return 0;
        // Công ty không cho nhân viên tự chấm công (nhập từ máy chấm công…) hoặc không dùng ca → ai cũng "chưa check-in", không được báo
        if (!company.hasFeature(CompanyFeatures.ATT_SELF) || !company.hasFeature(CompanyFeatures.SHIFT_BASIC)) return 0;

        ZoneId zone = CompanyZone.parseOrDefault(company.getTimezone());
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), zone);
        LocalDate today = now.toLocalDate();
        int waitMinutes = manager.effectiveAbsentMinutes();
        Locale loc = AppText.localeOf(manager.getLanguage());

        // Ca qua đêm / báo sau nửa đêm: phân ca của hôm qua vẫn có thể đang tới hạn
        List<ShiftAssignment> candidates = shiftAssignmentRepository
            .findAbsentAlertCandidates(manager.getEmployeeId(), today.minusDays(1), today);
        if (candidates.isEmpty()) return 0;
        WorkCalendarService.CalendarView calendar = workCalendarService.view(company.getId(), today.minusDays(1), today);

        int sent = 0;
        CompanyZone.set(zone); // PushService.record đóng dấu giờ theo múi giờ công ty
        try {
            for (ShiftAssignment sa : candidates) {
                try {
                    if (!isAbsent(sa, now, waitMinutes, calendar)) continue;
                    if (shiftAssignmentRepository.claimAbsentAlert(sa.getId(), now) != 1) continue; // instance khác đã báo
                    send(manager, loc, sa, now);
                    sent++;
                } catch (RuntimeException ex) {
                    log.warn("Không gửi được báo vắng cho phân ca {}: {}", sa.getId(), ex.getMessage());
                }
            }
        } finally {
            CompanyZone.clear();
        }
        return sent;
    }

    /** Phân ca cố định đã quá giờ vào ca {@code waitMinutes} phút (trong cửa sổ báo), chưa check-in, không nghỉ lễ / phép. */
    private boolean isAbsent(ShiftAssignment sa, LocalDateTime now, int waitMinutes, WorkCalendarService.CalendarView calendar) {
        if (sa.isFlexible()) return false;
        LocalTime startT = sa.effectiveStartTime();
        if (startT == null) return false;
        LocalDate date = sa.getWorkDate();
        LocalDateTime start = date.atTime(startT);
        LocalDateTime due = start.plusMinutes(waitMinutes);
        if (now.isBefore(due) || !now.isBefore(due.plusMinutes(WINDOW_MINUTES))) return false;
        LocalTime endT = sa.effectiveEndTime();
        if (endT != null) {
            LocalDateTime end = endT.isAfter(startT) ? date.atTime(endT) : date.plusDays(1).atTime(endT);
            if (!now.isBefore(end)) return false; // hết ca rồi thì báo vắng không còn ý nghĩa
        }
        if (calendar.isHolidayOff(date)) return false;
        if (onLeave(sa, startT, due.toLocalTime())) return false;
        return !checkedIn(sa);
    }

    private boolean checkedIn(ShiftAssignment sa) {
        for (Attendance a : attendanceRepository.findLiveByShiftAssignmentId(sa.getId())) {
            if (calcSvc.isActuallyPresent(a)) return true;
        }
        return false;
    }

    /** Có đơn nghỉ đã duyệt phủ phân ca: nghỉ theo ngày; nghỉ theo giờ thì khung giờ nghỉ chạm khoảng [giờ vào ca, giờ vào ca + N]. */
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

    private void send(User manager, Locale loc, ShiftAssignment sa, LocalDateTime now) {
        LocalDateTime start = sa.getWorkDate().atTime(sa.effectiveStartTime());
        long minutes = Math.max(java.time.Duration.between(start, now).toMinutes(), 1);
        String shiftName = sa.getSnapshotName() != null ? sa.getSnapshotName() : AppText.msgIn(loc, "shift.customName");
        pushService.notifyUser(manager, "ATTENDANCE_ABSENT",
            AppText.msgIn(loc, "push.absent.title"),
            AppText.msgIn(loc, "push.absent.body", sa.getEmployee().getFullName(), shiftName, start.format(HM), String.valueOf(minutes)),
            Map.of("employeeId", String.valueOf(sa.getEmployee().getId()), "workDate", sa.getWorkDate().toString()));
    }
}
