package com.bosskin.service.attendance;

import com.bosskin.dto.attendance.AttendanceDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.bosskin.service.timeclock.TimeclockPunchService;

/**
 * Chọn ca và dòng công cho một lượt chấm vào / ra tại một thời điểm — dùng chung cho chấm công bằng app
 * ({@code AttendanceController}) và lượt quẹt từ máy chấm công ({@link TimeclockPunchService}), để hai nguồn
 * theo đúng một luật: khung chấm vào / ra của ca, ca qua đêm, ca linh hoạt, chấm không cần xếp ca (V25, V34).
 */
@Service
@RequiredArgsConstructor
public class AttendancePunchService {

    private final AttendanceRepository attendanceRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final AttendanceCalculationService calc;

    public record ShiftWindow(Long id, String name, String color, LocalTime startTime, LocalTime endTime,
                               int checkInBeforeMinutes, int checkInAfterMinutes,
                               int checkOutBeforeMinutes, int checkOutAfterMinutes) {
        public LocalTime checkInFrom() { return startTime.minusMinutes(checkInBeforeMinutes); }
        public LocalTime checkInTo() { return startTime.plusMinutes(checkInAfterMinutes); }
        public LocalTime checkOutFrom() { return endTime.minusMinutes(checkOutBeforeMinutes); }
        public LocalTime checkOutTo() { return endTime.plusMinutes(checkOutAfterMinutes); }

        public AttendanceDTO.ShiftInfo toDto() {
            return AttendanceDTO.ShiftInfo.builder()
                .id(id)
                .name(name)
                .color(color)
                .startTime(startTime)
                .endTime(endTime)
                .checkInFrom(checkInFrom())
                .checkInTo(checkInTo())
                .checkOutFrom(checkOutFrom())
                .checkOutTo(checkOutTo())
                .build();
        }
    }

    /**
     * Một ca cụ thể theo thời gian tuyệt đối. Ca qua đêm (giờ kết thúc <= giờ bắt đầu)
     * kết thúc vào ngày hôm sau; ngày công ({@code workDate}) luôn là ngày bắt đầu ca.
     */
    public record Slot(LocalDate workDate, ShiftAssignment sa, ShiftWindow sw,
                        LocalDateTime start, LocalDateTime end) {
        public LocalDateTime checkInFrom() { return start.minusMinutes(sw.checkInBeforeMinutes()); }
        public LocalDateTime checkInTo()   {
            // Ca linh hoạt: vào muộn nhất là lúc còn vừa đủ số phút phải làm trước giờ đóng khung (Mốc 2b)
            Integer req = sa != null ? sa.flexibleRequiredMinutes() : null;
            if (req != null) {
                LocalDateTime latest = end.minusMinutes(req);
                return latest.isAfter(start) ? latest : start.plusMinutes(sw.checkInAfterMinutes());
            }
            return start.plusMinutes(sw.checkInAfterMinutes());
        }
        public LocalDateTime checkOutTo()  { return end.plusMinutes(sw.checkOutAfterMinutes()); }
    }

    public record ShiftTarget(Attendance attendance, ShiftAssignment shiftAssignment, ShiftWindow shift,
                               LocalDateTime shiftStart) {}

    /** Các ca của hôm qua và hôm nay (đủ để bắt ca qua đêm), sắp theo giờ bắt đầu. */
    public List<Slot> candidateSlots(Employee employee, Company company, LocalDate today) {
        List<Slot> slots = new ArrayList<>();
        for (LocalDate d : List.of(today.minusDays(1), today)) {
            for (ShiftAssignment sa : shiftAssignmentRepository.findByEmployeeIdAndWorkDateWithShift(employee.getId(), d)) {
                ShiftWindow sw = toShiftWindow(sa, company);
                if (sw == null) continue;
                LocalDateTime start = d.atTime(sw.startTime());
                LocalDateTime end = sw.endTime().isAfter(sw.startTime())
                    ? d.atTime(sw.endTime())
                    : d.plusDays(1).atTime(sw.endTime());
                slots.add(new Slot(d, sa, sw, start, end));
            }
        }
        slots.sort(Comparator.comparing(Slot::start));
        return slots;
    }

    public Attendance findExistingAttendance(Employee employee, LocalDate date, ShiftAssignment sa) {
        if (sa != null) {
            return attendanceRepository.findByEmployeeIdAndDateAndShift(employee.getId(), date, sa.getId()).orElse(null);
        }
        return attendanceRepository.findByEmployeeIdAndDate(employee.getId(), date).stream()
            .filter(a -> a.getShiftAssignment() == null).findFirst().orElse(null);
    }

    public Attendance getOrCreateAttendanceForShift(Employee employee, LocalDate date, ShiftAssignment sa) {
        Long saId = sa != null ? sa.getId() : null;
        if (saId != null) {
            return attendanceRepository.findByEmployeeIdAndDateAndShift(employee.getId(), date, saId)
                .orElseGet(() -> Attendance.builder()
                    .employee(employee)
                    .shiftAssignment(sa)
                    .date(date)
                    .status(Attendance.Status.PRESENT)
                    .build());
        }
        return attendanceRepository.findByEmployeeIdAndDate(employee.getId(), date).stream()
            .filter(a -> a.getShiftAssignment() == null)
            .findFirst()
            .orElseGet(() -> Attendance.builder()
                .employee(employee)
                .date(date)
                .status(Attendance.Status.PRESENT)
                .build());
    }

    public ShiftTarget findCheckInTarget(Employee employee, Company company, LocalDateTime now) {
        for (Slot sl : candidateSlots(employee, company, now.toLocalDate())) {
            if (now.isBefore(sl.checkInFrom()) || now.isAfter(sl.checkInTo())) continue;
            Attendance att = getOrCreateAttendanceForShift(employee, sl.workDate(), sl.sa());
            if (att.getCheckIn() == null) return new ShiftTarget(att, sl.sa(), sl.sw(), sl.start());
        }
        if (isFreeCheckInDay(employee, company, now)) {
            // Mỗi cặp vào / ra là một dòng riêng; còn lượt chưa chấm ra thì chưa được vào lượt mới.
            List<Attendance> punches = noShiftAttendances(employee, now.toLocalDate());
            // Lượt quá hạn chấm ra (V34) coi như không có check-out và không chặn lượt mới.
            if (punches.stream().noneMatch(a -> isOpenNoShiftPunch(a, company, now))) {
                Attendance fresh = punches.stream().filter(a -> a.getCheckIn() == null).findFirst()
                    .orElseGet(() -> Attendance.builder()
                        .employee(employee).date(now.toLocalDate())
                        .status(Attendance.Status.PRESENT).punchNo(punches.size()).build());
                return new ShiftTarget(fresh, null, null, null);
            }
        }
        return null;
    }

    /** Các dòng công không gắn ca của một ngày, theo thứ tự lượt. */
    private List<Attendance> noShiftAttendances(Employee employee, LocalDate date) {
        return attendanceRepository.findByEmployeeIdAndDate(employee.getId(), date).stream()
            .filter(a -> a.getShiftAssignment() == null)
            .sorted(Comparator.comparingInt(Attendance::getPunchNo).thenComparing(Attendance::getId))
            .toList();
    }

    /** Số phút tối đa mặc định từ lúc chấm vào không theo ca tới lúc chấm ra (quá thì coi như quên chấm ra, quản lý sửa công). */
    private static final int DEFAULT_NO_SHIFT_SESSION_MINUTES = 24 * 60;

    private static int noShiftSessionMinutes(Company company) {
        Integer m = com.bosskin.core.HrmCompany.of(company).getNoShiftMaxSessionMinutes();
        return m != null && m > 0 ? m : DEFAULT_NO_SHIFT_SESSION_MINUTES;
    }

    /** Lượt không theo ca đã chấm vào, chưa chấm ra và còn trong thời hạn chấm ra. */
    private static boolean isOpenNoShiftPunch(Attendance a, Company company, LocalDateTime now) {
        return a.getCheckIn() != null && a.getCheckOut() == null
            && !now.isAfter(a.getCheckIn().plusMinutes(noShiftSessionMinutes(company)));
    }

    /**
     * V25: công ty bật "chấm công không cần xếp ca", hôm nay nhân viên không có ca nào và không đang trong khung
     * của ca qua đêm hôm qua → được chấm vào / ra một lần trong ngày, công không gắn ca.
     */
    private boolean isFreeCheckInDay(Employee employee, Company company, LocalDateTime now) {
        if (company == null || !com.bosskin.core.HrmCompany.checkInWithoutShiftActive(company)) return false;
        if (!shiftAssignmentRepository.findByEmployeeIdAndWorkDateWithShift(employee.getId(), now.toLocalDate()).isEmpty()) {
            return false;
        }
        return candidateSlots(employee, company, now.toLocalDate()).stream()
            .noneMatch(sl -> !now.isBefore(sl.checkInFrom()) && !now.isAfter(sl.checkOutTo()));
    }

    /** Công không theo ca (hôm nay hoặc hôm qua) đã chấm vào, chưa chấm ra, trong thời hạn chấm ra của công ty (mặc định 24 giờ). */
    private ShiftTarget findNoShiftCheckOutTarget(Employee employee, Company company, LocalDateTime now) {
        if (company == null || !com.bosskin.core.HrmCompany.checkInWithoutShiftActive(company)) return null;
        for (LocalDate d : List.of(now.toLocalDate(), now.toLocalDate().minusDays(1))) {
            for (Attendance att : noShiftAttendances(employee, d)) {
                if (!now.isBefore(att.getCheckIn() != null ? att.getCheckIn() : now)
                    && isOpenNoShiftPunch(att, company, now)) {
                    return new ShiftTarget(att, null, null, null);
                }
            }
        }
        return null;
    }

    /**
     * Ca đã check-in, chưa check-out, và chưa quá hạn check-out (giờ kết thúc + khung sau).
     * Cho phép check-out bất kỳ lúc nào sau check-in — về sớm được ghi nhận, không bị chặn (A14).
     */
    public ShiftTarget findCheckOutTarget(Employee employee, Company company, LocalDateTime now) {
        for (Slot sl : candidateSlots(employee, company, now.toLocalDate())) {
            if (now.isAfter(sl.checkOutTo())) continue;
            Attendance att = findExistingAttendance(employee, sl.workDate(), sl.sa());
            if (att != null && att.getCheckIn() != null && att.getCheckOut() == null
                && !now.isBefore(att.getCheckIn())) {
                return new ShiftTarget(att, sl.sa(), sl.sw(), sl.start());
            }
        }
        return findNoShiftCheckOutTarget(employee, company, now);
    }

    public ShiftTarget requireCheckInTarget(Employee employee, Company company, LocalDateTime now) {
        ShiftTarget t = findCheckInTarget(employee, company, now);
        if (t != null) return t;
        if (isFreeCheckInDay(employee, company, now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.already_checked_in");
        }
        if (candidateSlots(employee, company, now.toLocalDate()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.no_shift_today");
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.outside_check_in_window");
    }

    public ShiftTarget requireCheckOutTarget(Employee employee, Company company, LocalDateTime now) {
        ShiftTarget t = findCheckOutTarget(employee, company, now);
        if (t != null) return t;
        if (isFreeCheckInDay(employee, company, now)) {
            boolean expired = noShiftAttendances(employee, now.toLocalDate()).stream()
                .anyMatch(a -> a.getCheckIn() != null && a.getCheckOut() == null);
            if (expired) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.session_expired");
            boolean anyPunch = noShiftAttendances(employee, now.toLocalDate()).stream().anyMatch(a -> a.getCheckIn() != null);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, anyPunch
                ? "error.attendance.already_checked_out" : "error.attendance.not_checked_in");
        }
        if (candidateSlots(employee, company, now.toLocalDate()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.no_shift_today");
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.outside_check_out_window");
    }

    /** Đi muộn khi check-in sau giờ bắt đầu ca + dung sai (phòng ban → công ty → mặc định 15 phút) (A13). */
    public Attendance.Status checkInStatus(Employee employee, ShiftTarget target, LocalDateTime now) {
        // Công không theo ca (V25): không có giờ bắt đầu để xét đi muộn
        if (target.shiftStart() == null) return Attendance.Status.PRESENT;
        // Ca linh hoạt: vào lúc nào trong khung cũng đúng giờ; thiếu giờ xét khi duyệt (Mốc 2b)
        if (target.shiftAssignment() != null && target.shiftAssignment().flexibleRequiredMinutes() != null) {
            return Attendance.Status.PRESENT;
        }
        Integer tol = calc.resolvePolicy(employee).checkInToleranceMinutes();
        int tolerance = tol != null ? tol : 15;
        return now.isAfter(target.shiftStart().plusMinutes(tolerance))
            ? Attendance.Status.LATE : Attendance.Status.PRESENT;
    }

    public ShiftWindow toShiftWindow(ShiftAssignment sa, Company company) {
        LocalTime start;
        LocalTime end;
        String name;
        String color;
        Long id = sa.getId();

        if (sa.isCustom()) {
            start = sa.getCustomStartTime();
            end = sa.getCustomEndTime();
            name = com.bosskin.i18n.AppText.msg("common.custom");
            color = "#1976D2";
        } else if (sa.getShift() != null) {
            var shift = sa.getShift();
            start = sa.effectiveStartTime();
            end = sa.effectiveEndTime();
            name = shift.getName();
            color = shift.getColor();
        } else {
            return null;
        }
        if (start == null || end == null) return null;
        int ciBefore = company != null ? com.bosskin.core.HrmCompany.of(company).getCheckInBeforeMinutes() : 30;
        int ciAfter  = company != null ? com.bosskin.core.HrmCompany.of(company).getCheckInAfterMinutes()  : 30;
        int coBefore = company != null ? com.bosskin.core.HrmCompany.of(company).getCheckOutBeforeMinutes() : 30;
        int coAfter  = company != null ? com.bosskin.core.HrmCompany.of(company).getCheckOutAfterMinutes()  : 30;
        return new ShiftWindow(id, name, color, start, end, ciBefore, ciAfter, coBefore, coAfter);
    }
}
