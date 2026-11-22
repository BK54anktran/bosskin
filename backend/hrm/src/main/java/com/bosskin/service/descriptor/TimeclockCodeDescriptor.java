package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.employee.EmployeeService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Excel mã chấm công của nhân viên (V59): mã nhân viên + mã trên máy chấm công (chữ, số, . _ -; duy nhất trong công ty). Ô mã trống = giữ nguyên, {@code -} = xoá mã.
 * Cần EMPLOYEE_UPDATE + phạm vi EMPLOYEE_VIEW. Mã gán xong thì lượt quẹt chưa gán xử lý lại ở màn Máy chấm công.
 */
@Component
@Order(83)
@RequiredArgsConstructor
public class TimeclockCodeDescriptor implements ExcelEntityDescriptor<TimeclockCodeDescriptor.Row> {

    private final EmployeeService service;
    private final EmployeeRepository employeeRepo;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;
    private final DeptScopeService deptScopeService;

    @Data
    public static class Row {
        private String empCode;
        private String empName;
        private String code;
    }

    @Override public String sheetKey() { return "excel.sheet.timeclock_code.list"; }
    @Override public String type()     { return "timeclock_code"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.timeclockCode.empCode", r -> r.getEmpCode(), (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.timeclockCode.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.timeclockCode.code", r -> r.getCode(), (r, v) -> r.setCode(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        Set<Long> scope = userId == null ? Set.of() : deptScopeService.resolvedScopes(userId, "EMPLOYEE_VIEW");
        List<Row> out = new ArrayList<>();
        for (var e : employeeRepo.findAllByCompanyIdFetchDepartment(companyId)) {
            if (!scope.isEmpty() && (e.getDepartment() == null || !scope.contains(e.getDepartment().getId()))) continue;
            if (!search.isEmpty() && !e.getEmployeeCode().toLowerCase(Locale.ROOT).contains(search) && !e.getFullName().toLowerCase(Locale.ROOT).contains(search)) continue;
            Row r = new Row();
            r.setEmpCode(e.getEmployeeCode());
            r.setEmpName(e.getFullName());
            r.setCode(e.getTimeclockCode() == null ? "" : e.getTimeclockCode());
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getEmpCode() == null ? "" : row.getEmpCode().trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        Set<String> taken = new HashSet<>();
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (d.getEmpCode() == null || d.getEmpCode().isBlank()) { results.add(SheetImportResult.RowResult.error(n, "error.leaveGrant.emp_required")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            if (rw.command() == ImportCommand.DELETE) { d.setCode("-"); }
            EmployeeService.CodeOutcome o = service.importTimeclockCode(user, d.getEmpCode(), d.getCode(), taken, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.TIMECLOCK)).orElse(false);
    }
}
