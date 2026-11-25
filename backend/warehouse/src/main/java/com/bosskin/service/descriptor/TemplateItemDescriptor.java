package com.bosskin.service.descriptor;

import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.VoucherTemplate;
import com.bosskin.repository.voucher.VoucherTemplateRepository;
import com.bosskin.service.voucher.template.TemplateItemService;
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

/**
 * Excel hàng của mẫu phiếu (loại {@code wh_template_item}): mỗi dòng = một hàng trong một mẫu (tên mẫu, [loại phiếu], mã hàng, thứ tự).
 * Mẫu phải có sẵn (tạo mẫu ở màn hình); file nạp hàng nghìn mã vào mẫu. Xuất đủ để nhập lại: nhập lại file xuất là "không đổi".
 * Mẫu trùng tên giữa các loại phiếu thì phân biệt bằng cột loại phiếu (RECEIPT | ISSUE | TRANSFER | COUNT).
 * Không gọi hàm {@code @Transactional} có thể ném lỗi ở đây (giao dịch tham gia sẽ rollback-only dù đã bắt lỗi): dùng planAdd + insertFresh.
 */
@Component
@Order(170)
@RequiredArgsConstructor
public class TemplateItemDescriptor implements ExcelEntityDescriptor<TemplateItemDescriptor.Row> {

    private final JdbcTemplate jdbc;
    private final VoucherTemplateRepository templates;
    private final TemplateItemService itemService;

    @Data
    public static class Row {
        private String template;
        private String docType;
        private String itemCode;
        private String itemName;
        private String sortOrder;
    }

    @Override public String sheetKey() { return "excel.sheet.wh_template_item.list"; }
    @Override public String type() { return "wh_template_item"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.whTemplateItem.template", Row::getTemplate, Row::setTemplate),
            ExcelColumn.ofI18n("excel.col.whTemplateItem.docType", Row::getDocType, Row::setDocType),
            ExcelColumn.ofI18n("excel.col.whTemplateItem.itemCode", Row::getItemCode, Row::setItemCode),
            ExcelColumn.readOnlyI18n("excel.col.whTemplateItem.itemName", Row::getItemName),
            ExcelColumn.ofI18n("excel.col.whTemplateItem.sortOrder", Row::getSortOrder, Row::setSortOrder));
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        return jdbc.query(
            "SELECT t.name, t.doc_type, i.code, i.name, ti.sort_order FROM wh_template_items ti "
                + "JOIN wh_voucher_templates t ON t.id = ti.template_id AND t.deleted = 0 "
                + "JOIN wh_items i ON i.id = ti.item_id AND i.deleted = 0 "
                + "WHERE t.company_id = ? ORDER BY t.sort_order, t.name, t.id, ti.sort_order, ti.item_id",
            (rs, n) -> {
                Row r = new Row();
                r.setTemplate(rs.getString(1));
                r.setDocType(rs.getString(2));
                r.setItemCode(rs.getString(3));
                r.setItemName(rs.getString(4));
                r.setSortOrder(String.valueOf(rs.getInt(5)));
                return r;
            }, companyId);
    }

    @Override
    public String getIdentifier(Row row) {
        return (row.getTemplate() == null ? "" : row.getTemplate().trim()) + " / "
            + (row.getItemCode() == null ? "" : row.getItemCode().trim().toUpperCase(Locale.ROOT));
    }

    /** Trạng thái một mẫu trong lượt nhập: hàng đang có (kể cả hàng vừa thêm ở dòng trước, để xem trước đúng) và thứ tự. */
    private static final class State {
        final VoucherTemplate template;
        final Map<Long, Integer> orderOf = new LinkedHashMap<>();
        int next;
        State(VoucherTemplate t) { this.template = t; }
    }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        Map<String, List<VoucherTemplate>> byName = new HashMap<>();
        for (VoucherTemplate t : templates.findByCompanyIdOrderBySortOrderAscNameAsc(companyId)) {
            byName.computeIfAbsent(t.getName().trim().toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(t);
        }
        Map<Long, State> states = new HashMap<>();
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            try {
                if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                results.add(importOne(companyId, rw, byName, states, dryRun));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(n, e.getMessage()));
            }
        }
        return results;
    }

    private SheetImportResult.RowResult importOne(Long companyId, RowWithCommand<Row> rw, Map<String, List<VoucherTemplate>> byName,
                                                  Map<Long, State> states, boolean dryRun) {
        int n = rw.rowNum();
        Row d = rw.data();
        String tplName = d.getTemplate() == null ? "" : d.getTemplate().trim();
        String code = d.getItemCode() == null ? "" : d.getItemCode().trim().toUpperCase(Locale.ROOT);
        if (tplName.isEmpty()) return SheetImportResult.RowResult.error(n, "error.warehouse.template_name_invalid");
        if (code.isEmpty()) return SheetImportResult.RowResult.error(n, "error.warehouse.template_item_code_required");

        DocType wanted = null;
        if (d.getDocType() != null && !d.getDocType().isBlank()) {
            try { wanted = DocType.valueOf(d.getDocType().trim().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { return SheetImportResult.RowResult.error(n, "error.warehouse.template_doc_type_invalid"); }
        }
        List<VoucherTemplate> candidates = new ArrayList<>(byName.getOrDefault(tplName.toLowerCase(Locale.ROOT), List.of()));
        if (wanted != null) { DocType w = wanted; candidates.removeIf(t -> t.getDocType() != w); }
        if (candidates.isEmpty()) return SheetImportResult.RowResult.error(n, "error.warehouse.template_not_found");
        if (candidates.size() > 1) return SheetImportResult.RowResult.error(n, "error.warehouse.template_ambiguous|" + tplName);
        VoucherTemplate t = candidates.get(0);
        State st = states.computeIfAbsent(t.getId(), id -> load(t));

        Integer order = null;
        if (d.getSortOrder() != null && !d.getSortOrder().isBlank()) {
            try { order = (int) Math.round(Double.parseDouble(d.getSortOrder().trim().replace(',', '.'))); }
            catch (NumberFormatException e) { return SheetImportResult.RowResult.error(n, "error.warehouse.template_sort_order_invalid"); }
        }
        Long itemId = itemService.findActiveItemId(companyId, code);
        ImportCommand cmd = rw.command();

        if (cmd == ImportCommand.DELETE) {
            if (itemId == null || !st.orderOf.containsKey(itemId)) return SheetImportResult.RowResult.skip(n);
            if (!dryRun) itemService.removeItems(t.getId(), List.of(itemId));
            st.orderOf.remove(itemId);
            return SheetImportResult.RowResult.ok(n);
        }
        if (itemId == null) return SheetImportResult.RowResult.error(n, "error.warehouse.template_item_invalid|" + code);
        boolean exists = st.orderOf.containsKey(itemId);
        if (cmd == ImportCommand.CREATE && exists) return SheetImportResult.RowResult.error(n, "error.warehouse.template_item_exists|" + code);
        if (cmd == ImportCommand.UPDATE && !exists) return SheetImportResult.RowResult.error(n, "error.warehouse.template_item_missing|" + code);

        if (!exists) {
            TemplateItemService.AddPlan plan = itemService.planAdd(companyId, t, List.of(itemId));
            int use = order != null ? order : st.next;
            if (!dryRun) itemService.insertFresh(companyId, t.getId(), plan.fresh(), use);
            st.orderOf.put(itemId, use);
            st.next = Math.max(st.next, use + 1);
            return SheetImportResult.RowResult.ok(n);
        }
        if (order == null || order.equals(st.orderOf.get(itemId))) {
            return SheetImportResult.RowResult.of(n, "OK", "preview.noChange");
        }
        String diff = "sortOrder: " + st.orderOf.get(itemId) + " → " + order;
        if (!dryRun) itemService.setSortOrder(t.getId(), itemId, order);
        st.orderOf.put(itemId, order);
        st.next = Math.max(st.next, order + 1);
        return SheetImportResult.RowResult.of(n, "OK", diff);
    }

    private State load(VoucherTemplate t) {
        State st = new State(t);
        jdbc.query("SELECT item_id, sort_order FROM wh_template_items WHERE template_id = ?",
            rs -> { st.orderOf.put(rs.getLong(1), rs.getInt(2)); }, t.getId());
        st.next = st.orderOf.values().stream().mapToInt(Integer::intValue).max().orElse(-1) + 1;
        return st;
    }
}
