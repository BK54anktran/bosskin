package com.bosskin.service.descriptor;

import com.bosskin.core.SearchText;
import com.bosskin.entity.item.CodeType;
import com.bosskin.service.item.ItemRules;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.bosskin.service.descriptor.WhImportKit.*;

/**
 * Excel mã phụ của hàng (loại {@code wh_item_code}): mỗi dòng = một mã phụ (mã hàng, loại SUPPLIER | BARCODE, mã, tên nhà cung cấp, ghi chú).
 * Cùng quy tắc như màn hình: mã nhà cung cấp bắt buộc có tên nhà cung cấp, mã vạch thì không; một mã (theo loại + nhà cung cấp) chỉ thuộc một hàng.
 * MERGE thêm mã mới hoặc sửa ghi chú; DELETE bỏ mã. Nhập lại file vừa xuất = "không đổi".
 */
@Component
@Order(166)
@RequiredArgsConstructor
public class ItemCodeDescriptor implements ExcelEntityDescriptor<ItemCodeDescriptor.Row> {

    private final JdbcTemplate jdbc;
    private final WhExcelEnums enums;

    @Data
    public static class Row {
        private String item, itemName, codeType, code, supplier, note;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_item_code.list"; }
    @Override public String type() { return "wh_item_code"; }
    @Override public Row newRow() { return new Row(); }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.whItemCode.item", Row::getItem, Row::setItem),
            ExcelColumn.readOnlyI18n("excel.col.whItemCode.itemName", Row::getItemName),
            ExcelColumn.ofI18n("excel.col.whItemCode.codeType", Row::getCodeType, Row::setCodeType),
            ExcelColumn.ofI18n("excel.col.whItemCode.code", Row::getCode, Row::setCode),
            ExcelColumn.ofI18n("excel.col.whItemCode.supplier", Row::getSupplier, Row::setSupplier),
            ExcelColumn.ofI18n("excel.col.whItemCode.note", Row::getNote, Row::setNote));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        return jdbc.query("SELECT i.code, i.name, c.code_type, c.code, c.supplier, c.note FROM wh_item_codes c JOIN wh_items i ON i.id = c.item_id AND i.deleted = 0 "
                + "WHERE c.company_id = ? ORDER BY i.code, c.id",
            (rs, n) -> {
                Row r = new Row();
                r.setItem(rs.getString(1)); r.setItemName(rs.getString(2)); r.setCodeType(enums.label(WhExcelEnums.CODE_TYPE, rs.getString(3))); r.setCode(rs.getString(4)); r.setSupplier(rs.getString(5)); r.setNote(rs.getString(6));
                return r;
            }, companyId);
    }

    @Override
    public String getIdentifier(Row row) { return trim(row.getItem()).toUpperCase(Locale.ROOT) + " / " + trim(row.getCode()); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        Map<String, Long[]> seen = new HashMap<>();   // khoá mã → {id hàng, id dòng (0 nếu mới trong file)}: mã tạo ở dòng trước trong cùng file
        Map<String, String> noteOf = new HashMap<>();
        List<SheetImportResult.RowResult> out = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            if (rw.command() == null) { out.add(SheetImportResult.RowResult.skip(rw.rowNum())); continue; }
            try { out.add(one(companyId, rw, seen, noteOf, dryRun)); }
            catch (Exception e) { out.add(SheetImportResult.RowResult.error(rw.rowNum(), e.getMessage())); }
        }
        return out;
    }

    private SheetImportResult.RowResult one(Long companyId, RowWithCommand<Row> rw, Map<String, Long[]> seen, Map<String, String> noteOf, boolean dryRun) {
        int n = rw.rowNum();
        Row d = rw.data();
        String itemCode = trim(d.getItem()).toUpperCase(Locale.ROOT);
        List<Long> ids = jdbc.queryForList("SELECT id FROM wh_items WHERE company_id = ? AND code = ? AND deleted = 0", Long.class, companyId, itemCode);
        if (ids.isEmpty()) throw new IllegalArgumentException("error.warehouse.item_not_found|" + itemCode);
        long itemId = ids.get(0);
        String code = trim(d.getCode());
        if (code.isEmpty() || code.length() > 64) throw new IllegalArgumentException("error.warehouse.code_alias_invalid|" + code);
        CodeType type;
        try { type = CodeType.valueOf(enums.code(WhExcelEnums.CODE_TYPE, d.getCodeType(), "SUPPLIER", "BARCODE").toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("error.warehouse.code_alias_invalid|" + code); }
        String supplier = ItemRules.optionalText(d.getSupplier(), 120, "error.warehouse.code_alias_invalid|" + code);
        if (type == CodeType.SUPPLIER && supplier == null) throw new IllegalArgumentException("error.warehouse.supplier_required|" + code);
        if (type == CodeType.BARCODE) supplier = null;
        String note = ItemRules.optionalText(d.getNote(), 255, "error.warehouse.code_alias_invalid|" + code);
        String key = ItemRules.codeKey(type, supplier, code);

        // Mã đang có (của hàng nào, ghi chú gì): trong CSDL hoặc vừa thêm ở dòng trước của file
        Long ownerId = null; String curNote = null; boolean persisted = false;
        Long[] mem = seen.get(key);
        if (mem != null) { ownerId = mem[0]; curNote = noteOf.get(key); }
        else {
            List<Map<String, Object>> found = jdbc.queryForList("SELECT item_id, note FROM wh_item_codes WHERE company_id = ? AND uniq_key = ?", companyId,
                type + "|" + (type == CodeType.BARCODE ? "" : (supplier == null ? "" : supplier)) + "|" + code);
            if (!found.isEmpty()) { ownerId = ((Number) found.get(0).get("item_id")).longValue(); curNote = (String) found.get(0).get("note"); persisted = true; }
        }
        if (ownerId != null && ownerId != itemId) throw new IllegalArgumentException("error.warehouse.code_alias_exists|" + code);
        boolean exists = ownerId != null;
        ImportCommand cmd = rw.command();
        if (cmd == ImportCommand.CREATE && exists) throw new IllegalArgumentException("error.warehouse.code_alias_exists|" + code);
        if (cmd == ImportCommand.UPDATE && !exists) throw new IllegalArgumentException("error.warehouse.code_alias_invalid|" + code);

        String uniqSupplier = type == CodeType.BARCODE ? "" : supplier;
        if (cmd == ImportCommand.DELETE) {
            if (!exists) return SheetImportResult.RowResult.skip(n);
            if (!dryRun) jdbc.update("DELETE FROM wh_item_codes WHERE company_id = ? AND item_id = ? AND code_type = ? AND code = ? AND COALESCE(supplier, '') = ?", companyId, itemId, type.name(), code, uniqSupplier);
            seen.remove(key); noteOf.remove(key);
            return SheetImportResult.RowResult.ok(n);
        }
        if (!exists) {
            if (!dryRun) jdbc.update("INSERT INTO wh_item_codes (company_id, item_id, code_type, code, supplier, note, search_text) VALUES (?, ?, ?, ?, ?, ?, ?)",
                companyId, itemId, type.name(), code, supplier, note, SearchText.of(200, code, supplier));
            seen.put(key, new Long[]{itemId, 0L}); noteOf.put(key, note);
            return SheetImportResult.RowResult.ok(n);
        }
        if (same(curNote, note)) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        if (!dryRun) jdbc.update("UPDATE wh_item_codes SET note = ? WHERE company_id = ? AND item_id = ? AND code_type = ? AND code = ? AND COALESCE(supplier, '') = ?", note, companyId, itemId, type.name(), code, uniqSupplier);
        seen.put(key, new Long[]{itemId, persisted ? 1L : 0L}); noteOf.put(key, note);
        return SheetImportResult.RowResult.of(n, "OK", "note");
    }
}
