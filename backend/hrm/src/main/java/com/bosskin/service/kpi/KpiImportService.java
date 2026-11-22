package com.bosskin.service.kpi;

import static com.bosskin.service.kpi.KpiService.*;

import com.bosskin.dto.StorageLinkDTO;
import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.core.KpiCalc;
import com.bosskin.dto.DocumentDTO;
import com.bosskin.dto.KpiDTO;
import com.bosskin.entity.*;
import com.bosskin.repository.*;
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

/** Nhập bộ KPI, gán KPI, chỉ tiêu và kết quả từ Excel chung. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KpiImportService {

    private final KpiSetRepository sets;
    private final KpiAssignmentRepository assignments;
    private final KpiTargetRepository targets;
    private final KpiEntryRepository entries;
    private final EmployeeRepository employees;
    private final ObjectMapper mapper;
    private final KpiService kpi;

    /** Một dòng bộ KPI; vai trò xem / ghi KHÔNG đổi qua Excel (bộ mới: chỉ KPI_MANAGE; bộ có sẵn: giữ nguyên). */
    public RowOutcome importSet(User user, String rawCode, String name, String description, String periodType, String calcMonths,
                                Boolean active, Boolean selfEntry, String specJson, boolean delete, boolean dryRun) {
        try {
            Long companyId = kpi.requireEnabled(user);
            requireManage(user);
            String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
            KpiSet cur = sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(code)).findFirst().orElse(null);
            if (delete) {
                if (cur == null) return new RowOutcome(null, null, true);
                if (entries.existsBySetId(cur.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.kpi.set_in_use");
                if (!dryRun) kpi.deleteSet(user, cur.getId());
                return RowOutcome.created();
            }
            if (!CODE.matcher(code).matches()) throw bad("error.kpi.code_invalid");
            KpiDTO.SetUpsert req = new KpiDTO.SetUpsert();
            req.setCode(code);
            req.setName(name == null || name.isBlank() ? (cur == null ? null : cur.getName()) : name.trim());
            req.setDescription(description == null || description.isBlank() ? (cur == null ? null : cur.getDescription()) : description.trim());
            req.setPeriodType(periodType == null || periodType.isBlank() ? (cur == null ? null : cur.getPeriodType()) : periodType.trim().toUpperCase());
            req.setCalcMonths(calcMonths == null || calcMonths.isBlank() ? (cur == null ? null : new ArrayList<>(kpi.parseMonths(cur)))
                : java.util.Arrays.stream(calcMonths.split("[,;\\s]+")).filter(x -> !x.isBlank()).map(x -> Integer.parseInt(x.trim())).toList());
            req.setActive(active != null ? active : cur == null || cur.isActive());
            req.setSelfEntry(selfEntry != null ? selfEntry : cur != null && cur.isSelfEntry());
            if (cur != null) {
                req.setViewRoleIds(readRoleIds(cur.getViewRoleIds()));
                req.setWriteRoleIds(readRoleIds(cur.getWriteRoleIds()));
            }
            req.setSpec(specJson == null || specJson.isBlank() ? (cur == null ? null : kpi.latestSpec(cur)) : mapper.readValue(specJson, KpiDTO.Spec.class));
            if (req.getName() == null || req.getName().isBlank() || req.getPeriodType() == null || req.getCalcMonths() == null
                || req.getCalcMonths().isEmpty() || req.getSpec() == null) throw bad("error.kpi.set_incomplete");
            if (cur == null) {
                kpi.validate(companyId, null, code, req);
                if (!dryRun) kpi.createSet(user, req);
                return RowOutcome.created();
            }
            kpi.validate(companyId, cur, code, req);
            if (entries.existsBySetId(cur.getId())) kpi.requireCodesKept(cur, req.getSpec());
            boolean same = cur.getName().equals(req.getName()) && java.util.Objects.equals(cur.getDescription(), req.getDescription())
                && cur.getPeriodType().equals(req.getPeriodType()) && new java.util.TreeSet<>(kpi.parseMonths(cur)).equals(new java.util.TreeSet<>(req.getCalcMonths()))
                && cur.isActive() == req.isActive() && cur.isSelfEntry() == req.isSelfEntry()
                && canon(mapper.valueToTree(kpi.latestSpec(cur))).equals(canon(mapper.valueToTree(req.getSpec())));
            if (same) return RowOutcome.same();
            if (!dryRun) kpi.updateSet(user, cur.getId(), req);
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
            Long companyId = kpi.requireEnabled(user);
            requireManage(user);
            KpiSet set = sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(setCode.trim())).findFirst()
                .orElseThrow(() -> bad("error.kpi.set_missing|" + setCode.trim()));
            Employee e = employees.findByCompanyId(companyId).stream().filter(x -> x.getEmployeeCode() != null && x.getEmployeeCode().equalsIgnoreCase(empCode.trim()))
                .findFirst().orElseThrow(() -> bad("error.employee.not_found|" + empCode.trim()));
            if (!kpi.inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
            KpiAssignment cur = assignments.findBySetIdAndEmployeeId(set.getId(), e.getId()).stream().filter(a -> a.getFromDate().equals(from)).findFirst().orElse(null);
            if (delete) {
                if (cur == null) return new RowOutcome(null, null, true);
                if (!dryRun) kpi.unassign(user, cur.getId());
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
                kpi.assign(user, set.getId(), u);
            }
            return RowOutcome.created();
        } catch (ResponseStatusException ex) {
            return RowOutcome.error(ex.getReason());
        }
    }

    /** Một mục tiêu (người × tháng tính × chỉ tiêu); {@code target} null = xoá mục tiêu đó. */
    public RowOutcome importTarget(User user, String setCode, String empCode, int year, int month, String indicator, BigDecimal target, boolean dryRun) {
        try {
            Long companyId = kpi.requireEnabled(user);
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
                if (!kpi.inScope(user, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
                if (month < 1 || month > 12 || year < 2000 || year > 2100) throw bad("error.kpi.period_invalid");
                if (!kpi.parseMonths(set).contains(month)) throw bad("error.kpi.month_not_calc");
                if (kpi.latestSpec(set).getIndicators().stream().noneMatch(i -> i.getCode().equals(ind))) throw bad("error.kpi.indicator_invalid|" + ind);
                if (target != null && target.signum() < 0) throw bad("error.kpi.target_invalid");
            } else {
                Map<String, BigDecimal> m = new LinkedHashMap<>();
                m.put(ind, target);
                kpi.setTargets(user, set.getId(), new KpiDTO.TargetUpsert(e.getId(), year, month, m));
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
            Long companyId = kpi.requireEnabled(user);
            KpiEntry cur = id == null ? null : entries.findByIdAndCompanyId(id, companyId).orElseThrow(() -> notFound("error.kpi.entry_not_found"));
            KpiSet set = cur != null ? kpi.getOrThrow(cur.getSetId(), companyId)
                : sets.findByCompanyIdOrderByNameAsc(companyId).stream().filter(x -> x.getCode().equalsIgnoreCase(setCode.trim())).findFirst()
                    .orElseThrow(() -> bad("error.kpi.set_missing|" + setCode.trim()));
            if (cur != null && setCode != null && !setCode.isBlank() && !set.getCode().equalsIgnoreCase(setCode.trim())) throw bad("error.kpi.entry_set_immutable");
            Employee e = cur != null ? employees.findByIdAndCompanyId(cur.getEmployeeId(), companyId).orElseThrow(() -> notFound("error.employee.not_found"))
                : employees.findByCompanyId(companyId).stream().filter(x -> x.getEmployeeCode() != null && x.getEmployeeCode().equalsIgnoreCase(empCode.trim()))
                    .findFirst().orElseThrow(() -> bad("error.employee.not_found|" + empCode.trim()));
            if (cur != null && empCode != null && !empCode.isBlank() && !e.getEmployeeCode().equalsIgnoreCase(empCode.trim())) throw bad("error.kpi.entry_employee_immutable");
            if (delete) {
                if (cur == null) return new RowOutcome(null, null, true);
                kpi.requireEditable(user, set, e, cur);
                if (!dryRun) kpi.deleteEntry(user, cur.getId());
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
                if (!dryRun) { kpi.createEntry(user, set.getId(), req); return RowOutcome.created(); }
                if (!set.isActive()) throw bad("error.kpi.set_inactive");
                if (!kpi.canWriteSet(user, set) || !kpi.canWriteEmployee(user, set, e)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
                kpi.requireAssigned(set.getId(), e.getId(), date);
                if (date.isAfter(CompanyZone.today())) throw bad("error.kpi.date_future");
                kpi.cleanValues(kpi.latestSpec(set), values, user, set.getId(), null);
                return RowOutcome.created();
            }
            if (!dryRun) { kpi.updateEntry(user, cur.getId(), req); }
            else {
                kpi.requireEditable(user, set, e, cur);
                kpi.requireAssigned(set.getId(), e.getId(), date);
                if (date.isAfter(CompanyZone.today())) throw bad("error.kpi.date_future");
                kpi.cleanValues(kpi.latestSpec(set), values, user, set.getId(), cur.getId());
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

    /** Kết quả một dòng: {@code error} (mã lỗi) hoặc {@code diff} (null = tạo mới, "" = không đổi, còn lại = mô tả); skipped = không có gì để xoá. */
    public record RowOutcome(String error, String diff, boolean skipped) {
        static RowOutcome error(String e) { return new RowOutcome(e, null, false); }
        static RowOutcome created() { return new RowOutcome(null, null, false); }
        static RowOutcome same() { return new RowOutcome(null, "", false); }
    }
}
