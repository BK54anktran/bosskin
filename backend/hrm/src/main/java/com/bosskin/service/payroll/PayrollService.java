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
import com.bosskin.service.employee.DependentService;
import com.bosskin.service.employee.EmployeeNotifier;
import com.bosskin.service.employee.JobHistoryService;
import com.bosskin.service.kpi.KpiPayrollService;
import com.bosskin.service.calendar.WorkCalendarService;

@lombok.extern.slf4j.Slf4j
@Service
@RequiredArgsConstructor
public class PayrollService {

    private final PayrollVariableBuilder variables;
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
    private final ObjectMapper               objectMapper;
    private final TaxPolicyService           taxPolicyService;
    private final WorkCalendarService        workCalendarService;
    private final JobHistoryService          jobHistoryService;
    private final ContractService            contractService;
    private final DependentService           dependentService;
    private final KpiPayrollService          kpiPayrollService;
    private final PiecePayrollService        piecePayrollService;

    /** Bộ nhớ tạm của MỘT lượt ước tính theo ngày ({@link #dayGross}): phần phụ thuộc kỳ + nhân viên (công thức, lịch, hợp đồng…) chỉ truy vấn một lần. */
    static final ThreadLocal<Map<String, Object>> DAY_MEMO = new ThreadLocal<>();

    @SuppressWarnings("unchecked")
    static <T> T memo(String key, java.util.function.Supplier<T> supplier) {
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
    // noRollbackFor: nơi gọi (Tổng quan, một giao dịch đọc chung) bắt lỗi cấu hình rồi chạy tiếp — không để lỗi đó đánh dấu cả giao dịch
    // rollback-only (nếu không, cuối lượt commit ném UnexpectedRollbackException → 500).
    @Transactional(readOnly = true, noRollbackFor = ResponseStatusException.class)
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
    public record ManualAdjustments(BigDecimal allowance, BigDecimal bonus, BigDecimal otherDeductions,
                                    Map<String, Payroll.ManualItem> items) {
        public ManualAdjustments(BigDecimal allowance, BigDecimal bonus, BigDecimal otherDeductions) {
            this(allowance, bonus, otherDeductions, Map.of());
        }
        static final ManualAdjustments NONE = new ManualAdjustments(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        Map<String, Payroll.ManualItem> itemsOrEmpty() { return items != null ? items : Map.of(); }
        java.util.List<Map.Entry<String, Payroll.ManualItem>> itemsOf(String group) {
            return itemsOrEmpty().entrySet().stream().filter(e -> group.equals(e.getValue().getGroup()))
                .sorted(java.util.Comparator.comparingInt(e -> e.getValue().getSortOrder())).toList();
        }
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
        Map<String, BigDecimal> vars = variables.buildFormulaVariables(attendances, baseSalary, employee, period, calendar,
            effectiveDeptId, periodType == Payroll.PeriodType.CUSTOM);
        variables.putBandVars(vars, attendances, employee, grade);
        KpiPayrollService.Result kpi = memo("kpi|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> kpiPayrollService.variables(employee, period, year, month, periodType));
        vars.putAll(kpi.vars());
        final SalaryGrade gradeP = grade;
        PiecePayrollService.Result piece = memo("pc|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> piecePayrollService.variables(employee, gradeP, period, calendar, effectiveDeptId));
        vars.putAll(piece.vars());
        variables.putContractVars(vars, memo("ct|" + employeeId + "|" + period.from() + "|" + period.to(),
            () -> contractService.payTerms(employee, period, calendar, effectiveDeptId)), baseSalary);
        // Bước M: số người phụ thuộc được giảm trừ trong tháng của kỳ
        // V26: tính năng người phụ thuộc tắt → coi như không có người phụ thuộc
        int dependents = employee.getCompany().hasFeature(com.bosskin.core.CompanyFeatures.PAY_DEPENDENT)
            ? memo("dep|" + employeeId + "|" + year + "-" + month,
                () -> dependentService.countDeductible(employeeId, java.time.YearMonth.of(year, month))) : 0;
        variables.putTaxPolicyVars(vars, policy, employee, dependents);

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
        // V102: khoản thêm nhanh của riêng phiếu này — tên không được trùng biến nào của công thức / hệ thống / Global
        for (var item : manual.itemsOrEmpty().entrySet()) {
            String k = item.getKey();
            if (FormulaEngine.ALLOWED_VARIABLES.contains(k) || allCustomExprs.containsKey(k)
                || (formula.getIncomeVars() != null && formula.getIncomeVars().containsKey(k))
                || (formula.getAllowanceVars() != null && formula.getAllowanceVars().containsKey(k))
                || (formula.getDeductionVars() != null && formula.getDeductionVars().containsKey(k))
                || (formula.getDisplayVars() != null && formula.getDisplayVars().containsKey(k))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.manual_item_name_conflict|" + k);
            }
            vars.put(k, item.getValue().getAmount() != null ? item.getValue().getAmount() : BigDecimal.ZERO);
        }
        // Tổng thu nhập / trợ cấp: biểu thức cộng các dòng của mục (+ khoản thêm nhanh) → được xếp thứ tự phụ thuộc như biến tuỳ chỉnh khác
        allCustomExprs.put(FormulaEngine.TOTAL_INCOME, sumExpression(sortedByOrder(formula.getIncomeVars()), manual.itemsOf("INCOME")));
        allCustomExprs.put(FormulaEngine.TOTAL_ALLOWANCE, sumExpression(sortedByOrder(formula.getAllowanceVars()), manual.itemsOf("ALLOWANCE")));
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
            addManualEntries(manual.itemsOf("DEDUCTION"), customDeductions);
            vars.put(FormulaEngine.TOTAL_DEDUCTION_ITEMS, customDeductions.values().stream()
                .map(Payroll.DeductionEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
            evaluateVarGroup(sortedByOrder(formula.getIncomeVars()),    vars, incomeEntries);
            addManualEntries(manual.itemsOf("INCOME"), incomeEntries);
            evaluateVarGroup(sortedByOrder(formula.getAllowanceVars()), vars, allowanceEntries);
            addManualEntries(manual.itemsOf("ALLOWANCE"), allowanceEntries);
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
            .employerSocialIns(variables.employerShare(employee.getCompany(), vars.get("INSURANCE_BASE"), com.bosskin.core.HrmCompany.of(employee.getCompany()).getEmployerSocialRate()))
            .employerHealthIns(variables.employerShare(employee.getCompany(), vars.get("INSURANCE_BASE"), com.bosskin.core.HrmCompany.of(employee.getCompany()).getEmployerHealthRate()))
            .employerUnemploymentIns(variables.employerShare(employee.getCompany(), vars.get("UNEMPLOYMENT_BASE"), com.bosskin.core.HrmCompany.of(employee.getCompany()).getEmployerUnemploymentRate()))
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
            new ManualAdjustments(payroll.getAllowance(), payroll.getBonus(), payroll.getOtherDeductions(), payroll.getManualItems()));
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

    private static final java.util.Set<String> MANUAL_ITEM_GROUPS = java.util.Set.of("INCOME", "ALLOWANCE", "DEDUCTION");
    private static final java.util.regex.Pattern MANUAL_ITEM_NAME = java.util.regex.Pattern.compile("^[A-Z][A-Z0-9_]{0,49}$");

    /**
     * V102: thêm (hoặc ghi đè cùng tên) một khoản vào phiếu lương NHÁP rồi tính lại. Chỉ áp cho phiếu này; khoản được cộng vào
     * TOTAL_INCOME / TOTAL_ALLOWANCE / TOTAL_DEDUCTION_ITEMS theo mục, còn dùng các biến tổng ra sao do công thức quyết định.
     */
    @Transactional
    public Payroll addManualItem(Long payrollId, String group, String name, String label, BigDecimal amount) {
        Payroll payroll = getOrThrow(payrollId);
        requireDraft(payroll);
        String g = group == null ? "" : group.trim().toUpperCase();
        if (!MANUAL_ITEM_GROUPS.contains(g)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.manual_item_group_invalid");
        }
        String key = name == null ? "" : name.trim().toUpperCase();
        if (!MANUAL_ITEM_NAME.matcher(key).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.manual_item_name_invalid");
        }
        if (amount == null || amount.signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.negative_adjustment");
        }
        String text = label == null || label.isBlank() ? key : label.trim();
        if (text.length() > 100) text = text.substring(0, 100);
        Map<String, Payroll.ManualItem> items = new java.util.LinkedHashMap<>(
            payroll.getManualItems() != null ? payroll.getManualItems() : Map.of());
        Payroll.ManualItem old = items.get(key);
        if (old == null && items.size() >= 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.manual_item_too_many");
        }
        int order = old != null ? old.getSortOrder()
            : items.values().stream().mapToInt(Payroll.ManualItem::getSortOrder).max().orElse(-1) + 1;
        items.put(key, new Payroll.ManualItem(g, text, amount.setScale(2, RoundingMode.HALF_UP), order));
        payroll.setManualItems(items);
        return recalculateInPlace(payroll, null);
    }

    /** V102: bỏ một khoản thêm nhanh khỏi phiếu nháp rồi tính lại (không có khoản đó thì bỏ qua). */
    @Transactional
    public Payroll removeManualItem(Long payrollId, String name) {
        Payroll payroll = getOrThrow(payrollId);
        requireDraft(payroll);
        Map<String, Payroll.ManualItem> items = new java.util.LinkedHashMap<>(
            payroll.getManualItems() != null ? payroll.getManualItems() : Map.of());
        if (items.remove(name == null ? "" : name.trim().toUpperCase()) == null) return payroll;
        payroll.setManualItems(items);
        return recalculateInPlace(payroll, null);
    }

    private static void requireDraft(Payroll payroll) {
        if (payroll.getStatus() != Payroll.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.edit_non_draft");
        }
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

    /** Biểu thức tổng các dòng của một mục ("(A + B + C)"; mục rỗng = 0). */
    private static String sumExpression(Map<String, SalaryFormula.DeductionVar> group,
                                        java.util.List<Map.Entry<String, Payroll.ManualItem>> manualItems) {
        java.util.List<String> keys = new java.util.ArrayList<>();
        if (group != null) group.entrySet().stream()
            .filter(e -> e.getValue() != null && e.getValue().getExpression() != null)
            .forEach(e -> keys.add(e.getKey()));
        manualItems.forEach(e -> keys.add(e.getKey()));
        String joined = String.join(" + ", keys);
        return joined.isEmpty() ? "0" : "(" + joined + ")";
    }

    /** V102: đưa khoản thêm nhanh vào danh sách dòng của phiếu (sau các dòng của công thức). */
    private static void addManualEntries(java.util.List<Map.Entry<String, Payroll.ManualItem>> items,
                                         Map<String, Payroll.DeductionEntry> target) {
        int order = target.values().stream().mapToInt(Payroll.DeductionEntry::getSortOrder).max().orElse(-1) + 1;
        for (var e : items) {
            BigDecimal amount = (e.getValue().getAmount() != null ? e.getValue().getAmount() : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
            target.put(e.getKey(), new Payroll.DeductionEntry(e.getValue().getLabel(), amount, order++));
        }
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


    private Payroll getOrThrow(Long id) {
        return payrollRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
    }
}
