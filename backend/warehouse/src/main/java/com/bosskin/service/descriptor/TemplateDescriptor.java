package com.bosskin.service.descriptor;

import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.VoucherTemplate;
import com.bosskin.repository.voucher.VoucherTemplateRepository;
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
 * Excel mẫu phiếu (loại {@code wh_template}): mã, tên, loại phiếu, mô tả, thứ tự, dùng. Trường tuỳ chọn của mẫu sửa ở màn hình; hàng của mẫu ở loại {@code wh_template_item}.
 * Cùng quy tắc như màn hình: mã duy nhất theo công ty; đã có phiếu dùng mẫu thì khoá loại phiếu; đổi sang nhập / chuyển / tồn thì hàng của mẫu không được có sản phẩm định mức chưa bật "Có tồn riêng".
 * Nhập lại file vừa xuất = "không đổi". Xoá mềm bằng lệnh DELETE.
 */
@Component
@Order(168)
@RequiredArgsConstructor
public class TemplateDescriptor implements ExcelEntityDescriptor<TemplateDescriptor.Row> {

    private final JdbcTemplate jdbc;
    private final VoucherTemplateRepository templates;
    private final WhExcelEnums enums;

    @Data
    public static class Row {
        private String code, name, docType, description, sortOrder, active;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_template.list"; }
    @Override public String type() { return "wh_template"; }
    @Override public Row newRow() { return new Row(); }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.whTemplate.code", Row::getCode, Row::setCode),
            ExcelColumn.ofI18n("excel.col.whTemplate.name", Row::getName, Row::setName),
            ExcelColumn.ofI18n("excel.col.whTemplate.docType", Row::getDocType, Row::setDocType),
            ExcelColumn.ofI18n("excel.col.whTemplate.description", Row::getDescription, Row::setDescription),
            ExcelColumn.ofI18n("excel.col.whTemplate.sortOrder", Row::getSortOrder, Row::setSortOrder),
            ExcelColumn.ofI18n("excel.col.whTemplate.active", Row::getActive, Row::setActive));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        return jdbc.query("SELECT code, name, doc_type, description, sort_order, active FROM wh_voucher_templates WHERE company_id = ? AND deleted = 0 ORDER BY sort_order, name, id",
            (rs, n) -> {
                Row r = new Row();
                r.setCode(rs.getString(1)); r.setName(rs.getString(2)); r.setDocType(enums.label(WhExcelEnums.DOC_TYPE, rs.getString(3))); r.setDescription(rs.getString(4));
                r.setSortOrder(String.valueOf(rs.getInt(5))); r.setActive(rs.getBoolean(6) ? "1" : "0");
                return r;
            }, companyId);
    }

    @Override public String getIdentifier(Row row) { return trim(row.getCode()).toUpperCase(Locale.ROOT); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        Set<String> seen = new HashSet<>();   // mã tạo mới trong cùng file: xem trước phải coi là đã có
        List<SheetImportResult.RowResult> out = new ArrayList<>();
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
        String code = ItemRules.normalizeCode(d.getCode(), "error.warehouse.template_code_invalid");
        VoucherTemplate cur = templates.findByCompanyIdAndCode(companyId, code).orElse(null);
        boolean exists = cur != null || seen.contains(code);
        ImportCommand cmd = rw.command();
        if (cmd == ImportCommand.CREATE && exists) throw new IllegalArgumentException("error.warehouse.template_code_exists|" + code);
        if (cmd == ImportCommand.UPDATE && !exists) throw new IllegalArgumentException("error.warehouse.template_not_found");
        if (cmd == ImportCommand.DELETE) {
            if (cur == null) return SheetImportResult.RowResult.skip(n);
            if (!dryRun) templates.delete(cur);
            return SheetImportResult.RowResult.ok(n);
        }
        String name = trim(d.getName());
        if (name.isEmpty() || name.length() > 120) throw new IllegalArgumentException("error.warehouse.template_name_invalid");
        DocType docType = null;
        if (!trim(d.getDocType()).isEmpty()) {
            try { docType = DocType.valueOf(enums.code(WhExcelEnums.DOC_TYPE, d.getDocType(), "RECEIPT", "ISSUE", "TRANSFER", "COUNT").toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("error.warehouse.template_doc_type_invalid"); }
        }
        String desc = ItemRules.optionalText(d.getDescription(), 255, "error.warehouse.template_description_too_long");
        Integer order = null;
        if (!trim(d.getSortOrder()).isEmpty()) {
            try { order = (int) Math.round(Double.parseDouble(trim(d.getSortOrder()).replace(',', '.'))); }
            catch (NumberFormatException e) { throw new IllegalArgumentException("error.warehouse.template_sort_order_invalid"); }
        }
        Boolean active = flag(d.getActive(), "error.warehouse.item_active_invalid");

        if (cur == null) {
            if (docType == null) throw new IllegalArgumentException("error.warehouse.template_doc_type_required");
            seen.add(code);
            if (!dryRun) templates.save(VoucherTemplate.builder().companyId(companyId).code(code).name(name).docType(docType).description(desc)
                .sortOrder(order == null ? 0 : order).active(active == null || active).build());
            return SheetImportResult.RowResult.ok(n);
        }
        List<String> diff = new ArrayList<>();
        if (!same(cur.getName(), name)) diff.add("name");
        if (docType != null && docType != cur.getDocType()) {
            Integer used = jdbc.queryForObject("SELECT COUNT(*) FROM wh_documents WHERE template_id = ? AND deleted = 0", Integer.class, cur.getId());
            if (used != null && used > 0) throw new IllegalArgumentException("error.warehouse.template_doc_type_locked");
            if (docType != DocType.ISSUE) {
                List<String> bad = jdbc.queryForList("SELECT i.code FROM wh_template_items ti JOIN wh_items i ON i.id = ti.item_id AND i.deleted = 0 WHERE ti.template_id = ? AND i.own_stock = 0 "
                    + "AND EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id) LIMIT 1", String.class, cur.getId());
                if (!bad.isEmpty()) throw new IllegalArgumentException("error.warehouse.bom_product_no_stock|" + bad.get(0));
            }
            diff.add("docType");
        }
        if (!same(cur.getDescription(), desc)) diff.add("description");
        if (order != null && order != cur.getSortOrder()) diff.add("sortOrder");
        if (active != null && active != cur.isActive()) diff.add("active");
        if (diff.isEmpty()) return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        if (!dryRun) {
            cur.setName(name);
            if (docType != null) cur.setDocType(docType);
            cur.setDescription(desc);
            if (order != null) cur.setSortOrder(order);
            if (active != null) cur.setActive(active);
            templates.save(cur);
        }
        return SheetImportResult.RowResult.of(n, "OK", String.join(", ", diff));
    }
}
