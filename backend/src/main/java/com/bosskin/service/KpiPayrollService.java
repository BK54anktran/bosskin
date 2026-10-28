package com.bosskin.service;

import com.bosskin.core.KpiCalc;
import com.bosskin.core.PayrollPeriod;
import com.bosskin.dto.KpiDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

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

    /**
     * @param period kỳ lương đang tính (tháng hoặc khoảng ngày tuỳ chọn); {@code year}/{@code month} = tháng của phiếu
     */
    @Transactional(readOnly = true)
    public Result variables(Employee employee, PayrollPeriod period, int year, int month, Payroll.PeriodType periodType) {
        Company company = employee.getCompany();
        Map<String, BigDecimal> vars = new LinkedHashMap<>();
        if (!company.kpiActive()) return new Result(vars, null);
        Long companyId = company.getId();
        Map<String, Object> snapshot = new LinkedHashMap<>();
        for (KpiSet set : sets.findByCompanyIdOrderByNameAsc(companyId)) {
            KpiDTO.Spec spec = kpiService.latestSpec(set);
            for (String n : KpiCalc.variableNames(set.getCode(), spec)) vars.put(n, BigDecimal.ZERO);
            Set<Integer> calcMonths = kpiService.parseMonths(set);
            Optional<PayrollPeriod> window = periodType == Payroll.PeriodType.CUSTOM
                ? (calcMonths.contains(month) ? Optional.of(period) : Optional.empty())
                : KpiCalc.window(calcMonths, year, month, company.getPayrollCutoffDay());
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

    private String toJson(Object o) {
        try {
            return mapper.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
