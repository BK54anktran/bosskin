package com.bosskin.service.descriptor;

import com.bosskin.entity.item.ItemKind;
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

import java.math.BigDecimal;
import java.util.*;

import static com.bosskin.service.descriptor.WhImportKit.*;

/**
 * Excel định mức vật tư (loại {@code wh_bom}): mỗi dòng = một vật tư trong định mức của một sản phẩm (mã sản phẩm, mã vật tư, số lượng cho 1 sản phẩm, ghi chú).
 * Cùng quy tắc như màn hình: sản phẩm là PRODUCT, thành phần là ITEM, số lượng > 0, không trùng vật tư; sản phẩm đang có tồn mà tắt "Có tồn riêng" thì chưa thêm định mức được.
 * MERGE thêm hoặc sửa số lượng của đúng cặp (sản phẩm, vật tư); DELETE bỏ cặp đó. Nhập lại file vừa xuất = "không đổi".
 */
@Component
@Order(165)
@RequiredArgsConstructor
public class BomDescriptor implements ExcelEntityDescriptor<BomDescriptor.Row> {

    private final JdbcTemplate jdbc;

    @Data
    public static class Row {
        private String product, component, productName, componentName, quantity, note;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_bom.list"; }
    @Override public String type() { return "wh_bom"; }
    @Override public Row newRow() { return new Row(); }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.whBom.product", Row::getProduct, Row::setProduct),
            ExcelColumn.readOnlyI18n("excel.col.whBom.productName", Row::getProductName),
            ExcelColumn.ofI18n("excel.col.whBom.component", Row::getComponent, Row::setComponent),
            ExcelColumn.readOnlyI18n("excel.col.whBom.componentName", Row::getComponentName),
            ExcelColumn.ofI18n("excel.col.whBom.quantity", Row::getQuantity, Row::setQuantity),
            ExcelColumn.ofI18n("excel.col.whBom.note", Row::getNote, Row::setNote));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        return jdbc.query("SELECT p.code, p.name, c.code, c.name, b.quantity, b.note FROM wh_bom_lines b "
                + "JOIN wh_items p ON p.id = b.product_id AND p.deleted = 0 JOIN wh_items c ON c.id = b.item_id AND c.deleted = 0 "
                + "WHERE b.company_id = ? ORDER BY p.code, b.id",
            (rs, n) -> {
                Row r = new Row();
                r.setProduct(rs.getString(1)); r.setProductName(rs.getString(2)); r.setComponent(rs.getString(3)); r.setComponentName(rs.getString(4));
                r.setQuantity(num(rs.getBigDecimal(5))); r.setNote(rs.getString(6));
                return r;
            }, companyId);
    }

    @Override
    public String getIdentifier(Row row) { return trim(row.getProduct()).toUpperCase(Locale.ROOT) + " / " + trim(row.getComponent()).toUpperCase(Locale.ROOT); }

    private record ItemInfo(long id, String code, ItemKind kind, boolean ownStock, boolean hasMinStock) {}

    /** Định mức hiện có của một sản phẩm trong lượt nhập (kể cả dòng vừa thêm ở dòng trước, để xem trước đúng). */
    private static final class State {
        final Map<Long, BigDecimal> qty = new LinkedHashMap<>();
        final Map<Long, String> note = new HashMap<>();
        boolean hadBom;
    }

    private ItemInfo item(Long companyId, String code) {
        List<ItemInfo> l = jdbc.query("SELECT id, code, kind, own_stock, min_stock IS NOT NULL FROM wh_items WHERE company_id = ? AND code = ? AND deleted = 0",
            (rs, n) -> new ItemInfo(rs.getLong(1), rs.getString(2), ItemKind.valueOf(rs.getString(3)), rs.getBoolean(4), rs.getBoolean(5)), companyId, code);
        return l.isEmpty() ? null : l.get(0);
    }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        Map<Long, State> states = new HashMap<>();
        List<SheetImportResult.RowResult> out = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            if (rw.command() == null) { out.add(SheetImportResult.RowResult.skip(rw.rowNum())); continue; }
            try { out.add(one(companyId, rw, states, dryRun)); }
            catch (Exception e) { out.add(SheetImportResult.RowResult.error(rw.rowNum(), e.getMessage())); }
        }
        return out;
    }

    private SheetImportResult.RowResult one(Long companyId, RowWithCommand<Row> rw, Map<Long, State> states, boolean dryRun) {
        int n = rw.rowNum();
        Row d = rw.data();
        String pCode = trim(d.getProduct()).toUpperCase(Locale.ROOT), cCode = trim(d.getComponent()).toUpperCase(Locale.ROOT);
        if (pCode.isEmpty() || cCode.isEmpty()) throw new IllegalArgumentException("error.warehouse.item_not_found|" + (pCode.isEmpty() ? cCode : pCode));
        ItemInfo p = item(companyId, pCode);
        if (p == null) throw new IllegalArgumentException("error.warehouse.item_not_found|" + pCode);
        if (p.kind() != ItemKind.PRODUCT) throw new IllegalArgumentException("error.warehouse.bom_not_product");
        ItemInfo c = item(companyId, cCode);
        if (c == null) throw new IllegalArgumentException("error.warehouse.item_not_found|" + cCode);
        if (c.kind() != ItemKind.ITEM) throw new IllegalArgumentException("error.warehouse.bom_component_not_item|" + c.code());

        State st = states.computeIfAbsent(p.id(), id -> {
            State s = new State();
            jdbc.query("SELECT item_id, quantity, note FROM wh_bom_lines WHERE product_id = ? ORDER BY id", rs -> { s.qty.put(rs.getLong(1), rs.getBigDecimal(2)); s.note.put(rs.getLong(1), rs.getString(3)); }, p.id());
            s.hadBom = !s.qty.isEmpty();
            return s;
        });
        boolean exists = st.qty.containsKey(c.id());
        ImportCommand cmd = rw.command();
        if (cmd == ImportCommand.CREATE && exists) throw new IllegalArgumentException("error.warehouse.bom_duplicate|" + c.code());
        if (cmd == ImportCommand.UPDATE && !exists) throw new IllegalArgumentException("error.warehouse.item_not_found|" + c.code());

        if (cmd == ImportCommand.DELETE) {
            if (!exists) return SheetImportResult.RowResult.skip(n);
            if (!dryRun) jdbc.update("DELETE FROM wh_bom_lines WHERE product_id = ? AND item_id = ?", p.id(), c.id());
            st.qty.remove(c.id()); st.note.remove(c.id());
            return SheetImportResult.RowResult.ok(n);
        }
        BigDecimal qty = decimal(d.getQuantity(), "error.warehouse.quantity_invalid");
        if (qty == null && exists) qty = st.qty.get(c.id());
        if (qty == null || qty.signum() <= 0) throw new IllegalArgumentException("error.warehouse.quantity_invalid");
        String note = com.bosskin.service.item.ItemRules.optionalText(d.getNote(), 255, "error.warehouse.note_invalid");

        if (!exists) {
            if (!st.hadBom && st.qty.isEmpty() && !p.ownStock()
                && Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_stock_balances WHERE item_id = ? AND quantity <> 0)", Boolean.class, p.id()))) {
                throw new IllegalArgumentException("error.warehouse.bom_has_stock|" + p.code());
            }
            if (!dryRun) {
                jdbc.update("INSERT INTO wh_bom_lines (company_id, product_id, item_id, quantity, note) VALUES (?, ?, ?, ?, ?)", companyId, p.id(), c.id(), qty, note);
                if (st.qty.isEmpty() && !p.ownStock() && p.hasMinStock()) jdbc.update("UPDATE wh_items SET min_stock = NULL WHERE id = ?", p.id());   // sản phẩm có định mức không có tồn riêng: mức tối thiểu vô nghĩa
            }
            st.qty.put(c.id(), qty); st.note.put(c.id(), note);
            return SheetImportResult.RowResult.ok(n);
        }
        List<String> diff = new ArrayList<>();
        if (!same(st.qty.get(c.id()), qty)) diff.add("quantity");
        if (!same(st.note.get(c.id()), note)) diff.add("note");
        if (diff.isEmpty()) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        if (!dryRun) jdbc.update("UPDATE wh_bom_lines SET quantity = ?, note = ? WHERE product_id = ? AND item_id = ?", qty, note, p.id(), c.id());
        st.qty.put(c.id(), qty); st.note.put(c.id(), note);
        return SheetImportResult.RowResult.of(n, "OK", String.join(", ", diff));
    }
}
