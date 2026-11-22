package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.shift.ShiftRotationDTO;
import com.bosskin.entity.shift.ShiftRotation;
import com.bosskin.entity.shift.WorkShift;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.shift.ShiftRotationRepository;
import com.bosskin.repository.shift.WorkShiftRepository;
import com.bosskin.service.shift.ShiftRotationService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportContext;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Excel mẫu xoay ca. Mẫu không có mã nên định danh theo tên (không phân biệt hoa thường). Cột "Chu kỳ": các ngày cách nhau dấu phẩy,
 * mỗi ngày là mã ca (nhiều ca trong ngày nối bằng "+"; "0", "-" hoặc để trống = nghỉ), vd. {@code SANG,SANG,CHIEU,CHIEU,0,0}.
 * Nhập sau ca (@Order 40), trước phân ca (100); mã ca do sheet Ca của cùng file tạo được coi là có khi xem trước.
 */
@Component
@Order(45)
@RequiredArgsConstructor
public class ShiftRotationDescriptor extends CatalogDescriptor<ShiftRotationDescriptor.Row, ShiftRotation> {

    private final ShiftRotationRepository repo;
    private final ShiftRotationService service;
    private final WorkShiftRepository shiftRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String name;
        private String pattern;
        private String cycleLength;
    }

    @Override public String sheetKey() { return "excel.sheet.shift_rotation.list"; }
    @Override public String type()     { return "shift_rotation"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.rotation.name",    r -> r.getName(),    (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.rotation.pattern", r -> r.getPattern(), (r, v) -> r.setPattern(v)),
            ExcelColumn.readOnlyI18n("excel.col.rotation.cycleLength", r -> r.getCycleLength())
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
        Map<Long, String> codes = shiftRepo.findByCompanyIdAndActiveTrue(companyId).stream()
            .collect(Collectors.toMap(WorkShift::getId, WorkShift::getCode, (a, b) -> a));
        return repo.findByCompanyIdAndActiveTrueOrderByName(companyId).stream()
            .filter(r -> search.isEmpty() || r.getName().toLowerCase(Locale.ROOT).contains(search))
            .map(r -> {
                List<List<Long>> days = r.days();
                Row row = new Row();
                row.setName(r.getName());
                row.setPattern(days.stream()
                    .map(d -> d.isEmpty() ? "0" : d.stream().map(id -> codes.getOrDefault(id, "?")).collect(Collectors.joining("+")))
                    .collect(Collectors.joining(",")));
                row.setCycleLength(String.valueOf(days.size()));
                return row;
            }).collect(Collectors.toList());
    }

    @Override public String getIdentifier(Row row) { return row.getName() == null ? "" : row.getName().trim(); }

    @Override protected String keyOf(Row row) { return key(row.getName()); }

    @Override
    protected Map<String, ShiftRotation> existing(Long companyId) {
        return repo.findByCompanyIdAndActiveTrueOrderByName(companyId).stream()
            .collect(Collectors.toMap(r -> key(r.getName()), r -> r, (a, b) -> a));
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.SHIFT_ROTATION)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        return row.getName() == null || row.getName().isBlank() ? "error.rotation.name_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, ShiftRotation entity, boolean dryRun) {
        Map<String, Long> shiftIds = shiftRepo.findByCompanyIdAndActiveTrue(companyId).stream()
            .collect(Collectors.toMap(s -> s.getCode().toUpperCase(Locale.ROOT), WorkShift::getId, (a, b) -> a));
        List<List<Long>> days = parsePattern(d.getPattern(), shiftIds, dryRun);
        String name = d.getName().trim();
        String diff = null;
        if (entity != null) {
            List<String> parts = new ArrayList<>();
            if (!entity.getName().equals(name)) parts.add("name: " + entity.getName() + " → " + name);
            if (!entity.getPattern().equals(ShiftRotation.encode(days))) parts.add("pattern");
            diff = String.join(" | ", parts);
            if (diff.isEmpty()) return "";
        }
        if (!dryRun) {
            ShiftRotationDTO.Upsert req = new ShiftRotationDTO.Upsert(name, days);
            if (entity == null) service.create(companyId, req); else service.update(companyId, entity.getId(), req);
        }
        return diff;
    }

    @Override
    protected void remove(Long companyId, ShiftRotation entity) { service.delete(companyId, entity.getId()); }

    /** "SANG,SANG+CHIEU,0,," → danh sách ngày (mỗi ngày là danh sách id ca; rỗng = nghỉ). Xem trước chấp nhận mã ca do cùng file tạo. */
    private static List<List<Long>> parsePattern(String pattern, Map<String, Long> shiftIds, boolean dryRun) {
        if (pattern == null || pattern.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.rotation.empty");
        List<List<Long>> days = new ArrayList<>();
        for (String day : pattern.trim().split(",", -1)) { // limit -1: ô trống cuối ("A,A,,") = ngày nghỉ
            List<Long> ids = new ArrayList<>();
            String t = day.trim();
            if (!t.isEmpty() && !t.equals("0") && !t.equals("-") && !t.equalsIgnoreCase("OFF") && !t.equalsIgnoreCase("NGHI")) {
                for (String code : t.split("\\+")) {
                    String c = code.trim().toUpperCase(Locale.ROOT);
                    if (c.isEmpty()) continue;
                    Long id = shiftIds.get(c);
                    if (id == null && dryRun && ImportContext.pending("excel.sheet.shift.list").contains(c)) id = -1L;
                    if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.rotation.shift_code_not_found|" + code.trim());
                    ids.add(id);
                }
            }
            days.add(ids);
        }
        return days;
    }

    private static String key(String name) { return name == null ? "" : name.trim().toLowerCase(Locale.ROOT); }
}
