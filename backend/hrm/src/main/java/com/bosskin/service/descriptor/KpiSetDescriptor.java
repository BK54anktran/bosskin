package com.bosskin.service.descriptor;

import com.bosskin.dto.KpiDTO;
import com.bosskin.entity.User;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.UserRepository;
import com.bosskin.service.kpi.KpiService;
import com.bosskin.service.kpi.KpiImportService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import tools.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Excel bộ KPI (V65): một dòng = một bộ (mã không đổi), phần nội dung / chỉ tiêu / thang điểm nằm trong MỘT ô JSON (cột "Cấu hình JSON" — cùng cấu trúc
 * với màn Bộ KPI). Ghi qua {@link KpiService} (cùng kiểm tra: trọng số = 100, tên biến không trùng, bộ đã có bản ghi không bỏ trường / chỉ tiêu).
 * Vai trò xem / ghi KHÔNG đổi qua Excel. Sửa cấu hình = phiên bản mới; cấu hình giống bản đang có thì "không đổi" (không tăng phiên bản).
 */
@Component
@Order(140)
@RequiredArgsConstructor
public class KpiSetDescriptor implements ExcelEntityDescriptor<KpiSetDescriptor.Row> {

    private final KpiService service;
    private final KpiImportService imports;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;
    private final ObjectMapper mapper;

    @Data
    public static class Row {
        private String code;
        private String name;
        private String description;
        private String periodType;
        private String calcMonths;
        private String active;
        private String selfEntry;
        private String spec;
    }

    @Override public String sheetKey() { return "excel.sheet.kpi_set.list"; }
    @Override public String type()     { return "kpi_set"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.kpiSet.code",        r -> r.getCode(),        (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.name",        r -> r.getName(),        (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.description", r -> r.getDescription(), (r, v) -> r.setDescription(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.periodType",  r -> r.getPeriodType(),  (r, v) -> r.setPeriodType(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.calcMonths",  r -> r.getCalcMonths(),  (r, v) -> r.setCalcMonths(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.active",      r -> r.getActive(),      (r, v) -> r.setActive(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.selfEntry",   r -> r.getSelfEntry(),   (r, v) -> r.setSelfEntry(v)),
            ExcelColumn.ofI18n("excel.col.kpiSet.spec",        r -> r.getSpec(),        (r, v) -> r.setSpec(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (!enabled(companyId) || user == null) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        List<Row> out = new ArrayList<>();
        for (KpiDTO.SetResponse s : service.listSets(user)) {
            if (!search.isEmpty() && !s.getCode().toLowerCase(Locale.ROOT).contains(search) && !s.getName().toLowerCase(Locale.ROOT).contains(search)) continue;
            Row r = new Row();
            r.setCode(s.getCode());
            r.setName(s.getName());
            r.setDescription(nvl(s.getDescription()));
            r.setPeriodType(s.getPeriodType());
            r.setCalcMonths(s.getCalcMonths().stream().map(String::valueOf).collect(Collectors.joining(",")));
            r.setActive(String.valueOf(s.isActive()));
            r.setSelfEntry(String.valueOf(s.isSelfEntry()));
            try { r.setSpec(mapper.writeValueAsString(s.getSpec())); } catch (Exception e) { r.setSpec(""); }
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return nvl(row.getCode()).trim().toUpperCase(Locale.ROOT); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (blank(d.getCode())) { results.add(SheetImportResult.RowResult.error(n, "error.kpi.code_invalid")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            results.add(result(n, imports.importSet(user, d.getCode(), d.getName(), d.getDescription(), d.getPeriodType(), d.getCalcMonths(),
                blank(d.getActive()) ? null : bool(d.getActive(), true), blank(d.getSelfEntry()) ? null : bool(d.getSelfEntry(), false), d.getSpec(), rw.command() == ImportCommand.DELETE, dryRun)));
        }
        return results;
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.kpiActive(c)).orElse(false);
    }

    private static SheetImportResult.RowResult result(int n, KpiImportService.RowOutcome o) {
        if (o.error() != null) return SheetImportResult.RowResult.error(n, o.error());
        if (o.skipped()) return SheetImportResult.RowResult.skip(n);
        if (o.diff() == null) return SheetImportResult.RowResult.ok(n);
        if (o.diff().isEmpty()) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        return SheetImportResult.RowResult.of(n, "OK", o.diff());
    }

    private static LocalDate date(String v) {
        String s = v == null ? "" : v.trim();
        try { return LocalDate.parse(s, DATE_FMT); } catch (Exception ignore) { /* ISO */ }
        return LocalDate.parse(s);
    }

    private static boolean bool(String v, boolean def) {
        if (v == null || v.isBlank()) return def;
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
