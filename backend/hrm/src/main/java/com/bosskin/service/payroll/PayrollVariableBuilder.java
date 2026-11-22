package com.bosskin.service.payroll;

import com.bosskin.core.PayrollPeriod;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.payroll.FormulaVariable;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.payroll.TaxPolicy;
import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.entity.payroll.SalaryHistory;
import com.bosskin.entity.payroll.SalaryGrade;
import tools.jackson.databind.ObjectMapper;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.FormulaVariableRepository;
import com.bosskin.repository.payroll.PayrollRepository;
import com.bosskin.repository.payroll.SalaryFormulaRepository;
import com.bosskin.repository.payroll.SalaryHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.bosskin.service.contract.ContractService;
import com.bosskin.service.attendance.HourSlotBands;
import com.bosskin.service.calendar.WorkCalendarService;

/** Dựng các biến hệ thống đưa vào công thức lương (hợp đồng, thuế / bảo hiểm, khung giờ). Không tính lương: việc tính vẫn ở PayrollService.computePayroll + FormulaEngine. */
@Service
@RequiredArgsConstructor
public class PayrollVariableBuilder {

    private final com.bosskin.repository.attendance.AttendanceApproveLeaveRepository approveLeaveRepository;
    private final SalaryGradeBandService        gradeBandService;

    /**
     * Bước L: biến theo hợp đồng hiệu lực trong kỳ. Có hợp đồng → CONTRACT_SALARY = lương bình quân theo công chuẩn
     * từng đoạn (tăng lương giữa kỳ bằng phụ lục), INSURANCE_SALARY / ALLOWANCE_* ở ngày cuối kỳ có hợp đồng.
     * Chưa có hợp đồng → như trước: lương HĐ trên hồ sơ nhân viên, lương đóng BH = lương HĐ hoặc đơn giá bậc lương.
     */
    public static void putContractVars(Map<String, BigDecimal> vars, Optional<ContractService.PayTerms> terms,
                                        BigDecimal baseSalary) {
        if (terms.isPresent()) {
            ContractService.PayTerms t = terms.get();
            vars.put("CONTRACT_SALARY",       t.contractSalary());
            vars.put("INSURANCE_SALARY",      t.insuranceSalary());
            vars.put("CONTRACT_ALLOWANCE",    t.allowanceTotal());
            vars.put("TAXABLE_ALLOWANCE",     t.taxableAllowance());
            vars.put("NON_TAXABLE_ALLOWANCE", t.nonTaxableAllowance());
            t.allowances().forEach((code, amount) -> vars.put("ALLOWANCE_" + code, amount));
            return;
        }
        BigDecimal contractSalary = vars.get("CONTRACT_SALARY");
        BigDecimal raw = contractSalary != null && contractSalary.signum() > 0 ? contractSalary : baseSalary;
        vars.put("INSURANCE_SALARY",      raw != null ? raw : BigDecimal.ZERO);
        vars.put("CONTRACT_ALLOWANCE",    BigDecimal.ZERO);
        vars.put("TAXABLE_ALLOWANCE",     BigDecimal.ZERO);
        vars.put("NON_TAXABLE_ALLOWANCE", BigDecimal.ZERO);
    }

    /**
     * Bước I: biến thuế / BH theo chính sách của kỳ. Lương đóng BH = INSURANCE_SALARY (bước L),
     * BHXH/BHYT tối đa {@code insurance_cap_multiplier} × mức tham chiếu, BHTN tối đa
     * {@code unemployment_cap_multiplier} × lương tối thiểu vùng của công ty. Người phụ thuộc: bước M (hiện 0).
     */
    /** Bước M: phần BH công ty đóng = lương đóng BH (sau sàn / trần) × tỷ lệ công ty. */
    /** V26: tính năng BH công ty đóng tắt → 0 (không hiện phần công ty đóng trên phiếu). */
    public static BigDecimal employerShare(com.bosskin.entity.company.Company company, BigDecimal base, BigDecimal rate) {
        if (!company.hasFeature(com.bosskin.core.CompanyFeatures.PAY_EMPLOYER_COST)) return BigDecimal.ZERO;
        return employerShare(base, rate);
    }

    private static BigDecimal employerShare(BigDecimal base, BigDecimal rate) {
        if (base == null || rate == null) return BigDecimal.ZERO;
        return base.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    public static void putTaxPolicyVars(Map<String, BigDecimal> vars, TaxPolicy policy, Employee employee,
                                         int dependentCount) {
        BigDecimal raw = vars.getOrDefault("INSURANCE_SALARY", BigDecimal.ZERO);
        BigDecimal regionMinWage = policy.minWageOfRegion(com.bosskin.core.HrmCompany.of(employee.getCompany()).getMinWageRegion());
        BigDecimal insuranceCap = policy.getReferenceWage()
            .multiply(BigDecimal.valueOf(policy.getInsuranceCapMultiplier()));
        BigDecimal unemploymentCap = regionMinWage
            .multiply(BigDecimal.valueOf(policy.getUnemploymentCapMultiplier()));
        // Bước M: sàn = lương tối thiểu vùng; không có lương đóng BH (0) → không đóng
        BigDecimal floor = raw.signum() > 0 ? regionMinWage : BigDecimal.ZERO;
        BigDecimal dependents = BigDecimal.valueOf(dependentCount);
        vars.put("PERSONAL_DEDUCTION",  policy.getPersonalDeduction());
        vars.put("DEPENDENT_DEDUCTION", policy.getDependentDeduction());
        vars.put("DEPENDENTS",          dependents);
        vars.put("FAMILY_DEDUCTION",    policy.getPersonalDeduction().add(policy.getDependentDeduction().multiply(dependents)));
        vars.put("INSURANCE_FLOOR",     regionMinWage);
        vars.put("INSURANCE_CAP",       insuranceCap);
        vars.put("INSURANCE_BASE",      raw.min(insuranceCap).max(floor));
        vars.put("UNEMPLOYMENT_CAP",    unemploymentCap);
        vars.put("UNEMPLOYMENT_BASE",   raw.min(unemploymentCap).max(floor));
    }

    /**
     * Biến khung giờ (V38, V97): khung khai trong BẬC LƯƠNG theo giờ. Mỗi mã khung của công ty (hợp mã của mọi bậc) có {@code CODE} / {@code CODE_OT}
     * (giờ) và {@code CODE_RATE} (đơn giá khung của bậc nhân viên đang ở; bậc không có mã đó = 0). Giờ làm chia theo ô giờ lúc duyệt công
     * ({@code snap_hour_minutes}); giờ ngoài mọi khung của bậc → {@code BAND_OUTSIDE_HOURS} / {@code BAND_OUTSIDE_OT_HOURS} (công thức tự tính giá cơ bản).
     * {@code BAND_PAY} / {@code BAND_OT_PAY} = Σ giờ × đơn giá khung (OT chưa nhân hệ số). Bậc không có khung → mọi biến khung = 0.
     */
    public void putBandVars(Map<String, BigDecimal> vars, List<Attendance> attendances, Employee employee, SalaryGrade grade) {
        Long companyId = employee.getCompany().getId();
        Set<String> codes = PayrollService.memo("bcodes|" + companyId, () -> gradeBandService.codes(companyId));
        final Long gradeIdB = grade != null ? grade.getId() : null;
        // Tính năng PAY_BAND (system admin) tắt = không chia giờ theo khung: biến khung vẫn có nhưng bằng 0, công thức không vỡ
        boolean bandFeature = employee.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.PAY_BAND);
        List<com.bosskin.entity.payroll.SalaryGradeBand> gradeBands = bandFeature && grade != null && grade.getPayType() == SalaryGrade.PayType.HOURLY
            ? PayrollService.memo("gbands|" + gradeIdB, () -> gradeBandService.bandsOfGrade(gradeIdB)) : List.of();
        List<HourSlotBands.Def> slotDefs = gradeBands.stream()
            .map(gb -> new HourSlotBands.Def(gb.getCode(), gb.getStartHour(), gb.getEndHour())).toList();
        Map<String, long[]> slotMinutes = new java.util.HashMap<>();
        long[] outside = new long[2];
        if (!gradeBands.isEmpty()) {
            for (Attendance a : attendances) {
                Map<String, int[]> hours = a.readHourMinutes();
                if (hours.isEmpty()) {
                    double total = nz(a.getSnapDayHours()) + nz(a.getSnapNightHours()) + nz(a.getSnapDayOt()) + nz(a.getSnapNightOt());
                    if (total > 0) {   // công đã duyệt trước V95 chưa bù ô giờ: không tính lặng lẽ thiếu tiền khung
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.hour_minutes_missing|"
                            + employee.getFullName() + "|" + a.getDate());
                    }
                    continue;
                }
                for (var e : hours.entrySet()) {
                    int[] m = e.getValue();
                    String hit = HourSlotBands.bandOf(slotDefs, e.getKey());
                    long[] t = hit == null ? outside : slotMinutes.computeIfAbsent(hit, k -> new long[2]);
                    t[0] += m[0]; t[1] += m[1];
                }
            }
        }
        BigDecimal bandPay = BigDecimal.ZERO, bandOtPay = BigDecimal.ZERO;
        Map<String, com.bosskin.entity.payroll.SalaryGradeBand> byCode = new java.util.HashMap<>();
        for (com.bosskin.entity.payroll.SalaryGradeBand gb : gradeBands) byCode.put(gb.getCode(), gb);
        for (String code : codes) {
            long[] m = slotMinutes.getOrDefault(code, new long[2]);
            com.bosskin.entity.payroll.SalaryGradeBand gb = byCode.get(code);
            BigDecimal rate = gb != null ? gb.getRate() : BigDecimal.ZERO;
            vars.put(code, BigDecimal.valueOf(m[0]).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            vars.put(code + "_OT", BigDecimal.valueOf(m[1]).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            BigDecimal otRate = gb != null && gb.getOtRate() != null ? gb.getOtRate() : rate;
            vars.put(code + "_RATE", rate);
            vars.put(code + "_OT_RATE", otRate);
            bandPay = bandPay.add(BigDecimal.valueOf(m[0]).multiply(rate).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            bandOtPay = bandOtPay.add(BigDecimal.valueOf(m[1]).multiply(otRate).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        }
        vars.put("BAND_PAY", bandPay);
        vars.put("BAND_OT_PAY", bandOtPay);
        vars.put("BASE_OT_RATE", grade == null ? BigDecimal.ZERO
            : grade.getBaseOtRate() != null ? grade.getBaseOtRate() : (grade.getBaseRate() != null ? grade.getBaseRate() : BigDecimal.ZERO));
        vars.put("BAND_OUTSIDE_HOURS", BigDecimal.valueOf(outside[0]).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        vars.put("BAND_OUTSIDE_OT_HOURS", BigDecimal.valueOf(outside[1]).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
    }

    public Map<String, BigDecimal> buildFormulaVariables(
            List<Attendance> attendances, BigDecimal baseRate,
            Employee employee, PayrollPeriod period, WorkCalendarService.CalendarView calendar, Long deptId,
            boolean customRange) {

        // ── Ngày công ─────────────────────────────────────────────────────────
        long presentDays = attendances.stream()
            .filter(a -> a.getStatus() == Attendance.Status.PRESENT || a.getStatus() == Attendance.Status.LATE)
            .map(Attendance::getDate)
            .distinct()
            .count();
        long absentDays = attendances.stream()
            .filter(a -> a.getStatus() == Attendance.Status.ABSENT)
            .map(Attendance::getDate)
            .distinct()
            .count();
        long leaveDays = attendances.stream()
            .filter(a -> a.getStatus() == Attendance.Status.LEAVE)
            .map(Attendance::getDate)
            .distinct()
            .count();

        // ── Work flags (đếm theo ngày duy nhất, lấy từ workFlags snapshot) ──
        java.util.Set<java.time.LocalDate> onTimeDates    = new java.util.HashSet<>();
        java.util.Set<java.time.LocalDate> lateInDates    = new java.util.HashSet<>();
        java.util.Set<java.time.LocalDate> earlyOutDates  = new java.util.HashSet<>();
        java.util.Set<java.time.LocalDate> overtimeDates  = new java.util.HashSet<>();
        for (Attendance a : attendances) {
            if (a.getWorkFlags() == null || a.getWorkFlags().isBlank()) continue;
            java.time.LocalDate d = a.getDate();
            for (String flag : a.getWorkFlags().split(",")) {
                switch (flag.trim()) {
                    case "ON_TIME"   -> onTimeDates.add(d);
                    case "LATE_IN"   -> lateInDates.add(d);
                    case "EARLY_OUT" -> earlyOutDates.add(d);
                    case "OVERTIME"  -> overtimeDates.add(d);
                }
            }
        }

        // ── Giờ công ──────────────────────────────────────────────────────────
        double dayHours = attendances.stream()
            .mapToDouble(a -> a.getSnapDayHours() != null ? a.getSnapDayHours() : 0).sum();
        double nightHours = attendances.stream()
            .mapToDouble(a -> a.getSnapNightHours() != null ? a.getSnapNightHours() : 0).sum();
        double dayOt = attendances.stream()
            .mapToDouble(a -> a.getSnapDayOt() != null ? a.getSnapDayOt() : 0).sum();
        double nightOt = attendances.stream()
            .mapToDouble(a -> a.getSnapNightOt() != null ? a.getSnapNightOt() : 0).sum();
        double totalOt = dayOt + nightOt;

        // ── Thâm niên (tính đến ngày đầu kỳ lương) ───────────────────────────
        java.time.LocalDate refDate = period.from();
        java.time.LocalDate joinDate = employee.getJoinDate() != null ? employee.getJoinDate() : refDate;
        java.time.Period tenure = java.time.Period.between(joinDate, refDate);
        long tenureYears  = tenure.getYears();
        long tenureMonths = tenureYears * 12L + tenure.getMonths();
        long tenureDays   = java.time.temporal.ChronoUnit.DAYS.between(joinDate, refDate);

        // ── Contract salary ───────────────────────────────────────────────────
        BigDecimal contractSalary = employee.getContractSalary() != null
            ? employee.getContractSalary() : BigDecimal.ZERO;

        // ── Build map ─────────────────────────────────────────────────────────
        Map<String, BigDecimal> vars = new HashMap<>();
        vars.put("PRESENT_DAYS",    BigDecimal.valueOf(presentDays));
        vars.put("ABSENT_DAYS",     BigDecimal.valueOf(absentDays));
        vars.put("LEAVE_DAYS",      BigDecimal.valueOf(leaveDays));
        vars.put("ON_TIME_DAYS",    BigDecimal.valueOf(onTimeDates.size()));
        vars.put("LATE_IN_DAYS",    BigDecimal.valueOf(lateInDates.size()));
        vars.put("EARLY_OUT_DAYS",  BigDecimal.valueOf(earlyOutDates.size()));
        vars.put("OVERTIME_DAYS",   BigDecimal.valueOf(overtimeDates.size()));
        vars.put("DAY_HOURS",       BigDecimal.valueOf(dayHours).setScale(2, RoundingMode.HALF_UP));
        vars.put("NIGHT_HOURS",     BigDecimal.valueOf(nightHours).setScale(2, RoundingMode.HALF_UP));
        vars.put("DAY_OT",          BigDecimal.valueOf(dayOt).setScale(2, RoundingMode.HALF_UP));
        vars.put("NIGHT_OT",        BigDecimal.valueOf(nightOt).setScale(2, RoundingMode.HALF_UP));
        vars.put("TOTAL_OT_HOURS",  BigDecimal.valueOf(totalOt).setScale(2, RoundingMode.HALF_UP));
        vars.put("BASE_RATE",       baseRate);
        vars.put("CONTRACT_SALARY", contractSalary);
        vars.put("TENURE_YEARS",    BigDecimal.valueOf(tenureYears));
        vars.put("TENURE_MONTHS",   BigDecimal.valueOf(tenureMonths));
        vars.put("TENURE_DAYS",     BigDecimal.valueOf(tenureDays));

        // L3: biến cài đặt trước đây được công bố nhưng không bao giờ gán giá trị
        Company company = employee.getCompany();
        WorkCalendarService.PeriodDays periodDays = calendar.periodDays(deptId, period.from(), period.to());
        // khoảng ngày tuỳ chọn: luôn theo lịch; cách tính dùng chung với Tổng quan (WorkCalendarService.standardDaysOf)
        vars.put("STANDARD_WORK_DAYS", WorkCalendarService.standardDaysOf(company, calendar, deptId, period.from(), period.to(), customRange));
        vars.put("HOLIDAY_DAYS", periodDays.holidayDays());
        double holidayHours = attendances.stream()
            .filter(a -> calendar.isHolidayOff(a.getDate()))
            .mapToDouble(a -> (a.getSnapDayHours() != null ? a.getSnapDayHours() : 0)
                + (a.getSnapNightHours() != null ? a.getSnapNightHours() : 0)
                + (a.getSnapDayOt() != null ? a.getSnapDayOt() : 0)
                + (a.getSnapNightOt() != null ? a.getSnapNightOt() : 0))
            .sum();
        vars.put("HOLIDAY_OT_HOURS", BigDecimal.valueOf(holidayHours).setScale(2, RoundingMode.HALF_UP));
        vars.put("HOURS_PER_DAY", com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay() != null
            ? com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay() : BigDecimal.valueOf(8));

        // L1: ngày nghỉ phép có lương / không lương (theo snapshot khi duyệt công)
        java.util.Map<Long, java.time.LocalDate> leaveAttDates = attendances.stream()
            .filter(a -> a.getStatus() == Attendance.Status.LEAVE)
            .collect(java.util.stream.Collectors.toMap(Attendance::getId, Attendance::getDate, (x, y) -> x));
        java.util.Set<java.time.LocalDate> paidLeaveDates = new java.util.HashSet<>();
        java.util.Set<java.time.LocalDate> unpaidLeaveDates = new java.util.HashSet<>();
        if (!leaveAttDates.isEmpty()) {
            for (var al : approveLeaveRepository.findByAttendanceIdIn(leaveAttDates.keySet())) {
                java.time.LocalDate d = leaveAttDates.get(al.getAttendance().getId());
                if (d == null) continue;
                (al.isPaid() ? paidLeaveDates : unpaidLeaveDates).add(d);
            }
            unpaidLeaveDates.removeAll(paidLeaveDates);
        }
        vars.put("PAID_LEAVE_DAYS",   BigDecimal.valueOf(paidLeaveDates.size()));
        vars.put("UNPAID_LEAVE_DAYS", BigDecimal.valueOf(unpaidLeaveDates.size()));
        return vars;
    }

    private static double nz(Double v) { return v == null ? 0 : v; }
}
