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

/** Excel phân công KPI (V65): khoá = (mã bộ, mã nhân viên, từ ngày). Chỉ thêm / xoá phân công (đổi đến ngày của phân công có sẵn → xoá rồi thêm lại). */
@Component
@Order(141)
@RequiredArgsConstructor
public class KpiAssignmentDescriptor implements ExcelEntityDescriptor<KpiAssignmentDescriptor.Row> {

    private final KpiService service;
    private final KpiImportService imports;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String setCode;
        private String empCode;
        private String empName;
        private String fromDate;
        private String toDate;
    }

    @Override public String sheetKey() { return "excel.sheet.kpi_assignment.list"; }
    @Override public String type()     { return "kpi_assignment"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.kpiAssignment.setCode", r -> r.getSetCode(), (r, v) -> r.setSetCode(v)),
            ExcelColumn.ofI18n("excel.col.kpiAssignment.empCode", r -> r.getEmpCode(), (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.kpiAssignment.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.kpiAssignment.fromDate", r -> r.getFromDate(), (r, v) -> r.setFromDate(v)),
            ExcelColumn.ofI18n("excel.col.kpiAssignment.toDate", r -> r.getToDate(), (r, v) -> r.setToDate(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (!enabled(companyId) || user == null) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        List<Row> out = new ArrayList<>();
        for (KpiDTO.SetResponse s : service.listSets(user)) {
            for (KpiDTO.AssignmentResponse a : service.listAssignments(user, s.getId())) {
                if (!search.isEmpty() && !nvl(a.getEmployeeCode()).toLowerCase(Locale.ROOT).contains(search)
                    && !nvl(a.getEmployeeName()).toLowerCase(Locale.ROOT).contains(search) && !s.getCode().toLowerCase(Locale.ROOT).contains(search)) continue;
                Row r = new Row();
                r.setSetCode(s.getCode());
                r.setEmpCode(a.getEmployeeCode());
                r.setEmpName(a.getEmployeeName());
                r.setFromDate(a.getFromDate().format(DATE_FMT));
                r.setToDate(a.getToDate() == null ? "" : a.getToDate().format(DATE_FMT));
                out.add(r);
            }
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return nvl(row.getSetCode()).trim() + "|" + nvl(row.getEmpCode()).trim() + "|" + nvl(row.getFromDate()).trim(); }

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
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            LocalDate from, to;
            try { from = date(d.getFromDate()); to = blank(d.getToDate()) ? null : date(d.getToDate()); }
            catch (Exception e) { results.add(SheetImportResult.RowResult.error(n, "error.dependent.invalid_date")); continue; }
            results.add(result(n, imports.importAssignment(user, d.getSetCode(), d.getEmpCode(), from, to, rw.command() == ImportCommand.DELETE, dryRun)));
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
