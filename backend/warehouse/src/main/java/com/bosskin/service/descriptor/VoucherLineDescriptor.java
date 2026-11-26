package com.bosskin.service.descriptor;

import com.bosskin.entity.account.User;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.util.*;
import com.bosskin.util.ExcelEntityDescriptor.RowWithCommand;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

import static com.bosskin.service.descriptor.WhImportKit.*;

/**
 * Excel dòng phiếu (loại {@code wh_voucher_line}, chỉ xuất): mỗi dòng = một dòng hàng của một phiếu. Chỉ phiếu của kho người xuất được thấy
 * (như màn hình); giá vốn chỉ có khi có quyền xem giá vốn; tối đa 50.000 dòng. Lọc theo ngày phiếu. Nhập lại trả error.excel.import_not_supported.
 */
@Component
@Order(175)
@RequiredArgsConstructor
public class VoucherLineDescriptor implements ExcelEntityDescriptor<VoucherLineDescriptor.Row> {

    static final int MAX_ROWS = 50_000;
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final WhAccess access;
    private final WhExcelEnums enums;

    @Data
    public static class Row {
        private String docNo, docType, docDate, status, warehouse, toWarehouse, counterparty, itemCode, itemName, unit, quantity, bookQuantity, unitCost, note;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_voucher_line.list"; }
    @Override public String type() { return "wh_voucher_line"; }
    @Override public Row newRow() { return new Row(); }
    @Override public boolean importable() { return false; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.docNo", Row::getDocNo),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.docType", Row::getDocType),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.docDate", Row::getDocDate),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.status", Row::getStatus),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.warehouse", Row::getWarehouse),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.toWarehouse", Row::getToWarehouse),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.counterparty", Row::getCounterparty),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.itemCode", Row::getItemCode),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.itemName", Row::getItemName),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.unit", Row::getUnit),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.quantity", Row::getQuantity),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.bookQuantity", Row::getBookQuantity),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.unitCost", Row::getUnitCost),
            ExcelColumn.readOnlyI18n("excel.col.whVoucherLine.note", Row::getNote));
    }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.dateRange("docDate", "filter.docDate"));
    }

    private static LocalDate parse(String s) {
        try { return s == null || s.isBlank() ? null : LocalDate.parse(s.trim()); } catch (DateTimeParseException e) { return null; }
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        User user = userId == null ? null : users.findById(userId).orElse(null);
        if (user == null) return List.of();
        Set<Long> visible = access.visibleWarehouseIds(user);
        if (visible != null && visible.isEmpty()) return List.of();
        boolean cost = access.canSeeCost(user);
        LocalDate from = parse(filters.get("docDateFrom")), to = parse(filters.get("docDateTo"));
        StringBuilder sql = new StringBuilder("SELECT d.doc_no, d.doc_type, d.doc_date, d.status, w.name, w2.name, d.counterparty, i.code, i.name, i.unit, l.quantity, l.book_quantity, l.unit_cost, l.note "
            + "FROM wh_document_lines l JOIN wh_documents d ON d.id = l.document_id AND d.deleted = 0 "
            + "JOIN wh_items i ON i.id = l.item_id JOIN wh_warehouses w ON w.id = d.warehouse_id LEFT JOIN wh_warehouses w2 ON w2.id = d.to_warehouse_id "
            + "WHERE d.company_id = ?");
        List<Object> args = new ArrayList<>(List.of(companyId));
        if (visible != null) {
            sql.append(" AND (d.warehouse_id IN (").append(String.join(",", Collections.nCopies(visible.size(), "?"))).append(") OR d.to_warehouse_id IN (").append(String.join(",", Collections.nCopies(visible.size(), "?"))).append("))");
            args.addAll(visible); args.addAll(visible);
        }
        if (from != null) { sql.append(" AND d.doc_date >= ?"); args.add(java.sql.Date.valueOf(from)); }
        if (to != null) { sql.append(" AND d.doc_date <= ?"); args.add(java.sql.Date.valueOf(to)); }
        sql.append(" ORDER BY d.doc_date, d.id, l.sort_order, l.id LIMIT ").append(MAX_ROWS);
        return jdbc.query(sql.toString(), (rs, n) -> {
            Row r = new Row();
            r.setDocNo(rs.getString(1)); r.setDocType(enums.label(WhExcelEnums.DOC_TYPE, rs.getString(2))); r.setDocDate(rs.getString(3)); r.setStatus(enums.label(WhExcelEnums.DOC_STATUS, rs.getString(4))); r.setWarehouse(rs.getString(5)); r.setToWarehouse(rs.getString(6));
            r.setCounterparty(rs.getString(7)); r.setItemCode(rs.getString(8)); r.setItemName(rs.getString(9)); r.setUnit(rs.getString(10));
            r.setQuantity(num(rs.getBigDecimal(11))); r.setBookQuantity(num(rs.getBigDecimal(12))); r.setUnitCost(cost ? num(rs.getBigDecimal(13)) : ""); r.setNote(rs.getString(14));
            return r;
        }, args.toArray());
    }

    @Override public String getIdentifier(Row row) { return trim(row.getDocNo()) + " / " + trim(row.getItemCode()); }

    @Override
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        return rows.stream().map(rw -> unsupported(rw.rowNum())).toList();
    }
}
