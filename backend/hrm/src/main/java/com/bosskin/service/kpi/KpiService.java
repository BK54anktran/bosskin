package com.bosskin.service.kpi;
import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.kpi.KpiAssignment;
import com.bosskin.entity.kpi.KpiEntry;
import com.bosskin.entity.kpi.KpiFile;
import com.bosskin.entity.kpi.KpiSet;
import com.bosskin.entity.kpi.KpiSetVersion;
import com.bosskin.entity.kpi.KpiTarget;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.role.RoleRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.kpi.KpiAssignmentRepository;
import com.bosskin.repository.kpi.KpiEntryRepository;
import com.bosskin.repository.kpi.KpiFileRepository;
import com.bosskin.repository.kpi.KpiSetRepository;
import com.bosskin.repository.kpi.KpiSetVersionRepository;
import com.bosskin.repository.kpi.KpiTargetRepository;
import com.bosskin.repository.payroll.FormulaVariableRepository;


import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.core.KpiCalc;
import com.bosskin.dto.document.DocumentDTO;
import com.bosskin.dto.kpi.KpiDTO;
import com.bosskin.entity.*;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.document.DocumentService;
import com.bosskin.service.storage.DocumentStorageService;
import com.bosskin.service.payroll.FormulaEngine;
import com.bosskin.service.document.HrmStorageCategoryResolver;
import com.bosskin.service.payroll.SalaryGradeBandService;
import com.bosskin.service.shift.WorkShiftService;

/**
 * KPI tuỳ biến theo công ty (V65, docs/thiet-ke/kpi.md): bộ KPI + phiên bản, áp dụng cho nhân viên, mục tiêu, bản ghi.
 * Quyền: KPI_MANAGE dựng / gán / đặt mục tiêu; xem + ghi bản ghi theo vai trò của từng bộ + phạm vi phòng ban của KPI_VIEW;
 * nhân viên luôn xem được bản ghi của mình. Danh sách vai trò rỗng = chỉ người có KPI_MANAGE.
 */
@Service
@RequiredArgsConstructor
public class KpiService {

    static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,19}");
    private static final Set<String> PERIODS = Set.of(KpiSet.MONTHLY, KpiSet.QUARTERLY, KpiSet.YEARLY);
    private static final int MAX_TEXT = 1000;

    private final KpiSetRepository sets;
    private final KpiSetVersionRepository versions;
    private final KpiAssignmentRepository assignments;
    private final KpiTargetRepository targets;
    private final KpiEntryRepository entries;
    private final KpiFileRepository files;
    private final DocumentStorageService storage;
    private final EmployeeRepository employees;
    private final RoleRepository roles;
    private final CompanyRepository companies;
    private final FormulaVariableRepository formulaVariables;
    private final SalaryGradeBandService gradeBandService;
    private final DeptScopeService deptScopeService;
    private final AuditService audit;
    private final ObjectMapper mapper;

    // ── Bật / tắt + quyền ───────────────────────────────────────────────────

    /** Công ty đang bật KPI (công tắc + tính năng); trả mã công ty. */
    public Long requireEnabled(User user) {
        if (user == null || user.getCompany() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long companyId = user.getCompany().getId();
        if (!companies.findById(companyId).map(com.bosskin.core.HrmCompany::kpiActive).orElse(false)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.kpi.disabled");
        }
        return companyId;
    }

    public static boolean canManage(User user) {
        return user.hasPermission("KPI_MANAGE");
    }

    private static void requireManage(User user) {
        if (!canManage(user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    static boolean holdsAny(User user, Collection<Long> roleIds) {
        if (com.bosskin.security.SysAdminImpersonateUser.bypassesRoleGates(user)) return true;
        return !roleIds.isEmpty() && user.getRoles().stream().anyMatch(r -> roleIds.contains(r.getId()));
    }

    /**
     * Giữ vai trò GHI của bộ KPI. Khác {@link #holdsAny} (đường xem): khoá MCP giới hạn KHÔNG được bỏ qua ở đây — vai trò ghi là quyền
     * ngoài mã {@code KPI_VIEW}, nên khoá chỉ có {@code KPI_VIEW} không được tạo bản ghi; muốn ghi phải có {@code KPI_MANAGE}.
     * Chỉ system admin đăng nhập thay không giới hạn ({@code isFullPower}) mới đi thẳng.
     */
    static boolean holdsAnyForWrite(User user, Collection<Long> roleIds) {
        if (com.bosskin.security.SysAdminImpersonateUser.isFullPower(user)) return true;
        if (user instanceof com.bosskin.security.SysAdminImpersonateUser) return false;
        return !roleIds.isEmpty() && user.getRoles().stream().anyMatch(r -> roleIds.contains(r.getId()));
    }

    private boolean inScope(User user, Employee e) {
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "KPI_VIEW");
        return WorkShiftService.inShiftScope(e, scope, user.getEmployeeId());
    }

    /** Xem được bộ KPI này (danh sách + cấu hình): quản lý, người có KPI_VIEW và giữ vai trò xem, hoặc có phân công của chính mình. */
    boolean canSeeSet(User user, KpiSet s) {
        if (canManage(user)) return true;
        if (user.hasPermission("KPI_VIEW") && holdsAny(user, roleIds(s.getViewRoleIds()))) return true;
        if (canWriteSet(user, s)) return true;   // người được ghi phải thấy bộ để ghi / sửa bản ghi của mình
        return user.getEmployeeId() != null && user.hasPermission("KPI_SELF")
            && !assignments.findBySetIdAndEmployeeId(s.getId(), user.getEmployeeId()).isEmpty();
    }

    boolean canWriteSet(User user, KpiSet s) {
        if (canManage(user)) return true;
        List<Long> w = roleIds(s.getWriteRoleIds());
        if (!holdsAnyForWrite(user, w)) return false;
        return user.hasPermission("KPI_VIEW") || (s.isSelfEntry() && user.getEmployeeId() != null);
    }

    /** Xem được bản ghi của nhân viên này (trong bộ này). */
    boolean canViewEmployee(User user, KpiSet s, Employee e) {
        if (user.getEmployeeId() != null && user.getEmployeeId().equals(e.getId())) return true;
        if (canManage(user)) return inScope(user, e);
        boolean viewer = holdsAny(user, roleIds(s.getViewRoleIds())) || holdsAny(user, roleIds(s.getWriteRoleIds()));
        return user.hasPermission("KPI_VIEW") && viewer && inScope(user, e);
    }

    boolean canWriteEmployee(User user, KpiSet s, Employee e) {
        boolean self = user.getEmployeeId() != null && user.getEmployeeId().equals(e.getId());
        if (canManage(user)) return self || inScope(user, e);
        if (!holdsAnyForWrite(user, roleIds(s.getWriteRoleIds()))) return false;
        if (user.hasPermission("KPI_VIEW") && inScope(user, e)) return true;
        return s.isSelfEntry() && self;
    }

    // ── Bộ KPI ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<KpiDTO.SetResponse> listSets(User user) {
        Long companyId = requireEnabled(user);
        return sets.findByCompanyIdOrderByNameAsc(companyId).stream()
            .filter(s -> canSeeSet(user, s)).map(s -> toResponse(user, s)).toList();
    }

    @Transactional(readOnly = true)
    public KpiDTO.SetResponse getSet(User user, Long id) {
        Long companyId = requireEnabled(user);
        KpiSet s = getOrThrow(id, companyId);
        if (!canSeeSet(user, s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        return toResponse(user, s);
    }

    @Transactional
    public KpiDTO.SetResponse createSet(User user, KpiDTO.SetUpsert req) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        String code = req.getCode() == null ? "" : req.getCode().trim().toUpperCase();
        if (!CODE.matcher(code).matches()) throw bad("error.kpi.code_invalid");
        if (sets.existsByCompanyIdAndCode(companyId, code)) throw bad("error.kpi.code_duplicate|" + code);
        validate(companyId, null, code, req);
        KpiSet s = KpiSet.builder().companyId(companyId).code(code).createdBy(user.getId()).build();
        apply(s, req);
        s = sets.save(s);
        saveVersion(s, req.getSpec());
        audit.log("KPI_SET_CREATE").entity("KPI_SET", s.getId()).summary(s.getName()).save();
        return toResponse(user, s);
    }

    @Transactional
    public KpiDTO.SetResponse updateSet(User user, Long id, KpiDTO.SetUpsert req) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        KpiSet s = sets.findForUpdate(id, companyId).orElseThrow(() -> notFound("error.kpi.set_not_found"));
        String code = s.getCode();
        if (req.getCode() != null && !req.getCode().trim().equalsIgnoreCase(code)) throw bad("error.kpi.code_immutable");
        validate(companyId, s, code, req);
        // trường / chỉ tiêu đã có bản ghi không được đổi mã hay xoá (biến công thức và dữ liệu cũ tham chiếu mã đó)
        if (entries.existsBySetId(s.getId())) requireCodesKept(s, req.getSpec());
        apply(s, req);
        s.setVersion(s.getVersion() + 1);
        s = sets.save(s);
        saveVersion(s, req.getSpec());
        audit.log("KPI_SET_UPDATE").entity("KPI_SET", s.getId()).summary(s.getName())
            .detail(AuditService.map("version", s.getVersion())).save();
        return toResponse(user, s);
    }

    /** Xoá mềm; bộ đã có bản ghi chỉ ngừng dùng (active = false), không xoá — biến công thức và dữ liệu cũ còn dùng mã này. */
    @Transactional
    public void deleteSet(User user, Long id) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        KpiSet s = sets.findForUpdate(id, companyId).orElseThrow(() -> notFound("error.kpi.set_not_found"));
        if (entries.existsBySetId(s.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.kpi.set_in_use");
        sets.delete(s);
        audit.log("KPI_SET_DELETE").entity("KPI_SET", s.getId()).summary(s.getName()).save();
    }

    // ── Excel chung (loại kpi_set / kpi_assignment / kpi_target) ─────────────
    // Lỗi được bắt TRONG lớp này (gọi hàm cùng lớp) nên không làm lượt nhập rollback-only; dryRun chỉ kiểm tra + tính khác biệt.

    /** Kết quả một dòng: {@code error} (mã lỗi) hoặc {@code diff} (null = tạo mới, "" = không đổi, còn lại = mô tả); skipped = không có gì để xoá. */
    public record RowOutcome(String error, String diff, boolean skipped) {
        static RowOutcome error(String e) { return new RowOutcome(e, null, false); }
        static RowOutcome created() { return new RowOutcome(null, null, false); }
        static RowOutcome same() { return new RowOutcome(null, "", false); }
    }

    /** Một dòng bộ KPI; vai trò xem / ghi KHÔNG đổi qua Excel (bộ mới: chỉ KPI_MANAGE; bộ có sẵn: giữ nguyên). */
    public RowOutcome importSet(User user, String rawCode, String name, String description, String periodType, String calcMonths,
                                Boolean active, Boolean selfEntry, String specJson, boolean delete, boolean dryRun) {
        try {
            Long companyId = requireEnabled(user);
            requireManage(user);
            String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
            KpiSet cur = sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(code)).findFirst().orElse(null);
            if (delete) {
                if (cur == null) return new RowOutcome(null, null, true);
                if (entries.existsBySetId(cur.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.kpi.set_in_use");
                if (!dryRun) deleteSet(user, cur.getId());
                return RowOutcome.created();
            }
            if (!CODE.matcher(code).matches()) throw bad("error.kpi.code_invalid");
            KpiDTO.SetUpsert req = new KpiDTO.SetUpsert();
            req.setCode(code);
            req.setName(name == null || name.isBlank() ? (cur == null ? null : cur.getName()) : name.trim());
            req.setDescription(description == null || description.isBlank() ? (cur == null ? null : cur.getDescription()) : description.trim());
            req.setPeriodType(periodType == null || periodType.isBlank() ? (cur == null ? null : cur.getPeriodType()) : periodType.trim().toUpperCase());
            req.setCalcMonths(calcMonths == null || calcMonths.isBlank() ? (cur == null ? null : new ArrayList<>(parseMonths(cur)))
                : java.util.Arrays.stream(calcMonths.split("[,;\\s]+")).filter(x -> !x.isBlank()).map(x -> Integer.parseInt(x.trim())).toList());
            req.setActive(active != null ? active : cur == null || cur.isActive());
            req.setSelfEntry(selfEntry != null ? selfEntry : cur != null && cur.isSelfEntry());
            if (cur != null) {
                req.setViewRoleIds(readRoleIds(cur.getViewRoleIds()));
                req.setWriteRoleIds(readRoleIds(cur.getWriteRoleIds()));
            }
            req.setSpec(specJson == null || specJson.isBlank() ? (cur == null ? null : latestSpec(cur)) : mapper.readValue(specJson, KpiDTO.Spec.class));
            if (req.getName() == null || req.getName().isBlank() || req.getPeriodType() == null || req.getCalcMonths() == null
                || req.getCalcMonths().isEmpty() || req.getSpec() == null) throw bad("error.kpi.set_incomplete");
            if (cur == null) {
                validate(companyId, null, code, req);
                if (!dryRun) createSet(user, req);
                return RowOutcome.created();
            }
            validate(companyId, cur, code, req);
            if (entries.existsBySetId(cur.getId())) requireCodesKept(cur, req.getSpec());
            boolean same = cur.getName().equals(req.getName()) && java.util.Objects.equals(cur.getDescription(), req.getDescription())
                && cur.getPeriodType().equals(req.getPeriodType()) && new java.util.TreeSet<>(parseMonths(cur)).equals(new java.util.TreeSet<>(req.getCalcMonths()))
                && cur.isActive() == req.isActive() && cur.isSelfEntry() == req.isSelfEntry()
                && canon(mapper.valueToTree(latestSpec(cur))).equals(canon(mapper.valueToTree(req.getSpec())));
            if (same) return RowOutcome.same();
            if (!dryRun) updateSet(user, cur.getId(), req);
            return new RowOutcome(null, "excel.col.kpiSet.spec", false);
        } catch (ResponseStatusException e) {
            return RowOutcome.error(e.getReason());
        } catch (tools.jackson.core.JacksonException | NumberFormatException e) {
            return RowOutcome.error("error.kpi.spec_invalid");
        }
    }

    private List<Long> readRoleIds(String json) {
        if (json == null || json.isBlank()) return null;
        try { return mapper.readValue(json, new tools.jackson.core.type.TypeReference<List<Long>>() {}); }
        catch (Exception e) { return null; }
    }

    /** Dạng chuẩn hoá của cây JSON để so sánh (số bỏ số 0 thừa, khoá giữ nguyên thứ tự khai báo). */
    private static String canon(tools.jackson.databind.JsonNode n) {
        if (n == null || n.isNull()) return "null";
        if (n.isNumber()) return new BigDecimal(n.asString()).stripTrailingZeros().toPlainString();
        if (n.isValueNode()) return n.toString();
        StringBuilder sb = new StringBuilder(n.isArray() ? "[" : "{");
        if (n.isArray()) { for (var c : n) sb.append(canon(c)).append(','); }
        else n.properties().forEach(f -> sb.append(f.getKey()).append(':').append(canon(f.getValue())).append(','));
        return sb.append(n.isArray() ? "]" : "}").toString();
    }

    public RowOutcome importAssignment(User user, String setCode, String empCode, LocalDate from, LocalDate to, boolean delete, boolean dryRun) {
        try {
            Long companyId = requireEnabled(user);
            requireManage(user);
            KpiSet set = sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(setCode.trim())).findFirst()
                .orElseThrow(() -> bad("error.kpi.set_missing|" + setCode.trim()));
            Employee e = employees.findByCompanyId(companyId).stream().filter(x -> x.getEmployeeCode() != null && x.getEmployeeCode().equalsIgnoreCase(empCode.trim()))
                .findFirst().orElseThrow(() -> bad("error.employee.not_found|" + empCode.trim()));
            if (!inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
            KpiAssignment cur = assignments.findBySetIdAndEmployeeId(set.getId(), e.getId()).stream().filter(a -> a.getFromDate().equals(from)).findFirst().orElse(null);
            if (delete) {
                if (cur == null) return new RowOutcome(null, null, true);
                if (!dryRun) unassign(user, cur.getId());
                return RowOutcome.created();
            }
            if (cur != null) {
                return java.util.Objects.equals(cur.getToDate(), to) ? RowOutcome.same() : RowOutcome.error("error.kpi.assignment_exists|" + empCode.trim() + "|" + from);
            }
            KpiDTO.AssignmentUpsert u = new KpiDTO.AssignmentUpsert(e.getId(), from, to);
            if (dryRun) {
                if (to != null && to.isBefore(from)) throw bad("error.kpi.assignment_range_invalid");
                LocalDate end = to == null ? LocalDate.of(9999, 12, 31) : to;
                for (KpiAssignment a : assignments.findBySetIdAndEmployeeId(set.getId(), e.getId())) {
                    LocalDate aTo = a.getToDate() == null ? LocalDate.of(9999, 12, 31) : a.getToDate();
                    if (!a.getFromDate().isAfter(end) && !aTo.isBefore(from)) throw bad("error.kpi.assignment_overlap");
                }
            } else {
                assign(user, set.getId(), u);
            }
            return RowOutcome.created();
        } catch (ResponseStatusException ex) {
            return RowOutcome.error(ex.getReason());
        }
    }

    /** Một mục tiêu (người × tháng tính × chỉ tiêu); {@code target} null = xoá mục tiêu đó. */
    public RowOutcome importTarget(User user, String setCode, String empCode, int year, int month, String indicator, BigDecimal target, boolean dryRun) {
        try {
            Long companyId = requireEnabled(user);
            requireManage(user);
            KpiSet set = sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(setCode.trim())).findFirst()
                .orElseThrow(() -> bad("error.kpi.set_missing|" + setCode.trim()));
            Employee e = employees.findByCompanyId(companyId).stream().filter(x -> x.getEmployeeCode() != null && x.getEmployeeCode().equalsIgnoreCase(empCode.trim()))
                .findFirst().orElseThrow(() -> bad("error.employee.not_found|" + empCode.trim()));
            String ind = indicator.trim();
            KpiTarget cur = targets.findBySetIdAndEmployeeIdAndPeriodYearAndPeriodMonth(set.getId(), e.getId(), year, month).stream()
                .filter(t -> t.getIndicatorCode().equals(ind)).findFirst().orElse(null);
            if (cur != null && target != null && cur.getTarget().compareTo(target) == 0) return RowOutcome.same();
            if (cur == null && target == null) return new RowOutcome(null, null, true);
            if (dryRun) {
                if (!inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
                if (month < 1 || month > 12 || year < 2000 || year > 2100) throw bad("error.kpi.period_invalid");
                if (!parseMonths(set).contains(month)) throw bad("error.kpi.month_not_calc");
                if (latestSpec(set).getIndicators().stream().noneMatch(i -> i.getCode().equals(ind))) throw bad("error.kpi.indicator_invalid|" + ind);
                if (target != null && target.signum() < 0) throw bad("error.kpi.target_invalid");
            } else {
                Map<String, BigDecimal> m = new LinkedHashMap<>();
                m.put(ind, target);
                setTargets(user, set.getId(), new KpiDTO.TargetUpsert(e.getId(), year, month, m));
            }
            return cur == null ? RowOutcome.created()
                : new RowOutcome(null, "excel.col.kpiTarget.target:" + cur.getTarget().stripTrailingZeros().toPlainString() + "→"
                    + (target == null ? "" : target.stripTrailingZeros().toPlainString()), false);
        } catch (ResponseStatusException ex) {
            return RowOutcome.error(ex.getReason());
        }
    }

    /**
     * Một bản ghi KPI cho Excel chung. {@code id} có = sửa / xoá bản ghi đó; trống = tạo mới (một người có thể có nhiều bản ghi một ngày nên không có khoá tự nhiên).
     * Dùng đúng kiểm tra của màn hình (quyền ghi theo bộ + phạm vi, phân công, ngày tương lai, kiểu giá trị). Trường FILE không nhập qua file.
     */
    public RowOutcome importEntry(User user, Long id, String setCode, String empCode, LocalDate date, String valuesJson, boolean delete, boolean dryRun) {
        try {
            Long companyId = requireEnabled(user);
            KpiEntry cur = id == null ? null : entries.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound("error.kpi.entry_not_found"));
            KpiSet set = cur != null ? getOrThrow(cur.getSetId(), companyId)
                : sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(setCode.trim())).findFirst()
                    .orElseThrow(() -> bad("error.kpi.set_missing|" + setCode.trim()));
            if (cur != null && setCode != null && !setCode.isBlank() && !set.getCode().equalsIgnoreCase(setCode.trim())) throw bad("error.kpi.entry_set_immutable");
            Employee e = cur != null ? employees.findByIdAndCompanyId(cur.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"))
                : employees.findByCompanyId(companyId).stream().filter(x -> x.getEmployeeCode() != null && x.getEmployeeCode().equalsIgnoreCase(empCode.trim()))
                    .findFirst().orElseThrow(() -> bad("error.employee.not_found|" + empCode.trim()));
            if (cur != null && empCode != null && !empCode.isBlank() && !e.getEmployeeCode().equalsIgnoreCase(empCode.trim())) throw bad("error.kpi.entry_employee_immutable");
            if (delete) {
                if (cur == null) return new RowOutcome(null, null, true);
                requireEditable(user, set, e, cur);
                if (!dryRun) deleteEntry(user, cur.getId());
                return RowOutcome.created();
            }
            Map<String, Object> values = valuesJson == null || valuesJson.isBlank() ? null
                : mapper.readValue(valuesJson, new tools.jackson.core.type.TypeReference<Map<String, Object>>() {});
            if (values == null) {
                if (cur == null) throw bad("error.kpi.spec_invalid");
                values = mapper.readValue(cur.getValuesJson(), new tools.jackson.core.type.TypeReference<Map<String, Object>>() {});
            }
            if (cur != null && date.equals(cur.getEntryDate()) && canon(mapper.valueToTree(values)).equals(canonJson(cur.getValuesJson()))) return RowOutcome.same();
            KpiDTO.EntryUpsert req = new KpiDTO.EntryUpsert(e.getId(), date, values);
            if (cur == null) {
                if (!dryRun) { createEntry(user, set.getId(), req); return RowOutcome.created(); }
                if (!set.isActive()) throw bad("error.kpi.set_inactive");
                if (!canWriteSet(user, set) || !canWriteEmployee(user, set, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
                requireAssigned(set.getId(), e.getId(), date);
                if (date.isAfter(CompanyZone.today())) throw bad("error.kpi.date_future");
                cleanValues(latestSpec(set), values, user, set.getId(), null);
                return RowOutcome.created();
            }
            if (!dryRun) { updateEntry(user, cur.getId(), req); }
            else {
                requireEditable(user, set, e, cur);
                requireAssigned(set.getId(), e.getId(), date);
                if (date.isAfter(CompanyZone.today())) throw bad("error.kpi.date_future");
                cleanValues(latestSpec(set), values, user, set.getId(), cur.getId());
            }
            return new RowOutcome(null, "excel.col.kpiEntry.values", false);
        } catch (ResponseStatusException ex) {
            return RowOutcome.error(ex.getReason());
        } catch (tools.jackson.core.JacksonException ex) {
            return RowOutcome.error("error.kpi.spec_invalid");
        }
    }

    private String canonJson(String j) {
        try { return canon(mapper.readTree(j)); } catch (Exception e) { return String.valueOf(j); }
    }

    private void requireCodesKept(KpiSet s, KpiDTO.Spec incoming) {
        KpiDTO.Spec old = latestSpec(s);
        Set<String> fieldCodes = incoming.getFields().stream().map(KpiDTO.FieldDef::getCode).collect(Collectors.toSet());
        for (KpiDTO.FieldDef f : old.getFields()) {
            if (!fieldCodes.contains(f.getCode())) throw bad("error.kpi.field_removed|" + f.getCode());
        }
        Set<String> indCodes = incoming.getIndicators().stream().map(KpiDTO.IndicatorDef::getCode).collect(Collectors.toSet());
        for (KpiDTO.IndicatorDef i : old.getIndicators()) {
            if (!indCodes.contains(i.getCode())) throw bad("error.kpi.indicator_removed|" + i.getCode());
        }
    }

    private void apply(KpiSet s, KpiDTO.SetUpsert req) {
        s.setName(req.getName().trim());
        s.setDescription(req.getDescription() == null || req.getDescription().isBlank() ? null : req.getDescription().trim());
        s.setPeriodType(req.getPeriodType());
        s.setCalcMonths(req.getCalcMonths().stream().distinct().sorted().map(String::valueOf).collect(Collectors.joining(",")));
        s.setActive(req.isActive());
        s.setSelfEntry(req.isSelfEntry());
        s.setViewRoleIds(roleIdsJson(req.getViewRoleIds()));
        s.setWriteRoleIds(roleIdsJson(req.getWriteRoleIds()));
    }

    private void saveVersion(KpiSet s, KpiDTO.Spec spec) {
        spec.setCapPercent(spec.getCapPercent() == null ? KpiCalc.DEFAULT_CAP : spec.getCapPercent());
        versions.save(KpiSetVersion.builder().setId(s.getId()).version(s.getVersion()).specJson(json(spec))
            .createdAt(java.time.LocalDateTime.now()).build());
    }

    private void validate(Long companyId, KpiSet existing, String code, KpiDTO.SetUpsert req) {
        if (!PERIODS.contains(req.getPeriodType())) throw bad("error.kpi.period_invalid");
        Set<Integer> months = new TreeSet<>(req.getCalcMonths());
        if (months.stream().anyMatch(m -> m == null || m < 1 || m > 12)) throw bad("error.kpi.period_invalid");
        switch (req.getPeriodType()) {
            case KpiSet.MONTHLY -> { if (months.size() != 12) throw bad("error.kpi.period_invalid"); }
            case KpiSet.QUARTERLY -> { if (!Set.of(3, 6, 9, 12).containsAll(months)) throw bad("error.kpi.period_invalid"); }
            default -> { if (!months.equals(Set.of(12))) throw bad("error.kpi.period_invalid"); }
        }
        Set<Long> companyRoles = roles.findByCompanyId(companyId).stream().map(Role::getId).collect(Collectors.toSet());
        for (List<Long> ids : Arrays.asList(req.getViewRoleIds(), req.getWriteRoleIds())) {
            if (ids != null && !companyRoles.containsAll(ids)) throw bad("error.kpi.role_invalid");
        }
        KpiDTO.Spec spec = req.getSpec();
        if (spec.getFields() == null || spec.getFields().isEmpty() || spec.getFields().size() > 40) throw bad("error.kpi.field_invalid|?");
        if (spec.getIndicators() == null) spec.setIndicators(new ArrayList<>());
        if (spec.getScale() == null) spec.setScale(new ArrayList<>());
        Map<String, KpiDTO.FieldDef> byCode = new LinkedHashMap<>();
        for (KpiDTO.FieldDef f : spec.getFields()) {
            String c = f.getCode() == null ? "" : f.getCode().trim().toUpperCase();
            String label = f.getLabel() == null ? "" : f.getLabel().trim();
            if (!CODE.matcher(c).matches() || label.isEmpty() || label.length() > 100 || f.getType() == null
                || !KpiDTO.FIELD_TYPES.contains(f.getType())) throw bad("error.kpi.field_invalid|" + (label.isEmpty() ? c : label));
            if (byCode.put(c, f) != null) throw bad("error.kpi.field_duplicate|" + c);
            f.setCode(c);
            f.setLabel(label);
            if (f.getAgg() == null || f.getAgg().isBlank()) f.setAgg("SUM");
            if (!KpiDTO.AGGS.contains(f.getAgg())) throw bad("error.kpi.field_invalid|" + label);
            if ("SELECT".equals(f.getType())) {
                if (f.getOptions() == null || f.getOptions().isEmpty() || f.getOptions().size() > 50) throw bad("error.kpi.field_invalid|" + label);
                Set<String> seen = new HashSet<>();
                for (KpiDTO.Option o : f.getOptions()) {
                    if (o.getLabel() == null || o.getLabel().isBlank() || !seen.add(o.getLabel().trim())) throw bad("error.kpi.field_invalid|" + label);
                    o.setLabel(o.getLabel().trim());
                    if (o.getValue() == null) o.setValue(BigDecimal.ZERO);
                }
            } else {
                f.setOptions(null);
            }
        }
        Set<String> indCodes = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (KpiDTO.IndicatorDef i : spec.getIndicators()) {
            String c = i.getCode() == null ? "" : i.getCode().trim().toUpperCase();
            KpiDTO.FieldDef f = byCode.get(i.getField() == null ? "" : i.getField().trim().toUpperCase());
            if (!CODE.matcher(c).matches() || i.getLabel() == null || i.getLabel().isBlank() || f == null
                || !(KpiDTO.NUMERIC_TYPES.contains(f.getType()) || "BOOL".equals(f.getType()) || "SELECT".equals(f.getType()))
                || i.getWeight() == null || i.getWeight().signum() <= 0) throw bad("error.kpi.indicator_invalid|" + c);
            if (!indCodes.add(c)) throw bad("error.kpi.indicator_duplicate|" + c);
            i.setCode(c);
            i.setLabel(i.getLabel().trim());
            i.setField(f.getCode());
            if (i.getAgg() == null || !KpiDTO.AGGS.contains(i.getAgg())) i.setAgg(f.getAgg());
            if (!"LOWER".equals(i.getDirection())) i.setDirection("HIGHER");
            total = total.add(i.getWeight());
        }
        if (!spec.getIndicators().isEmpty() && total.compareTo(KpiCalc.HUNDRED) != 0) throw bad("error.kpi.weight_total");
        if (spec.getCapPercent() != null && (spec.getCapPercent().compareTo(KpiCalc.HUNDRED) < 0
            || spec.getCapPercent().compareTo(BigDecimal.valueOf(1000)) > 0)) throw bad("error.kpi.cap_invalid");
        Set<BigDecimal> froms = new HashSet<>();
        for (KpiDTO.ScaleStep st : spec.getScale()) {
            if (st.getFrom() == null || st.getFactor() == null || st.getFrom().signum() < 0 || st.getFactor().signum() < 0
                || !froms.add(st.getFrom().stripTrailingZeros())) throw bad("error.kpi.scale_invalid");
        }
        checkVariableNames(companyId, existing, code, spec);
    }

    /** Tên biến sinh ra không được trùng nhau, biến KPI của bộ khác, biến hệ thống, biến Global, mã khung giờ. */
    private void checkVariableNames(Long companyId, KpiSet existing, String code, KpiDTO.Spec spec) {
        List<String> mine = new ArrayList<>();
        String p = "KPI_" + code + "_";
        for (KpiDTO.FieldDef f : spec.getFields()) {
            if (KpiDTO.NUMERIC_TYPES.contains(f.getType()) || "BOOL".equals(f.getType()) || "SELECT".equals(f.getType())) mine.add(p + f.getCode());
        }
        for (KpiDTO.IndicatorDef i : spec.getIndicators()) {
            mine.add(p + "THUCTE_" + i.getCode());
            mine.add(p + "MUCTIEU_" + i.getCode());
            mine.add(p + "HOANTHANH_" + i.getCode());
        }
        mine.add(p + "DIEM");
        mine.add(p + "HESO");
        Set<String> seen = new HashSet<>();
        for (String n : mine) if (!seen.add(n)) throw bad("error.kpi.variable_conflict|" + n);
        Set<String> taken = new HashSet<>();
        for (KpiSet o : sets.findByCompanyIdOrderByNameAsc(companyId)) {
            if (existing != null && o.getId().equals(existing.getId())) continue;
            taken.addAll(KpiCalc.variableNames(o.getCode(), latestSpec(o)));
        }
        formulaVariables.findByCompanyIdOrderByName(companyId).forEach(v -> taken.add(v.getName()));
        taken.addAll(gradeBandService.variableNames(companyId));
        for (String n : mine) {
            if (taken.contains(n) || FormulaEngine.isSystemName(n) || n.startsWith("ALLOWANCE_")) throw bad("error.kpi.variable_conflict|" + n);
        }
    }

    /** Tên biến KPI của công ty (mọi bộ chưa xoá, kể cả ngừng dùng) — công thức lương dùng. */
    @Transactional(readOnly = true)
    public Set<String> variableNames(Long companyId) {
        Set<String> names = new LinkedHashSet<>();
        for (KpiSet s : sets.findByCompanyIdOrderByNameAsc(companyId)) names.addAll(KpiCalc.variableNames(s.getCode(), latestSpec(s)));
        return names;
    }

    /** Tên biến KPI → ghi chú ngắn (tab Biến số). */
    @Transactional(readOnly = true)
    public Map<String, String[]> variableInfo(Long companyId, java.util.function.BiFunction<String, Object[], String> text) {
        Map<String, String[]> out = new LinkedHashMap<>();
        if (!companies.findById(companyId).map(com.bosskin.core.HrmCompany::kpiActive).orElse(false)) return out;
        for (KpiSet s : sets.findByCompanyIdOrderByNameAsc(companyId)) {
            KpiDTO.Spec spec = latestSpec(s);
            String p = "KPI_" + s.getCode() + "_";
            for (KpiDTO.FieldDef f : spec.getFields()) {
                if (KpiDTO.NUMERIC_TYPES.contains(f.getType()) || "BOOL".equals(f.getType()) || "SELECT".equals(f.getType())) {
                    out.put(p + f.getCode(), new String[]{text.apply("var.desc.kpi.field", new Object[]{s.getName(), f.getLabel(), f.getAgg()})});
                }
            }
            for (KpiDTO.IndicatorDef i : spec.getIndicators()) {
                out.put(p + "THUCTE_" + i.getCode(), new String[]{text.apply("var.desc.kpi.actual", new Object[]{s.getName(), i.getLabel()})});
                out.put(p + "MUCTIEU_" + i.getCode(), new String[]{text.apply("var.desc.kpi.target", new Object[]{s.getName(), i.getLabel()})});
                out.put(p + "HOANTHANH_" + i.getCode(), new String[]{text.apply("var.desc.kpi.completion", new Object[]{s.getName(), i.getLabel()})});
            }
            out.put(p + "DIEM", new String[]{text.apply("var.desc.kpi.score", new Object[]{s.getName()})});
            out.put(p + "HESO", new String[]{text.apply("var.desc.kpi.factor", new Object[]{s.getName()})});
        }
        return out;
    }

    // ── Phân công ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<KpiDTO.AssignmentResponse> listAssignments(User user, Long setId) {
        Long companyId = requireEnabled(user);
        KpiSet s = getOrThrow(setId, companyId);
        if (!canSeeSet(user, s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        Map<Long, Employee> emps = employees.findByCompanyId(companyId).stream().collect(Collectors.toMap(Employee::getId, e -> e));
        return assignments.findBySetIdOrderByEmployeeIdAscFromDateAsc(setId).stream()
            .filter(a -> emps.containsKey(a.getEmployeeId()) && (canManage(user) || canViewEmployee(user, s, emps.get(a.getEmployeeId()))))
            .map(a -> toAssignment(a, emps.get(a.getEmployeeId()))).toList();
    }

    @Transactional
    public KpiDTO.AssignmentResponse assign(User user, Long setId, KpiDTO.AssignmentUpsert req) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        KpiSet s = sets.findForUpdate(setId, companyId).orElseThrow(() -> notFound("error.kpi.set_not_found"));
        Employee e = employees.findByIdAndCompanyId(req.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"));
        if (!inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        if (req.getToDate() != null && req.getToDate().isBefore(req.getFromDate())) throw bad("error.kpi.assignment_range_invalid");
        LocalDate to = req.getToDate() == null ? LocalDate.of(9999, 12, 31) : req.getToDate();
        for (KpiAssignment a : assignments.findBySetIdAndEmployeeId(setId, e.getId())) {
            LocalDate aTo = a.getToDate() == null ? LocalDate.of(9999, 12, 31) : a.getToDate();
            if (!a.getFromDate().isAfter(to) && !aTo.isBefore(req.getFromDate())) throw bad("error.kpi.assignment_overlap");
        }
        KpiAssignment a = assignments.save(KpiAssignment.builder().companyId(companyId).setId(s.getId()).employeeId(e.getId())
            .fromDate(req.getFromDate()).toDate(req.getToDate()).build());
        audit.log("KPI_ASSIGN").entity("KPI_SET", s.getId()).summary(s.getName() + " → " + e.getEmployeeCode()).save();
        return toAssignment(a, e);
    }

    /** Gán nhiều người một lượt; mỗi người kiểm riêng, lỗi (trùng ngày, ngoài phạm vi…) thì bỏ qua và báo lại, không huỷ cả lượt. */
    @Transactional
    public KpiDTO.AssignmentBulkResult assignBulk(User user, Long setId, KpiDTO.AssignmentBulk req) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        KpiSet s = sets.findForUpdate(setId, companyId).orElseThrow(() -> notFound("error.kpi.set_not_found"));
        if (req.getToDate() != null && req.getToDate().isBefore(req.getFromDate())) throw bad("error.kpi.assignment_range_invalid");
        LocalDate to = req.getToDate() == null ? LocalDate.of(9999, 12, 31) : req.getToDate();
        int created = 0;
        List<KpiDTO.Skipped> skipped = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(req.getEmployeeIds())) {
            Employee e = employees.findByIdAndCompanyId(id, companyId).orElse(null);
            if (e == null) { skipped.add(KpiDTO.Skipped.builder().employeeId(id).error("error.employee.not_found").build()); continue; }
            String err = null;
            if (!inScope(user, e)) err = "error.permission.denied";
            else {
                for (KpiAssignment a : assignments.findBySetIdAndEmployeeId(setId, e.getId())) {
                    LocalDate aTo = a.getToDate() == null ? LocalDate.of(9999, 12, 31) : a.getToDate();
                    if (!a.getFromDate().isAfter(to) && !aTo.isBefore(req.getFromDate())) { err = "error.kpi.assignment_overlap"; break; }
                }
            }
            if (err != null) {
                skipped.add(KpiDTO.Skipped.builder().employeeId(e.getId()).employeeCode(e.getEmployeeCode()).employeeName(e.getFullName()).error(err).build());
                continue;
            }
            assignments.save(KpiAssignment.builder().companyId(companyId).setId(s.getId()).employeeId(e.getId())
                .fromDate(req.getFromDate()).toDate(req.getToDate()).build());
            created++;
        }
        audit.log("KPI_ASSIGN").entity("KPI_SET", s.getId()).summary(s.getName() + " → " + created + " / " + req.getEmployeeIds().size()).save();
        return KpiDTO.AssignmentBulkResult.builder().created(created).skipped(skipped).build();
    }

    @Transactional
    public void unassign(User user, Long assignmentId) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        KpiAssignment a = assignments.findByIdAndCompanyId(assignmentId, companyId).orElseThrow(() -> notFound("error.kpi.assignment_not_found"));
        Employee e = employees.findByIdAndCompanyId(a.getEmployeeId(), companyId).orElse(null);
        if (e != null && !inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        assignments.delete(a);
        audit.log("KPI_UNASSIGN").entity("KPI_SET", a.getSetId()).summary(String.valueOf(a.getEmployeeId())).save();
    }

    // ── Mục tiêu ─────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<KpiDTO.TargetResponse> listTargets(User user, Long setId, int year, int month) {
        Long companyId = requireEnabled(user);
        KpiSet s = getOrThrow(setId, companyId);
        if (!canSeeSet(user, s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        Map<Long, Employee> emps = employees.findByCompanyId(companyId).stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<Long, Map<String, BigDecimal>> byEmp = new LinkedHashMap<>();
        for (KpiTarget t : targets.findBySetIdAndPeriodYearAndPeriodMonth(setId, year, month)) {
            Employee e = emps.get(t.getEmployeeId());
            if (e == null || !(canManage(user) || canViewEmployee(user, s, e))) continue;
            byEmp.computeIfAbsent(t.getEmployeeId(), k -> new LinkedHashMap<>()).put(t.getIndicatorCode(), t.getTarget());
        }
        return byEmp.entrySet().stream().map(en -> KpiDTO.TargetResponse.builder().employeeId(en.getKey()).year(year).month(month)
            .targets(en.getValue()).build()).toList();
    }

    @Transactional
    public KpiDTO.TargetResponse setTargets(User user, Long setId, KpiDTO.TargetUpsert req) {
        Long companyId = requireEnabled(user);
        requireManage(user);
        KpiSet s = sets.findForUpdate(setId, companyId).orElseThrow(() -> notFound("error.kpi.set_not_found"));
        Employee e = employees.findByIdAndCompanyId(req.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"));
        if (!inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        if (req.getMonth() < 1 || req.getMonth() > 12 || req.getYear() < 2000 || req.getYear() > 2100) throw bad("error.kpi.period_invalid");
        if (!parseMonths(s).contains(req.getMonth())) throw bad("error.kpi.month_not_calc");
        Set<String> indicators = latestSpec(s).getIndicators().stream().map(KpiDTO.IndicatorDef::getCode).collect(Collectors.toSet());
        Map<String, KpiTarget> existing = targets.findBySetIdAndEmployeeIdAndPeriodYearAndPeriodMonth(setId, e.getId(), req.getYear(), req.getMonth())
            .stream().collect(Collectors.toMap(KpiTarget::getIndicatorCode, t -> t));
        for (Map.Entry<String, BigDecimal> en : req.getTargets().entrySet()) {
            if (!indicators.contains(en.getKey())) throw bad("error.kpi.indicator_invalid|" + en.getKey());
            KpiTarget t = existing.get(en.getKey());
            if (en.getValue() == null) {
                if (t != null) targets.delete(t);
                continue;
            }
            if (en.getValue().signum() < 0) throw bad("error.kpi.target_invalid");
            if (t == null) {
                t = KpiTarget.builder().companyId(companyId).setId(setId).employeeId(e.getId()).periodYear(req.getYear())
                    .periodMonth(req.getMonth()).indicatorCode(en.getKey()).build();
            }
            t.setTarget(en.getValue());
            targets.save(t);
        }
        audit.log("KPI_TARGET_SET").entity("KPI_SET", s.getId()).summary(s.getName() + " → " + e.getEmployeeCode()
            + " " + req.getMonth() + "/" + req.getYear()).save();
        return KpiDTO.TargetResponse.builder().employeeId(e.getId()).year(req.getYear()).month(req.getMonth())
            .targets(targets.findBySetIdAndEmployeeIdAndPeriodYearAndPeriodMonth(setId, e.getId(), req.getYear(), req.getMonth()).stream()
                .collect(Collectors.toMap(KpiTarget::getIndicatorCode, KpiTarget::getTarget, (a, b) -> a, LinkedHashMap::new))).build();
    }

    // ── Bản ghi ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public KpiDTO.PageResult<KpiDTO.EntryResponse> listEntries(User user, Long setId, LocalDate from, LocalDate to,
                                                               Long employeeId, Long departmentId, String keyword, int page, int size) {
        Long companyId = requireEnabled(user);
        KpiSet s = getOrThrow(setId, companyId);
        if (!canSeeSet(user, s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        Map<Long, Employee> emps = employees.findByCompanyId(companyId).stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Set<Long> deptIds = departmentId == null ? null : deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
        String kw = keyword == null ? "" : fold(keyword.trim());
        List<Long> visible = emps.values().stream().filter(e -> canViewEmployee(user, s, e))
            .filter(e -> deptIds == null || (e.getDepartment() != null && deptIds.contains(e.getDepartment().getId())))
            .filter(e -> kw.isEmpty() || fold(e.getFullName() + " " + e.getEmployeeCode()).contains(kw))
            .map(Employee::getId).toList();
        if (visible.isEmpty()) return KpiDTO.PageResult.<KpiDTO.EntryResponse>builder().content(List.of()).total(0).build();
        var p = entries.search(companyId, setId, from == null ? LocalDate.of(2000, 1, 1) : from, to == null ? LocalDate.of(2100, 1, 1) : to,
            employeeId, false, visible, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        return KpiDTO.PageResult.<KpiDTO.EntryResponse>builder()
            .content(p.getContent().stream().map(en -> toEntry(user, s, en, emps.get(en.getEmployeeId()))).toList()).total(p.getTotalElements()).build();
    }

    private static String fold(String s) {
        return java.text.Normalizer.normalize(s == null ? "" : s, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D').toLowerCase(java.util.Locale.ROOT);
    }

    @Transactional
    public KpiDTO.EntryResponse createEntry(User user, Long setId, KpiDTO.EntryUpsert req) {
        Long companyId = requireEnabled(user);
        KpiSet s = getOrThrow(setId, companyId);
        if (!s.isActive()) throw bad("error.kpi.set_inactive");
        Employee e = employees.findByIdAndCompanyId(req.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"));
        if (!canWriteSet(user, s) || !canWriteEmployee(user, s, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        employees.lockById(e.getId());
        requireAssigned(setId, e.getId(), req.getEntryDate());
        if (req.getEntryDate().isAfter(CompanyZone.today())) throw bad("error.kpi.date_future");
        KpiDTO.Spec spec = latestSpec(s);
        Map<String, Object> values = cleanValues(spec, req.getValues(), user, s.getId(), null);
        KpiEntry en = entries.save(KpiEntry.builder().companyId(companyId).setId(s.getId()).setVersion(s.getVersion())
            .employeeId(e.getId()).entryDate(req.getEntryDate()).valuesJson(json(values)).createdBy(user.getId()).build());
        attachFiles(en, spec, values);
        audit.log("KPI_ENTRY_CREATE").entity("KPI_ENTRY", en.getId()).summary(s.getName() + " → " + e.getEmployeeCode()
            + " " + en.getEntryDate()).save();
        return toEntry(user, s, en, e);
    }

    @Transactional
    public KpiDTO.EntryResponse updateEntry(User user, Long id, KpiDTO.EntryUpsert req) {
        Long companyId = requireEnabled(user);
        KpiEntry en = entries.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound("error.kpi.entry_not_found"));
        KpiSet s = getOrThrow(en.getSetId(), companyId);
        Employee e = employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"));
        requireEditable(user, s, e, en);
        if (!req.getEmployeeId().equals(en.getEmployeeId())) throw bad("error.kpi.entry_employee_immutable");
        requireAssigned(s.getId(), e.getId(), req.getEntryDate());
        if (req.getEntryDate().isAfter(CompanyZone.today())) throw bad("error.kpi.date_future");
        KpiDTO.Spec spec = latestSpec(s);
        Map<String, Object> values = cleanValues(spec, req.getValues(), user, s.getId(), en.getId());
        en.setEntryDate(req.getEntryDate());
        en.setValuesJson(json(values));
        en.setSetVersion(s.getVersion());
        en = entries.save(en);
        Set<Long> keep = fileIds(spec, values);
        for (KpiFile f : files.findByEntryId(en.getId())) if (!keep.contains(f.getId())) files.delete(f);
        attachFiles(en, spec, values);
        audit.log("KPI_ENTRY_UPDATE").entity("KPI_ENTRY", en.getId()).summary(s.getName() + " → " + e.getEmployeeCode()).save();
        return toEntry(user, s, en, e);
    }

    @Transactional
    public void deleteEntry(User user, Long id) {
        Long companyId = requireEnabled(user);
        KpiEntry en = entries.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound("error.kpi.entry_not_found"));
        KpiSet s = getOrThrow(en.getSetId(), companyId);
        Employee e = employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"));
        requireEditable(user, s, e, en);
        entries.delete(en);
        audit.log("KPI_ENTRY_DELETE").entity("KPI_ENTRY", id).summary(s.getName() + " → " + e.getEmployeeCode() + " " + en.getEntryDate()).save();
    }

    /** Sửa / xoá: người quản lý KPI hoặc chính người đã ghi (và vẫn còn quyền ghi cho nhân viên đó). */
    private void requireEditable(User user, KpiSet s, Employee e, KpiEntry en) {
        if (!canEditEntry(user, s, e, en)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    private boolean canEditEntry(User user, KpiSet s, Employee e, KpiEntry en) {
        boolean author = user.getId() != null && user.getId().equals(en.getCreatedBy()); // system admin đăng nhập thay không có id
        return canManage(user) ? canWriteEmployee(user, s, e) : author && canWriteSet(user, s) && canWriteEmployee(user, s, e);
    }

    private void requireAssigned(Long setId, Long employeeId, LocalDate date) {
        boolean ok = assignments.findBySetIdAndEmployeeId(setId, employeeId).stream()
            .anyMatch(a -> !a.getFromDate().isAfter(date) && (a.getToDate() == null || !a.getToDate().isBefore(date)));
        if (!ok) throw bad("error.kpi.not_assigned");
    }

    /** Kiểm và chuẩn hoá giá trị theo phiên bản bộ KPI hiện hành. */
    Map<String, Object> cleanValues(KpiDTO.Spec spec, Map<String, Object> raw, User user, Long setId, Long entryId) {
        Map<String, KpiDTO.FieldDef> byCode = spec.getFields().stream().collect(Collectors.toMap(KpiDTO.FieldDef::getCode, f -> f));
        for (String k : raw.keySet()) if (!byCode.containsKey(k)) throw bad("error.kpi.field_unknown|" + k);
        Map<String, Object> out = new LinkedHashMap<>();
        for (KpiDTO.FieldDef f : spec.getFields()) {
            Object v = raw.get(f.getCode());
            boolean empty = v == null || (v instanceof String str && str.isBlank());
            if (empty) {
                if (f.isRequired()) throw bad("error.kpi.value_required|" + f.getLabel());
                continue;
            }
            switch (f.getType()) {
                case "NUMBER", "MONEY", "PERCENT" -> {
                    BigDecimal n;
                    try {
                        n = new BigDecimal(v.toString().trim());
                    } catch (NumberFormatException ex) {
                        throw bad("error.kpi.value_invalid|" + f.getLabel());
                    }
                    if (n.abs().compareTo(new BigDecimal("1000000000000000")) > 0) throw bad("error.kpi.value_invalid|" + f.getLabel());
                    out.put(f.getCode(), n.stripTrailingZeros().toPlainString());
                }
                case "BOOL" -> {
                    String t = v.toString().trim().toLowerCase();
                    if (!t.equals("true") && !t.equals("false")) throw bad("error.kpi.value_invalid|" + f.getLabel());
                    out.put(f.getCode(), Boolean.parseBoolean(t));
                }
                case "FILE" -> out.put(f.getCode(), cleanFileIds(f, v, user, setId, entryId));
                case "DATE" -> {
                    try {
                        out.put(f.getCode(), LocalDate.parse(v.toString().trim()).toString());
                    } catch (Exception ex) {
                        throw bad("error.kpi.value_invalid|" + f.getLabel());
                    }
                }
                case "SELECT" -> {
                    String t = v.toString();
                    if (f.getOptions().stream().noneMatch(o -> o.getLabel().equals(t))) throw bad("error.kpi.value_invalid|" + f.getLabel());
                    out.put(f.getCode(), t);
                }
                default -> {
                    String t = v.toString();
                    if (t.length() > MAX_TEXT) throw bad("error.kpi.value_invalid|" + f.getLabel());
                    out.put(f.getCode(), t);
                }
            }
        }
        return out;
    }

    /** Tệp đã tải lên: cùng công ty + cùng bộ, chưa gắn (và do chính người này tải) hoặc đã gắn đúng bản ghi này; tối đa 10 tệp mỗi trường. */
    private List<Long> cleanFileIds(KpiDTO.FieldDef f, Object v, User user, Long setId, Long entryId) {
        if (!(v instanceof List<?> l)) throw bad("error.kpi.value_invalid|" + f.getLabel());
        if (l.size() > 10) throw bad("error.kpi.value_invalid|" + f.getLabel());
        List<Long> ids = new ArrayList<>();
        for (Object o : l) {
            if (!(o instanceof Number n)) throw bad("error.kpi.value_invalid|" + f.getLabel());
            ids.add(n.longValue());
        }
        List<KpiFile> found = files.findByIdInAndCompanyId(ids, user.getCompanyId());
        if (found.size() != new HashSet<>(ids).size()) throw bad("error.kpi.value_invalid|" + f.getLabel());
        for (KpiFile x : found) {
            boolean mine = x.getEntryId() == null ? x.getUploadedBy().equals(user.getId()) : x.getEntryId().equals(entryId);
            if (!x.getSetId().equals(setId) || !mine) throw bad("error.kpi.value_invalid|" + f.getLabel());
        }
        return ids.stream().distinct().toList();
    }

    private static Set<Long> fileIds(KpiDTO.Spec spec, Map<String, Object> values) {
        Set<Long> ids = new HashSet<>();
        for (KpiDTO.FieldDef f : spec.getFields()) {
            if ("FILE".equals(f.getType()) && values.get(f.getCode()) instanceof List<?> l) l.forEach(o -> ids.add(((Number) o).longValue()));
        }
        return ids;
    }

    private void attachFiles(KpiEntry en, KpiDTO.Spec spec, Map<String, Object> values) {
        for (KpiDTO.FieldDef f : spec.getFields()) {
            if (!"FILE".equals(f.getType()) || !(values.get(f.getCode()) instanceof List<?> l) || l.isEmpty()) continue;
            List<Long> ids = l.stream().map(o -> ((Number) o).longValue()).toList();
            for (KpiFile x : files.findByIdInAndCompanyId(ids, en.getCompanyId())) {
                x.setEntryId(en.getId());
                x.setFieldCode(f.getCode());
                files.save(x);
            }
        }
    }

    /** Tải tệp lên trước khi gắn vào bản ghi (cần quyền ghi bộ KPI này). */
    @Transactional
    public KpiDTO.FileView upload(User user, Long setId, MultipartFile file) {
        Long companyId = requireEnabled(user);
        KpiSet s = getOrThrow(setId, companyId);
        if (!canWriteSet(user, s)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        if (file == null || file.isEmpty()) throw bad("error.s3.file_empty");
        if (file.getSize() > DocumentService.MAX_FILE_SIZE) throw bad("error.s3.file_too_large");
        String contentType = file.getContentType();
        if (contentType == null || !DocumentService.ALLOWED_TYPES.contains(contentType)) throw bad("error.s3.invalid_type");
        String fileName = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()
            ? "file" : file.getOriginalFilename().replaceAll("[\\\\/\\r\\n]", "_");
        if (fileName.length() > 255) fileName = fileName.substring(fileName.length() - 255);
        String key;
        try {
            key = storage.store(companyId, file.getBytes(), fileName, contentType, HrmStorageCategoryResolver.KPI, user.getId());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.s3.upload_failed");
        }
        KpiFile f = files.save(KpiFile.builder().companyId(companyId).setId(setId).uploadedBy(user.getId()).fileKey(key)
            .fileName(fileName).contentType(contentType).fileSize(file.getSize()).createdAt(java.time.LocalDateTime.now()).build());
        return toFileView(f);
    }

    /** Link ký tạm: người tải lên, hoặc người xem được bản ghi chứa tệp. */
    @Transactional
    public StorageLinkDTO fileLink(User user, Long fileId) {
        Long companyId = requireEnabled(user);
        KpiFile f = files.findByIdAndCompanyId(fileId, companyId).orElseThrow(() -> notFound("error.kpi.file_not_found"));
        boolean ok = f.getUploadedBy().equals(user.getId());
        if (!ok && f.getEntryId() != null) {
            KpiEntry en = entries.findByIdAndCompanyId(f.getEntryId(), companyId).orElse(null);
            KpiSet s = en == null ? null : sets.findByIdAndCompanyId(en.getSetId(), companyId).orElse(null);
            Employee e = en == null ? null : employees.findByIdAndCompanyId(en.getEmployeeId(), companyId).orElse(null);
            ok = s != null && e != null && canViewEmployee(user, s, e);
        }
        if (!ok) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        audit.log("KPI_FILE_VIEW").entity("KPI_ENTRY", f.getEntryId()).summary(f.getFileName()).save();
        return storage.link(f.getFileKey(), f.getFileName(), f.getContentType());
    }

    private KpiDTO.FileView toFileView(KpiFile f) {
        return KpiDTO.FileView.builder().id(f.getId()).fieldCode(f.getFieldCode()).fileName(f.getFileName())
            .contentType(f.getContentType()).size(f.getFileSize()).build();
    }

    // ── Dùng chung cho tính lương / xem kết quả ─────────────────────────────

    public KpiSet getOrThrow(Long id, Long companyId) {
        return sets.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound("error.kpi.set_not_found"));
    }

    public KpiDTO.Spec latestSpec(KpiSet s) {
        KpiSetVersion v = versions.findBySetIdAndVersion(s.getId(), s.getVersion())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.kpi.set_not_found"));
        return spec(v.getSpecJson());
    }

    KpiDTO.Spec spec(String json) {
        try {
            return mapper.readValue(json, KpiDTO.Spec.class);
        } catch (JacksonException e) {
            throw new IllegalStateException("Bộ KPI hỏng JSON", e);
        }
    }

    public Set<Integer> parseMonths(KpiSet s) {
        Set<Integer> r = new TreeSet<>();
        for (String x : s.getCalcMonths().split(",")) r.add(Integer.parseInt(x.trim()));
        return r;
    }

    Map<String, Object> readValues(String json) {
        try {
            return mapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (JacksonException e) {
            return new LinkedHashMap<>();
        }
    }

    List<Long> roleIds(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (JacksonException e) {
            return List.of();
        }
    }

    private String roleIdsJson(List<Long> ids) {
        return ids == null || ids.isEmpty() ? null : json(ids.stream().distinct().toList());
    }

    String json(Object o) {
        try {
            return mapper.writeValueAsString(o);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }

    private KpiDTO.SetResponse toResponse(User user, KpiSet s) {
        Set<Long> live = roles.findByCompanyId(s.getCompanyId()).stream().map(Role::getId).collect(Collectors.toSet());
        return KpiDTO.SetResponse.builder().id(s.getId()).code(s.getCode()).name(s.getName()).description(s.getDescription())
            .periodType(s.getPeriodType()).calcMonths(new ArrayList<>(parseMonths(s))).active(s.isActive()).selfEntry(s.isSelfEntry())
            .version(s.getVersion()).viewRoleIds(roleIds(s.getViewRoleIds()).stream().filter(live::contains).toList())
            .writeRoleIds(roleIds(s.getWriteRoleIds()).stream().filter(live::contains).toList()).spec(latestSpec(s))
            .canWrite(canWriteSet(user, s)).createdAt(s.getCreatedAt()).build();
    }

    private KpiDTO.AssignmentResponse toAssignment(KpiAssignment a, Employee e) {
        return KpiDTO.AssignmentResponse.builder().id(a.getId()).setId(a.getSetId()).employeeId(a.getEmployeeId())
            .employeeCode(e.getEmployeeCode()).employeeName(e.getFullName()).fromDate(a.getFromDate()).toDate(a.getToDate()).build();
    }

    private KpiDTO.EntryResponse toEntry(User user, KpiSet s, KpiEntry en, Employee e) {
        return KpiDTO.EntryResponse.builder().id(en.getId()).setId(en.getSetId()).setVersion(en.getSetVersion()).employeeId(en.getEmployeeId())
            .employeeCode(e == null ? null : e.getEmployeeCode()).employeeName(e == null ? null : e.getFullName())
            .entryDate(en.getEntryDate()).values(readValues(en.getValuesJson()))
            .files(files.findByEntryId(en.getId()).stream().map(this::toFileView).toList())
            .canEdit(e != null && s.isActive() && canEditEntry(user, s, e, en))
            .createdBy(en.getCreatedBy()).createdAt(en.getCreatedAt()).build();
    }

    private static ResponseStatusException bad(String key) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, key);
    }

    private static ResponseStatusException notFound(String key) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, key);
    }
}
