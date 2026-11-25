package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyZone;
import com.bosskin.dto.stock.StockDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.stock.StockReportService;
import com.bosskin.util.*;
import com.bosskin.util.ExcelEntityDescriptor.RowWithCommand;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

import static com.bosskin.service.descriptor.WhImportKit.num;
import static com.bosskin.service.descriptor.WhImportKit.trim;
import static com.bosskin.service.descriptor.WhImportKit.unsupported;

/**
 * Excel báo cáo Nhập – Xuất – Tồn (loại {@code wh_stock_report}, chỉ xuất). Lấy dữ liệu qua ĐÚNG hàm của màn hình ({@link StockReportService}) nên
 * quyền, phạm vi kho và cách tính giống hệt; cột giá trị chỉ có khi người xuất có quyền xem giá vốn. Lọc theo kỳ (mặc định tháng hiện tại) và cách gộp.
 * Nhập lại trả error.excel.import_not_supported.
 */
@Component
@Order(176)
@RequiredArgsConstructor
public class StockReportDescriptor implements ExcelEntityDescriptor<StockReportDescriptor.Row> {

    private final StockReportService reports;
    private final UserRepository users;

    @Data
    public static class Row {
        private String itemCode, itemName, unit, warehouse, openingQty, inQty, outQty, closingQty, openingValue, inValue, outValue, closingValue;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_stock_report.list"; }
    @Override public String type() { return "wh_stock_report"; }
    @Override public Row newRow() { return new Row(); }
    @Override public boolean importable() { return false; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.itemCode", Row::getItemCode),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.itemName", Row::getItemName),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.unit", Row::getUnit),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.warehouse", Row::getWarehouse),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.openingQty", Row::getOpeningQty),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.inQty", Row::getInQty),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.outQty", Row::getOutQty),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.closingQty", Row::getClosingQty),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.openingValue", Row::getOpeningValue),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.inValue", Row::getInValue),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.outValue", Row::getOutValue),
            ExcelColumn.readOnlyI18n("excel.col.whStockReport.closingValue", Row::getClosingValue));
    }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(
            FilterDefinition.dateRange("period", "filter.whPeriod"),
            FilterDefinition.select("groupBy", "filter.whGroupBy", List.of(
                FilterDefinition.opt("warehouse", "filter.whGroupBy.warehouse"), FilterDefinition.opt("item", "filter.whGroupBy.item"))));
    }

    private static LocalDate parse(String s) {
        try { return s == null || s.isBlank() ? null : LocalDate.parse(s.trim()); } catch (DateTimeParseException e) { return null; }
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : users.findById(userId).orElse(null);
        if (user == null) return List.of();
        LocalDate today = CompanyZone.today();
        LocalDate from = parse(filters.get("periodFrom")), to = parse(filters.get("periodTo"));
        if (from == null) from = today.withDayOfMonth(1);
        if (to == null) to = today;
        boolean byItem = "item".equals(filters.get("groupBy"));
        StockDTO.Report rep = reports.exportAll(user, from, to, null, byItem ? "item" : "warehouse");
        return rep.getRows().getContent().stream().map(r -> {
            Row o = new Row();
            o.setItemCode(r.getItemCode()); o.setItemName(r.getItemName()); o.setUnit(r.getUnit()); o.setWarehouse(r.getWarehouseCode());
            o.setOpeningQty(num(r.getOpeningQty())); o.setInQty(num(r.getInQty())); o.setOutQty(num(r.getOutQty())); o.setClosingQty(num(r.getClosingQty()));
            if (rep.isCostVisible()) {
                o.setOpeningValue(num(r.getOpeningValue())); o.setInValue(num(r.getInValue())); o.setOutValue(num(r.getOutValue())); o.setClosingValue(num(r.getClosingValue()));
            }
            return o;
        }).toList();
    }

    @Override public String getIdentifier(Row row) { return trim(row.getItemCode()) + (trim(row.getWarehouse()).isEmpty() ? "" : " / " + trim(row.getWarehouse())); }

    @Override
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        return rows.stream().map(rw -> unsupported(rw.rowNum())).toList();
    }
}
