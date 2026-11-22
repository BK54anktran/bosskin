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
 * Excel bản ghi KPI (V65): cột "Mã bản ghi" có = sửa / xoá bản ghi đó, trống = tạo mới (một người có thể có nhiều bản ghi một ngày). Giá trị các trường nằm trong một ô JSON
 * (mã trường → giá trị; trường FILE không nhập qua file). Ghi qua {@link KpiService} (quyền ghi theo bộ + phạm vi, phân công, ngày tương lai). Xuất theo tháng (bộ lọc "month" yyyy-MM, mặc định tháng này).
 */
@Component
@Order(143)
@RequiredArgsConstructor
public class KpiEntryDescriptor implements ExcelEntityDescriptor<KpiEntryDescriptor.Row> {

    private final KpiService service;
    private final KpiImportService imports;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;
    private final ObjectMapper mapper;

    @Data
    public static class Row {
        private String id;
        private String setCode;
        private String empCode;
        private String empName;
        private String date;
        private String values;
    }

    @Override public String sheetKey() { return "excel.sheet.kpi_entry.list"; }
    @Override public String type()     { return "kpi_entry"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.kpiEntry.id", r -> r.getId(), (r, v) -> r.setId(v)),
            ExcelColumn.ofI18n("excel.col.kpiEntry.setCode", r -> r.getSetCode(), (r, v) -> r.setSetCode(v)),
            ExcelColumn.ofI18n("excel.col.kpiEntry.empCode", r -> r.getEmpCode(), (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.kpiEntry.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.kpiEntry.date", r -> r.getDate(), (r, v) -> r.setDate(v)),
            ExcelColumn.ofI18n("excel.col.kpiEntry.values", r -> r.getValues(), (r, v) -> r.setValues(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("month", "filter.month"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        if (!enabled(companyId) || user == null) return List.of();
        java.time.YearMonth ym;
        try { ym = java.time.YearMonth.parse(filters.getOrDefault("month", "").trim()); } catch (Exception e) { ym = java.time.YearMonth.from(com.bosskin.core.CompanyZone.today()); }
        List<Row> out = new ArrayList<>();
        for (KpiDTO.SetResponse s : service.listSets(user)) {
            for (int page = 0; page < 50; page++) {
                KpiDTO.PageResult<KpiDTO.EntryResponse> p = service.listEntries(user, s.getId(), ym.atDay(1), ym.atEndOfMonth(), null, null, null, page, 200);
                for (KpiDTO.EntryResponse e : p.getContent()) {
                    Row r = new Row();
                    r.setId(String.valueOf(e.getId()));
                    r.setSetCode(s.getCode());
                    r.setEmpCode(e.getEmployeeCode());
                    r.setEmpName(e.getEmployeeName());
                    r.setDate(e.getEntryDate().format(DATE_FMT));
                    try { r.setValues(mapper.writeValueAsString(e.getValues())); } catch (Exception ex) { r.setValues(""); }
                    out.add(r);
                }
                if ((long) (page + 1) * 200 >= p.getTotal()) break;
            }
        }
        return out;
    }

    @Override public String getIdentifier(Row row) {
        return !blank(row.getId()) ? "#" + row.getId().trim() : nvl(row.getSetCode()).trim() + "|" + nvl(row.getEmpCode()).trim() + "|" + nvl(row.getDate()).trim();
    }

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
            boolean delete = rw.command() == ImportCommand.DELETE;
            if (blank(d.getId()) && (blank(d.getSetCode()) || blank(d.getEmpCode()))) { results.add(SheetImportResult.RowResult.error(n, "error.kpi.code_invalid")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            Long id = null;
            LocalDate date = null;
            try {
                if (!blank(d.getId())) id = (long) Math.round(Double.parseDouble(d.getId().trim()));
                if (!delete || !blank(d.getDate())) date = date(d.getDate());
            } catch (Exception e) { results.add(SheetImportResult.RowResult.error(n, "error.dependent.invalid_date")); continue; }
            results.add(result(n, imports.importEntry(user, id, d.getSetCode(), d.getEmpCode(), date, d.getValues(), delete, dryRun)));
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
