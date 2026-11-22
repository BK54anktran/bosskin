package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.calendar.HolidayDTO;
import com.bosskin.entity.calendar.Holiday;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.service.calendar.HolidayService;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Excel ngày lễ (V14): khoá = ngày. Ghi qua {@link HolidayService} (cùng đường nhập của màn Ngày lễ: sao mẫu hệ thống sang công ty ở lần chỉnh
 * đầu tiên của năm đó). Xuất năm hiện tại và năm sau (hoặc năm chọn ở bộ lọc "year"); dòng DELETE = xoá ngày lễ đó.
 */
@Component
@Order(37)
@RequiredArgsConstructor
public class HolidayDescriptor implements ExcelEntityDescriptor<HolidayDescriptor.Row> {

    private final HolidayService service;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String date;
        private String name;
        private String type;
        private String paid;
    }

    @Override public String sheetKey() { return "excel.sheet.holiday"; }
    @Override public String type()     { return "holiday"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.holiday.date", r -> r.getDate(), (r, v) -> r.setDate(v)),
            ExcelColumn.ofI18n("excel.col.holiday.name", r -> r.getName(), (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.holiday.type", r -> r.getType(), (r, v) -> r.setType(v)),
            ExcelColumn.ofI18n("excel.col.holiday.paid", r -> r.getPaid(), (r, v) -> r.setPaid(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("year", "filter.year"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        int from, to;
        try {
            int y = Integer.parseInt(filters.getOrDefault("year", "").trim());
            from = to = y;
        } catch (NumberFormatException e) {
            from = CompanyZone.today().getYear();
            to = from + 1;
        }
        List<Row> out = new ArrayList<>();
        for (Holiday h : service.effective(companyId, LocalDate.of(from, 1, 1), LocalDate.of(to, 12, 31))) {
            Row r = new Row();
            r.setDate(h.getDate().toString());
            r.setName(h.getName());
            r.setType(h.getType().name());
            r.setPaid(h.isPaid() ? "1" : "0");
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getDate() == null ? "" : row.getDate().trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (d.getDate() == null || d.getDate().isBlank()) { results.add(SheetImportResult.RowResult.error(n, "error.holiday.date_invalid|")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            HolidayDTO.ImportRow ir = new HolidayDTO.ImportRow();
            ir.setDate(d.getDate()); ir.setName(d.getName()); ir.setType(d.getType()); ir.setPaid(d.getPaid());
            if (rw.command() == ImportCommand.DELETE) ir.setDelete("x");
            HolidayService.RowOutcome o = service.processRow(companyId, ir, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.skipped()) results.add(SheetImportResult.RowResult.skip(n));
            else if (o.diff() == null) results.add(SheetImportResult.RowResult.ok(n));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.CAL_HOLIDAY)).orElse(false);
    }
}
