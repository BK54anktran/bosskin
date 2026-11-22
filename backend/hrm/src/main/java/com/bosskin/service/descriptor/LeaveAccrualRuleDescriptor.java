package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.leave.LeaveDTO;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.leave.LeaveAccrualRule;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.leave.LeaveAccrualRuleRepository;
import com.bosskin.service.leave.LeaveService;
import com.bosskin.service.leave.LeaveAccrualService;
import com.bosskin.util.ExcelColumn;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Excel quy tắc cộng phép tự động (không có mã nên định danh theo tên). Cộng thật vẫn do việc nền / nút "Chạy cộng phép"; ở đây chỉ cấu hình quy tắc. */
@Component
@Order(52)
@RequiredArgsConstructor
public class LeaveAccrualRuleDescriptor extends CatalogDescriptor<LeaveAccrualRuleDescriptor.Row, LeaveAccrualRule> {

    private final LeaveAccrualRuleRepository repo;
    private final LeaveService service;
    private final LeaveAccrualService accrual;
    private final DepartmentRepository deptRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String name;
        private String departmentCode;
        private String grantDays;
        private String grantHours;
        private String frequency;
        private String dayOfMonth;
        private String monthOfYear;
        private String minTenureYears;
        private String validFrom;
        private String validTo;
        private String expireAfterDays;
        private String active;
    }

    @Override public String sheetKey() { return "excel.sheet.leave_accrual.list"; }
    @Override public String type()     { return "leave_accrual_rule"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.accrual.name",           r -> r.getName(),           (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.accrual.departmentCode", r -> r.getDepartmentCode(), (r, v) -> r.setDepartmentCode(v)),
            ExcelColumn.ofI18n("excel.col.accrual.grantDays",      r -> r.getGrantDays(),      (r, v) -> r.setGrantDays(v)),
            ExcelColumn.ofI18n("excel.col.accrual.grantHours",     r -> r.getGrantHours(),     (r, v) -> r.setGrantHours(v)),
            ExcelColumn.ofI18n("excel.col.accrual.frequency",      r -> r.getFrequency(),      (r, v) -> r.setFrequency(v)),
            ExcelColumn.ofI18n("excel.col.accrual.dayOfMonth",     r -> r.getDayOfMonth(),     (r, v) -> r.setDayOfMonth(v)),
            ExcelColumn.ofI18n("excel.col.accrual.monthOfYear",    r -> r.getMonthOfYear(),    (r, v) -> r.setMonthOfYear(v)),
            ExcelColumn.ofI18n("excel.col.accrual.minTenureYears", r -> r.getMinTenureYears(), (r, v) -> r.setMinTenureYears(v)),
            ExcelColumn.ofI18n("excel.col.accrual.validFrom",      r -> r.getValidFrom(),      (r, v) -> r.setValidFrom(v)),
            ExcelColumn.ofI18n("excel.col.accrual.validTo",        r -> r.getValidTo(),        (r, v) -> r.setValidTo(v)),
            ExcelColumn.ofI18n("excel.col.accrual.expireAfterDays", r -> r.getExpireAfterDays(), (r, v) -> r.setExpireAfterDays(v)),
            ExcelColumn.ofI18n("excel.col.accrual.active",         r -> r.getActive(),         (r, v) -> r.setActive(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        return repo.findByCompanyIdAndDeletedFalseOrderByCreatedAtDesc(companyId).stream().map(x -> {
            Row r = new Row();
            r.setName(x.getName());
            r.setDepartmentCode(x.getDepartment() == null ? "" : x.getDepartment().getCode());
            r.setGrantDays(str(x.getGrantDays()));
            r.setGrantHours(str(x.getGrantHours()));
            r.setFrequency(x.getFrequency().name());
            r.setDayOfMonth(str(x.getDayOfMonth()));
            r.setMonthOfYear(str(x.getMonthOfYear()));
            r.setMinTenureYears(str(x.getMinTenureYears()));
            r.setValidFrom(str(x.getValidFrom()));
            r.setValidTo(str(x.getValidTo()));
            r.setExpireAfterDays(str(x.getExpireAfterDays()));
            r.setActive(String.valueOf(x.isActive()));
            return r;
        }).collect(Collectors.toList());
    }

    @Override public String getIdentifier(Row row) { return row.getName() == null ? "" : row.getName().trim(); }
    @Override protected String keyOf(Row row) { return key(row.getName()); }

    @Override
    protected Map<String, LeaveAccrualRule> existing(Long companyId) {
        return repo.findByCompanyIdAndDeletedFalseOrderByCreatedAtDesc(companyId).stream()
            .collect(Collectors.toMap(x -> key(x.getName()), x -> x, (a, b) -> a));
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.LEAVE_ACCRUAL)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        return row.getName() == null || row.getName().isBlank() ? "error.leave_rule.name_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, LeaveAccrualRule e, boolean dryRun) {
        Department dept = null;
        if (d.getDepartmentCode() != null && !d.getDepartmentCode().isBlank()) {
            dept = deptRepo.findByCodeAndCompanyId(d.getDepartmentCode().trim(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.import.department_missing|" + d.getDepartmentCode().trim()));
        }
        LeaveAccrualRule.Frequency freq;
        try {
            freq = LeaveAccrualRule.Frequency.valueOf(d.getFrequency() == null ? "" : d.getFrequency().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_rule.frequency_invalid");
        }
        LeaveDTO.LeaveAccrualRuleUpsert u = new LeaveDTO.LeaveAccrualRuleUpsert();
        u.setName(d.getName().trim());
        u.setDepartmentId(dept == null ? null : dept.getId());
        u.setGrantDays(dec(d.getGrantDays()));
        u.setGrantHours(dec(d.getGrantHours()));
        u.setFrequency(freq);
        u.setDayOfMonth(num(d.getDayOfMonth()));
        u.setMonthOfYear(num(d.getMonthOfYear()));
        u.setMinTenureYears(num(d.getMinTenureYears()));
        u.setValidFrom(date(d.getValidFrom()));
        u.setValidTo(date(d.getValidTo()));
        u.setExpireAfterDays(num(d.getExpireAfterDays()));
        u.setActive(d.getActive() == null || d.getActive().isBlank() ? (e == null || e.isActive()) : bool(d.getActive()));
        String diff = null;
        if (e != null) {
            List<String> parts = new ArrayList<>();
            if (!Objects.equals(e.getDepartment() == null ? null : e.getDepartment().getId(), u.getDepartmentId())) parts.add("department");
            if (!same(e.getGrantDays(), u.getGrantDays())) parts.add("grantDays: " + str(e.getGrantDays()) + " → " + str(u.getGrantDays()));
            if (!same(e.getGrantHours(), u.getGrantHours())) parts.add("grantHours: " + str(e.getGrantHours()) + " → " + str(u.getGrantHours()));
            if (e.getFrequency() != u.getFrequency()) parts.add("frequency: " + e.getFrequency() + " → " + u.getFrequency());
            if (!Objects.equals(e.getDayOfMonth(), u.getDayOfMonth())) parts.add("dayOfMonth");
            if (!Objects.equals(e.getMonthOfYear(), u.getMonthOfYear())) parts.add("monthOfYear");
            if (!Objects.equals(e.getMinTenureYears(), u.getMinTenureYears() == null ? 0 : u.getMinTenureYears())) parts.add("minTenureYears");
            if (!Objects.equals(e.getValidFrom(), u.getValidFrom()) || !Objects.equals(e.getValidTo(), u.getValidTo())) parts.add("validity");
            if (!Objects.equals(e.getExpireAfterDays(), u.getExpireAfterDays())) parts.add("expireAfterDays");
            if (e.isActive() != Boolean.TRUE.equals(u.getActive())) parts.add("active: " + e.isActive() + " → " + u.getActive());
            diff = String.join(" | ", parts);
            if (diff.isEmpty()) return "";
        }
        if (!dryRun) {
            if (e == null) accrual.createAccrualRule(companyId, u); else accrual.updateAccrualRule(companyId, e.getId(), u);
        }
        return diff;
    }

    @Override
    protected void remove(Long companyId, LeaveAccrualRule e) { accrual.deleteAccrualRule(companyId, e.getId()); }

    private static boolean same(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : (b != null && a.compareTo(b) == 0);
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }

    private static BigDecimal dec(String v) {
        if (v == null || v.isBlank()) return null;
        try { return new BigDecimal(v.trim().replace(',', '.')); }
        catch (NumberFormatException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_rule.number_invalid"); }
    }

    private static Integer num(String v) {
        BigDecimal b = dec(v);
        return b == null ? null : b.intValue();
    }

    private static LocalDate date(String v) {
        if (v == null || v.isBlank()) return null;
        try { return LocalDate.parse(v.trim()); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.leave_rule.date_invalid"); }
    }

    private static boolean bool(String v) {
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }

    private static String key(String name) { return name == null ? "" : name.trim().toLowerCase(Locale.ROOT); }
}
