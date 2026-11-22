package com.bosskin.service.kpi;
import com.bosskin.entity.Company;
import com.bosskin.entity.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.kpi.KpiAssignment;
import com.bosskin.entity.kpi.KpiSet;
import com.bosskin.entity.kpi.KpiTarget;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.kpi.KpiAssignmentRepository;
import com.bosskin.repository.kpi.KpiEntryRepository;
import com.bosskin.repository.kpi.KpiSetRepository;
import com.bosskin.repository.kpi.KpiTargetRepository;


import com.bosskin.core.KpiCalc;
import com.bosskin.core.PayrollPeriod;
import com.bosskin.dto.kpi.KpiDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import com.bosskin.service.DeptScopeService;

/**
 * Nối KPI vào công thức lương (V65): mỗi lần tính phiếu, sinh biến {@code KPI_<BỘ>_…} từ kết quả KPI của nhân viên trong khoảng ngày
 * của kỳ ("tháng tính" của bộ). Mọi biến luôn có mặt (= 0 khi không áp dụng / không phải tháng tính) để công thức không lỗi.
 * Tiền thưởng chỉ do công thức lương tính; ở đây chỉ xuất điểm / hệ số / thực tế / mục tiêu.
 */
@Service
@RequiredArgsConstructor
public class KpiPayrollService {

    public record Result(Map<String, BigDecimal> vars, String snapshot) {}

    private final KpiService kpiService;
    private final KpiSetRepository sets;
    private final KpiAssignmentRepository assignments;
    private final KpiEntryRepository entries;
    private final KpiTargetRepository targets;
    private final ObjectMapper mapper;
    private final EmployeeRepository employees;
    private final CompanyRepository companies;
    private final DeptScopeService deptScope;

    /**
     * @param period kỳ lương đang tính (tháng hoặc khoảng ngày tuỳ chọn); {@code year}/{@code month} = tháng của phiếu
     */
    @Transactional(readOnly = true)
    public Result variables(Employee employee, PayrollPeriod period, int year, int month, Payroll.PeriodType periodType) {
        Company company = employee.getCompany();
        Map<String, BigDecimal> vars = new LinkedHashMap<>();
        Long companyId = company.getId();
        boolean active = com.bosskin.core.HrmCompany.kpiActive(company);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        for (KpiSet set : sets.findByCompanyIdOrderByNameAsc(companyId)) {
            KpiDTO.Spec spec = kpiService.latestSpec(set);
            // mọi biến luôn có (= 0): công thức đã lưu dùng KPI vẫn tính được khi công ty tắt KPI
            for (String n : KpiCalc.variableNames(set.getCode(), spec)) vars.put(n, BigDecimal.ZERO);
            if (!active) continue;
            Set<Integer> calcMonths = kpiService.parseMonths(set);
            Optional<PayrollPeriod> window = periodType == Payroll.PeriodType.CUSTOM
                ? (calcMonths.contains(month) ? Optional.of(period) : Optional.empty())
                : KpiCalc.window(calcMonths, year, month, com.bosskin.core.HrmCompany.of(company).getPayrollCutoffDay());
            if (window.isEmpty()) continue;
            LocalDate from = window.get().from(), to = window.get().to();
            List<KpiAssignment> mine = assignments.findBySetIdAndEmployeeId(set.getId(), employee.getId()).stream()
                .filter(a -> !a.getFromDate().isAfter(to) && (a.getToDate() == null || !a.getToDate().isBefore(from))).toList();
            if (mine.isEmpty()) continue;
            List<KpiCalc.EntryValues> values = entries.findByCompanyIdAndEmployeeIdAndEntryDateBetween(companyId, employee.getId(), from, to).stream()
                .filter(e -> e.getSetId().equals(set.getId()))
                .filter(e -> mine.stream().anyMatch(a -> !a.getFromDate().isAfter(e.getEntryDate())
                    && (a.getToDate() == null || !a.getToDate().isBefore(e.getEntryDate()))))
                .map(e -> new KpiCalc.EntryValues(e.getEntryDate(), e.getId(), kpiService.readValues(e.getValuesJson()))).toList();
            Map<String, BigDecimal> tg = targets.findBySetIdAndEmployeeIdAndPeriodYearAndPeriodMonth(set.getId(), employee.getId(), year, month)
                .stream().collect(Collectors.toMap(KpiTarget::getIndicatorCode, KpiTarget::getTarget, (a, b) -> a));
            KpiDTO.Result r = KpiCalc.compute(spec, tg, values);
            Map<String, BigDecimal> setVars = KpiCalc.variableValues(set.getCode(), r);
            vars.putAll(setVars);
            Map<String, Object> snap = new LinkedHashMap<>();
            snap.put("version", set.getVersion());
            snap.put("from", from.toString());
            snap.put("to", to.toString());
            snap.put("entries", values.size());
            snap.put("score", r.getScore());
            snap.put("factor", r.getFactor());
            snap.put("grade", r.getGrade());
            snap.put("vars", setVars);
            snapshot.put(set.getCode(), snap);
        }
        return new Result(vars, snapshot.isEmpty() ? null : toJson(snapshot));
    }

    /** Kết quả KPI ở một tháng tính của mọi nhân viên được gán (và người gọi xem được). Tháng không phải tháng tính → danh sách rỗng. */
    @Transactional(readOnly = true)
    public KpiDTO.ResultPage results(User user, Long setId, int year, int month, Long departmentId, String keyword, int page, int size) {
        Long companyId = kpiService.requireEnabled(user);
        KpiSet set = kpiService.getOrThrow(setId, companyId);
        if (!kpiService.canSeeSet(user, set)) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied");
        Set<Integer> calcMonths = kpiService.parseMonths(set);
        Company company = companies.findById(companyId).orElseThrow();
        Optional<PayrollPeriod> window = KpiCalc.window(calcMonths, year, month, com.bosskin.core.HrmCompany.of(company).getPayrollCutoffDay());
        if (window.isEmpty()) return KpiDTO.ResultPage.builder().rows(List.of()).build();
        LocalDate from = window.get().from(), to = window.get().to();
        KpiDTO.Spec spec = kpiService.latestSpec(set);
        Set<Long> deptIds = departmentId == null ? null : deptScope.expandDepartmentsWithDescendants(Set.of(departmentId));
        String kw = keyword == null ? "" : java.text.Normalizer.normalize(keyword.trim(), java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D').toLowerCase(java.util.Locale.ROOT);
        Map<Long, Employee> emps = employees.findByCompanyId(companyId).stream()
            .filter(e -> deptIds == null || (e.getDepartment() != null && deptIds.contains(e.getDepartment().getId())))
            .filter(e -> kw.isEmpty() || foldText(e.getFullName() + " " + e.getEmployeeCode()).contains(kw))
            .collect(Collectors.toMap(Employee::getId, e -> e));
        Map<Long, List<KpiAssignment>> byEmp = assignments.findBySetIdOrderByEmployeeIdAscFromDateAsc(setId).stream()
            .filter(a -> !a.getFromDate().isAfter(to) && (a.getToDate() == null || !a.getToDate().isBefore(from)))
            .collect(Collectors.groupingBy(KpiAssignment::getEmployeeId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, Map<String, BigDecimal>> targetsByEmp = new HashMap<>();
        for (KpiTarget t : targets.findBySetIdAndPeriodYearAndPeriodMonth(setId, year, month)) {
            targetsByEmp.computeIfAbsent(t.getEmployeeId(), k -> new HashMap<>()).put(t.getIndicatorCode(), t.getTarget());
        }
        List<KpiDTO.ResultRow> out = new ArrayList<>();
        for (Map.Entry<Long, List<KpiAssignment>> en : byEmp.entrySet()) {
            Employee e = emps.get(en.getKey());
            if (e == null || !kpiService.canViewEmployee(user, set, e)) continue;
            List<KpiAssignment> mine = en.getValue();
            List<KpiCalc.EntryValues> values = entries.findByCompanyIdAndEmployeeIdAndEntryDateBetween(companyId, e.getId(), from, to).stream()
                .filter(x -> x.getSetId().equals(setId))
                .filter(x -> mine.stream().anyMatch(a -> !a.getFromDate().isAfter(x.getEntryDate())
                    && (a.getToDate() == null || !a.getToDate().isBefore(x.getEntryDate()))))
                .map(x -> new KpiCalc.EntryValues(x.getEntryDate(), x.getId(), kpiService.readValues(x.getValuesJson()))).toList();
            KpiDTO.Result r = KpiCalc.compute(spec, targetsByEmp.getOrDefault(e.getId(), Map.of()), values);
            r.setSetId(setId); r.setSetCode(set.getCode()); r.setEmployeeId(e.getId()); r.setFrom(from); r.setTo(to); r.setVersion(set.getVersion());
            out.add(KpiDTO.ResultRow.builder().employeeId(e.getId()).employeeCode(e.getEmployeeCode()).employeeName(e.getFullName())
                .departmentName(e.getDepartment() == null ? null : e.getDepartment().getName()).result(r).build());
        }
        out.sort(Comparator.comparing(KpiDTO.ResultRow::getEmployeeName, Comparator.nullsLast(String::compareToIgnoreCase)));
        int high = 0, mid = 0, low = 0, none = 0;
        for (KpiDTO.ResultRow r : out) {
            KpiDTO.Result x = r.getResult();
            boolean missing = x.getIndicators() != null && !x.getIndicators().isEmpty() && x.getIndicators().stream().allMatch(KpiDTO.IndicatorResult::isMissingTarget);
            if (missing) none++;
            else if (x.getScore().compareTo(BigDecimal.valueOf(100)) >= 0) high++;
            else if (x.getScore().compareTo(BigDecimal.valueOf(60)) >= 0) mid++;
            else low++;
        }
        int sz = Math.min(Math.max(size, 1), 200), pg = Math.max(page, 0);
        List<KpiDTO.ResultRow> slice = out.subList(Math.min(pg * sz, out.size()), Math.min(pg * sz + sz, out.size()));
        return KpiDTO.ResultPage.builder().from(from).to(to).rows(new ArrayList<>(slice)).total(out.size())
            .high(high).mid(mid).low(low).noTarget(none).build();
    }

    private static String foldText(String s) {
        return java.text.Normalizer.normalize(s == null ? "" : s, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D').toLowerCase(java.util.Locale.ROOT);
    }

    private String toJson(Object o) {
        try {
            return mapper.writeValueAsString(o);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }
}
