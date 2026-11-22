package com.bosskin.service.dashboard;

import com.bosskin.dto.dashboard.DashboardDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.attendance.AttendanceRequest;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.contract.LaborContract;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.account.User;
import java.time.LocalTime;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.attendance.AttendanceRequestRepository;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.contract.LaborContractRepository;
import com.bosskin.repository.leave.LeaveRequestRepository;
import com.bosskin.repository.payroll.PayrollRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import com.bosskin.service.attendance.AttendanceCalculationService;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.calendar.WorkCalendarService;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final AttendanceRequestRepository attendanceRequestRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PayrollRepository payrollRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final AttendanceCalculationService calcSvc;
    private final DeptScopeService deptScopeService;
    private final WorkCalendarService workCalendarService;

    @Transactional(readOnly = true)
    public DashboardDTO.Response getDashboard(User user, Long departmentId, LocalDate date) {
        Long companyId = user.getCompanyId();
        LocalDate today = date != null ? date : com.bosskin.core.CompanyZone.today();

        long totalEmployees = headcount(companyId, departmentId);

        List<Attendance> todayAttendances = departmentId != null
            ? attendanceRepository.findByCompanyAndDateAndDept(companyId, today, departmentId)
            : attendanceRepository.findByCompanyAndDate(companyId, today);

        // Load approved requests cho ngay nay -- dung de tinh effective check-in/out
        List<AttendanceRequest> allRequests =
            attendanceRequestRepository.findByCompanyAndRequestDate(companyId, today);
        Map<Long, List<AttendanceRequest>> requestsByEmployee = allRequests.stream()
            .filter(r -> r.getStatus() == AttendanceRequest.Status.APPROVED && r.isApplied())
            .collect(Collectors.groupingBy(r -> r.getEmployee().getId()));

        // Đếm theo NGƯỜI (không theo dòng công): một người chấm 2 lượt hay có 2 ca vẫn tính 1
        TodayCounts counts = todayCounts(companyId, today, departmentId, todayAttendances);
        long onLeave = counts.leaveIds().size();
        long present = counts.presentIds().size();
        long late = counts.lateIds().size();
        // Vắng = NV có ca hôm nay ĐÃ KẾT THÚC nhưng chưa có mặt và không nghỉ phép. NV không có ca (T7/CN, NV mới
        // chưa xếp ca) không tính là vắng. Ca chưa tới giờ / đang diễn ra mà chưa check-in thì chưa tính vắng (13/10/2026).
        long absent = counts.scheduledEnded().stream()
            .filter(id -> !counts.presentIds().contains(id) && !counts.leaveIds().contains(id)).count();

        List<DashboardDTO.AttendanceRow> attendanceRows = todayAttendances.stream()
            .map(a -> {
                Employee emp = a.getEmployee();
                List<AttendanceRequest> empRequests = requestsByEmployee.getOrDefault(emp.getId(), List.of());

                // Effective check-in: chon cai som hon giua actual va applied request
                LocalTime actualIn  = a.getCheckIn()  != null ? a.getCheckIn().toLocalTime()  : null;
                LocalTime actualOut = a.getCheckOut() != null ? a.getCheckOut().toLocalTime() : null;

                LocalTime reqIn = empRequests.stream()
                    .filter(r -> r.getRequestType() == AttendanceRequest.Type.CHECK_IN
                              && r.getRequestedCheckIn() != null)
                    .map(AttendanceRequest::getRequestedCheckIn)
                    .findFirst().orElse(null);
                LocalTime reqOut = empRequests.stream()
                    .filter(r -> r.getRequestType() == AttendanceRequest.Type.CHECK_OUT
                              && r.getRequestedCheckOut() != null)
                    .map(AttendanceRequest::getRequestedCheckOut)
                    .findFirst().orElse(null);

                LocalTime effectiveIn  = earlierOf(actualIn,  reqIn);
                LocalTime effectiveOut = laterOf(actualOut, reqOut);

                // Neu override, uu tien override
                if (a.getOverrideCheckIn()  != null) effectiveIn  = a.getOverrideCheckIn();
                if (a.getOverrideCheckOut() != null) effectiveOut = a.getOverrideCheckOut();

                LocalDateTime displayIn  = effectiveIn  != null ? today.atTime(effectiveIn)  : null;
                LocalDateTime displayOut = effectiveOut != null ? today.atTime(effectiveOut) : null;

                boolean actuallyPresent = calcSvc.isActuallyPresent(a);
                return DashboardDTO.AttendanceRow.builder()
                    .employeeId(emp.getId())
                    .employeeCode(emp.getEmployeeCode())
                    .employeeName(emp.getFullName())
                    .departmentName(emp.getDepartment() != null ? emp.getDepartment().getName() : null)
                    .checkIn(actuallyPresent ? displayIn : null)
                    .checkOut(actuallyPresent ? displayOut : null)
                    .status(actuallyPresent ? a.getStatus().name() : Attendance.Status.ABSENT.name())
                    .late(actuallyPresent && calcSvc.isLate(a))
                    .build();
            })
            .collect(Collectors.toList());

        DashboardDTO.TodayStats stats = DashboardDTO.TodayStats.builder()
            .totalEmployees(totalEmployees)
            .present(present)
            .onLeave(onLeave)
            .absent(absent)
            .late(late)
            .build();

        DashboardDTO.RecentPayroll recentPayroll = latestPayroll(companyId, YearMonth.from(com.bosskin.core.CompanyZone.today()), departmentId);

        return DashboardDTO.Response.builder()
            .date(today)
            .todayStats(stats)
            .todayAttendance(attendanceRows)
            .recentPayroll(canSeeSalary(user, departmentId) ? recentPayroll : null)
            .build();
    }

    private LocalTime earlierOf(LocalTime a, LocalTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isBefore(b) ? a : b;
    }

    private LocalTime laterOf(LocalTime a, LocalTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    @Transactional(readOnly = true)
    public DashboardDTO.RangeResponse getRangeDashboard(User user, Long departmentId, LocalDate from, LocalDate to) {
        Long companyId = user.getCompanyId();

        long totalEmployees = headcount(companyId, departmentId);

        List<Attendance> attendances = departmentId != null
            ? attendanceRepository.findByCompanyAndDateRangeAndDept(companyId, from, to, departmentId)
            : attendanceRepository.findByCompanyAndDateRange(companyId, from, to);

        // Shift assignments -- key: (employeeId, date) -> ShiftAssignment
        // Dung de lay ca tuong ung voi moi Attendance khi tinh trang thai
        List<com.bosskin.entity.shift.ShiftAssignment> shiftAssignments =
            shiftAssignmentRepository.findByCompanyAndDateRange(companyId, from, to);
        // employeeId -> date -> ShiftAssignment (lay cai dau tien neu co nhieu ca)
        Map<Long, Map<LocalDate, com.bosskin.entity.shift.ShiftAssignment>> shiftByEmpDate = new java.util.HashMap<>();
        for (com.bosskin.entity.shift.ShiftAssignment sa : shiftAssignments) {
            shiftByEmpDate
                .computeIfAbsent(sa.getEmployee().getId(), k -> new java.util.HashMap<>())
                .putIfAbsent(sa.getWorkDate(), sa);
        }

        // Tien ich: tính trang thai hien thi tu Attendance va ShiftAssignment tuong ung
        // Dashboard khong load AttendanceRequest (qua nang) nen dung empty requests
        var emptyRequests = calcSvc.resolveRequests(List.of(), null, 0);

        java.util.function.Function<Attendance, Attendance.Status> deriveStatus = att -> {
            com.bosskin.entity.shift.ShiftAssignment sa = shiftByEmpDate
                .getOrDefault(att.getEmployee().getId(), Map.of())
                .get(att.getDate());
            var shift = calcSvc.resolveShiftTimes(sa);
            var effectiveCheckIn = calcSvc.resolveEffectiveCheckIn(att, emptyRequests, shift);
            var policy = calcSvc.resolvePolicy(att.getEmployee());
            var flagCheckIn  = calcSvc.roundUp(
                att.getOverrideCheckIn() != null ? att.getOverrideCheckIn()
                    : (att.getCheckIn() != null ? att.getCheckIn().toLocalTime() : null),
                policy.roundingCheckInMinutes());
            var flagCheckOut = calcSvc.roundDown(
                att.getOverrideCheckOut() != null ? att.getOverrideCheckOut()
                    : (att.getCheckOut() != null ? att.getCheckOut().toLocalTime() : null),
                policy.roundingCheckOutMinutes());
            return calcSvc.deriveDisplayStatus(att, sa, effectiveCheckIn, flagCheckIn, flagCheckOut, shift, policy);
        };

        // Trạng thái của MỘT ngày của MỘT nhân viên từ các dòng công trong ngày: có mặt (đi muộn nếu có lượt muộn) > nghỉ phép > vắng
        java.util.function.Function<List<Attendance>, Attendance.Status> dayStatus = dayRows -> {
            boolean anyLate = false, anyPresent = false, anyLeave = false, anyAbsent = false;
            for (Attendance a : dayRows) {
                Attendance.Status st = deriveStatus.apply(a);
                if (st == Attendance.Status.LATE) anyLate = true;
                else if (st == Attendance.Status.PRESENT) anyPresent = true;
                else if (st == Attendance.Status.LEAVE) anyLeave = true;
                else if (st == Attendance.Status.ABSENT) anyAbsent = true;
            }
            if (anyLate) return Attendance.Status.LATE;
            if (anyPresent) return Attendance.Status.PRESENT;
            if (anyLeave) return Attendance.Status.LEAVE;
            return anyAbsent ? Attendance.Status.ABSENT : Attendance.Status.PRESENT;
        };

        // Group by employee
        Map<Long, List<Attendance>> byEmployee = attendances.stream()
            .collect(Collectors.groupingBy(a -> a.getEmployee().getId()));

        long totalWorkDays = 0, totalLateDays = 0, totalAbsentDays = 0, totalLeaveDays = 0;

        List<DashboardDTO.RangeEmployeeRow> rows = new java.util.ArrayList<>();
        for (Map.Entry<Long, List<Attendance>> entry : byEmployee.entrySet()) {
            List<Attendance> empAtts = entry.getValue();
            Employee emp = empAtts.get(0).getEmployee();

            // Mỗi NGÀY một trạng thái (nhiều lượt chấm / nhiều ca trong ngày không nhân đôi số ngày công)
            long present = 0, late = 0, absent = 0, leave = 0;
            for (List<Attendance> dayRows : empAtts.stream().collect(Collectors.groupingBy(Attendance::getDate)).values()) {
                switch (dayStatus.apply(dayRows)) {
                    case PRESENT -> present++;
                    case LATE -> late++;
                    case LEAVE -> leave++;
                    case ABSENT -> absent++;
                    default -> { }
                }
            }

            totalWorkDays   += present + late;
            totalLateDays   += late;
            totalAbsentDays += absent;
            totalLeaveDays  += leave;

            rows.add(DashboardDTO.RangeEmployeeRow.builder()
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(emp.getFullName())
                .departmentName(emp.getDepartment() != null ? emp.getDepartment().getName() : null)
                .presentDays(present + late)
                .lateDays(late)
                .absentDays(absent)
                .leaveDays(leave)
                .build());
        }

        rows.sort(java.util.Comparator.comparing(DashboardDTO.RangeEmployeeRow::getEmployeeName));

        // Daily trend: group by date, count totals
        Map<LocalDate, List<Attendance>> byDate = attendances.stream()
            .collect(Collectors.groupingBy(Attendance::getDate));
        List<DashboardDTO.RangeDailyPoint> dailyTrend = byDate.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(e -> {
                List<Attendance> dayAtts = e.getValue();
                long p = 0, l = 0, ab = 0, lv = 0;
                for (List<Attendance> perEmp : dayAtts.stream().collect(Collectors.groupingBy(a -> a.getEmployee().getId())).values()) {
                    switch (dayStatus.apply(perEmp)) {
                        case PRESENT -> p++;
                        case LATE -> l++;
                        case LEAVE -> lv++;
                        case ABSENT -> ab++;
                        default -> { }
                    }
                }
                return DashboardDTO.RangeDailyPoint.builder()
                    .date(e.getKey())
                    .present(p)
                    .late(l)
                    .absent(ab)
                    .onLeave(lv)
                    .build();
            })
            .collect(Collectors.toList());

        return DashboardDTO.RangeResponse.builder()
            .from(from)
            .to(to)
            .stats(DashboardDTO.RangeStats.builder()
                .totalEmployees(totalEmployees)
                .totalWorkDays(totalWorkDays)
                .totalLateDays(totalLateDays)
                .totalAbsentDays(totalAbsentDays)
                .totalLeaveDays(totalLeaveDays)
                .build())
            .rows(rows)
            .dailyTrend(dailyTrend)
            .build();
    }

    @Transactional(readOnly = true)
    /** Số liệu lương trên dashboard chỉ hiện cho người có quyền xem lương (S7). */
    boolean canSeeSalary(User user, Long departmentId) {
        if (!user.can("payroll.view")) return false;
        Set<Long> payrollScope = deptScopeService.resolvedScopes(user.getId(), "PAYROLL_VIEW");
        // Phạm vi lương bị giới hạn: chỉ xem được khi đã chọn một phòng ban nằm trong phạm vi đó
        return payrollScope.isEmpty() || (departmentId != null && payrollScope.contains(departmentId));
    }

    /**
     * Phòng ban được phép dùng cho các số liệu dashboard của {@code user}: phạm vi của DASHBOARD_VIEW giới hạn người xem trong
     * các phòng ban của họ. Chưa chọn thì lấy phòng của chính họ (nếu nằm trong phạm vi) hoặc phòng duy nhất được phép;
     * chọn phòng ngoài phạm vi → 403. Không bị giới hạn (phạm vi rỗng) thì giữ nguyên lựa chọn.
     */
    public Long scopedDepartment(User user, Long requested) {
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "DASHBOARD_VIEW");
        if (scope.isEmpty()) return requested;
        Set<Long> depts = scope.stream().filter(id -> id != null && id > 0).collect(java.util.stream.Collectors.toSet());
        if (requested != null) {
            if (!depts.contains(requested)) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.department_scope");
            return requested;
        }
        var ownEmployee = com.bosskin.core.UserEmployees.of(user);
        Long own = ownEmployee != null && ownEmployee.getDepartment() != null
            ? ownEmployee.getDepartment().getId() : null;
        if (own != null && depts.contains(own)) return own;
        if (depts.size() == 1) return depts.iterator().next();
        throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.department_scope");
    }

    // ── KPI Summary ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public DashboardDTO.KpiResponse getKpi(User user, Long departmentId, LocalDate date) {
        Long companyId = user.getCompanyId();
        LocalDate today = date != null ? date : com.bosskin.core.CompanyZone.today();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate lastMonthStart = monthStart.minusMonths(1);
        LocalDate lastMonthEnd = monthStart.minusDays(1);

        long total = headcount(companyId, departmentId);

        long newHiresThis = employeeRepository.countJoinedBetween(companyId, monthStart, today, departmentId);
        long newHiresLast = employeeRepository.countJoinedBetween(companyId, lastMonthStart, lastMonthEnd, departmentId);
        long resignedThis  = employeeRepository.countResignedBetween(companyId, monthStart, today, departmentId);

        long totalAtMonthStart = Math.max(1, total + resignedThis - newHiresThis);
        double attritionRate = Math.round((double) resignedThis / totalAtMonthStart * 1000.0) / 10.0;

        List<Attendance> todayAtts = departmentId != null
            ? attendanceRepository.findByCompanyAndDateAndDept(companyId, today, departmentId)
            : attendanceRepository.findByCompanyAndDate(companyId, today);

        TodayCounts counts = todayCounts(companyId, today, departmentId, todayAtts);
        long onLeave = counts.leaveIds().size();
        long todayPresent = counts.presentIds().size();
        long todayLate = counts.lateIds().size();
        // Vắng: cùng định nghĩa với thẻ "Hôm nay" (ca đã kết thúc, chưa có mặt, không nghỉ phép)
        long todayAbsent = counts.scheduledEnded().stream()
            .filter(id -> !counts.presentIds().contains(id) && !counts.leaveIds().contains(id)).count();

        // Tỷ lệ chuyên cần = số người có mặt / số người dự kiến làm hôm nay (có ca hoặc đã chấm công) trừ người nghỉ phép
        java.util.Set<Long> expected = new java.util.HashSet<>(counts.scheduledAll());
        expected.addAll(counts.presentIds());
        expected.removeIf(id -> counts.leaveIds().contains(id) && !counts.presentIds().contains(id));
        double attendanceRate = expected.isEmpty() ? 0.0
            : Math.round((double) counts.presentIds().size() / expected.size() * 1000.0) / 10.0;

        DashboardDTO.RecentPayroll payroll = latestPayroll(companyId, YearMonth.from(today), departmentId);

        return DashboardDTO.KpiResponse.builder()
            .totalActiveEmployees((int) total)
            .newHiresThisMonth((int) newHiresThis)
            .newHiresLastMonth((int) newHiresLast)
            .resignedThisMonth((int) resignedThis)
            .attritionRate(attritionRate)
            .todayPresent(todayPresent)
            .todayAbsent(todayAbsent)
            .todayOnLeave(onLeave)
            .todayLate(todayLate)
            .todayAttendanceRate(attendanceRate)
            .currentMonthPayroll(canSeeSalary(user, departmentId) ? payroll.getTotalNetSalary() : null)
            .currentMonthPayrollCount(canSeeSalary(user, departmentId) ? payroll.getEmployeeCount() : 0)
            .currentMonthPayrollStatus(canSeeSalary(user, departmentId) ? payroll.getStatus() : null)
            .currentMonthPayrollYear(canSeeSalary(user, departmentId) ? payroll.getYear() : null)
            .currentMonthPayrollMonth(canSeeSalary(user, departmentId) ? payroll.getMonth() : null)
            .date(today)
            .build();
    }

    // ── Risk & Warnings ────────────────────────────────────────────────────────

    /**
     * Công chuẩn của kỳ lương chứa ngày công — cùng cách tính với phiếu lương (biến STANDARD_WORK_DAYS,
     * {@link WorkCalendarService#standardDaysOf}); lưu theo (kỳ, phòng ban) để không dựng lịch lại cho từng dòng công.
     */
    BigDecimal standardDaysOf(Company company, Attendance attendance, Map<String, BigDecimal> cache) {
        com.bosskin.core.PayrollPeriod period = com.bosskin.core.PayrollPeriod.containing(attendance.getDate(), com.bosskin.core.HrmCompany.of(company).getPayrollCutoffDay());
        Long deptId = attendance.getEmployee().getDepartment() != null ? attendance.getEmployee().getDepartment().getId() : null;
        return cache.computeIfAbsent(period.from() + "|" + deptId, k -> WorkCalendarService.standardDaysOf(company,
            workCalendarService.view(company.getId(), period.from(), period.to()), deptId, period.from(), period.to(), false));
    }

    /** Đơn giá giờ ước tính của bậc: giờ = BASE_RATE; ngày = /giờ mỗi ngày; tháng = /công chuẩn /giờ mỗi ngày. */
    public static BigDecimal hourlyRateOf(SalaryGrade grade, BigDecimal standardDays, BigDecimal hoursPerDay) {
        BigDecimal base = grade.getBaseRate();
        if (grade.getPayType() == SalaryGrade.PayType.HOURLY) return base;
        BigDecimal perDay = base;
        if (grade.getPayType() == SalaryGrade.PayType.MONTHLY) {
            BigDecimal std = standardDays != null && standardDays.signum() > 0 ? standardDays : BigDecimal.valueOf(22);
            perDay = base.divide(std, 8, RoundingMode.HALF_UP);
        }
        return perDay.divide(hoursPerDay, 8, RoundingMode.HALF_UP);
    }

    double resolveActualHours(Attendance attendance) {
        if (attendance.getSnapActualHours() != null && attendance.getSnapActualHours() > 0) {
            return attendance.getSnapActualHours();
        }

        double total = 0d;
        if (attendance.getSnapDayHours() != null) total += attendance.getSnapDayHours();
        if (attendance.getSnapNightHours() != null) total += attendance.getSnapNightHours();
        if (attendance.getSnapDayOt() != null) total += attendance.getSnapDayOt();
        if (attendance.getSnapNightOt() != null) total += attendance.getSnapNightOt();
        return total;
    }

    /**
     * Kỳ lương hiển thị ở Tổng quan: kỳ gần nhất (12 tháng trở lại) đã chốt xong — có phiếu lương và không còn
     * phiếu nháp. Chưa có kỳ nào chốt xong → kỳ gần nhất có phiếu bất kỳ. Trước đây lấy tháng hiện tại dù
     * mới có 1 phiếu nháp.
     */
    private DashboardDTO.RecentPayroll latestPayroll(Long companyId, YearMonth from, Long departmentId) {
        DashboardDTO.RecentPayroll firstAny = null;
        for (int i = 0; i < 12; i++) {
            YearMonth ym = from.minusMonths(i);
            long count = payrollRepository.countByCompanyMonthDept(companyId, ym.getYear(), ym.getMonthValue(), departmentId);
            if (count == 0) continue;
            DashboardDTO.RecentPayroll p = buildRecentPayroll(companyId, ym, departmentId);
            boolean hasDraft = payrollRepository.findStatusSummaryByCompanyMonthDept(companyId, ym.getYear(), ym.getMonthValue(), departmentId)
                .stream().anyMatch(row -> row[0] == Payroll.Status.DRAFT);
            if (!hasDraft) return p;
            if (firstAny == null) firstAny = p;
        }
        return firstAny != null ? firstAny : buildRecentPayroll(companyId, from, departmentId);
    }

    private DashboardDTO.RecentPayroll buildRecentPayroll(Long companyId, YearMonth ym, Long departmentId) {
        long count = payrollRepository.countByCompanyMonthDept(companyId, ym.getYear(), ym.getMonthValue(), departmentId);
        BigDecimal total = payrollRepository.sumNetSalaryByCompanyMonthDept(companyId, ym.getYear(), ym.getMonthValue(), departmentId);
        List<Object[]> statusRows = payrollRepository.findStatusSummaryByCompanyMonthDept(companyId, ym.getYear(), ym.getMonthValue(), departmentId);

        String dominantStatus = "DRAFT";
        if (!statusRows.isEmpty()) {
            dominantStatus = ((Payroll.Status) statusRows.get(0)[0]).name();
        }

        return DashboardDTO.RecentPayroll.builder()
            .year(ym.getYear())
            .month(ym.getMonthValue())
            .totalNetSalary(total != null ? total : BigDecimal.ZERO)
            .employeeCount(count)
            .status(dominantStatus)
            .build();
    }

    /** Quân số hiện có: bỏ NV đã nghỉ việc (INACTIVE); NV nghỉ dài hạn (ON_LEAVE) vẫn là nhân sự của công ty. */
    long headcount(Long companyId, Long departmentId) {
        return departmentId != null
            ? employeeRepository.countByCompanyIdAndDepartmentIdAndStatusNot(companyId, departmentId, Employee.Status.INACTIVE)
            : employeeRepository.countByCompanyIdAndStatusNot(companyId, Employee.Status.INACTIVE);
    }

    /** Số liệu một ngày theo NGƯỜI (id nhân viên), dùng chung cho thẻ "Hôm nay" và KPI để hai nơi không lệch nhau. */
    private record TodayCounts(java.util.Set<Long> presentIds, java.util.Set<Long> lateIds, java.util.Set<Long> leaveIds,
                               java.util.Set<Long> scheduledAll, java.util.Set<Long> scheduledEnded) {}

    private TodayCounts todayCounts(Long companyId, LocalDate today, Long departmentId, List<Attendance> atts) {
        java.util.Set<Long> presentIds = new java.util.HashSet<>();
        java.util.Set<Long> lateIds = new java.util.HashSet<>();
        for (Attendance a : atts) {
            if (!calcSvc.isActuallyPresent(a)) continue;
            Long id = a.getEmployee().getId();
            presentIds.add(id);
            if (calcSvc.isLate(a)) lateIds.add(id);
        }
        java.util.Set<Long> leaveIds = (departmentId != null
                ? leaveRequestRepository.findApprovedByCompanyAndDateAndDept(companyId, today, departmentId)
                : leaveRequestRepository.findApprovedByCompanyAndDate(companyId, today)).stream()
            .map(l -> l.getEmployee().getId())
            .collect(Collectors.toSet());
        java.util.Set<Long> scheduledAll = new java.util.HashSet<>();
        java.util.Set<Long> scheduledEnded = new java.util.HashSet<>();
        for (var sa : shiftAssignmentRepository.findByCompanyAndDate(companyId, today)) {
            Employee e = sa.getEmployee();
            if (e.getStatus() == Employee.Status.INACTIVE) continue;
            if (departmentId != null && (e.getDepartment() == null || !departmentId.equals(e.getDepartment().getId()))) continue;
            scheduledAll.add(e.getId());
            if (calcSvc.shiftEnded(today, calcSvc.resolveShiftTimes(sa))) scheduledEnded.add(e.getId());
        }
        return new TodayCounts(presentIds, lateIds, leaveIds, scheduledAll, scheduledEnded);
    }
}
