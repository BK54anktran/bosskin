package com.bosskin.service;

import com.bosskin.core.PayrollPeriod;
import com.bosskin.entity.Attendance;
import com.bosskin.entity.Company;
import com.bosskin.entity.Employee;
import com.bosskin.entity.FormulaVariable;
import com.bosskin.entity.Payroll;
import com.bosskin.entity.TaxPolicy;
import com.bosskin.entity.SalaryFormula;
import com.bosskin.entity.SalaryHistory;
import com.bosskin.entity.SalaryGrade;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.bosskin.repository.AttendanceRepository;
import com.bosskin.repository.EmployeeRepository;
import com.bosskin.repository.FormulaVariableRepository;
import com.bosskin.repository.PayrollRepository;
import com.bosskin.repository.SalaryFormulaRepository;
import com.bosskin.repository.SalaryHistoryRepository;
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

@lombok.extern.slf4j.Slf4j
@Service
@RequiredArgsConstructor
public class PayrollService {

    private static final BigDecimal DEFAULT_SOCIAL_INS_RATE   = new BigDecimal("0.08");
    private static final BigDecimal DEFAULT_HEALTH_INS_RATE   = new BigDecimal("0.015");
    private static final BigDecimal DEFAULT_UNEMPLOYMENT_RATE = new BigDecimal("0.01");

    private final EmployeeNotifier employeeNotifier;
    private final PayrollRepository          payrollRepository;
    private final EmployeeRepository         employeeRepository;
    private final AttendanceRepository       attendanceRepository;
    private final SalaryHistoryRepository    salaryHistoryRepository;
    private final SalaryFormulaRepository    salaryFormulaRepository;
    private final FormulaVariableRepository  formulaVariableRepository;
    private final FormulaEngine              formulaEngine;
    private final com.bosskin.repository.AttendanceApproveLeaveRepository approveLeaveRepository;
    private final ObjectMapper               objectMapper;
    private final TaxPolicyService           taxPolicyService;
    private final WorkCalendarService        workCalendarService;
    private final JobHistoryService          jobHistoryService;
    private final ContractService            contractService;
    private final DependentService           dependentService;
    private final TimeBandService            timeBandService;
    private final KpiPayrollService          kpiPayrollService;
    private final PiecePayrollService        piecePayrollService;

    /** Bộ nhớ tạm của MỘT lượt ước tính theo ngày ({@link #dayGross}): phần phụ thuộc kỳ + nhân viên (công thức, lịch, hợp đồng…) chỉ truy vấn một lần. */
    private static final ThreadLocal<Map<String, Object>> DAY_MEMO = new ThreadLocal<>();

    @SuppressWarnings("unchecked")
    private <T> T memo(String key, java.util.function.Supplier<T> supplier) {
        Map<String, Object> m = DAY_MEMO.get();
        if (m == null) return supplier.get();
        if (m.containsKey(key)) return (T) m.get(key);
        T v = supplier.get();
        m.put(key, v);
        return v;
    }

    @Transactional
    public Payroll generatePayroll(Long employeeId, int year, int month) {
        return generatePayroll(employeeId, year, month, null);
    }

    @Transactional
    public Payroll generatePayrollWithFormula(Long employeeId, int year, int month, SalaryFormula inlineFormula) {
        return doGeneratePayroll(employeeId, year, month, null, inlineFormula);
    }

    @Transactional
    public Payroll generatePayroll(Long employeeId, int year, int month, Long formulaId) {
        if (payrollRepository.findByEmployeeIdAndYearAndMonthAndPeriodType(employeeId, year, month, Payroll.PeriodType.MONTHLY).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.payroll.already_exists");
        }
        Employee employee = employeeRepository.findById(employeeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        PayrollPeriod period = PayrollPeriod.of(year, month, com.bosskin.core.HrmCompany.of(employee.getCompany()).getPayrollCutoffDay());
        requireNoOverlap(employeeId, period, null);
        return doGeneratePayroll(employeeId, year, month, formulaId, null);
    }

    /** Giới hạn khoảng ngày của phiếu lương tuỳ chọn (ngày). */
    public static final int MAX_CUSTOM_PERIOD_DAYS = 93;

    /**
     * Phiếu lương theo khoảng ngày tuỳ chọn [from, to] (V39): tính y như phiếu tháng nhưng trên đúng khoảng ngày đó —
     * công đã duyệt, công chuẩn theo lịch làm việc (luôn theo lịch, bất kể cài đặt công chuẩn cố định), lương hợp đồng bình quân từng đoạn.
     * Thuế / BH tính theo chính sách hiệu lực ở ngày cuối và giữ nguyên cách tính theo tháng — công thức quyết định có dùng hay không.
     * Không được chồng ngày với phiếu khác của cùng nhân viên.
     */
    @Transactional
    public Payroll generateCustom(Long employeeId, java.time.LocalDate from, java.time.LocalDate to, Long formulaId) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.period_invalid");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1 > MAX_CUSTOM_PERIOD_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.period_too_long|" + MAX_CUSTOM_PERIOD_DAYS);
        }
        PayrollPeriod period = new PayrollPeriod(from, to);
        requireNoOverlap(employeeId, period, null);
        return payrollRepository.save(computePayroll(employeeId, period, to.getYear(), to.getMonthValue(),
            Payroll.PeriodType.CUSTOM, formulaId, null, ManualAdjustments.NONE));
    }

    private void requireNoOverlap(Long employeeId, PayrollPeriod period, Long excludeId) {
        // nối tiếp theo nhân viên: hai yêu cầu cùng lúc không cùng lọt qua kiểm tra chồng ngày
        employeeRepository.lockById(employeeId);
        var clash = payrollRepository.findOverlapping(employeeId, period.from(), period.to(), excludeId);
        if (!clash.isEmpty()) {
            Payroll c = clash.get(0);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.payroll.period_overlap|" + c.getPeriodFrom() + "|" + c.getPeriodTo());
        }
    }

    /**
     * Tổng lương gộp (GROSS) do công của MỘT ngày tạo ra, tính bằng đúng công thức lương của bậc (cùng đường tính với phiếu lương):
     * chạy công thức trên KỲ LƯƠNG chứa ngày đó (công chuẩn, lịch, hợp đồng… như phiếu tháng) nhưng chỉ với công của ngày, rồi
     * trừ phần "nền" của cùng kỳ khi không có công nào (phụ cấp / thưởng / lương sản phẩm… cố định theo kỳ) để không bị tính lặp mỗi ngày.
     * Không ghi dữ liệu. {@code baselineCache} (khoá nhân viên|đầu kỳ) dùng chung trong một lượt để mỗi kỳ chỉ tính nền một lần.
     * Lỗi cấu hình (chưa có công thức, thiếu đơn giá khung giờ…) ném ra như khi tạo phiếu — nơi gọi quyết định cách xử lý.
     */
    @Transactional(readOnly = true)
    public BigDecimal dayGross(Long employeeId, java.time.LocalDate day, Map<String, BigDecimal> baselineCache) {
        Employee employee = employeeRepository.findById(employeeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        PayrollPeriod period = PayrollPeriod.containing(day,
            com.bosskin.core.HrmCompany.of(employee.getCompany()).getPayrollCutoffDay());
        int year = period.to().getYear(), month = period.to().getMonthValue();
        String key = employeeId + "|" + period.from();
        BigDecimal baseline = baselineCache.get(key);
        if (baseline == null) {
            baseline = computePayroll(employeeId, period, year, month, Payroll.PeriodType.MONTHLY, null, null,
                ManualAdjustments.NONE, a -> false).getGrossSalary();
            baselineCache.put(key, baseline);
        }
        BigDecimal withDay = computePayroll(employeeId, period, year, month, Payroll.PeriodType.MONTHLY, null, null,
            ManualAdjustments.NONE, a -> day.equals(a.getDate())).getGrossSalary();
        BigDecimal diff = withDay.subtract(baseline);
        return diff.signum() < 0 ? BigDecimal.ZERO : diff;
    }

    /** Mở bộ nhớ tạm cho một lượt gọi {@link #dayGross} liên tiếp (phải gọi {@link #endDayCostScope()} trong finally). */
    public void beginDayCostScope() {
        DAY_MEMO.set(new java.util.HashMap<>());
    }

    public void endDayCostScope() {
        DAY_MEMO.remove();
    }

    /** Khoản chỉnh tay trên bảng lương nháp: phụ cấp, thưởng cộng vào GROSS; khấu trừ khác trừ sau NET. */
    public record ManualAdjustments(BigDecimal allowance, BigDecimal bonus, BigDecimal otherDeductions) {
        static final ManualAdjustments NONE = new ManualAdjustments(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        BigDecimal allowanceOrZero()       { return allowance != null ? allowance : BigDecimal.ZERO; }
        BigDecimal bonusOrZero()           { return bonus != null ? bonus : BigDecimal.ZERO; }
        BigDecimal otherDeductionsOrZero() { return otherDeductions != null ? otherDeductions : BigDecimal.ZERO; }
    }

    private Payroll doGeneratePayroll(Long employeeId, int year, int month, Long formulaId, SalaryFormula inlineFormula) {
        return payrollRepository.save(computePayroll(employeeId, null, year, month, Payroll.PeriodType.MONTHLY,
            formulaId, inlineFormula, ManualAdjustments.NONE));
    }

    /** Tính bảng lương (chưa lưu). */
    private Payroll computePayroll(Long employeeId, PayrollPeriod explicitPeriod, int year, int month,
                                   Payroll.PeriodType periodType, Long formulaId, SalaryFormula inlineFormula,
                                   ManualAdjustments manual) {
        return computePayroll(employeeId, explicitPeriod, year, month, periodType, formulaId, inlineFormula, manual, null);
    }

    /** Như trên; {@code attendanceFilter} (null = mọi công đã duyệt trong kỳ) chỉ giữ lại công thoả điều kiện — dùng để ước tính chi phí theo ngày. */
    private Payroll computePayroll(Long employeeId, PayrollPeriod explicitPeriod, int year, int month,
                                   Payroll.PeriodType periodType, Long formulaId, SalaryFormula inlineFormula,
                                   ManualAdjustments manual, java.util.function.Predicate<Attendance> attendanceFilter) {
        Employee employee = employeeRepository.findById(employeeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));

        PayrollPeriod period = explicitPeriod != null ? explicitPeriod
            : PayrollPeriod.of(year, month, com.bosskin.core.HrmCompany.of(employee.getCompany()).getPayrollCutoffDay());
        // Bước I: thông số thuế / BH theo chính sách hiệu lực ở ngày cuối kỳ; PIT_VN dùng biểu của chính sách đó
        TaxPolicy policy = memo("tax|" + period.to(), () -> taxPolicyService.forDate(period.to()));
        return formulaEngine.withPitBrackets(memo("brk|" + period.to(), () -> taxPolicyService.bracketsOf(policy)),
            () -> computePayroll(employee, period, policy, year, month, periodType, formulaId, inlineFormula, manual, attendanceFilter));
    }

    private Payroll computePayroll(Employee employee, PayrollPeriod period, TaxPolicy policy, int year, int month,
                                   Payroll.PeriodType periodType,
                                   Long formulaId, SalaryFormula inlineFormula, ManualAdjustments manual,
                                   java.util.function.Predicate<Attendance> attendanceFilter) {
        Long employeeId = employee.getId();
        // Bước K: phòng ban / bậc lương theo mốc công tác hiệu lực ở ngày cuối kỳ (NV chuyển giữa kỳ vẫn đúng)
        JobHistoryService.Effective effective = memo("eff|" + employeeId + "|" + period.to(),
            () -> jobHistoryService.effectiveOn(employee, period.to()));
        SalaryGrade grade = effective.salaryGrade();

        BigDecimal baseSalary;
        if (grade != null) {
            baseSalary = grade.getBaseRate();
        } else {
            SalaryHistory salaryHistory = salaryHistoryRepository
                .findTopByEmployeeIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(employeeId, period.from())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "error.payroll.salary_not_configured"));
            baseSalary = salaryHistory.getBaseSalary();
        }

        List<Attendance> attendances = memo("att|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> attendanceRepository.findApprovedByEmployeeAndDateRange(employeeId, period.from(), period.to()));
        if (attendanceFilter != null) attendances = attendances.stream().filter(attendanceFilter).toList();

        long presentDays = attendances.stream()
            .filter(a -> a.getStatus() == Attendance.Status.PRESENT || a.getStatus() == Attendance.Status.LATE)
            .map(Attendance::getDate)
            .distinct()
            .count();

        double totalOvertimeDouble = attendances.stream()
            .mapToDouble(a -> (a.getSnapDayOt() != null ? a.getSnapDayOt() : 0)
                            + (a.getSnapNightOt() != null ? a.getSnapNightOt() : 0))
            .sum();
        BigDecimal totalOvertime = BigDecimal.valueOf(totalOvertimeDouble).setScale(2, RoundingMode.HALF_UP);

        BigDecimal snapDayHours   = BigDecimal.valueOf(attendances.stream().mapToDouble(a -> a.getSnapDayHours()   != null ? a.getSnapDayHours()   : 0).sum()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal snapNightHours = BigDecimal.valueOf(attendances.stream().mapToDouble(a -> a.getSnapNightHours() != null ? a.getSnapNightHours() : 0).sum()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal snapDayOt      = BigDecimal.valueOf(attendances.stream().mapToDouble(a -> a.getSnapDayOt()      != null ? a.getSnapDayOt()      : 0).sum()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal snapNightOt    = BigDecimal.valueOf(attendances.stream().mapToDouble(a -> a.getSnapNightOt()    != null ? a.getSnapNightOt()    : 0).sum()).setScale(2, RoundingMode.HALF_UP);

        // Resolve formula: inline > formulaId > auto-lookup
        SalaryFormula formula;
        if (inlineFormula != null) {
            formula = inlineFormula;
        } else {
            Optional<SalaryFormula> formulaOpt;
            if (formulaId != null) {
                formulaOpt = salaryFormulaRepository.findById(formulaId);
            } else if (grade != null) {
                final SalaryGrade gradeF = grade;
                formulaOpt = memo("frm|" + gradeF.getId() + "|" + period.from(), () -> {
                    Optional<SalaryFormula> f = salaryFormulaRepository
                        .findTopBySalaryGradeIdAndEffectiveDateLessThanEqualOrderByEffectiveDateDesc(
                            gradeF.getId(), period.from());
                    return f.isPresent() ? f : salaryFormulaRepository
                        .findTopBySalaryGradeIdOrderByEffectiveDateDesc(gradeF.getId());
                });
            } else {
                formulaOpt = Optional.empty();
            }
            formula = formulaOpt.orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.formula_not_configured"));
        }

        BigDecimal grossSalary;
        BigDecimal socialInsurance;
        BigDecimal healthInsurance;
        BigDecimal unemploymentInsurance;
        BigDecimal personalIncomeTax;
        BigDecimal netSalary;
        BigDecimal overtimePay;
        Map<String, Payroll.DeductionEntry> customDeductions = new java.util.LinkedHashMap<>();
        Map<String, Payroll.DeductionEntry> incomeEntries    = new java.util.LinkedHashMap<>();
        Map<String, Payroll.DeductionEntry> allowanceEntries = new java.util.LinkedHashMap<>();
        Map<String, Payroll.DeductionEntry> displayEntries   = new java.util.LinkedHashMap<>();

        // Bước J: công chuẩn / ngày lễ theo lịch tuần của phòng + danh sách ngày lễ
        WorkCalendarService.CalendarView calendar = memo("cal|" + employee.getCompany().getId() + "|" + period.from() + "|" + period.to(),
            () -> workCalendarService.view(employee.getCompany().getId(), period.from(), period.to()));
        Long effectiveDeptId = JobHistoryService.deptId(effective.department());
        Map<String, BigDecimal> vars = buildFormulaVariables(attendances, baseSalary, employee, period, calendar,
            effectiveDeptId, periodType == Payroll.PeriodType.CUSTOM);
        putBandVars(vars, attendances, employee, grade);
        KpiPayrollService.Result kpi = memo("kpi|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> kpiPayrollService.variables(employee, period, year, month, periodType));
        vars.putAll(kpi.vars());
        final SalaryGrade gradeP = grade;
        PiecePayrollService.Result piece = memo("pc|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> piecePayrollService.variables(employee, gradeP, period, calendar, effectiveDeptId));
        vars.putAll(piece.vars());
        putContractVars(vars, memo("ct|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> contractService.payTerms(employee, period, calendar, effectiveDeptId)), baseSalary);
        // Bước M: số người phụ thuộc được giảm trừ trong tháng của kỳ
        // V26: tính năng người phụ thuộc tắt → coi như không có người phụ thuộc
        int dependents = employee.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.PAY_DEPENDENT)
            ? memo("dep|" + employeeId + "|" + year + "-" + month,
                () -> dependentService.countDeductible(employeeId, java.time.YearMonth.of(year, month))) : 0;
        putTaxPolicyVars(vars, policy, employee, dependents);

        List<FormulaVariable> globalVarList = memo("gv|" + employee.getCompany().getId(),
            () -> formulaVariableRepository.findByCompanyIdOrderByName(employee.getCompany().getId()));
        Map<String, String> globalVarExprs = globalVarList.stream()
            .collect(java.util.stream.Collectors.toMap(
                FormulaVariable::getName, FormulaVariable::getExpression));
        Map<String, String> allCustomExprs = new java.util.LinkedHashMap<>(globalVarExprs);
        if (formula.getCustomVars() != null) allCustomExprs.putAll(formula.getCustomVars());
        sortedByOrder(formula.getIncomeVars()).forEach((k, v) -> {
            if (v != null && v.getExpression() != null) allCustomExprs.put(k, v.getExpression());
        });
        sortedByOrder(formula.getAllowanceVars()).forEach((k, v) -> {
            if (v != null && v.getExpression() != null) allCustomExprs.put(k, v.getExpression());
        });
        // L2: chỉ tính các biến tuỳ chỉnh/global thực sự được dùng — một biến global lỗi mà không
        // công thức nào dùng không còn làm hỏng lương mọi người.
        java.util.Set<String> roots = new java.util.HashSet<>(IMPLICIT_SYSTEM_VARS);
        roots.addAll(formulaEngine.referencedVariables(formula.getExpressionGross()));
        roots.addAll(formulaEngine.referencedVariables(formula.getExpressionNet()));
        if (formula.getDisplayVars() != null) {
            formula.getDisplayVars().values().forEach(v -> { if (v != null) roots.addAll(formulaEngine.referencedVariables(v.getExpression())); });
        }
        for (var group : java.util.Arrays.asList(formula.getDeductionVars(), formula.getIncomeVars(), formula.getAllowanceVars())) {
            if (group == null) continue;
            group.forEach((k, v) -> { roots.add(k); if (v != null) roots.addAll(formulaEngine.referencedVariables(v.getExpression())); });
        }
        Map<String, String> usedCustomExprs = formulaEngine.keepReachable(allCustomExprs, roots);
        // Biến bảo hiểm/thuế do hệ thống tính (nếu công ty không tự định nghĩa) có sau GROSS
        java.util.Set<String> systemComputed = new java.util.HashSet<>(SYSTEM_COMPUTED_VARS);
        systemComputed.removeAll(usedCustomExprs.keySet());
        try {
            // Giai đoạn 1: biến không phụ thuộc GROSS → tính GROSS
            java.util.Set<String> notYet = new java.util.HashSet<>(systemComputed);
            notYet.add("GROSS");
            vars = formulaEngine.resolveCustomVarsExcept(usedCustomExprs, vars, notYet);
            // L6: phụ cấp/thưởng chỉnh tay vào GROSS trước khi tính bảo hiểm, thuế, NET
            vars.put("ALLOWANCE_MANUAL", manual.allowanceOrZero());
            vars.put("BONUS", manual.bonusOrZero());
            vars.put("OTHER_DEDUCTIONS", manual.otherDeductionsOrZero());
            grossSalary = labeled("GROSS", formula.getExpressionGross(), vars)
                .add(manual.allowanceOrZero()).add(manual.bonusOrZero());
            vars.put("GROSS", grossSalary);
            // Giai đoạn 2: biến phụ thuộc GROSS (trừ bảo hiểm/thuế hệ thống)
            vars = formulaEngine.resolveCustomVarsExcept(usedCustomExprs, vars, systemComputed);

            // Bảo hiểm tính trên INSURANCE_SALARY (hợp đồng, bước L), đã áp trần theo chính sách (bước I)
            BigDecimal insuranceBase    = vars.get("INSURANCE_BASE");
            BigDecimal unemploymentBase = vars.get("UNEMPLOYMENT_BASE");
            BigDecimal socialRate   = vars.getOrDefault("SOCIAL_INS_RATE",  DEFAULT_SOCIAL_INS_RATE);
            BigDecimal healthRate   = vars.getOrDefault("HEALTH_INS_RATE",  DEFAULT_HEALTH_INS_RATE);
            BigDecimal unemployRate = vars.getOrDefault("UNEMPLOYMENT_RATE", DEFAULT_UNEMPLOYMENT_RATE);
            socialInsurance       = vars.getOrDefault("SOCIAL_INS",
                    insuranceBase.multiply(socialRate)).setScale(2, RoundingMode.HALF_UP);
            healthInsurance       = vars.getOrDefault("HEALTH_INS",
                    insuranceBase.multiply(healthRate)).setScale(2, RoundingMode.HALF_UP);
            unemploymentInsurance = vars.getOrDefault("UNEMPLOYMENT_INS",
                    unemploymentBase.multiply(unemployRate)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal taxableIncome = grossSalary
                .subtract(socialInsurance).subtract(healthInsurance)
                .subtract(unemploymentInsurance).subtract(vars.get("FAMILY_DEDUCTION"));
            personalIncomeTax = vars.getOrDefault("PIT",
                    taxableIncome.compareTo(BigDecimal.ZERO) > 0
                        ? FormulaEngine.pitVN(taxableIncome) : BigDecimal.ZERO);

            // V26: tính năng thuế & bảo hiểm tắt → lương không trừ thuế TNCN / BHXH / BHYT / BHTN (kể cả khi công thức riêng có đặt)
            if (!employee.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.PAY_TAX_INS)) {
                socialInsurance = healthInsurance = unemploymentInsurance = personalIncomeTax = BigDecimal.ZERO.setScale(2);
            }

            // L5: đưa bảo hiểm/thuế vào biến để công thức NET dùng đúng các số đã lưu
            vars.put("SOCIAL_INS", socialInsurance);
            vars.put("HEALTH_INS", healthInsurance);
            vars.put("UNEMPLOYMENT_INS", unemploymentInsurance);
            vars.put("TOTAL_INSURANCE", socialInsurance.add(healthInsurance).add(unemploymentInsurance));
            vars.put("PIT", personalIncomeTax);
            vars = formulaEngine.resolveCustomVars(usedCustomExprs, vars);

            evaluateVarGroup(sortedByOrder(formula.getDeductionVars()), vars, customDeductions);
            evaluateVarGroup(sortedByOrder(formula.getIncomeVars()),    vars, incomeEntries);
            evaluateVarGroup(sortedByOrder(formula.getAllowanceVars()), vars, allowanceEntries);
            evaluateDisplayGroup(sortedByOrder(formula.getDisplayVars()), vars, displayEntries);

            netSalary = labeled("NET", formula.getExpressionNet(), vars)
                .subtract(manual.otherDeductionsOrZero());
        } catch (FormulaEngine.FormulaEvaluationException e) {
            log.warn("Tính lương NV {} kỳ {}/{} lỗi công thức: {}", employeeId, month, year, e.getMessage());
            // Lỗi chi tiết cho FE: "key|tên NV|[biến] lý do"
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.payroll.formula_evaluation_failed|" + employee.getFullName() + "|"
                    + e.getMessage().replace('|', '/'));
        }
        overtimePay = vars.getOrDefault("DAY_OT", BigDecimal.ZERO)
            .add(vars.getOrDefault("NIGHT_OT", BigDecimal.ZERO));

        Payroll payroll = Payroll.builder()
            .employee(employee)
            .year(year)
            .month(month)
            .baseSalary(baseSalary)
            .overtimePay(overtimePay)
            .grossSalary(grossSalary)
            .socialInsurance(socialInsurance)
            .healthInsurance(healthInsurance)
            .unemploymentInsurance(unemploymentInsurance)
            .personalIncomeTax(personalIncomeTax)
            .customDeductions(customDeductions)
            .incomeEntries(incomeEntries)
            .allowanceEntries(allowanceEntries)
            .displayEntries(displayEntries)
            .kpiSnapshot(kpi.snapshot())
            .pieceSnapshot(piece.snapshot())
            .netSalary(netSalary)
            .payType(grade != null ? grade.getPayType().name() : null)
            .salaryGradeId(grade != null ? grade.getId() : null)
            .salaryGradeCode(grade != null ? grade.getCode() : null)
            .salaryGradeName(grade != null ? grade.getName() : null)
            .departmentId(JobHistoryService.deptId(effective.department()))
            .departmentName(jobHistoryService.deptName(effective.department()))
            .standardWorkDays(vars.get("STANDARD_WORK_DAYS"))
            .familyDeduction(vars.get("FAMILY_DEDUCTION"))
            .insuranceBase(vars.get("INSURANCE_BASE"))
            .dependents(dependents)
            .employerSocialIns(employerShare(employee.getCompany(), vars.get("INSURANCE_BASE"), com.bosskin.core.HrmCompany.of(employee.getCompany()).getEmployerSocialRate()))
            .employerHealthIns(employerShare(employee.getCompany(), vars.get("INSURANCE_BASE"), com.bosskin.core.HrmCompany.of(employee.getCompany()).getEmployerHealthRate()))
            .employerUnemploymentIns(employerShare(employee.getCompany(), vars.get("UNEMPLOYMENT_BASE"), com.bosskin.core.HrmCompany.of(employee.getCompany()).getEmployerUnemploymentRate()))
            .periodType(periodType)
            .periodFrom(period.from())
            .periodTo(period.to())
            .presentDays((int) presentDays)
            .totalOvertimeHours(totalOvertime)
            .dayHours(snapDayHours)
            .nightHours(snapNightHours)
            .dayOt(snapDayOt)
            .nightOt(snapNightOt)
            .allowance(manual.allowanceOrZero())
            .bonus(manual.bonusOrZero())
            .otherDeductions(manual.otherDeductionsOrZero())
            .build();

        return payroll;
    }

    /**
     * L7: tính lại bảng lương nháp NGAY TRÊN bản ghi đang có (một transaction): giữ id, trạng thái,
     * ghi chú, khoản chỉnh tay, công thức riêng. Tính lỗi thì bản nháp cũ còn nguyên.
     */
    @Transactional
    public Payroll recalculate(Long payrollId, Long formulaId) {
        Payroll payroll = getOrThrow(payrollId);
        if (payroll.getStatus() != Payroll.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.recalculate_non_draft");
        }
        return recalculateInPlace(payroll, formulaId);
    }

    private Payroll recalculateInPlace(Payroll payroll, Long formulaId) {
        SalaryFormula inline = payroll.getCustomFormula() != null ? toInlineFormula(payroll) : null;
        boolean custom = payroll.getPeriodType() == Payroll.PeriodType.CUSTOM && payroll.getPeriodFrom() != null && payroll.getPeriodTo() != null;
        Payroll fresh = computePayroll(payroll.getEmployee().getId(),
            custom ? new PayrollPeriod(payroll.getPeriodFrom(), payroll.getPeriodTo()) : null,
            payroll.getYear(), payroll.getMonth(), custom ? Payroll.PeriodType.CUSTOM : Payroll.PeriodType.MONTHLY,
            inline != null ? null : formulaId, inline,
            new ManualAdjustments(payroll.getAllowance(), payroll.getBonus(), payroll.getOtherDeductions()));
        copyComputed(fresh, payroll);
        return payrollRepository.save(payroll);
    }

    private SalaryFormula toInlineFormula(Payroll payroll) {
        Payroll.CustomFormula cf = payroll.getCustomFormula();
        return SalaryFormula.builder()
            .salaryGrade(payroll.getEmployee().getSalaryGrade())
            .name(cf.getName())
            .effectiveDate(com.bosskin.core.CompanyZone.today())
            .expressionGross(cf.getExpressionGross())
            .expressionNet(cf.getExpressionNet())
            .customVars(cf.getCustomVars() != null ? cf.getCustomVars() : new java.util.LinkedHashMap<>())
            .deductionVars(withSortOrder(cf.getDeductionVars()))
            .incomeVars(withSortOrder(cf.getIncomeVars()))
            .allowanceVars(withSortOrder(cf.getAllowanceVars()))
            .displayVars(withSortOrder(cf.getDisplayVars()))
            .build();
    }

    private static void copyComputed(Payroll src, Payroll dst) {
        dst.setBaseSalary(src.getBaseSalary());
        dst.setOvertimePay(src.getOvertimePay());
        dst.setGrossSalary(src.getGrossSalary());
        dst.setSocialInsurance(src.getSocialInsurance());
        dst.setHealthInsurance(src.getHealthInsurance());
        dst.setUnemploymentInsurance(src.getUnemploymentInsurance());
        dst.setPersonalIncomeTax(src.getPersonalIncomeTax());
        dst.setCustomDeductions(src.getCustomDeductions());
        dst.setIncomeEntries(src.getIncomeEntries());
        dst.setAllowanceEntries(src.getAllowanceEntries());
        dst.setDisplayEntries(src.getDisplayEntries());
        dst.setKpiSnapshot(src.getKpiSnapshot());
        dst.setPieceSnapshot(src.getPieceSnapshot());
        dst.setNetSalary(src.getNetSalary());
        dst.setPayType(src.getPayType());
        dst.setSalaryGradeId(src.getSalaryGradeId());
        dst.setSalaryGradeCode(src.getSalaryGradeCode());
        dst.setSalaryGradeName(src.getSalaryGradeName());
        dst.setDepartmentId(src.getDepartmentId());
        dst.setDepartmentName(src.getDepartmentName());
        dst.setStandardWorkDays(src.getStandardWorkDays());
        dst.setFamilyDeduction(src.getFamilyDeduction());
        dst.setInsuranceBase(src.getInsuranceBase());
        dst.setDependents(src.getDependents());
        dst.setEmployerSocialIns(src.getEmployerSocialIns());
        dst.setEmployerHealthIns(src.getEmployerHealthIns());
        dst.setEmployerUnemploymentIns(src.getEmployerUnemploymentIns());
        dst.setPeriodFrom(src.getPeriodFrom());
        dst.setPeriodTo(src.getPeriodTo());
        dst.setPresentDays(src.getPresentDays());
        dst.setTotalOvertimeHours(src.getTotalOvertimeHours());
        dst.setDayHours(src.getDayHours());
        dst.setNightHours(src.getNightHours());
        dst.setDayOt(src.getDayOt());
        dst.setNightOt(src.getNightOt());
        dst.setAllowance(src.getAllowance());
        dst.setBonus(src.getBonus());
        dst.setOtherDeductions(src.getOtherDeductions());
    }

    @Transactional
    public Payroll patchDraft(Long payrollId, BigDecimal allowance, BigDecimal bonus,
                               BigDecimal otherDeductions, String note,
                               Payroll.CustomFormula customFormula) {
        Payroll payroll = getOrThrow(payrollId);
        if (payroll.getStatus() != Payroll.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.payroll.edit_non_draft");
        }
        if ((allowance != null && allowance.signum() < 0) || (bonus != null && bonus.signum() < 0)
                || (otherDeductions != null && otherDeductions.signum() < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.negative_adjustment");
        }
        if (customFormula != null) payroll.setCustomFormula(customFormula);
        if (allowance != null)       payroll.setAllowance(allowance);
        if (bonus != null)           payroll.setBonus(bonus);
        if (otherDeductions != null) payroll.setOtherDeductions(otherDeductions);
        if (note != null)            payroll.setNote(note);
        // L6: luôn tính lại theo công thức (phụ cấp/thưởng vào GROSS → BH/thuế/NET tính lại),
        // không còn ghi đè NET bằng công thức cứng gross − BH − thuế
        return recalculateInPlace(payroll, null);
    }

    @Transactional
    public Payroll approve(Long payrollId) {
        return approve(payrollId, null);
    }

    @Transactional
    public Payroll approve(Long payrollId, Long approvedById) {
        Payroll payroll = getOrThrow(payrollId);
        if (payroll.getStatus() != Payroll.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.payroll.approve_non_draft");
        }
        payroll.setStatus(Payroll.Status.APPROVED);
        payroll.setApprovedAt(com.bosskin.core.CompanyZone.now());
        payroll.setApprovedById(approvedById);
        employeeNotifier.notify(payroll.getEmployee(), "PAYROLL", "payrollApproved", java.util.Map.of("kind", "PAYROLL"), payroll.getMonth() + "/" + payroll.getYear());
        return payrollRepository.save(payroll);
    }

    @Transactional
    public Payroll markAsPaid(Long payrollId) {
        return markAsPaid(payrollId, null);
    }

    @Transactional
    public Payroll markAsPaid(Long payrollId, Long paidById) {
        Payroll payroll = getOrThrow(payrollId);
        if (payroll.getStatus() != Payroll.Status.APPROVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "error.payroll.pay_non_approved");
        }
        payroll.setStatus(Payroll.Status.PAID);
        payroll.setPaidAt(com.bosskin.core.CompanyZone.now());
        payroll.setPaidById(paidById);
        employeeNotifier.notify(payroll.getEmployee(), "PAYROLL", "payrollPaid", java.util.Map.of("kind", "PAYROLL"), payroll.getMonth() + "/" + payroll.getYear());
        return payrollRepository.save(payroll);
    }

    private static Map<String, SalaryFormula.DeductionVar> withSortOrder(Map<String, SalaryFormula.DeductionVar> vars) {
        if (vars == null || vars.isEmpty()) return new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, SalaryFormula.DeductionVar> result = new java.util.LinkedHashMap<>();
        int i = 0;
        for (Map.Entry<String, SalaryFormula.DeductionVar> e : vars.entrySet()) {
            SalaryFormula.DeductionVar dv = e.getValue();
            result.put(e.getKey(), new SalaryFormula.DeductionVar(dv.getLabel(), dv.getExpression(), i++));
        }
        return result;
    }

    private static Map<String, SalaryFormula.DeductionVar> sortedByOrder(Map<String, SalaryFormula.DeductionVar> vars) {
        if (vars == null || vars.isEmpty()) return vars;
        return vars.entrySet().stream()
            .sorted(java.util.Comparator.comparingInt(e -> e.getValue().getSortOrder()))
            .collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey, Map.Entry::getValue,
                (a, b) -> a, java.util.LinkedHashMap::new));
    }

    private void evaluateVarGroup(
        Map<String, SalaryFormula.DeductionVar> group,
        Map<String, BigDecimal> vars,
        Map<String, Payroll.DeductionEntry> target
    ) throws FormulaEngine.FormulaEvaluationException {
        if (group == null) return;
        for (Map.Entry<String, SalaryFormula.DeductionVar> entry : group.entrySet()) {
            SalaryFormula.DeductionVar dv;
            if (entry.getValue() instanceof SalaryFormula.DeductionVar) {
                dv = entry.getValue();
            } else {
                dv = objectMapper.convertValue(entry.getValue(), SalaryFormula.DeductionVar.class);
            }
            if (dv == null || dv.getExpression() == null) continue;
            BigDecimal amount = labeled(entry.getKey(), dv.getExpression(), vars)
                .setScale(2, RoundingMode.HALF_UP);
            target.put(entry.getKey(), new Payroll.DeductionEntry(dv.getLabel(), amount, dv.getSortOrder()));
            vars.put(entry.getKey(), amount);
        }
    }

    /** Khối thông tin đầu phiếu: chỉ tính và lưu để hiện, không thành biến cho công thức khác. */
    private void evaluateDisplayGroup(
        Map<String, SalaryFormula.DeductionVar> group,
        Map<String, BigDecimal> vars,
        Map<String, Payroll.DeductionEntry> target
    ) throws FormulaEngine.FormulaEvaluationException {
        if (group == null) return;
        for (Map.Entry<String, SalaryFormula.DeductionVar> entry : group.entrySet()) {
            SalaryFormula.DeductionVar dv = objectMapper.convertValue(entry.getValue(), SalaryFormula.DeductionVar.class);
            if (dv == null || dv.getExpression() == null) continue;
            BigDecimal amount = labeled(entry.getKey(), dv.getExpression(), vars).setScale(2, RoundingMode.HALF_UP);
            target.put(entry.getKey(), new Payroll.DeductionEntry(dv.getLabel(), amount, dv.getSortOrder()));
        }
    }

    /** Gắn tên biến/biểu thức vào lỗi công thức để FE chỉ ra chỗ sai. */
    private BigDecimal labeled(String name, String expression, Map<String, BigDecimal> vars) {
        try {
            return formulaEngine.evaluate(expression, vars);
        } catch (FormulaEngine.FormulaEvaluationException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.startsWith("[")) throw e;
            throw new FormulaEngine.FormulaEvaluationException("[" + name + "] " + msg);
        }
    }

    /** Biến code Java đọc trực tiếp từ vars (nên luôn được tính nếu công ty có định nghĩa). */
    private static final java.util.Set<String> IMPLICIT_SYSTEM_VARS = java.util.Set.of(
        "SOCIAL_INS_RATE", "HEALTH_INS_RATE", "UNEMPLOYMENT_RATE",
        "SOCIAL_INS", "HEALTH_INS", "UNEMPLOYMENT_INS", "PIT");
    /** Biến hệ thống chỉ có giá trị sau khi tính GROSS. */
    private static final java.util.Set<String> SYSTEM_COMPUTED_VARS = java.util.Set.of(
        "SOCIAL_INS", "HEALTH_INS", "UNEMPLOYMENT_INS", "TOTAL_INSURANCE", "PIT");

    /**
     * Bước L: biến theo hợp đồng hiệu lực trong kỳ. Có hợp đồng → CONTRACT_SALARY = lương bình quân theo công chuẩn
     * từng đoạn (tăng lương giữa kỳ bằng phụ lục), INSURANCE_SALARY / ALLOWANCE_* ở ngày cuối kỳ có hợp đồng.
     * Chưa có hợp đồng → như trước: lương HĐ trên hồ sơ nhân viên, lương đóng BH = lương HĐ hoặc đơn giá bậc lương.
     */
    private static void putContractVars(Map<String, BigDecimal> vars, Optional<ContractService.PayTerms> terms,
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
    private static BigDecimal employerShare(com.bosskin.entity.Company company, BigDecimal base, BigDecimal rate) {
        if (!company.hasFeature(com.bosskin.core.CompanyFeatures.PAY_EMPLOYER_COST)) return BigDecimal.ZERO;
        return employerShare(base, rate);
    }

    private static BigDecimal employerShare(BigDecimal base, BigDecimal rate) {
        if (base == null || rate == null) return BigDecimal.ZERO;
        return base.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    private static void putTaxPolicyVars(Map<String, BigDecimal> vars, TaxPolicy policy, Employee employee,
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
     * V38: biến khung giờ — mỗi khung (kể cả khung ngừng dùng; công thức cũ vẫn chạy) có {@code CODE} / {@code CODE_OT} (giờ)
     * và {@code CODE_RATE} (đơn giá của bậc lương); {@code BAND_PAY} / {@code BAND_OT_PAY} = Σ giờ × đơn giá (OT chưa nhân hệ số).
     * Tính năng tắt hoặc công chưa có giờ theo khung → 0. Bậc lương đã có đơn giá theo khung mà thiếu giá của khung có giờ → lỗi rõ.
     */
    private void putBandVars(Map<String, BigDecimal> vars, List<Attendance> attendances, Employee employee, SalaryGrade grade) {
        BigDecimal bandPay = BigDecimal.ZERO, bandOtPay = BigDecimal.ZERO;
        Long companyId = employee.getCompany().getId();
        boolean on = com.bosskin.core.HrmCompany.timeBandActive(employee.getCompany());
        List<com.bosskin.entity.TimeBand> bands = memo("bands|" + companyId, () -> timeBandService.allBands(companyId));
        final Long gradeIdB = grade != null ? grade.getId() : null;
        Map<Long, BigDecimal> rates = on ? memo("brates|" + gradeIdB, () -> timeBandService.ratesOfGrade(gradeIdB)) : Map.of();
        // V96: bậc lương có khung giờ riêng → công đã có ô giờ (V95) tính theo khung của bậc; giờ ngoài khung = giá cơ bản.
        List<com.bosskin.entity.SalaryGradeBand> gradeBands = on && grade != null && grade.getPayType() == SalaryGrade.PayType.HOURLY
            ? memo("gbands|" + gradeIdB, () -> timeBandService.bandsOfGrade(gradeIdB)) : List.of();
        boolean byGrade = !gradeBands.isEmpty();
        List<HourSlotBands.Def> slotDefs = gradeBands.stream()
            .map(gb -> new HourSlotBands.Def(gb.getTimeBand().getCode(), gb.getStartHour(), gb.getEndHour())).toList();
        Map<Long, com.bosskin.entity.SalaryGradeBand> gradeBandOf = new java.util.HashMap<>();
        for (com.bosskin.entity.SalaryGradeBand gb : gradeBands) gradeBandOf.put(gb.getTimeBand().getId(), gb);
        Map<String, long[]> minutes = new java.util.HashMap<>();      // công theo cách cũ (snap_band_hours)
        Map<String, long[]> slotMinutes = new java.util.HashMap<>();  // công có ô giờ, tính theo khung của bậc
        long[] outside = new long[2];
        if (on) {
            for (Attendance a : attendances) {
                Map<String, int[]> hours = byGrade ? a.readHourMinutes() : Map.of();
                if (byGrade && !hours.isEmpty()) {
                    for (var e : hours.entrySet()) {
                        int[] m = e.getValue();
                        String hit = HourSlotBands.bandOf(slotDefs, e.getKey());
                        long[] t = hit == null ? outside : slotMinutes.computeIfAbsent(hit, k -> new long[2]);
                        t[0] += m[0]; t[1] += m[1];
                    }
                } else {
                    a.readBandMinutes().forEach((code, m) -> {
                        long[] t = minutes.computeIfAbsent(code, k -> new long[2]);
                        t[0] += m[0]; t[1] += m[1];
                    });
                }
            }
        }
        for (com.bosskin.entity.TimeBand b : bands) {
            long[] legacy = minutes.getOrDefault(b.getCode(), new long[2]);
            long[] slots = slotMinutes.getOrDefault(b.getCode(), new long[2]);
            BigDecimal oldRate = rates.get(b.getId());
            com.bosskin.entity.SalaryGradeBand gb = gradeBandOf.get(b.getId());
            if (on && oldRate == null && (legacy[0] > 0 || legacy[1] > 0) && !byGrade) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.band_rate_missing|"
                    + employee.getFullName() + "|" + b.getCode());
            }
            // Công cũ chưa có ô giờ của bậc có khung riêng: dùng đơn giá khung cũ nếu có, không thì không cộng tiền khung (chờ bù dữ liệu).
            BigDecimal legacyRate = oldRate != null ? oldRate : BigDecimal.ZERO;
            BigDecimal slotRate = gb != null ? gb.getRate() : BigDecimal.ZERO;
            long reg = legacy[0] + slots[0], ot = legacy[1] + slots[1];
            vars.put(b.getCode(), BigDecimal.valueOf(reg).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            vars.put(b.getCode() + "_OT", BigDecimal.valueOf(ot).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            vars.put(b.getCode() + "_RATE", gb != null ? slotRate : legacyRate);
            bandPay = bandPay.add(BigDecimal.valueOf(legacy[0]).multiply(legacyRate).add(BigDecimal.valueOf(slots[0]).multiply(slotRate))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            bandOtPay = bandOtPay.add(BigDecimal.valueOf(legacy[1]).multiply(legacyRate).add(BigDecimal.valueOf(slots[1]).multiply(slotRate))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        }
        vars.put("BAND_PAY", bandPay);
        vars.put("BAND_OT_PAY", bandOtPay);
        vars.put("BAND_OUTSIDE_HOURS", BigDecimal.valueOf(outside[0]).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        vars.put("BAND_OUTSIDE_OT_HOURS", BigDecimal.valueOf(outside[1]).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
    }

    private Map<String, BigDecimal> buildFormulaVariables(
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

    private Payroll getOrThrow(Long id) {
        return payrollRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
    }
}
