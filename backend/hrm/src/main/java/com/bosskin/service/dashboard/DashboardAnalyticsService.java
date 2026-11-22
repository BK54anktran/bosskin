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
import com.bosskin.service.employee.JobHistoryService;
import com.bosskin.service.payroll.PayrollService;

/** Phân tích tổng quan: lương theo bậc, biến động, tỷ trọng. */
@Service
@RequiredArgsConstructor
public class DashboardAnalyticsService {

    private final AttendanceRepository attendanceRepository;
    private final CompanyRepository companyRepository;
    private final PayrollRepository payrollRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final AttendanceCalculationService calcSvc;
    private final PayrollService payrollService;
    private final JobHistoryService jobHistoryService;
    private final DashboardService dashboard;

    /** Một giao dịch đọc cho cả lượt: ước tính chi phí theo ngày gọi công thức lương hàng trăm lần, không mở giao dịch riêng cho từng lần. */
    @Transactional(readOnly = true)
    public DashboardDTO.AnalyticsResponse getAnalytics(User user, Long departmentId, LocalDate from, LocalDate to) {
        Long companyId = user.getCompanyId();
        if (companyId == null) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.BAD_REQUEST, "error.company.not_found");
        Company company = companyRepository.findById(companyId)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "error.company.not_found"));
        final LocalDate rangeFrom = from, rangeTo = to;

        // Chi lương theo tháng: các tháng chạm khoảng — chỉ khi có quyền xem lương (S7)
        final boolean canSeeSalary = dashboard.canSeeSalary(user, departmentId);
        List<DashboardDTO.MonthlySalaryStat> salaryTrend = new ArrayList<>();
        YearMonth firstMonth = YearMonth.from(rangeFrom), lastMonth = YearMonth.from(rangeTo);
        for (int y = firstMonth.getYear(); canSeeSalary && y <= lastMonth.getYear(); y++) {
            List<Object[]> salaryTrendRows = departmentId != null
                ? payrollRepository.findMonthlySalaryTrendByDept(companyId, y, departmentId)
                : payrollRepository.findMonthlySalaryTrend(companyId, y);
            for (Object[] row : salaryTrendRows) {
                YearMonth ym = YearMonth.of(y, ((Number) row[0]).intValue());
                if (ym.isBefore(firstMonth) || ym.isAfter(lastMonth)) continue;
                salaryTrend.add(DashboardDTO.MonthlySalaryStat.builder()
                    .year(y)
                    .month(ym.getMonthValue())
                    .totalNetSalary(row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO)
                    .employeeCount(((Number) row[2]).longValue())
                    .build());
            }
        }

        // Công theo ngày trong khoảng được chọn
        LocalDate trendFrom = rangeFrom;
        LocalDate trendTo   = rangeTo;

        Map<LocalDate, List<Attendance>> attendanceByDate = (departmentId != null
            ? attendanceRepository.findByCompanyAndDateRangeAndDept(companyId, trendFrom, trendTo, departmentId)
            : attendanceRepository.findByCompanyAndDateRange(companyId, trendFrom, trendTo))
            .stream()
            .collect(Collectors.groupingBy(Attendance::getDate));

        // Shift assignments cho trend period -- de tinh absent dung (chi tinh khi co ca)
        List<com.bosskin.entity.shift.ShiftAssignment> trendShifts =
            shiftAssignmentRepository.findByCompanyAndDateRange(companyId, trendFrom, trendTo);
        Map<Long, java.util.Set<LocalDate>> trendShiftDates = new java.util.HashMap<>();
        for (com.bosskin.entity.shift.ShiftAssignment sa : trendShifts) {
            trendShiftDates.computeIfAbsent(sa.getEmployee().getId(), k -> new java.util.HashSet<>())
                           .add(sa.getWorkDate());
        }

        // Chi phí theo ngày chạy ĐÚNG công thức lương: nền của từng (nhân viên, kỳ) tính một lần cho cả lượt
        Map<String, BigDecimal> dayCostBaselines = new java.util.HashMap<>();
        List<DashboardDTO.DailyAttendanceStat> attendanceTrend = new ArrayList<>();
        List<LocalDate> dates = attendanceByDate.keySet().stream()
            .sorted(Comparator.naturalOrder())
            .toList();
        if (canSeeSalary) payrollService.beginDayCostScope();
        try {
            for (LocalDate date : dates) {
                List<Attendance> dayAttendances = attendanceByDate.getOrDefault(date, List.of());
                List<DashboardDTO.DailyAttendanceGradeBreakdown> gradeBreakdown = buildGradeBreakdown(dayAttendances, company, canSeeSalary, dayCostBaselines);
                BigDecimal estimated = gradeBreakdown.stream()
                    .map(DashboardDTO.DailyAttendanceGradeBreakdown::getEstimatedCost)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(0, RoundingMode.HALF_UP);
                // Đếm theo NGƯỜI trong ngày: đi muộn nếu có lượt muộn; vắng chỉ khi cả ngày không có lượt nào có mặt
                java.util.Set<Long> dayPresent = new java.util.HashSet<>(), dayLate = new java.util.HashSet<>(), dayAbsent = new java.util.HashSet<>();
                for (Attendance a : dayAttendances) {
                    Long empId = a.getEmployee().getId();
                    if (calcSvc.isActuallyPresent(a)) {
                        if (calcSvc.isLate(a)) dayLate.add(empId); else dayPresent.add(empId);
                    } else {
                        java.util.Set<LocalDate> sd = trendShiftDates.getOrDefault(empId, java.util.Set.of());
                        if (calcSvc.isAbsent(a, sd.contains(a.getDate()))) dayAbsent.add(empId);
                    }
                }
                dayPresent.removeAll(dayLate);
                dayAbsent.removeAll(dayLate);
                dayAbsent.removeAll(dayPresent);
                long present = dayPresent.size();
                long late = dayLate.size();
                long absent = dayAbsent.size();
                double totalHours = gradeBreakdown.stream()
                    .mapToDouble(DashboardDTO.DailyAttendanceGradeBreakdown::getTotalHours)
                    .sum();
                attendanceTrend.add(DashboardDTO.DailyAttendanceStat.builder()
                    .date(date)
                    .present(present)
                    .late(late)
                    .absent(absent)
                    .totalHours(totalHours)
                    .estimatedCost(canSeeSalary ? estimated : null)
                    .gradeBreakdown(canSeeSalary ? gradeBreakdown : List.of())
                    .build());
            }
        } finally {
            if (canSeeSalary) payrollService.endDayCostScope();
        }

        // Top 10 nhan vien di muon trong khoang
        List<DashboardDTO.TopLateEmployee> topLate = new ArrayList<>();
        for (Object[] row : attendanceRepository.findTopLateEmployees(companyId, rangeFrom, rangeTo, departmentId, PageRequest.of(0, 10))) {
            topLate.add(DashboardDTO.TopLateEmployee.builder()
                .employeeId(((Number) row[0]).longValue())
                .employeeCode((String) row[1])
                .employeeName((String) row[2])
                .departmentName((String) row[3])
                .lateDays(((Number) row[4]).longValue())
                .build());
        }

        // Tổng hợp cho khoảng
        List<Attendance> yearAtts = departmentId != null
            ? attendanceRepository.findByCompanyAndDateRangeAndDept(companyId, rangeFrom, rangeTo, departmentId)
            : attendanceRepository.findByCompanyAndDateRange(companyId, rangeFrom, rangeTo);

        long totalEmployees = dashboard.headcount(companyId, departmentId);

        Map<Long, List<Attendance>> byEmp = yearAtts.stream()
            .collect(Collectors.groupingBy(a -> a.getEmployee().getId()));

        long totalWorkDays = 0, totalLate = 0, totalAbsent = 0, totalLeave = 0;
        // Đếm theo NGÀY của từng nhân viên (nhiều lượt chấm trong ngày chỉ tính một ngày)
        for (List<Attendance> empAtts : byEmp.values()) {
            for (List<Attendance> dayRows : empAtts.stream().collect(Collectors.groupingBy(Attendance::getDate)).values()) {
                boolean present = dayRows.stream().anyMatch(a -> calcSvc.isActuallyPresent(a));
                if (present) {
                    totalWorkDays++;
                    if (dayRows.stream().anyMatch(a -> calcSvc.isActuallyPresent(a) && calcSvc.isLate(a))) totalLate++;
                } else if (dayRows.stream().anyMatch(a -> Attendance.Status.LEAVE == a.getStatus())) {
                    totalLeave++;
                } else if (dayRows.stream().anyMatch(a -> Attendance.Status.ABSENT == a.getStatus())) {
                    totalAbsent++;
                }
            }
        }

        return DashboardDTO.AnalyticsResponse.builder()
            .from(rangeFrom)
            .to(rangeTo)
            .salaryTrend(salaryTrend)
            .attendanceTrend(attendanceTrend)
            .topLate(topLate)
            .overallStats(DashboardDTO.RangeStats.builder()
                .totalEmployees(totalEmployees)
                .totalWorkDays(totalWorkDays)
                .totalLateDays(totalLate)
                .totalAbsentDays(totalAbsent)
                .totalLeaveDays(totalLeave)
                .build())
            .build();
    }

    private List<DashboardDTO.DailyAttendanceGradeBreakdown> buildGradeBreakdown(
            List<Attendance> attendances, Company company, boolean withCost, Map<String, BigDecimal> baselines) {
        if (attendances == null || attendances.isEmpty()) {
            return List.of();
        }

        BigDecimal hoursPerDay = com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay() != null
            && com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay().compareTo(BigDecimal.ZERO) > 0
            ? com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay()
            : BigDecimal.valueOf(8);

        // Gộp theo nhân viên trong ngày (một ngày có thể có nhiều lượt chấm)
        Map<Long, List<Attendance>> byEmployee = new java.util.LinkedHashMap<>();
        for (Attendance attendance : attendances) {
            if (attendance == null || attendance.getEmployee() == null) continue;
            byEmployee.computeIfAbsent(attendance.getEmployee().getId(), k -> new ArrayList<>()).add(attendance);
        }

        Map<Long, GradeAcc> byGrade = new java.util.LinkedHashMap<>();
        Map<String, BigDecimal> standardDaysCache = new java.util.HashMap<>();
        for (List<Attendance> rows : byEmployee.values()) {
            Attendance first = rows.get(0);
            double actualHours = rows.stream().mapToDouble(dashboard::resolveActualHours).sum();
            if (actualHours <= 0d) continue;
            LocalDate day = first.getDate();

            // Bậc theo mốc công tác ở cuối kỳ lương chứa ngày — cùng cách phiếu lương chọn bậc / công thức
            com.bosskin.core.PayrollPeriod period = com.bosskin.core.PayrollPeriod.containing(day,
                com.bosskin.core.HrmCompany.of(company).getPayrollCutoffDay());
            SalaryGrade grade = jobHistoryService.effectiveOn(first.getEmployee(), period.to()).salaryGrade();
            if (grade == null) continue;

            BigDecimal estimated = BigDecimal.ZERO;
            if (withCost) {
                try {
                    estimated = payrollService.dayGross(first.getEmployee().getId(), day, baselines);
                } catch (org.springframework.web.server.ResponseStatusException ex) {
                    // Chưa cấu hình công thức / thiếu đơn giá… → quay về ước tính theo giờ công như trước
                    estimated = grade.getBaseRate() == null || grade.getBaseRate().signum() <= 0 ? BigDecimal.ZERO
                        : dashboard.hourlyRateOf(grade, grade.getPayType() == SalaryGrade.PayType.MONTHLY
                            ? dashboard.standardDaysOf(company, first, standardDaysCache) : BigDecimal.ONE, hoursPerDay)
                            .multiply(BigDecimal.valueOf(actualHours));
                }
            }

            GradeAcc acc = byGrade.computeIfAbsent(grade.getId(), k -> new GradeAcc(grade));
            acc.totalHours = acc.totalHours.add(BigDecimal.valueOf(actualHours));
            acc.estimatedCost = acc.estimatedCost.add(estimated);
            acc.employeeIds.add(first.getEmployee().getId());
        }

        return byGrade.values().stream()
            .map(acc -> DashboardDTO.DailyAttendanceGradeBreakdown.builder()
                .salaryGradeId(acc.grade.getId())
                .salaryGradeCode(acc.grade.getCode())
                .salaryGradeName(acc.grade.getName())
                .payType(acc.grade.getPayType() != null ? acc.grade.getPayType().name() : null)
                .totalHours(acc.totalHours.setScale(2, RoundingMode.HALF_UP).doubleValue())
                .estimatedCost(acc.estimatedCost.setScale(0, RoundingMode.HALF_UP))
                .employeeCount(acc.employeeIds.size())
                .build())
            .toList();
    }

    private static class GradeAcc {
        final SalaryGrade grade;
        BigDecimal totalHours = BigDecimal.ZERO;
        BigDecimal estimatedCost = BigDecimal.ZERO;
        final java.util.Set<Long> employeeIds = new java.util.HashSet<>();

        GradeAcc(SalaryGrade grade) {
            this.grade = grade;
        }
    }
}
