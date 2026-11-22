package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.SensitiveData;
import com.bosskin.dto.employee.DependentDTO;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.employee.EmployeeDependent;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeDependentRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.service.employee.DependentService;
import com.bosskin.service.company.DeptScopeService;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Excel người phụ thuộc (V17): một dòng = một người, định danh (mã nhân viên, họ tên). Ghi qua {@link DependentService} nên dùng đúng kiểm tra
 * và nhật ký của màn hình; phạm vi theo EMPLOYEE_VIEW, MST / CCCD che như dữ liệu nhạy cảm (gửi lại bản che = giữ giá trị cũ).
 */
@Component
@Order(85)
@RequiredArgsConstructor
public class DependentDescriptor implements ExcelEntityDescriptor<DependentDescriptor.Row> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmployeeDependentRepository repo;
    private final EmployeeRepository employeeRepo;
    private final DependentService service;
    private final DeptScopeService deptScopeService;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String empCode;
        private String empName;
        private String fullName;
        private String relationship;
        private String dateOfBirth;
        private String taxCode;
        private String identityNo;
        private String deductionFrom;
        private String deductionTo;
        private String status;
        private String note;
    }

    @Override public String sheetKey() { return "excel.sheet.dependent.list"; }
    @Override public String type()     { return "dependent"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.dependent.empCode",       r -> r.getEmpCode(),       (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.dependent.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.dependent.fullName",      r -> r.getFullName(),      (r, v) -> r.setFullName(v)),
            ExcelColumn.ofI18n("excel.col.dependent.relationship",  r -> r.getRelationship(),  (r, v) -> r.setRelationship(v)),
            ExcelColumn.ofI18n("excel.col.dependent.dateOfBirth",   r -> r.getDateOfBirth(),   (r, v) -> r.setDateOfBirth(v)),
            ExcelColumn.ofI18n("excel.col.dependent.taxCode",       r -> r.getTaxCode(),       (r, v) -> r.setTaxCode(v)),
            ExcelColumn.ofI18n("excel.col.dependent.identityNo",    r -> r.getIdentityNo(),    (r, v) -> r.setIdentityNo(v)),
            ExcelColumn.ofI18n("excel.col.dependent.deductionFrom", r -> r.getDeductionFrom(), (r, v) -> r.setDeductionFrom(v)),
            ExcelColumn.ofI18n("excel.col.dependent.deductionTo",   r -> r.getDeductionTo(),   (r, v) -> r.setDeductionTo(v)),
            ExcelColumn.ofI18n("excel.col.dependent.status",        r -> r.getStatus(),        (r, v) -> r.setStatus(v)),
            ExcelColumn.ofI18n("excel.col.dependent.note",          r -> r.getNote(),          (r, v) -> r.setNote(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        Set<Long> scope = userId == null ? Set.of() : deptScopeService.resolvedScopes(userId, "EMPLOYEE_VIEW");
        return repo.findByCompany(companyId).stream()
            .filter(d -> inScope(scope, d.getEmployee()))
            .filter(d -> search.isEmpty()
                || nvl(d.getEmployee().getEmployeeCode()).toLowerCase(Locale.ROOT).contains(search)
                || nvl(d.getEmployee().getFullName()).toLowerCase(Locale.ROOT).contains(search)
                || d.getFullName().toLowerCase(Locale.ROOT).contains(search))
            .map(d -> {
                Row r = new Row();
                r.setEmpCode(d.getEmployee().getEmployeeCode());
                r.setEmpName(d.getEmployee().getFullName());
                r.setFullName(d.getFullName());
                r.setRelationship(d.getRelationship().name());
                r.setDateOfBirth(fmt(d.getDateOfBirth()));
                r.setTaxCode(nvl(SensitiveData.forViewer(d.getTaxCode())));
                r.setIdentityNo(nvl(SensitiveData.forViewer(d.getIdentityNo())));
                r.setDeductionFrom(fmt(d.getDeductionFrom()));
                r.setDeductionTo(fmt(d.getDeductionTo()));
                r.setStatus(d.getRegistrationStatus().name());
                r.setNote(nvl(d.getNote()));
                return r;
            }).collect(Collectors.toList());
    }

    @Override
    public String getIdentifier(Row row) {
        return nvl(row.getEmpCode()).trim() + "|" + nvl(row.getFullName()).trim();
    }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        Map<String, Employee> emps = employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
            .collect(Collectors.toMap(e -> e.getEmployeeCode(), e -> e, (a, b) -> a));
        Set<Long> scope = userId == null ? Set.of() : deptScopeService.resolvedScopes(userId, "EMPLOYEE_VIEW");
        Map<String, EmployeeDependent> existing = new java.util.HashMap<>();
        for (EmployeeDependent d : repo.findByCompany(companyId)) {
            existing.putIfAbsent(key(d.getEmployee().getEmployeeCode(), d.getFullName()), d);
        }
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            try {
                if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                Row d = rw.data();
                if (blank(d.getEmpCode())) { results.add(SheetImportResult.RowResult.error(n, "error.leaveGrant.emp_required")); continue; }
                if (blank(d.getFullName())) { results.add(SheetImportResult.RowResult.error(n, "error.dependent.name_required")); continue; }
                if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
                Employee emp = emps.get(d.getEmpCode().trim());
                if (emp == null) { results.add(SheetImportResult.RowResult.error(n, "error.employee.not_found|" + d.getEmpCode().trim())); continue; }
                // Cùng logic với DependentService.requireScope: kiểm trước để service không ném lỗi qua ranh giới giao dịch
                if (!inScope(scope, emp)) { results.add(SheetImportResult.RowResult.error(n, "error.permission.department_scope")); continue; }
                EmployeeDependent cur = existing.get(key(emp.getEmployeeCode(), d.getFullName()));
                if (rw.command() == ImportCommand.DELETE) {
                    if (cur == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                    if (!dryRun) { service.delete(companyId, userId, cur.getId()); existing.remove(key(emp.getEmployeeCode(), d.getFullName())); }
                    results.add(SheetImportResult.RowResult.ok(n));
                    continue;
                }
                if (rw.command() == ImportCommand.UPDATE && cur == null) {
                    results.add(SheetImportResult.RowResult.error(n, "error.dependent.not_found")); continue;
                }
                DependentDTO.Upsert u = toUpsert(d, emp, cur);
                String diff = cur == null ? null : diff(cur, u);
                if (diff != null && diff.isEmpty()) { results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange")); continue; }
                if (!dryRun) {
                    EmployeeDependent saved = null;
                    if (cur == null) service.create(companyId, userId, u); else service.update(companyId, userId, cur.getId(), u);
                    existing.put(key(emp.getEmployeeCode(), d.getFullName()), repo.findByCompany(companyId).stream()
                        .filter(x -> x.getEmployee().getId().equals(emp.getId()) && x.getFullName().equalsIgnoreCase(d.getFullName().trim()))
                        .findFirst().orElse(saved));
                } else if (cur == null) {
                    existing.put(key(emp.getEmployeeCode(), d.getFullName()), EmployeeDependent.builder().employee(emp).fullName(d.getFullName().trim())
                        .relationship(u.getRelationship()).deductionFrom(u.getDeductionFrom()).build());
                }
                results.add(diff == null ? SheetImportResult.RowResult.ok(n) : SheetImportResult.RowResult.of(n, "OK", diff));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(n, e.getMessage()));
            }
        }
        return results;
    }

    private DependentDTO.Upsert toUpsert(Row d, Employee emp, EmployeeDependent cur) {
        DependentDTO.Upsert u = new DependentDTO.Upsert();
        u.setEmployeeId(emp.getId());
        u.setFullName(d.getFullName().trim());
        u.setRelationship(enumOf(EmployeeDependent.Relationship.class, d.getRelationship(),
            cur == null ? null : cur.getRelationship(), "error.dependent.relationship_invalid"));
        u.setDateOfBirth(blank(d.getDateOfBirth()) ? (cur == null ? null : cur.getDateOfBirth()) : date(d.getDateOfBirth()));
        // Ô trống = giữ giá trị cũ; bản che (****1234) được service giữ lại qua SensitiveData.incoming
        u.setTaxCode(blank(d.getTaxCode()) ? (cur == null ? null : cur.getTaxCode()) : d.getTaxCode().trim());
        u.setIdentityNo(blank(d.getIdentityNo()) ? (cur == null ? null : cur.getIdentityNo()) : d.getIdentityNo().trim());
        LocalDate from = blank(d.getDeductionFrom()) ? (cur == null ? null : cur.getDeductionFrom()) : date(d.getDeductionFrom());
        if (from == null) throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.BAD_REQUEST, "error.dependent.from_required");
        u.setDeductionFrom(from.withDayOfMonth(1));
        LocalDate to = "-".equals(nvl(d.getDeductionTo()).trim()) ? null
            : blank(d.getDeductionTo()) ? (cur == null ? null : cur.getDeductionTo()) : date(d.getDeductionTo()).withDayOfMonth(1);
        if (to != null && to.isBefore(u.getDeductionFrom())) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.dependent.invalid_period");
        }
        u.setDeductionTo(to);
        u.setRegistrationStatus(enumOf(EmployeeDependent.RegistrationStatus.class, d.getStatus(),
            cur == null ? EmployeeDependent.RegistrationStatus.PENDING : cur.getRegistrationStatus(), "error.dependent.status_invalid"));
        u.setNote(blank(d.getNote()) ? (cur == null ? null : cur.getNote()) : d.getNote().trim());
        return u;
    }

    /** "" = không đổi, còn lại mô tả khác biệt. MST / CCCD bản che không tính là đổi. */
    private static String diff(EmployeeDependent c, DependentDTO.Upsert u) {
        List<String> p = new ArrayList<>();
        if (c.getRelationship() != u.getRelationship()) p.add("excel.col.dependent.relationship:" + c.getRelationship() + "→" + u.getRelationship());
        if (!Objects.equals(c.getDateOfBirth(), u.getDateOfBirth())) p.add("excel.col.dependent.dateOfBirth:" + fmt(c.getDateOfBirth()) + "→" + fmt(u.getDateOfBirth()));
        if (changedSensitive(c.getTaxCode(), u.getTaxCode())) p.add("excel.col.dependent.taxCode");
        if (changedSensitive(c.getIdentityNo(), u.getIdentityNo())) p.add("excel.col.dependent.identityNo");
        if (!Objects.equals(c.getDeductionFrom(), u.getDeductionFrom())) p.add("excel.col.dependent.deductionFrom:" + fmt(c.getDeductionFrom()) + "→" + fmt(u.getDeductionFrom()));
        if (!Objects.equals(c.getDeductionTo(), u.getDeductionTo())) p.add("excel.col.dependent.deductionTo:" + fmt(c.getDeductionTo()) + "→" + fmt(u.getDeductionTo()));
        if (c.getRegistrationStatus() != u.getRegistrationStatus()) p.add("excel.col.dependent.status:" + c.getRegistrationStatus() + "→" + u.getRegistrationStatus());
        if (!Objects.equals(nvl(c.getNote()), nvl(u.getNote()))) p.add("excel.col.dependent.note");
        return String.join(",", p);
    }

    private static boolean changedSensitive(String current, String sent) {
        // SensitiveData.incoming: bản che hoặc rỗng → giữ cũ; còn lại so sánh trực tiếp
        String resolved = SensitiveData.incoming(current, sent);
        return !Objects.equals(nvl(current).trim(), nvl(resolved).trim());
    }

    private static <E extends Enum<E>> E enumOf(Class<E> cls, String v, E def, String err) {
        if (blank(v)) {
            if (def == null) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, err);
            return def;
        }
        try { return Enum.valueOf(cls, v.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, err);
        }
    }

    private static LocalDate date(String v) {
        String s = v.trim();
        try { return LocalDate.parse(s, DATE_FMT); } catch (Exception ignore) { /* thử dạng khác */ }
        try { return LocalDate.parse(s); } catch (Exception ignore) { /* sai */ }
        try { return java.time.YearMonth.parse(s, DateTimeFormatter.ofPattern("MM/yyyy")).atDay(1); } catch (Exception ignore) { /* sai */ }
        throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.BAD_REQUEST, "error.dependent.invalid_date");
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.PAY_DEPENDENT)).orElse(false);
    }

    private static boolean inScope(Set<Long> scope, Employee e) {
        return scope.isEmpty() || (e.getDepartment() != null && scope.contains(e.getDepartment().getId()));
    }

    private static String key(String code, String name) { return nvl(code).trim() + "|" + nvl(name).trim().toLowerCase(Locale.ROOT); }
    private static String fmt(LocalDate d) { return d == null ? "" : d.format(DATE_FMT); }
    private static String nvl(String s) { return s == null ? "" : s; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
