package com.bosskin.service.descriptor;

import com.bosskin.dto.TimeBandDTO;
import com.bosskin.entity.TimeBand;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.TimeBandRepository;
import com.bosskin.service.TimeBandService;
import com.bosskin.util.ExcelColumn;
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
 * Excel khung giờ tính công (V38). Mã (= tên biến công thức) không đổi và không xoá được — "ngừng dùng" bằng cột Còn dùng = false;
 * lệnh DELETE bị từ chối. Công tắc công ty + tính năng `TIME_BAND` phải bật. Đơn giá theo khung của từng bậc lương nằm ở bậc lương.
 */
@Component
@Order(48)
@RequiredArgsConstructor
public class TimeBandDescriptor extends CatalogDescriptor<TimeBandDescriptor.Row, TimeBand> {

    private final TimeBandRepository repo;
    private final TimeBandService service;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String code;
        private String name;
        private String startTime;
        private String endTime;
        private String sortOrder;
        private String active;
    }

    @Override public String sheetKey() { return "excel.sheet.time_band.list"; }
    @Override public String type()     { return "time_band"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.timeBand.code",      r -> r.getCode(),      (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.timeBand.name",      r -> r.getName(),      (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.timeBand.startTime", r -> r.getStartTime(), (r, v) -> r.setStartTime(v)),
            ExcelColumn.ofI18n("excel.col.timeBand.endTime",   r -> r.getEndTime(),   (r, v) -> r.setEndTime(v)),
            ExcelColumn.ofI18n("excel.col.timeBand.sortOrder", r -> r.getSortOrder(), (r, v) -> r.setSortOrder(v)),
            ExcelColumn.ofI18n("excel.col.timeBand.active",    r -> r.getActive(),    (r, v) -> r.setActive(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        return repo.findByCompanyIdOrderBySortOrderAscStartTimeAscIdAsc(companyId).stream().map(b -> {
            Row r = new Row();
            r.setCode(b.getCode());
            r.setName(b.getName());
            r.setStartTime(b.getStartTime().toString());
            r.setEndTime(b.getEndTime().toString());
            r.setSortOrder(String.valueOf(b.getSortOrder()));
            r.setActive(String.valueOf(b.isActive()));
            return r;
        }).collect(Collectors.toList());
    }

    @Override public String getIdentifier(Row row) { return row.getCode() == null ? "" : row.getCode().trim().toUpperCase(Locale.ROOT); }
    @Override protected String keyOf(Row row) { return getIdentifier(row); }

    @Override
    protected Map<String, TimeBand> existing(Long companyId) {
        return repo.findByCompanyIdOrderBySortOrderAscStartTimeAscIdAsc(companyId).stream()
            .collect(Collectors.toMap(b -> b.getCode().toUpperCase(Locale.ROOT), b -> b, (a, b) -> a));
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.timeBandActive(c)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        if (row.getCode() == null || row.getCode().isBlank()) return "error.time_band.code_invalid";
        return null;
    }

    @Override
    protected String upsert(Long companyId, Row d, TimeBand e, boolean dryRun) {
        if (d.getName() == null || d.getName().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.name_required");
        if (d.getStartTime() == null || d.getStartTime().isBlank() || d.getEndTime() == null || d.getEndTime().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.time_invalid");
        if (e == null) service.validateNewCode(companyId, d.getCode());
        TimeBandDTO.Upsert u = new TimeBandDTO.Upsert();
        u.setCode(d.getCode().trim());
        u.setName(d.getName().trim());
        u.setStartTime(com.bosskin.util.TimeText.normalize(d.getStartTime()));
        u.setEndTime(com.bosskin.util.TimeText.normalize(d.getEndTime()));
        u.setSortOrder(d.getSortOrder() == null || d.getSortOrder().isBlank() ? null : (int) Math.round(Double.parseDouble(d.getSortOrder().trim())));
        u.setActive(d.getActive() == null || d.getActive().isBlank() ? null : bool(d.getActive()));
        String diff = null;
        if (e != null) {
            List<String> parts = new ArrayList<>();
            if (!e.getName().equals(u.getName())) parts.add("name: " + e.getName() + " → " + u.getName());
            if (!e.getStartTime().toString().equals(u.getStartTime())) parts.add("start: " + e.getStartTime() + " → " + u.getStartTime());
            if (!e.getEndTime().toString().equals(u.getEndTime())) parts.add("end: " + e.getEndTime() + " → " + u.getEndTime());
            if (u.getSortOrder() != null && e.getSortOrder() != u.getSortOrder()) parts.add("sortOrder");
            if (u.getActive() != null && e.isActive() != u.getActive()) parts.add("active: " + e.isActive() + " → " + u.getActive());
            diff = String.join(" | ", parts);
            if (diff.isEmpty()) return "";
        }
        if (!dryRun) {
            if (e == null) service.create(companyId, u); else service.update(e.getId(), companyId, u);
        }
        return diff;
    }

    @Override
    protected void checkRemove(Long companyId, TimeBand e) {
        // Khung giờ không xoá (mã là tên biến đã có thể nằm trong công thức) — chỉ ngừng dùng
        throw new ResponseStatusException(HttpStatus.CONFLICT, "error.time_band.cannot_delete");
    }

    @Override
    protected void remove(Long companyId, TimeBand e) { checkRemove(companyId, e); }

    private static boolean bool(String v) {
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }
}
