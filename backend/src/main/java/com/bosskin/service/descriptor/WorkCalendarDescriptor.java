package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.WorkCalendarDTO;
import com.bosskin.entity.Department;
import com.bosskin.entity.WorkCalendar;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.DepartmentRepository;
import com.bosskin.repository.WorkCalendarRepository;
import com.bosskin.service.WorkCalendarService;
import com.bosskin.util.ExcelColumn;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Excel lịch làm việc theo tuần (Bước J). Định danh theo tên; lịch mặc định của công ty là dòng tên {@value #DEFAULT_NAME} (chỉ sửa được chu kỳ tuần,
 * không xoá). "Chu kỳ tuần" 7 ký tự T2→CN: F cả ngày, H nửa ngày, O nghỉ. "Mã phòng ban" cách nhau dấu phẩy = các phòng dùng lịch này
 * (để trống = giữ nguyên danh sách đang gán). Ngày lễ vẫn nhập ở màn Ngày lễ.
 */
@Component
@Order(38)
@RequiredArgsConstructor
public class WorkCalendarDescriptor extends CatalogDescriptor<WorkCalendarDescriptor.Row, WorkCalendar> {

    public static final String DEFAULT_NAME = "(default)";

    private final WorkCalendarRepository repo;
    private final WorkCalendarService service;
    private final DepartmentRepository deptRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String name;
        private String weekPattern;
        private String departmentCodes;
    }

    @Override public String sheetKey() { return "excel.sheet.work_calendar.list"; }
    @Override public String type()     { return "work_calendar"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.calendar.name",            r -> r.getName(),            (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.calendar.weekPattern",     r -> r.getWeekPattern(),     (r, v) -> r.setWeekPattern(v)),
            ExcelColumn.ofI18n("excel.col.calendar.departmentCodes", r -> r.getDepartmentCodes(), (r, v) -> r.setDepartmentCodes(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        Map<Long, String> codes = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> d.getCode() != null)
            .collect(Collectors.toMap(Department::getId, Department::getCode, (a, b) -> a));
        List<Row> out = new ArrayList<>();
        for (WorkCalendarDTO.Response c : service.list(companyId)) {
            Row r = new Row();
            r.setName(c.isDefault() ? DEFAULT_NAME : c.getName());
            r.setWeekPattern(c.getWeekPattern());
            r.setDepartmentCodes(c.getDepartmentIds() == null ? "" : c.getDepartmentIds().stream()
                .map(id -> codes.getOrDefault(id, "")).filter(s -> !s.isEmpty()).collect(Collectors.joining(",")));
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getName() == null ? "" : row.getName().trim(); }
    @Override protected String keyOf(Row row) { return key(row.getName()); }

    @Override
    protected Map<String, WorkCalendar> existing(Long companyId) {
        return repo.findByCompanyIdAndDeletedFalseOrderByIsDefaultDescNameAsc(companyId).stream()
            .collect(Collectors.toMap(c -> c.isDefault() ? key(DEFAULT_NAME) : key(c.getName()), c -> c, (a, b) -> a));
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.CAL_WORKCAL)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        return row.getName() == null || row.getName().isBlank() ? "error.work_calendar.name_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, WorkCalendar e, boolean dryRun) {
        boolean isDefault = key(DEFAULT_NAME).equals(key(d.getName()));
        String pattern = d.getWeekPattern() == null ? "" : d.getWeekPattern().trim().toUpperCase(Locale.ROOT);
        if (!pattern.matches("[FHO]{7}")) {
            if (pattern.isEmpty() && e != null) pattern = e.getWeekPattern();
            else throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_calendar.pattern_invalid");
        }
        if (isDefault) {
            String before = e == null ? WorkCalendar.DEFAULT_PATTERN : e.getWeekPattern();
            if (before.equals(pattern)) return "";
            if (!dryRun) {
                WorkCalendarDTO.DefaultUpsert u = new WorkCalendarDTO.DefaultUpsert();
                u.setWeekPattern(pattern);
                service.saveDefault(companyId, u);
            }
            return "weekPattern: " + before + " → " + pattern;
        }
        List<Long> deptIds = null; // null = giữ danh sách đang gán
        if (d.getDepartmentCodes() != null && !d.getDepartmentCodes().isBlank()) {
            deptIds = new ArrayList<>();
            for (String code : new LinkedHashSet<>(Arrays.asList(d.getDepartmentCodes().split(",")))) {
                String c = code.trim();
                if (c.isEmpty()) continue;
                deptIds.add(deptRepo.findByCodeAndCompanyId(c, companyId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.import.department_missing|" + c)).getId());
            }
        }
        String diff = null;
        if (e != null) {
            List<String> parts = new ArrayList<>();
            if (!e.getName().equals(d.getName().trim())) parts.add("name: " + e.getName() + " → " + d.getName().trim());
            if (!e.getWeekPattern().equals(pattern)) parts.add("weekPattern: " + e.getWeekPattern() + " → " + pattern);
            if (deptIds != null) {
                Set<Long> cur = deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
                    .filter(x -> e.getId().equals(x.getWorkCalendarId())).map(Department::getId).collect(Collectors.toSet());
                if (!cur.equals(new java.util.HashSet<>(deptIds))) parts.add("departments");
            }
            diff = String.join(" | ", parts);
            if (diff.isEmpty()) return "";
        }
        if (!dryRun) {
            WorkCalendarDTO.Upsert u = new WorkCalendarDTO.Upsert();
            u.setName(d.getName().trim());
            u.setWeekPattern(pattern);
            if (e == null) {
                u.setDepartmentIds(deptIds == null ? List.of() : deptIds);
                service.create(companyId, u);
            } else {
                u.setDepartmentIds(deptIds != null ? deptIds : deptRepo.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
                    .filter(x -> e.getId().equals(x.getWorkCalendarId())).map(Department::getId).collect(Collectors.toList()));
                service.update(companyId, e.getId(), u);
            }
        }
        return diff;
    }

    @Override
    protected void checkRemove(Long companyId, WorkCalendar e) {
        if (e.isDefault()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_calendar.default_readonly");
    }

    @Override
    protected void remove(Long companyId, WorkCalendar e) { service.delete(companyId, e.getId()); }

    private static String key(String name) { return name == null ? "" : name.trim().toLowerCase(Locale.ROOT); }
}
