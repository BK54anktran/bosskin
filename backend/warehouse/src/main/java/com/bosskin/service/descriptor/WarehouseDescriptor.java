package com.bosskin.service.descriptor;

import com.bosskin.entity.warehouse.Warehouse;
import com.bosskin.entity.warehouse.WarehouseType;
import com.bosskin.repository.warehouse.WarehouseRepository;
import com.bosskin.repository.warehouse.WarehouseTypeRepository;
import com.bosskin.service.item.ItemRules;
import com.bosskin.util.*;
import com.bosskin.util.ExcelEntityDescriptor.RowWithCommand;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.bosskin.service.descriptor.WhImportKit.*;

/**
 * Excel kho (loại {@code wh_warehouse}): mã, tên, địa chỉ, mã loại kho, ghi chú, dùng. Loại kho phải có sẵn (tạo ở màn hình).
 * Gán người vào kho làm ở màn hình. Xoá qua Excel không hỗ trợ (ngừng dùng bằng cột Dùng = 0).
 */
@Component
@Order(165)
@RequiredArgsConstructor
public class WarehouseDescriptor implements ExcelEntityDescriptor<WarehouseDescriptor.Row> {

    private final JdbcTemplate jdbc;
    private final WarehouseRepository warehouses;
    private final WarehouseTypeRepository types;

    @Data
    public static class Row {
        private String code, name, address, typeCode, typeName, note, active;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_warehouse.list"; }
    @Override public String type() { return "wh_warehouse"; }
    @Override public Row newRow() { return new Row(); }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.whWarehouse.code", Row::getCode, Row::setCode),
            ExcelColumn.ofI18n("excel.col.whWarehouse.name", Row::getName, Row::setName),
            ExcelColumn.ofI18n("excel.col.whWarehouse.address", Row::getAddress, Row::setAddress),
            ExcelColumn.ofI18n("excel.col.whWarehouse.typeCode", Row::getTypeCode, Row::setTypeCode),
            ExcelColumn.readOnlyI18n("excel.col.whWarehouse.typeName", Row::getTypeName),
            ExcelColumn.ofI18n("excel.col.whWarehouse.note", Row::getNote, Row::setNote),
            ExcelColumn.ofI18n("excel.col.whWarehouse.active", Row::getActive, Row::setActive));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        return jdbc.query("SELECT w.code, w.name, w.address, t.code, t.name, w.note, w.active FROM wh_warehouses w LEFT JOIN wh_warehouse_types t ON t.id = w.type_id AND t.deleted = 0 WHERE w.company_id = ? AND w.deleted = 0 ORDER BY w.code",
            (rs, n) -> {
                Row r = new Row();
                r.setCode(rs.getString(1)); r.setName(rs.getString(2)); r.setAddress(rs.getString(3)); r.setTypeCode(rs.getString(4)); r.setTypeName(rs.getString(5)); r.setNote(rs.getString(6)); r.setActive(rs.getBoolean(7) ? "1" : "0");
                return r;
            }, companyId);
    }

    @Override public String getIdentifier(Row row) { return trim(row.getCode()).toUpperCase(Locale.ROOT); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        List<SheetImportResult.RowResult> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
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
        String code = ItemRules.normalizeCode(d.getCode(), "error.warehouse.warehouse_code_invalid");
        Warehouse cur = warehouses.findByCompanyIdAndCode(companyId, code).orElse(null);
        boolean exists = cur != null || seen.contains(code);
        if (rw.command() == ImportCommand.CREATE && exists) return SheetImportResult.RowResult.error(n, "error.warehouse.warehouse_code_exists|" + code);
        if (rw.command() == ImportCommand.UPDATE && !exists) return SheetImportResult.RowResult.error(n, "error.warehouse.warehouse_not_found");

        String name = ItemRules.requireText(d.getName(), 150, "error.warehouse.warehouse_name_required");
        String address = ItemRules.optionalText(d.getAddress(), 255, "error.warehouse.warehouse_address_invalid");
        String note = ItemRules.optionalText(d.getNote(), 255, "error.warehouse.warehouse_note_invalid");
        Boolean active = flag(d.getActive(), "error.warehouse.item_active_invalid");
        Long typeId = null;
        String typeCode = blankToNull(d.getTypeCode());
        if (typeCode != null) {
            WarehouseType t = types.findByCompanyIdAndCode(companyId, typeCode.toUpperCase(Locale.ROOT)).orElse(null);
            if (t == null) throw new IllegalArgumentException("error.warehouse.warehouse_type_not_found");
            typeId = t.getId();
        }
        if (cur == null) {
            seen.add(code);
            if (!dryRun) warehouses.save(Warehouse.builder().companyId(companyId).code(code).name(name).address(address).typeId(typeId).note(note).active(active == null || active).build());
            return SheetImportResult.RowResult.ok(n);
        }
        List<String> diff = new ArrayList<>();
        if (!same(cur.getName(), name)) diff.add("name");
        if (!same(cur.getAddress(), address)) diff.add("address");
        if (!Objects.equals(cur.getTypeId(), typeId)) diff.add("type");
        if (!same(cur.getNote(), note)) diff.add("note");
        if (active != null && active != cur.isActive()) diff.add("active");
        if (diff.isEmpty()) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        if (!dryRun) {
            cur.setName(name); cur.setAddress(address); cur.setTypeId(typeId); cur.setNote(note);
            if (active != null) cur.setActive(active);
            warehouses.save(cur);
        }
        return SheetImportResult.RowResult.of(n, "OK", String.join(", ", diff));
    }
}
