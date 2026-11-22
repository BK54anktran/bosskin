package com.bosskin.service.descriptor;

import com.bosskin.dto.location.WorkLocationDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.location.WorkLocation;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.location.WorkLocationRepository;
import com.bosskin.service.location.WorkLocationService;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Excel danh mục địa điểm làm việc (V35). Nhập trước phân ca (@Order 100) để phân ca tham chiếu được mã địa điểm. */
@Component
@Order(35)
@RequiredArgsConstructor
public class WorkLocationDescriptor implements ExcelEntityDescriptor<WorkLocationDescriptor.Row> {

    private final WorkLocationRepository repo;
    private final WorkLocationService service;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String code;
        private String name;
        private String type;
        private String address;
        private String latitude;
        private String longitude;
        private String radius;
        private String color;
        private String active;
        private String note;
    }

    @Override public String sheetKey() { return "excel.sheet.work_location.list"; }
    @Override public String type()     { return "work_location"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.workLocation.code",      r -> r.getCode(),      (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.name",      r -> r.getName(),      (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.type",      r -> r.getType(),      (r, v) -> r.setType(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.address",   r -> r.getAddress(),   (r, v) -> r.setAddress(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.latitude",  r -> r.getLatitude(),  (r, v) -> r.setLatitude(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.longitude", r -> r.getLongitude(), (r, v) -> r.setLongitude(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.radius",    r -> r.getRadius(),    (r, v) -> r.setRadius(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.color",     r -> r.getColor(),     (r, v) -> r.setColor(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.active",    r -> r.getActive(),    (r, v) -> r.setActive(v)),
            ExcelColumn.ofI18n("excel.col.workLocation.note",      r -> r.getNote(),      (r, v) -> r.setNote(v))
        );
    }

    @Override
    public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(
            FilterDefinition.text("search", "filter.search"),
            FilterDefinition.select("status", "filter.status", List.of(
                FilterDefinition.opt("active",   "filter.status.active"),
                FilterDefinition.opt("inactive", "filter.status.inactive")
            ))
        );
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        String search = filters.getOrDefault("search", "").trim().toLowerCase();
        String status = filters.getOrDefault("status", "").trim().toLowerCase();
        return repo.findByCompanyIdAndDirectEntryFalseOrderByNameAsc(companyId).stream()
            .filter(l -> search.isEmpty() || l.getName().toLowerCase().contains(search)
                || l.getCode().toLowerCase().contains(search))
            .filter(l -> !"active".equals(status) || l.isActive())
            .filter(l -> !"inactive".equals(status) || !l.isActive())
            .map(l -> {
                Row r = new Row();
                r.setCode(l.getCode());
                r.setName(l.getName());
                r.setType(l.getType().name());
                r.setAddress(nvl(l.getAddress()));
                r.setLatitude(l.getLatitude() != null ? String.valueOf(l.getLatitude()) : "");
                r.setLongitude(l.getLongitude() != null ? String.valueOf(l.getLongitude()) : "");
                r.setRadius(String.valueOf(l.getRadiusMeters()));
                r.setColor(nvl(l.getColor()));
                r.setActive(String.valueOf(l.isActive()));
                r.setNote(nvl(l.getNote()));
                return r;
            })
            .collect(Collectors.toList());
    }

    @Override
    public String getIdentifier(Row row) {
        return row.getCode() != null ? row.getCode().trim().toUpperCase(Locale.ROOT) : "";
    }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId,
                                                        List<RowWithCommand<Row>> rows, boolean dryRun) {
        Company company = companyRepo.findById(companyId).orElse(null);
        boolean enabled = company != null && com.bosskin.core.HrmCompany.workLocationsActive(company);
        Map<String, WorkLocation> existing = repo.findByCompanyIdAndDirectEntryFalseOrderByNameAsc(companyId).stream()
            .collect(Collectors.toMap(l -> l.getCode().toUpperCase(Locale.ROOT), l -> l, (a, b) -> a));

        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int rowNum = rw.rowNum();
            try {
                if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(rowNum)); continue; }
                Row d = rw.data();
                if (d.getCode() == null || d.getCode().isBlank()) {
                    results.add(SheetImportResult.RowResult.error(rowNum, "error.work_location.code_invalid"));
                    continue;
                }
                if (!enabled) {
                    results.add(SheetImportResult.RowResult.error(rowNum, "error.work_location.disabled"));
                    continue;
                }
                String key = d.getCode().trim().toUpperCase(Locale.ROOT);
                WorkLocation entity = existing.get(key);

                if (rw.command() == ImportCommand.DELETE) {
                    if (entity == null) { results.add(SheetImportResult.RowResult.skip(rowNum)); continue; }
                    if (!dryRun) service.delete(entity.getId(), companyId);
                    results.add(SheetImportResult.RowResult.ok(rowNum));
                    continue;
                }
                if (d.getName() == null || d.getName().isBlank()) {
                    results.add(SheetImportResult.RowResult.error(rowNum, "error.work_location.name_required"));
                    continue;
                }

                WorkLocationDTO.Upsert req = toUpsert(d, entity);
                String diff = entity == null ? null : diff(entity, req);
                if (entity != null && diff.isEmpty()) {
                    results.add(SheetImportResult.RowResult.of(rowNum, "OK", "preview.noChange"));
                    continue;
                }
                if (!dryRun) {
                    if (entity == null) service.create(companyId, req);
                    else service.update(entity.getId(), companyId, req);
                }
                results.add(diff == null ? SheetImportResult.RowResult.ok(rowNum)
                    : SheetImportResult.RowResult.of(rowNum, "OK", diff));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(rowNum, e.getMessage()));
            }
        }
        return results;
    }

    private WorkLocationDTO.Upsert toUpsert(Row d, WorkLocation entity) {
        WorkLocationDTO.Upsert u = new WorkLocationDTO.Upsert();
        u.setCode(d.getCode().trim());
        u.setName(d.getName().trim());
        u.setType(d.getType() != null && !d.getType().isBlank() ? d.getType().trim() : (entity != null ? entity.getType().name() : null));
        u.setAddress(d.getAddress());
        u.setLatitude(parseDouble(d.getLatitude()));
        u.setLongitude(parseDouble(d.getLongitude()));
        u.setRadiusMeters(parseRadius(d.getRadius()));
        u.setColor(d.getColor() != null && !d.getColor().isBlank() ? d.getColor().trim() : null);
        u.setNote(d.getNote());
        u.setActive(parseBool(d.getActive(), entity == null || entity.isActive()));
        return u;
    }

    private static String diff(WorkLocation e, WorkLocationDTO.Upsert u) {
        List<String> parts = new ArrayList<>();
        if (!e.getName().equals(u.getName())) parts.add("name: " + e.getName() + " → " + u.getName());
        if (!e.getType().name().equalsIgnoreCase(u.getType() == null ? "OTHER" : u.getType()))
            parts.add("type: " + e.getType() + " → " + u.getType());
        if (!Objects.equals(nvl(e.getAddress()), nvl(u.getAddress()).trim())) parts.add("address");
        if (!Objects.equals(e.getLatitude(), u.getLatitude()) || !Objects.equals(e.getLongitude(), u.getLongitude()))
            parts.add("coordinates");
        if (u.getRadiusMeters() != null && e.getRadiusMeters() != u.getRadiusMeters()) parts.add("radius: " + e.getRadiusMeters() + " → " + u.getRadiusMeters());
        if (!nvl(e.getColor()).equalsIgnoreCase(nvl(u.getColor()))) parts.add("color");
        if (!Objects.equals(nvl(e.getNote()), nvl(u.getNote()).trim())) parts.add("note");
        if (e.isActive() != Boolean.TRUE.equals(u.getActive())) parts.add("active: " + e.isActive() + " → " + u.getActive());
        return String.join(" | ", parts);
    }

    private static Double parseDouble(String v) {
        if (v == null || v.isBlank()) return null;
        try { return Double.parseDouble(v.trim().replace(',', '.')); }
        catch (NumberFormatException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.work_location.coordinates_invalid");
        }
    }

    private static Integer parseRadius(String v) {
        if (v == null || v.isBlank()) return null;
        try { return (int) Math.round(Double.parseDouble(v.trim().replace(',', '.'))); }
        catch (NumberFormatException e) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.work_location.radius_invalid");
        }
    }

    private static boolean parseBool(String v, boolean def) {
        if (v == null || v.isBlank()) return def;
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }

    private static String nvl(String s) { return s != null ? s : ""; }
}
