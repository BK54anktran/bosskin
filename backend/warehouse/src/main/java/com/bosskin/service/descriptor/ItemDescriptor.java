package com.bosskin.service.descriptor;

import com.bosskin.entity.item.Item;
import com.bosskin.entity.item.ItemKind;
import com.bosskin.repository.item.ItemRepository;
import com.bosskin.service.item.ItemRules;
import com.bosskin.util.*;
import com.bosskin.util.ExcelEntityDescriptor.RowWithCommand;
import com.bosskin.core.SearchText;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

import static com.bosskin.service.descriptor.WhImportKit.*;

/**
 * Excel hàng hoá (loại {@code wh_item}): mã, tên, đơn vị, loại, nhóm, tồn tối thiểu, giá nhập, mô tả, dùng, có tồn riêng (chỉ sản phẩm).
 * Mã phụ và định mức BOM có ở hai loại riêng {@code wh_item_code} và {@code wh_bom}. Mã không đổi sau khi tạo; đổi loại hàng đã phát sinh bị khoá như ở màn hình.
 * Nhập lại file vừa xuất = "không đổi". Xoá qua Excel không hỗ trợ (ngừng dùng bằng cột Dùng = 0).
 */
@Component
@Order(160)
@RequiredArgsConstructor
public class ItemDescriptor implements ExcelEntityDescriptor<ItemDescriptor.Row> {

    private final JdbcTemplate jdbc;
    private final ItemRepository items;
    private final WhExcelEnums enums;

    @Data
    public static class Row {
        private String code, name, unit, kind, itemGroup, minStock, purchasePrice, description, active, ownStock;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_item.list"; }
    @Override public String type() { return "wh_item"; }
    @Override public Row newRow() { return new Row(); }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.whItem.code", Row::getCode, Row::setCode),
            ExcelColumn.ofI18n("excel.col.whItem.name", Row::getName, Row::setName),
            ExcelColumn.ofI18n("excel.col.whItem.unit", Row::getUnit, Row::setUnit),
            ExcelColumn.ofI18n("excel.col.whItem.kind", Row::getKind, Row::setKind),
            ExcelColumn.ofI18n("excel.col.whItem.itemGroup", Row::getItemGroup, Row::setItemGroup),
            ExcelColumn.ofI18n("excel.col.whItem.minStock", Row::getMinStock, Row::setMinStock),
            ExcelColumn.ofI18n("excel.col.whItem.purchasePrice", Row::getPurchasePrice, Row::setPurchasePrice),
            ExcelColumn.ofI18n("excel.col.whItem.description", Row::getDescription, Row::setDescription),
            ExcelColumn.ofI18n("excel.col.whItem.active", Row::getActive, Row::setActive),
            ExcelColumn.ofI18n("excel.col.whItem.ownStock", Row::getOwnStock, Row::setOwnStock));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        return jdbc.query("SELECT code, name, unit, kind, item_group, min_stock, purchase_price, description, active, own_stock FROM wh_items WHERE company_id = ? AND deleted = 0 ORDER BY kind DESC, code",
            (rs, n) -> {
                Row r = new Row();
                r.setCode(rs.getString(1)); r.setName(rs.getString(2)); r.setUnit(rs.getString(3)); r.setKind(enums.label(WhExcelEnums.ITEM_KIND, rs.getString(4))); r.setItemGroup(rs.getString(5));
                r.setMinStock(num(rs.getBigDecimal(6))); r.setPurchasePrice(num(rs.getBigDecimal(7))); r.setDescription(rs.getString(8)); r.setActive(rs.getBoolean(9) ? "1" : "0");
                r.setOwnStock(rs.getBoolean(10) ? "1" : "0");
                return r;
            }, companyId);
    }

    @Override public String getIdentifier(Row row) { return trim(row.getCode()).toUpperCase(Locale.ROOT); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        List<SheetImportResult.RowResult> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();   // mã tạo mới trong cùng file: xem trước phải coi là đã có
        for (RowWithCommand<Row> rw : rows) {
            if (rw.command() == null) { out.add(SheetImportResult.RowResult.skip(rw.rowNum())); continue; }
            try { out.add(one(companyId, rw, seen, dryRun)); }
            catch (Exception e) { out.add(SheetImportResult.RowResult.error(rw.rowNum(), e.getMessage())); }
        }
        return out;
    }

    private SheetImportResult.RowResult one(Long companyId, RowWithCommand<Row> rw, Set<String> seen, boolean dryRun) {
        int n = rw.rowNum();
        Row d = rw.data();
        if (rw.command() == ImportCommand.DELETE) return unsupported(n);
        String code = ItemRules.normalizeCode(d.getCode(), "error.warehouse.item_code_invalid");
        Item cur = items.findByCompanyIdAndCode(companyId, code).orElse(null);
        boolean exists = cur != null || seen.contains(code);
        SheetImportResult.RowResult bad = checkCommand(n, rw.command(), exists, code);
        if (bad != null) return bad;

        String name = ItemRules.requireText(d.getName(), 150, "error.warehouse.item_name_required");
        String unit = ItemRules.requireText(d.getUnit(), 20, "error.warehouse.item_unit_required");
        ItemKind kind = null;
        if (!trim(d.getKind()).isEmpty()) {
            try { kind = ItemKind.valueOf(enums.code(WhExcelEnums.ITEM_KIND, d.getKind(), "PRODUCT", "ITEM").toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("error.warehouse.item_kind_required"); }
        }
        String group = ItemRules.optionalText(d.getItemGroup(), 60, "error.warehouse.item_group_invalid");
        BigDecimal min = ItemRules.nonNegative(decimal(d.getMinStock(), "error.warehouse.quantity_invalid"), "error.warehouse.quantity_invalid");
        BigDecimal price = ItemRules.nonNegative(decimal(d.getPurchasePrice(), "error.warehouse.price_invalid"), "error.warehouse.price_invalid");
        String desc = ItemRules.optionalText(d.getDescription(), 255, "error.warehouse.item_description_invalid");
        Boolean active = flag(d.getActive(), "error.warehouse.item_active_invalid");
        Boolean own = flag(d.getOwnStock(), "error.warehouse.item_active_invalid");

        if (cur == null) {
            if (kind == null) throw new IllegalArgumentException("error.warehouse.item_kind_required");
            seen.add(code);
            if (!dryRun) {
                Item it = Item.builder().companyId(companyId).code(code).name(name).unit(unit).kind(kind).itemGroup(group).minStock(min).purchasePrice(price).description(desc).active(active == null || active).ownStock(own != null && own && kind == ItemKind.PRODUCT).build();
                it.setSearchText(SearchText.of(300, code, name));
                items.save(it);
            }
            return SheetImportResult.RowResult.ok(n);
        }
        List<String> diff = new ArrayList<>();
        if (!same(cur.getName(), name)) diff.add("name");
        if (!same(cur.getUnit(), unit)) diff.add("unit");
        if (kind != null && kind != cur.getKind()) {
            boolean locked = Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_bom_lines WHERE product_id = ? OR item_id = ?) OR EXISTS (SELECT 1 FROM wh_stock_movements WHERE item_id = ?) OR EXISTS (SELECT 1 FROM wh_document_lines WHERE item_id = ?) OR EXISTS (SELECT 1 FROM wh_template_items WHERE item_id = ?)", Boolean.class, cur.getId(), cur.getId(), cur.getId(), cur.getId(), cur.getId()));
            if (locked) throw new IllegalArgumentException("error.warehouse.item_kind_locked");
            diff.add("kind");
        }
        if (!same(cur.getItemGroup(), group)) diff.add("itemGroup");
        if (!same(cur.getMinStock(), min)) diff.add("minStock");
        if (!same(cur.getPurchasePrice(), price)) diff.add("purchasePrice");
        if (!same(cur.getDescription(), desc)) diff.add("description");
        if (active != null && active != cur.isActive()) diff.add("active");
        boolean wantOwn = own != null && own && (kind == null ? cur.getKind() : kind) == ItemKind.PRODUCT;
        if (own != null && wantOwn != cur.isOwnStock()) {
            if (!wantOwn && Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_stock_balances WHERE item_id = ? AND quantity <> 0)", Boolean.class, cur.getId()))) {
                throw new IllegalArgumentException("error.warehouse.bom_own_stock_nonzero|" + cur.getCode());
            }
            diff.add("ownStock");
        }
        if (diff.isEmpty()) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        if (!dryRun) {
            cur.setName(name); cur.setUnit(unit);
            if (kind != null) cur.setKind(kind);
            cur.setItemGroup(group); cur.setMinStock(min); cur.setPurchasePrice(price); cur.setDescription(desc);
            if (active != null) cur.setActive(active);
            if (own != null) cur.setOwnStock(wantOwn);
            cur.setSearchText(SearchText.of(300, cur.getCode(), name));
            items.save(cur);
        }
        return SheetImportResult.RowResult.of(n, "OK", String.join(", ", diff));
    }
}
