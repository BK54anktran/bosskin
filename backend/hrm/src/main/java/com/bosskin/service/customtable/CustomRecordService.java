package com.bosskin.service.customtable;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.customtable.CustomTableDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.customtable.CustomTable;
import com.bosskin.entity.customtable.CustomTableColumn;
import com.bosskin.entity.customtable.CustomTableRecord;
import com.bosskin.entity.employee.Employee;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.customtable.CustomTableRecordRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.shift.WorkShiftService;
import com.bosskin.service.workflow.WorkflowSourceService;
import com.bosskin.util.AppJson;
import com.bosskin.util.TimeText;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.bosskin.service.customtable.CustomTableService.*;

/**
 * Dòng dữ liệu của bảng tuỳ biến (V115): kiểm theo kiểu cột, phạm vi phòng ban, tìm kiếm + phân trang + tổng, ô chọn nhân viên.
 * Nhân viên / phòng ban / ngày của dòng suy ra từ cột kiểu tương ứng ĐẦU TIÊN của bảng.
 */
@Service
@RequiredArgsConstructor
public class CustomRecordService {

    static final int MAX_RECORDS = 50_000;
    static final int MAX_DATA_BYTES = 16 * 1024;
    static final int MAX_BULK = 500;
    private static final String PERM_VIEW = "CUSTOM_TABLE_VIEW";

    private final CustomTableService tableService;
    private final CustomTableRecordRepository recordRepo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final WorkflowSourceService sources;
    private final DeptScopeService deptScope;
    private final AuditService audit;
    private final EntityManager em;

    // ── Phạm vi ─────────────────────────────────────────────────────────────

    private Set<Long> scopeOf(User user) {
        return user.getId() == null ? Set.of() : deptScope.resolvedScopes(user.getId(), PERM_VIEW);
    }

    private static boolean inScope(Set<Long> scope, Employee emp, Long departmentId, Long selfEmployeeId) {
        if (scope.isEmpty()) return true;
        if (emp != null) return WorkShiftService.inShiftScope(emp, scope, selfEmployeeId);
        return departmentId != null && scope.contains(departmentId);
    }

    /** Thấy được dòng này: có quyền xem trong phạm vi, hoặc là dòng của chính mình (bảng cho nhân viên tự xem). */
    private boolean rowVisible(User user, CustomTable t, boolean owner, Set<Long> scope, CustomTableRecord r, Employee emp) {
        Long self = user.getEmployeeId();
        if (canSelfView(user, t, owner) && r.getEmployeeId() != null && r.getEmployeeId().equals(self)) return true;
        return canViewRows(user, t) && inScope(scope, emp, r.getDepartmentId(), self);
    }

    private boolean rowEditable(User user, CustomTable t, boolean owner, Set<Long> scope, Long employeeId, Long departmentId, Employee emp) {
        Long self = user.getEmployeeId();
        if (canEditRows(user, t) && inScope(scope, emp, departmentId, self)) return true;
        return canSelfEnter(user, t, owner) && employeeId != null && employeeId.equals(self);
    }

    // ── Danh sách ───────────────────────────────────────────────────────────

    public CustomTableDTO.RecordPage list(User user, String code, LocalDate from, LocalDate to, Long employeeId, Long departmentId,
                                          String keyword, Map<String, String> colFilters, int page, int size) {
        return listFiltered(user, code, from, to, employeeId == null ? null : Set.of(employeeId),
            departmentId == null ? null : Set.of(departmentId), keyword, colFilters, page, size);
    }

    /** Như {@link #list} nhưng lọc theo TẬP nhân viên / phòng ban (xuất Excel chọn nhiều); null = không lọc, tập rỗng = không có dòng nào. */
    @Transactional(readOnly = true)
    public CustomTableDTO.RecordPage listFiltered(User user, String code, LocalDate from, LocalDate to, Collection<Long> employeeIds,
                                                  Collection<Long> departmentIds, String keyword, Map<String, String> colFilters, int page, int size) {
        Loaded l = tableService.requireUsable(user, code);
        CustomTable t = l.table();
        boolean owner = hasOwner(l.columns());
        boolean viewAll = canViewRows(user, t);
        if (!viewAll && !canSelfView(user, t, owner)) throw forbidden();
        if (from != null && to != null && to.isBefore(from)) throw bad("error.customtable.filter_range_invalid");
        int sz = Math.max(1, Math.min(size, 200));
        int pg = Math.max(0, page);

        StringBuilder where = new StringBuilder(" from CustomTableRecord r left join Employee e on e.id = r.employeeId left join e.department ed where r.tableId = :tid and r.companyId = :cid");
        Map<String, Object> params = new HashMap<>();
        params.put("tid", t.getId());
        params.put("cid", user.getCompanyId());
        Long self = user.getEmployeeId() == null ? -1L : user.getEmployeeId();
        if (!viewAll) {
            where.append(" and r.employeeId = :self");
            params.put("self", self);
        } else {
            Set<Long> scope = scopeOf(user);
            if (!scope.isEmpty()) {
                Set<Long> depts = scope.stream().filter(id -> id != null && id > 0).collect(Collectors.toSet());
                where.append(" and (r.employeeId = :self");
                if (!depts.isEmpty()) where.append(" or ed.id in :depts or (r.employeeId is null and r.departmentId in :depts)");
                where.append(")");
                params.put("self", self);
                if (!depts.isEmpty()) params.put("depts", depts);
            }
        }
        if (from != null) { where.append(" and r.recordDate >= :from"); params.put("from", from); }
        if (to != null) { where.append(" and r.recordDate <= :to"); params.put("to", to); }
        if (employeeIds != null) {
            if (employeeIds.isEmpty()) where.append(" and 1 = 0");
            else { where.append(" and r.employeeId in :eids"); params.put("eids", employeeIds); }
        }
        if (departmentIds != null) {
            if (departmentIds.isEmpty()) where.append(" and 1 = 0");
            else { where.append(" and (r.departmentId in :dids or ed.id in :dids)"); params.put("dids", departmentIds); }
        }
        int fi = 0;
        for (Map.Entry<String, String> f : (colFilters == null ? Map.<String, String>of() : colFilters).entrySet()) {
            String v = f.getValue() == null ? "" : f.getValue().trim();
            if (v.isEmpty()) continue;
            CustomTableColumn c = l.active().stream().filter(x -> x.getColKey().equals(f.getKey())).findFirst()
                .orElseThrow(() -> bad("error.customtable.column_unknown|" + f.getKey()));
            if (v.length() > 255) throw bad("error.customtable.text_too_long|" + c.getLabel());
            boolean firstEmp = c == firstOf(l.columns(), "EMPLOYEE"), firstDept = c == firstOf(l.columns(), "DEPARTMENT");
            String p = "cf" + (fi++);
            // khoá cột chỉ gồm c + số (đã kiểm ở bảng) nên ghép thẳng vào đường dẫn JSON là an toàn
            String json = "function('json_unquote', function('json_extract', r.data, '$." + c.getColKey() + "'))";
            switch (c.getType()) {
                case "EMPLOYEE" -> {
                    long id = asLong(v, c.getLabel(), "error.customtable.invalid_employee|");
                    if (firstEmp) { where.append(" and r.employeeId = :" + p); params.put(p, id); }
                    else { where.append(" and " + json + " = :" + p); params.put(p, String.valueOf(id)); }
                }
                case "DEPARTMENT" -> {
                    long id = asLong(v, c.getLabel(), "error.customtable.invalid_department|");
                    if (firstDept) { where.append(" and (r.departmentId = :" + p + " or ed.id = :" + p + ")"); params.put(p, id); }
                    else { where.append(" and " + json + " = :" + p); params.put(p, String.valueOf(id)); }
                }
                case "SELECT", "BOOL" -> { where.append(" and " + json + " = :" + p); params.put(p, v); }
                case "TEXT" -> {
                    where.append(" and lower(" + json + ") like :" + p);
                    params.put(p, "%" + v.toLowerCase(Locale.ROOT).replaceAll("[%_\\\\]", " ") + "%");
                }
                default -> throw bad("error.customtable.column_type_invalid|" + c.getLabel());
            }
        }
        String kw = fold(keyword).replaceAll("[%_\\\\]", " ").trim();
        if (!kw.isEmpty()) { where.append(" and r.searchText like :kw"); params.put("kw", "%" + kw + "%"); }

        TypedQuery<Long> count = em.createQuery("select count(r)" + where, Long.class);
        params.forEach(count::setParameter);
        long total = count.getSingleResult();

        TypedQuery<CustomTableRecord> q = em.createQuery("select r" + where + " order by r.recordDate desc, r.id desc", CustomTableRecord.class);
        params.forEach(q::setParameter);
        q.setFirstResult(pg * sz).setMaxResults(sz);
        List<CustomTableRecord> rows = q.getResultList();

        Set<Long> empIds = rows.stream().map(CustomTableRecord::getEmployeeId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Employee> emps = empIds.isEmpty() ? Map.of() : employeeRepo.findAllById(empIds).stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Set<Long> deptIds = rows.stream().map(CustomTableRecord::getDepartmentId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Department> depts = deptIds.isEmpty() ? Map.of() : departmentRepo.findAllById(deptIds).stream().collect(Collectors.toMap(Department::getId, d -> d));
        Set<Long> editScope = scopeOf(user);
        List<CustomTableDTO.RecordResponse> items = rows.stream().map(r -> toResponse(user, t, owner, editScope, r,
            r.getEmployeeId() == null ? null : emps.get(r.getEmployeeId()), r.getDepartmentId() == null ? null : depts.get(r.getDepartmentId()))).toList();
        return CustomTableDTO.RecordPage.builder().items(items).total(total).page(pg).size(sz).build();
    }

    // ── Thêm / sửa / xoá ────────────────────────────────────────────────────

    @Transactional
    public CustomTableDTO.RecordResponse create(User user, String code, Map<String, Object> values) {
        Loaded l = tableService.requireUsable(user, code);
        return respond(user, l, createRecord(user, l, values));
    }

    @Transactional
    public CustomTableDTO.RecordResponse update(User user, String code, Long id, Map<String, Object> values) {
        Loaded l = tableService.requireUsable(user, code);
        return respond(user, l, updateRecord(user, l, id, values));
    }

    private CustomTableDTO.RecordResponse respond(User user, Loaded l, CustomTableRecord r) {
        Employee emp = r.getEmployeeId() == null ? null : employeeRepo.findById(r.getEmployeeId()).orElse(null);
        return toResponse(user, l.table(), hasOwner(l.columns()), scopeOf(user), r, emp,
            r.getDepartmentId() == null ? null : departmentRepo.findById(r.getDepartmentId()).orElse(null));
    }

    /** Thêm một dòng (không tự mở giao dịch: nhập Excel gọi nhiều lần trong một giao dịch và tự bắt lỗi từng dòng). */
    CustomTableRecord createRecord(User user, Loaded l, Map<String, Object> values) {
        CustomTable t = l.table();
        boolean owner = hasOwner(l.columns());
        boolean edit = canEditRows(user, t);
        if (!edit && !canSelfEnter(user, t, owner)) throw forbidden();
        if (recordRepo.countByTableId(t.getId()) >= MAX_RECORDS) throw bad("error.customtable.record_limit");
        Map<String, Object> in = values == null ? new LinkedHashMap<>() : new LinkedHashMap<>(values);
        if (!edit) { // người tự nhập: ô Nhân viên mặc định là chính mình
            String k = firstOf(l.columns(), "EMPLOYEE").getColKey();
            if (isBlank(in.get(k))) in.put(k, user.getEmployeeId());
        }
        Map<String, Object> data = validate(user, l, in, null);
        CustomTableRecord r = CustomTableRecord.builder().companyId(user.getCompanyId()).tableId(t.getId()).createdBy(user.getId()).build();
        apply(r, l, data, user);
        Employee emp = r.getEmployeeId() == null ? null : employeeRepo.findById(r.getEmployeeId()).orElse(null);
        if (!rowEditable(user, t, owner, scopeOf(user), r.getEmployeeId(), r.getDepartmentId(), emp)) throw forbidden();
        r = recordRepo.save(r);
        audit.log("CUSTOM_RECORD_CREATE").entity("CUSTOM_RECORD", r.getId()).summary(t.getCode() + " #" + r.getId()).save();
        return r;
    }

    /** Sửa một dòng (xem {@link #createRecord}). */
    CustomTableRecord updateRecord(User user, Loaded l, Long id, Map<String, Object> values) {
        CustomTable t = l.table();
        boolean owner = hasOwner(l.columns());
        CustomTableRecord r = recordRepo.findByIdAndTableIdAndCompanyId(id, t.getId(), user.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.customtable.record_not_found"));
        Set<Long> scope = scopeOf(user);
        Employee oldEmp = r.getEmployeeId() == null ? null : employeeRepo.findById(r.getEmployeeId()).orElse(null);
        if (!rowVisible(user, t, owner, scope, r, oldEmp)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.customtable.record_not_found");
        if (!rowEditable(user, t, owner, scope, r.getEmployeeId(), r.getDepartmentId(), oldEmp)) throw forbidden();
        Map<String, Object> data = validate(user, l, values == null ? Map.of() : values, parse(r.getData()));
        apply(r, l, data, user);
        Employee emp = r.getEmployeeId() == null ? null : employeeRepo.findById(r.getEmployeeId()).orElse(null);
        if (!rowEditable(user, t, owner, scope, r.getEmployeeId(), r.getDepartmentId(), emp)) throw forbidden();
        r.setUpdatedBy(user.getId());
        r = recordRepo.save(r);
        audit.log("CUSTOM_RECORD_UPDATE").entity("CUSTOM_RECORD", r.getId()).summary(t.getCode() + " #" + r.getId()).save();
        return r;
    }

    /** Thêm / sửa nhiều dòng trong một giao dịch: một dòng lỗi thì không dòng nào được ghi. */
    @Transactional
    public Map<String, Integer> bulk(User user, String code, List<CustomTableDTO.BulkRow> rows) {
        Loaded l = tableService.requireUsable(user, code);
        if (rows == null || rows.isEmpty()) throw bad("error.customtable.bulk_empty");
        if (rows.size() > MAX_BULK) throw bad("error.customtable.bulk_too_many");
        int created = 0, updated = 0;
        for (int i = 0; i < rows.size(); i++) {
            CustomTableDTO.BulkRow row = rows.get(i);
            try {
                if (row.getId() == null) { createRecord(user, l, row.getValues()); created++; }
                else { updateRecord(user, l, row.getId(), row.getValues()); updated++; }
            } catch (ResponseStatusException e) {
                throw bad("error.customtable.bulk_row|" + (i + 1) + "|" + e.getReason());
            }
        }
        return Map.of("created", created, "updated", updated);
    }

    @Transactional
    public void delete(User user, String code, Long id) {
        deleteRecord(user, tableService.requireUsable(user, code), id);
    }

    /** Xoá một dòng (xem {@link #createRecord}: không tự mở giao dịch). */
    void deleteRecord(User user, Loaded l, Long id) {
        CustomTable t = l.table();
        boolean owner = hasOwner(l.columns());
        CustomTableRecord r = recordRepo.findByIdAndTableIdAndCompanyId(id, t.getId(), user.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.customtable.record_not_found"));
        Set<Long> scope = scopeOf(user);
        Employee emp = r.getEmployeeId() == null ? null : employeeRepo.findById(r.getEmployeeId()).orElse(null);
        if (!rowVisible(user, t, owner, scope, r, emp)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.customtable.record_not_found");
        if (!rowEditable(user, t, owner, scope, r.getEmployeeId(), r.getDepartmentId(), emp)) throw forbidden();
        recordRepo.delete(r);
        audit.log("CUSTOM_RECORD_DELETE").entity("CUSTOM_RECORD", r.getId()).summary(t.getCode() + " #" + r.getId()).save();
    }

    // ── Ô chọn nhân viên (phân trang + tìm kiếm phía server) ─────────────────

    @Transactional(readOnly = true)
    public CustomTableDTO.EmployeeOptionPage employeeOptions(User user, String keyword, int page, int size, List<Long> ids) {
        Long companyId = companyOf(user);
        if (!(user.hasPermission("CUSTOM_TABLE_VIEW") || user.hasPermission("CUSTOM_TABLE_EDIT")
            || user.hasPermission("CUSTOM_TABLE_SELF") || user.hasPermission("CUSTOM_TABLE_MANAGE"))) throw forbidden();
        int sz = Math.max(1, Math.min(size, 50));
        int pg = Math.max(0, page);
        if (ids != null && !ids.isEmpty()) { // nhãn của giá trị đã chọn, không phụ thuộc trang đang mở
            List<CustomTableDTO.EmployeeOption> items = employeeRepo.findAllById(ids.stream().limit(200).toList()).stream()
                .filter(e -> e.getCompany() != null && companyId.equals(e.getCompany().getId())).map(CustomRecordService::option).toList();
            return CustomTableDTO.EmployeeOptionPage.builder().items(items).total(items.size()).page(0).size(items.size()).build();
        }
        String kw = fold(keyword).trim();
        List<Employee> all = sources.visibleEmployees(user).stream()
            .filter(e -> kw.isEmpty() || fold(e.getFullName() + " " + e.getEmployeeCode()).contains(kw))
            .sorted(Comparator.comparing(e -> String.valueOf(e.getFullName()), String.CASE_INSENSITIVE_ORDER)).toList();
        int fromIdx = Math.min(pg * sz, all.size());
        List<CustomTableDTO.EmployeeOption> items = all.subList(fromIdx, Math.min(fromIdx + sz, all.size())).stream().map(CustomRecordService::option).toList();
        return CustomTableDTO.EmployeeOptionPage.builder().items(items).total(all.size()).page(pg).size(sz).build();
    }

    private static CustomTableDTO.EmployeeOption option(Employee e) {
        return CustomTableDTO.EmployeeOption.builder().id(e.getId()).code(e.getEmployeeCode()).name(e.getFullName())
            .department(e.getDepartment() == null ? null : e.getDepartment().getName()).build();
    }

    // ── Kiểm dữ liệu theo kiểu cột ──────────────────────────────────────────

    /**
     * Kiểm giá trị gửi lên theo định nghĩa cột. Ô không đổi so với bản cũ giữ nguyên, KHÔNG kiểm lại (vd. lựa chọn đã bị bỏ,
     * cột mới thành bắt buộc) để dòng cũ vẫn sửa được các ô khác.
     */
    Map<String, Object> validate(User user, Loaded l, Map<String, Object> input, Map<String, Object> old) {
        Map<String, CustomTableColumn> byKey = l.active().stream().collect(Collectors.toMap(CustomTableColumn::getColKey, c -> c));
        for (String k : input.keySet()) {
            if (!byKey.containsKey(k)) throw bad("error.customtable.column_unknown|" + k);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (CustomTableColumn c : l.active()) {
            Object raw = input.get(c.getColKey());
            Object oldV = old == null ? null : old.get(c.getColKey());
            // Sửa dòng: khoá vắng mặt trong yêu cầu = giữ nguyên (muốn xoá giá trị phải gửi null / rỗng)
            if (old != null && !input.containsKey(c.getColKey())) {
                if (oldV != null) out.put(c.getColKey(), oldV);
                continue;
            }
            if (old != null && same(raw, oldV)) {
                if (oldV != null) out.put(c.getColKey(), oldV);
                continue;
            }
            if (isBlank(raw)) {
                if (c.isRequired()) throw bad("error.customtable.required|" + c.getLabel());
                continue;
            }
            out.put(c.getColKey(), convert(user, c, raw));
        }
        if (toJson(out).getBytes(StandardCharsets.UTF_8).length > MAX_DATA_BYTES) {
            throw bad("error.customtable.data_too_large");
        }
        return out;
    }

    private Object convert(User user, CustomTableColumn c, Object raw) {
        String label = c.getLabel();
        switch (c.getType()) {
            case "TEXT": {
                String s = String.valueOf(raw).trim();
                if (s.length() > 255) throw bad("error.customtable.text_too_long|" + label);
                return s;
            }
            case "TEXTAREA": {
                String s = String.valueOf(raw).trim();
                if (s.length() > 4000) throw bad("error.customtable.text_too_long|" + label);
                return s;
            }
            case "NUMBER":
            case "MONEY": {
                BigDecimal v;
                try {
                    v = raw instanceof Number n ? toDecimal(n) : new BigDecimal(String.valueOf(raw).trim().replace(",", "."));
                } catch (NumberFormatException e) {
                    throw bad("error.customtable.invalid_number|" + label);
                }
                if (v.abs().compareTo(new BigDecimal("1000000000000")) >= 0) throw bad("error.customtable.invalid_number|" + label);
                return v.setScale(c.getDecimals(), RoundingMode.HALF_UP);
            }
            case "DATE": {
                try { return LocalDate.parse(String.valueOf(raw).trim()).toString(); }
                catch (RuntimeException e) { throw bad("error.customtable.invalid_date|" + label); }
            }
            case "TIME": {
                try { return LocalTime.parse(TimeText.normalize(String.valueOf(raw).trim())).toString(); }
                catch (RuntimeException e) { throw bad("error.customtable.invalid_time|" + label); }
            }
            case "BOOL": {
                if (raw instanceof Boolean b) return b;
                String s = String.valueOf(raw).trim();
                if ("true".equalsIgnoreCase(s)) return true;
                if ("false".equalsIgnoreCase(s)) return false;
                throw bad("error.customtable.invalid_bool|" + label);
            }
            case "SELECT": {
                String s = String.valueOf(raw).trim();
                List<String> opts = c.getOptions() == null ? List.of() : Arrays.asList(c.getOptions().split("\n"));
                if (!opts.contains(s)) throw bad("error.customtable.invalid_option|" + label);
                return s;
            }
            case "EMPLOYEE": {
                Long id = asLong(raw, label, "error.customtable.invalid_employee|");
                Employee e = employeeRepo.findByIdAndCompanyId(id, user.getCompanyId()).orElseThrow(() -> bad("error.customtable.invalid_employee|" + label));
                if (!sources.canPick(user, e)) throw bad("error.customtable.invalid_employee|" + label);
                return id;
            }
            case "DEPARTMENT": {
                Long id = asLong(raw, label, "error.customtable.invalid_department|");
                departmentRepo.findByIdAndCompanyId(id, user.getCompanyId()).orElseThrow(() -> bad("error.customtable.invalid_department|" + label));
                return id;
            }
            default:
                throw bad("error.customtable.column_type_invalid|" + label);
        }
    }

    private static Long asLong(Object raw, String label, String key) {
        try { return raw instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(raw).trim()); }
        catch (NumberFormatException e) { throw bad(key + label); }
    }

    /** Gán dữ liệu + ba trường chỉ mục (nhân viên / phòng ban / ngày) suy ra từ cột đầu tiên mỗi kiểu + chữ tìm kiếm. */
    private void apply(CustomTableRecord r, Loaded l, Map<String, Object> data, User user) {
        CustomTableColumn emp = firstOf(l.columns(), "EMPLOYEE"), dept = firstOf(l.columns(), "DEPARTMENT"), date = firstOf(l.columns(), "DATE");
        Long empId = emp == null ? null : (data.get(emp.getColKey()) instanceof Number n ? n.longValue() : null);
        Long deptId = dept == null ? null : (data.get(dept.getColKey()) instanceof Number n ? n.longValue() : null);
        Employee e = empId == null ? null : employeeRepo.findById(empId).orElse(null);
        if (deptId == null && e != null && e.getDepartment() != null) deptId = e.getDepartment().getId(); // bảng không có cột Phòng ban: theo nhân viên lúc ghi
        r.setEmployeeId(empId);
        r.setDepartmentId(deptId);
        r.setRecordDate(date == null || !(data.get(date.getColKey()) instanceof String s) ? null : LocalDate.parse(s));
        r.setData(toJson(data));
        StringBuilder sb = new StringBuilder();
        for (CustomTableColumn c : l.active()) {
            Object v = data.get(c.getColKey());
            if (v instanceof String s && ("TEXT".equals(c.getType()) || "TEXTAREA".equals(c.getType()) || "SELECT".equals(c.getType()))) sb.append(s).append(' ');
        }
        if (e != null) sb.append(e.getFullName()).append(' ').append(e.getEmployeeCode()).append(' ');
        if (deptId != null) departmentRepo.findById(deptId).ifPresent(d -> sb.append(d.getName()));
        String text = fold(sb.toString());
        r.setSearchText(text.length() > 2000 ? text.substring(0, 2000) : text);
    }

    // ── Tiện ích ────────────────────────────────────────────────────────────

    private CustomTableDTO.RecordResponse toResponse(User user, CustomTable t, boolean owner, Set<Long> scope,
                                                     CustomTableRecord r, Employee emp, Department dept) {
        return CustomTableDTO.RecordResponse.builder().id(r.getId()).values(parse(r.getData()))
            .employeeId(r.getEmployeeId()).employeeName(emp == null ? null : emp.getFullName())
            .departmentId(r.getDepartmentId()).departmentName(dept == null ? null : dept.getName())
            .recordDate(r.getRecordDate()).canEdit(rowEditable(user, t, owner, scope, r.getEmployeeId(), r.getDepartmentId(), emp)).build();
    }

    static String toJson(Map<String, Object> m) { return AppJson.MAPPER.writeValueAsString(m); }

    static Map<String, Object> parse(String json) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (json == null || json.isBlank()) return out;
        JsonNode root = AppJson.MAPPER.readTree(json);
        for (Map.Entry<String, JsonNode> en : root.properties()) {
            JsonNode n = en.getValue();
            Object v;
            if (n.isNull()) v = null;
            else if (n.isIntegralNumber()) v = n.longValue();
            else if (n.isNumber()) v = n.decimalValue();
            else if (n.isBoolean()) v = n.booleanValue();
            else v = n.asString();
            out.put(en.getKey(), v);
        }
        return out;
    }

    private static boolean isBlank(Object v) { return v == null || (v instanceof String s && s.isBlank()); }

    private static boolean same(Object raw, Object old) {
        if (isBlank(raw) && isBlank(old)) return true;
        if (isBlank(raw) || isBlank(old)) return false;
        if (raw instanceof Number a && old instanceof Number b) return toDecimal(a).compareTo(toDecimal(b)) == 0;
        return String.valueOf(raw).trim().equals(String.valueOf(old).trim());
    }

    private static BigDecimal toDecimal(Number n) { return n instanceof BigDecimal b ? b : new BigDecimal(n.toString()); }

    static String fold(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
            .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }
}
