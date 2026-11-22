package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.employee.JobHistoryDTO;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.employee.EmployeeJobHistory;
import com.bosskin.entity.company.Position;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.employee.EmployeeJobHistoryRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.company.PositionRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.employee.JobHistoryService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Excel quá trình công tác (V15): một dòng = một mốc (mã nhân viên + ngày hiệu lực), gồm phòng ban / chức vụ / bậc lương / quản lý trực tiếp
 * theo MÃ. Chỉ thêm mốc mới và xoá mốc chưa tới ngày, giống màn hình — mốc đã có (hoặc đã tới ngày) không sửa được: nhập lại đúng nội dung
 * thì "không đổi", khác nội dung thì báo lỗi. Ghi qua {@link JobHistoryService#create} nên dùng chung kiểm tra, đồng bộ hồ sơ và nhật ký.
 */
@Component
@Order(86)
@RequiredArgsConstructor
public class JobHistoryDescriptor implements ExcelEntityDescriptor<JobHistoryDescriptor.Row> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmployeeJobHistoryRepository repo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository deptRepo;
    private final PositionRepository positionRepo;
    private final SalaryGradeRepository gradeRepo;
    private final UserRepository userRepo;
    private final JobHistoryService service;
    private final DeptScopeService deptScopeService;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String empCode;
        private String empName;
        private String effectiveFrom;
        private String changeType;
        private String deptCode;
        private String deptName;
        private String positionCode;
        private String positionName;
        private String gradeCode;
        private String gradeName;
        private String managerCode;
        private String managerName;
        private String note;
    }

    @Override public String sheetKey() { return "excel.sheet.job_history.list"; }
    @Override public String type()     { return "job_history"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.jobHistory.empCode",       r -> r.getEmpCode(),       (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.jobHistory.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.jobHistory.effectiveFrom", r -> r.getEffectiveFrom(), (r, v) -> r.setEffectiveFrom(v)),
            ExcelColumn.ofI18n("excel.col.jobHistory.changeType",    r -> r.getChangeType(),    (r, v) -> r.setChangeType(v)),
            ExcelColumn.ofI18n("excel.col.jobHistory.deptCode",      r -> r.getDeptCode(),      (r, v) -> r.setDeptCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.jobHistory.deptName", r -> r.getDeptName()),
            ExcelColumn.ofI18n("excel.col.jobHistory.positionCode",  r -> r.getPositionCode(),  (r, v) -> r.setPositionCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.jobHistory.positionName", r -> r.getPositionName()),
            ExcelColumn.ofI18n("excel.col.jobHistory.gradeCode",     r -> r.getGradeCode(),     (r, v) -> r.setGradeCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.jobHistory.gradeName", r -> r.getGradeName()),
            ExcelColumn.ofI18n("excel.col.jobHistory.managerCode",   r -> r.getManagerCode(),   (r, v) -> r.setManagerCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.jobHistory.managerName", r -> r.getManagerName()),
            ExcelColumn.ofI18n("excel.col.jobHistory.note",          r -> r.getNote(),          (r, v) -> r.setNote(v))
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
        List<Row> out = new ArrayList<>();
        for (Employee e : employeeRepo.findAllByCompanyIdFetchDepartment(companyId)) {
            if (!inScope(scope, e)) continue;
            if (!search.isEmpty() && !nvl(e.getEmployeeCode()).toLowerCase(Locale.ROOT).contains(search)
                && !nvl(e.getFullName()).toLowerCase(Locale.ROOT).contains(search)) continue;
            List<EmployeeJobHistory> hs = new ArrayList<>(repo.findByEmployee(e.getId()));
            java.util.Collections.reverse(hs); // cũ → mới
            for (EmployeeJobHistory h : hs) out.add(toRow(e, h));
        }
        return out;
    }

    private Row toRow(Employee e, EmployeeJobHistory h) {
        Row r = new Row();
        r.setEmpCode(e.getEmployeeCode());
        r.setEmpName(e.getFullName());
        r.setEffectiveFrom(fmt(h.getEffectiveFrom()));
        r.setChangeType(h.getChangeType().name());
        r.setDeptCode(h.getDepartment().getCode());
        r.setDeptName(h.getDepartment().getName());
        if (h.getPosition() != null) { r.setPositionCode(h.getPosition().getCode()); r.setPositionName(h.getPosition().getName()); }
        if (h.getSalaryGrade() != null) { r.setGradeCode(h.getSalaryGrade().getCode()); r.setGradeName(h.getSalaryGrade().getName()); }
        if (h.getManager() != null) { r.setManagerCode(h.getManager().getEmployeeCode()); r.setManagerName(h.getManager().getFullName()); }
        r.setNote(nvl(h.getNote()));
        return r;
    }

    @Override
    public String getIdentifier(Row row) {
        return nvl(row.getEmpCode()).trim() + "|" + nvl(row.getEffectiveFrom()).trim();
    }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        Map<String, Employee> emps = employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
            .collect(Collectors.toMap(Employee::getEmployeeCode, e -> e, (a, b) -> a));
        Map<String, Department> depts = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> d.getCode() != null)
            .collect(Collectors.toMap(d -> d.getCode().toUpperCase(Locale.ROOT), d -> d, (a, b) -> a));
        List<Position> positions = positionRepo.findByCompanyId(companyId);
        List<SalaryGrade> grades = gradeRepo.findByCompanyId(companyId);
        Set<Long> scope = userId == null ? Set.of() : deptScopeService.resolvedScopes(userId, "EMPLOYEE_VIEW");
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        LocalDate today = CompanyZone.today();
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        // Mốc đã có (kể cả vừa thêm ở dòng trước cùng file): (mã NV|ngày) → mốc
        Map<String, EmployeeJobHistory> existing = new java.util.HashMap<>();
        for (Employee e : emps.values()) {
            for (EmployeeJobHistory h : repo.findByEmployee(e.getId())) existing.putIfAbsent(key(e.getEmployeeCode(), h.getEffectiveFrom()), h);
        }
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            try {
                if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                Row d = rw.data();
                if (blank(d.getEmpCode())) { results.add(SheetImportResult.RowResult.error(n, "error.leaveGrant.emp_required")); continue; }
                if (blank(d.getEffectiveFrom())) { results.add(SheetImportResult.RowResult.error(n, "error.job_history.date_required")); continue; }
                if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
                Employee emp = emps.get(d.getEmpCode().trim());
                if (emp == null) { results.add(SheetImportResult.RowResult.error(n, "error.employee.not_found|" + d.getEmpCode().trim())); continue; }
                if (!inScope(scope, emp)) { results.add(SheetImportResult.RowResult.error(n, "error.permission.department_scope")); continue; }
                LocalDate from = date(d.getEffectiveFrom());
                EmployeeJobHistory cur = existing.get(key(emp.getEmployeeCode(), from));
                if (rw.command() == ImportCommand.DELETE) {
                    if (cur == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                    if (!from.isAfter(today)) { results.add(SheetImportResult.RowResult.error(n, "error.job_history.past_readonly")); continue; }
                    if (!dryRun && cur.getId() != null && user != null) service.delete(companyId, user, cur.getId());
                    existing.remove(key(emp.getEmployeeCode(), from));
                    results.add(SheetImportResult.RowResult.ok(n));
                    continue;
                }
                // Giải quyết mã → thực thể (kiểm trước, để service không ném lỗi qua ranh giới giao dịch)
                Department dept = blank(d.getDeptCode()) ? (cur != null ? cur.getDepartment() : null) : depts.get(d.getDeptCode().trim().toUpperCase(Locale.ROOT));
                if (dept == null) {
                    results.add(SheetImportResult.RowResult.error(n, blank(d.getDeptCode()) ? "error.job_history.dept_required"
                        : "error.import.department_missing|" + d.getDeptCode().trim() + "|" + d.getEmpCode().trim())); continue;
                }
                if (!scope.isEmpty() && !scope.contains(dept.getId())) { results.add(SheetImportResult.RowResult.error(n, "error.permission.department_scope")); continue; }
                Position pos = null;
                if (!blank(d.getPositionCode())) {
                    String pc = d.getPositionCode().trim();
                    pos = positions.stream().filter(p -> p.getCode().equalsIgnoreCase(pc) && p.usableIn(dept.getId())).findFirst().orElse(null);
                    if (pos == null) {
                        boolean exists = positions.stream().anyMatch(p -> p.getCode().equalsIgnoreCase(pc));
                        results.add(SheetImportResult.RowResult.error(n, exists ? "error.position.not_in_department" : "error.import.position_missing|" + pc + "|" + d.getEmpCode().trim())); continue;
                    }
                }
                SalaryGrade grade = null;
                if (!blank(d.getGradeCode())) {
                    String gc = d.getGradeCode().trim();
                    final Department fd = dept;
                    grade = grades.stream().filter(g -> g.getCode().equalsIgnoreCase(gc) && g.getDepartment() != null && g.getDepartment().getId().equals(fd.getId())).findFirst()
                        .orElseGet(() -> grades.stream().filter(g -> g.getCode().equalsIgnoreCase(gc) && g.getDepartment() == null).findFirst().orElse(null));
                    if (grade == null) { results.add(SheetImportResult.RowResult.error(n, "error.grade.not_found|" + gc)); continue; }
                }
                Employee manager = null;
                if (!blank(d.getManagerCode())) {
                    manager = emps.get(d.getManagerCode().trim());
                    if (manager == null) { results.add(SheetImportResult.RowResult.error(n, "error.import.manager_not_found|" + d.getManagerCode().trim())); continue; }
                    String bad = managerProblem(emp, manager);
                    if (bad != null) { results.add(SheetImportResult.RowResult.error(n, bad)); continue; }
                }
                EmployeeJobHistory.ChangeType type = blank(d.getChangeType()) ? EmployeeJobHistory.ChangeType.OTHER : changeType(d.getChangeType());
                String note = blank(d.getNote()) ? null : d.getNote().trim();
                if (cur != null) {
                    boolean same = cur.getDepartment().getId().equals(dept.getId())
                        && Objects.equals(idOf(cur.getPosition()), idOf(pos)) && Objects.equals(idOf(cur.getSalaryGrade()), idOf(grade))
                        && Objects.equals(idOf(cur.getManager()), idOf(manager)) && cur.getChangeType() == type
                        && Objects.equals(nvl(cur.getNote()), nvl(note));
                    results.add(same ? SheetImportResult.RowResult.of(n, "OK", "preview.noChange")
                        : SheetImportResult.RowResult.error(n, "error.job_history.exists|" + d.getEmpCode().trim() + "|" + fmt(from)));
                    continue;
                }
                if (from.isBefore(emp.getJoinDate())) { results.add(SheetImportResult.RowResult.error(n, "error.job_history.before_join_date")); continue; }
                if (!dryRun) {
                    if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
                    JobHistoryDTO.Upsert u = new JobHistoryDTO.Upsert();
                    u.setEffectiveFrom(from); u.setChangeType(type); u.setDepartmentId(dept.getId());
                    u.setPositionId(idOf(pos)); u.setSalaryGradeId(idOf(grade)); u.setManagerId(idOf(manager)); u.setNote(note);
                    service.create(companyId, user, emp.getId(), u);
                    for (EmployeeJobHistory h : repo.findByEmployee(emp.getId())) existing.putIfAbsent(key(emp.getEmployeeCode(), h.getEffectiveFrom()), h);
                } else {
                    existing.put(key(emp.getEmployeeCode(), from), EmployeeJobHistory.builder().employee(emp).effectiveFrom(from).changeType(type)
                        .department(dept).position(pos).salaryGrade(grade).manager(manager).note(note).build());
                }
                results.add(SheetImportResult.RowResult.ok(n));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(n, e.getMessage()));
            }
        }
        return results;
    }

    /** Giống JobHistoryService.resolveManager nhưng trả mã lỗi thay vì ném (không đánh dấu giao dịch rollback). */
    private static String managerProblem(Employee e, Employee manager) {
        if (manager.getId().equals(e.getId())) return "error.employee.manager_self";
        Set<Long> seen = new HashSet<>();
        for (Employee m = manager; m != null && seen.add(m.getId()); m = m.getManager()) {
            if (m.getId().equals(e.getId())) return "error.employee.manager_cycle";
        }
        return null;
    }

    private static EmployeeJobHistory.ChangeType changeType(String v) {
        try { return EmployeeJobHistory.ChangeType.valueOf(v.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.job_history.type_invalid"); }
    }

    private static LocalDate date(String v) {
        try { return LocalDate.parse(v.trim(), DATE_FMT); } catch (Exception ignore) { /* thử dạng ISO */ }
        try { return LocalDate.parse(v.trim()); } catch (Exception ignore) { /* sai */ }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.dependent.invalid_date");
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.HR_JOBHISTORY)).orElse(false);
    }

    private static boolean inScope(Set<Long> scope, Employee e) {
        return scope.isEmpty() || (e.getDepartment() != null && scope.contains(e.getDepartment().getId()));
    }

    private static Long idOf(Position p) { return p == null ? null : p.getId(); }
    private static Long idOf(SalaryGrade g) { return g == null ? null : g.getId(); }
    private static Long idOf(Employee e) { return e == null ? null : e.getId(); }
    private static String key(String code, LocalDate d) { return nvl(code).trim() + "|" + d; }
    private static String fmt(LocalDate d) { return d == null ? "" : d.format(DATE_FMT); }
    private static String nvl(String s) { return s == null ? "" : s; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
