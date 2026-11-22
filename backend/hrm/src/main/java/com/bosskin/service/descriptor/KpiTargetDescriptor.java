package com.bosskin.service.descriptor;

import com.bosskin.dto.KpiDTO;
import com.bosskin.entity.User;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.UserRepository;
import com.bosskin.service.kpi.KpiService;
import com.bosskin.service.kpi.KpiImportService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import tools.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Excel mục tiêu KPI (V65): khoá = (mã bộ, mã nhân viên, năm, tháng tính, mã chỉ tiêu); giá trị = mục tiêu (≥ 0). Dòng DELETE hoặc ô mục tiêu để trống = xoá mục tiêu đó.
 * Tháng phải thuộc "tháng tính" của bộ; chỉ tiêu phải có trong cấu hình bộ.
 */
@Component
@Order(142)
@RequiredArgsConstructor
public class KpiTargetDescriptor implements ExcelEntityDescriptor<KpiTargetDescriptor.Row> {

    private final KpiService service;
    private final KpiImportService imports;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;
    private final com.bosskin.repository.EmployeeRepository employeeRepo;

    @Data
    public static class Row {
        private String setCode;
        private String empCode;
        private String empName;
        private String year;
        private String month;
        private String indicator;
        private String target;
    }

    @Override public String sheetKey() { return "excel.sheet.kpi_target.list"; }
    @Override public String type()     { return "kpi_target"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.kpiTarget.setCode", r -> r.getSetCode(), (r, v) -> r.setSetCode(v)),
            ExcelColumn.ofI18n("excel.col.kpiTarget.empCode", r -> r.getEmpCode(), (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.kpiTarget.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.kpiTarget.year", ExcelColumn.ColType.INTEGER, r -> r.getYear(), (r, v) -> r.setYear(v)),
            ExcelColumn.ofI18n("excel.col.kpiTarget.month", ExcelColumn.ColType.INTEGER, r -> r.getMonth(), (r, v) -> r.setMonth(v)),
            ExcelColumn.ofI18n("excel.col.kpiTarget.indicator", r -> r.getIndicator(), (r, v) -> r.setIndicator(v)),
            ExcelColumn.ofI18n("excel.col.kpiTarget.target", ExcelColumn.ColType.DECIMAL, r -> r.getTarget(), (r, v) -> r.setTarget(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("year", "filter.year"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (!enabled(companyId) || user == null) return List.of();
        int year;
        try { year = Integer.parseInt(filters.getOrDefault("year", "").trim()); } catch (NumberFormatException e) { year = com.bosskin.core.CompanyZone.today().getYear(); }
        Map<Long, com.bosskin.entity.Employee> emps = employeeRepo.findByCompanyId(companyId).stream()
            .collect(Collectors.toMap(com.bosskin.entity.Employee::getId, e -> e, (a, b) -> a));
        List<Row> out = new ArrayList<>();
        for (KpiDTO.SetResponse s : service.listSets(user)) {
            for (int m : s.getCalcMonths()) {
                for (KpiDTO.TargetResponse t : service.listTargets(user, s.getId(), year, m)) {
                    for (Map.Entry<String, BigDecimal> en : t.getTargets().entrySet()) {
                        Row r = new Row();
                        r.setSetCode(s.getCode());
                        com.bosskin.entity.Employee e = emps.get(t.getEmployeeId());
                        r.setEmpCode(e == null ? String.valueOf(t.getEmployeeId()) : e.getEmployeeCode());
                        r.setEmpName(e == null ? "" : e.getFullName());
                        r.setYear(String.valueOf(year));
                        r.setMonth(String.valueOf(m));
                        r.setIndicator(en.getKey());
                        r.setTarget(en.getValue().stripTrailingZeros().toPlainString());
                        out.add(r);
                    }
                }
            }
        }
        return out;
    }

    @Override public String getIdentifier(Row row) {
        return nvl(row.getSetCode()).trim() + "|" + nvl(row.getEmpCode()).trim() + "|" + nvl(row.getYear()).trim() + "|" + nvl(row.getMonth()).trim() + "|" + nvl(row.getIndicator()).trim();
    }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (blank(d.getSetCode())) { results.add(SheetImportResult.RowResult.error(n, "error.kpi.code_invalid")); continue; }
            if (blank(d.getEmpCode())) { results.add(SheetImportResult.RowResult.error(n, "error.leaveGrant.emp_required")); continue; }
            if (blank(d.getIndicator())) { results.add(SheetImportResult.RowResult.error(n, "error.kpi.indicator_invalid|")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            int year, month;
            BigDecimal target = null;
            try {
                year = (int) Math.round(Double.parseDouble(nvl(d.getYear()).trim()));
                month = (int) Math.round(Double.parseDouble(nvl(d.getMonth()).trim()));
                if (rw.command() != ImportCommand.DELETE) {
                    // Ô mục tiêu trống = giữ nguyên (xoá mục tiêu: dùng lệnh DELETE hoặc nhập "-"), để dòng thiếu cột (AI) không xoá nhầm
                    if (blank(d.getTarget())) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                    if (!d.getTarget().trim().equals("-")) target = new BigDecimal(d.getTarget().trim());
                }
            } catch (NumberFormatException e) { results.add(SheetImportResult.RowResult.error(n, "error.kpi.period_invalid")); continue; }
            results.add(result(n, imports.importTarget(user, d.getSetCode(), d.getEmpCode(), year, month, d.getIndicator(), target, dryRun)));
        }
        return results;
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.kpiActive(c)).orElse(false);
    }

    private static SheetImportResult.RowResult result(int n, KpiImportService.RowOutcome o) {
        if (o.error() != null) return SheetImportResult.RowResult.error(n, o.error());
        if (o.skipped()) return SheetImportResult.RowResult.skip(n);
        if (o.diff() == null) return SheetImportResult.RowResult.ok(n);
        if (o.diff().isEmpty()) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        return SheetImportResult.RowResult.of(n, "OK", o.diff());
    }

    private static LocalDate date(String v) {
        String s = v == null ? "" : v.trim();
        try { return LocalDate.parse(s, DATE_FMT); } catch (Exception ignore) { /* ISO */ }
        return LocalDate.parse(s);
    }

    private static boolean bool(String v, boolean def) {
        if (v == null || v.isBlank()) return def;
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
