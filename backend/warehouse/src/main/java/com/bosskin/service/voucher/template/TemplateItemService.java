package com.bosskin.service.voucher.template;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.WhPage;
import com.bosskin.dto.voucher.TemplateDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.VoucherTemplate;
import com.bosskin.repository.voucher.VoucherTemplateRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Hàng có sẵn của mẫu phiếu (bảng wh_template_items): xem phân trang, thêm theo lô (≤ 5.000 / mẫu), bớt, sắp lại thứ tự.
 * Dùng JdbcTemplate cho thao tác hàng loạt (mẫu phiếu đếm có thể hàng nghìn mã). Hàng phải thuộc công ty, còn dùng; mẫu nhập / chuyển / tồn
 * không nhận sản phẩm có định mức BOM (sản phẩm có BOM không có tồn riêng).
 */
@Service
@RequiredArgsConstructor
public class TemplateItemService {

    public static final int MAX_ITEMS = 5000;
    private static final int CHUNK = 500;

    private final JdbcTemplate jdbc;
    private final VoucherTemplateRepository templates;
    private final AuditService audit;
    private final WhAccess access;

    // ── Đọc ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public WhPage<TemplateDTO.ItemRow> page(Long templateId, int page, int size) {
        int s = size <= 0 ? 50 : Math.min(size, 200);
        int p = Math.max(page, 0);
        Long total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM wh_template_items ti JOIN wh_items i ON i.id = ti.item_id AND i.deleted = 0 WHERE ti.template_id = ?",
            Long.class, templateId);
        List<TemplateDTO.ItemRow> rows = jdbc.query(
            "SELECT ti.item_id, i.code, i.name, i.unit, ti.sort_order FROM wh_template_items ti "
                + "JOIN wh_items i ON i.id = ti.item_id AND i.deleted = 0 WHERE ti.template_id = ? "
                + "ORDER BY ti.sort_order, ti.item_id LIMIT ? OFFSET ?",
            (rs, n) -> {
                TemplateDTO.ItemRow r = new TemplateDTO.ItemRow();
                r.setItemId(rs.getLong(1));
                r.setItemCode(rs.getString(2));
                r.setItemName(rs.getString(3));
                r.setUnit(rs.getString(4));
                r.setSortOrder(rs.getInt(5));
                return r;
            }, templateId, s, (long) p * s);
        return WhPage.of(rows, p, s, total == null ? 0 : total);
    }

    // ── Ghi (người dùng) ──────────────────────────────────────────────────

    @Transactional
    public TemplateDTO.AddResult add(User user, Long templateId, List<Long> itemIds) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate t = getOrThrow(user, templateId);
        TemplateDTO.AddResult r = addItems(t.getCompanyId(), t, itemIds);
        audit.log("WH_TEMPLATE_UPDATE").entity("WH_TEMPLATE", templateId)
            .summary(t.getName() + ": thêm " + r.getAdded() + " hàng").save();
        return r;
    }

    @Transactional
    public TemplateDTO.RemoveResult remove(User user, Long templateId, List<Long> itemIds) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate t = getOrThrow(user, templateId);
        TemplateDTO.RemoveResult r = removeItems(templateId, itemIds);
        audit.log("WH_TEMPLATE_UPDATE").entity("WH_TEMPLATE", templateId)
            .summary(t.getName() + ": bớt " + r.getRemoved() + " hàng").save();
        return r;
    }

    @Transactional
    public TemplateDTO.AddResult reorder(User user, Long templateId, List<Long> orderedItemIds) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate t = getOrThrow(user, templateId);
        reorderItems(templateId, orderedItemIds);
        audit.log("WH_TEMPLATE_UPDATE").entity("WH_TEMPLATE", templateId).summary(t.getName() + ": sắp lại thứ tự hàng").save();
        TemplateDTO.AddResult r = new TemplateDTO.AddResult();
        r.setItemCount(count(templateId));
        return r;
    }

    // ── Thao tác theo công ty (dùng chung với Excel) ──────────────────────

    /** Kết quả kiểm trước khi thêm: hàng mới thật sự cần thêm, số hàng bỏ qua (đã có), số hàng đang có trong mẫu. */
    public record AddPlan(List<Long> fresh, int skipped, int existingCount) {}

    /**
     * Kiểm (KHÔNG ghi, KHÔNG gắn giao dịch — dùng được từ vòng nhập Excel bắt lỗi từng dòng mà không làm giao dịch rollback-only):
     * hàng thuộc công ty, còn dùng, BOM theo loại phiếu của mẫu, trần 5.000 hàng / mẫu. Trùng thì bỏ qua.
     */
    public AddPlan planAdd(Long companyId, VoucherTemplate t, List<Long> itemIds) {
        List<Long> ids = distinct(itemIds);
        Set<Long> existing = new HashSet<>(jdbc.queryForList("SELECT item_id FROM wh_template_items WHERE template_id = ?", Long.class, t.getId()));
        if (ids.isEmpty()) return new AddPlan(List.of(), 0, existing.size());
        Map<Long, ItemInfo> info = loadItems(companyId, ids);
        for (Long id : ids) {
            ItemInfo i = info.get(id);
            if (i == null || !i.active) {
                throw WhAccess.bad("error.warehouse.template_item_invalid|" + (i == null ? id : i.code));
            }
        }
        checkBom(t.getDocType(), info.values());
        List<Long> fresh = new ArrayList<>();
        for (Long id : ids) if (!existing.contains(id)) fresh.add(id);
        if (existing.size() + fresh.size() > MAX_ITEMS) throw WhAccess.bad("error.warehouse.template_item_limit");
        return new AddPlan(fresh, ids.size() - fresh.size(), existing.size());
    }

    /** Ghi hàng đã qua {@link #planAdd}; thứ tự nối tiếp cuối mẫu (hoặc bắt đầu từ {@code firstOrder} nếu có). Không ném lỗi nghiệp vụ. */
    public void insertFresh(Long companyId, Long templateId, List<Long> fresh, Integer firstOrder) {
        if (fresh.isEmpty()) return;
        int next;
        if (firstOrder != null) {
            next = firstOrder;
        } else {
            Integer max = jdbc.queryForObject("SELECT COALESCE(MAX(sort_order), -1) FROM wh_template_items WHERE template_id = ?", Integer.class, templateId);
            next = (max == null ? -1 : max) + 1;
        }
        List<Object[]> batch = new ArrayList<>();
        for (Long id : fresh) batch.add(new Object[]{companyId, templateId, id, next++});
        jdbc.batchUpdate("INSERT INTO wh_template_items (company_id, template_id, item_id, sort_order) VALUES (?, ?, ?, ?)", batch);
    }

    /** Thêm theo lô, trùng thì bỏ qua; kiểm hàng thuộc công ty, còn dùng, BOM, trần 5.000. Thứ tự nối tiếp cuối mẫu. */
    @Transactional
    public TemplateDTO.AddResult addItems(Long companyId, VoucherTemplate t, List<Long> itemIds) {
        AddPlan plan = planAdd(companyId, t, itemIds);
        insertFresh(companyId, t.getId(), plan.fresh(), null);
        TemplateDTO.AddResult r = new TemplateDTO.AddResult();
        r.setAdded(plan.fresh().size());
        r.setSkipped(plan.skipped());
        r.setItemCount(plan.existingCount() + plan.fresh().size());
        return r;
    }

    /** Mã hàng → id hàng còn dùng của công ty (chữ hoa); hàng không có / ngừng dùng thì vắng mặt. Dùng cho nhập Excel. */
    public Long findActiveItemId(Long companyId, String code) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM wh_items WHERE company_id = ? AND deleted = 0 AND active = 1 AND code = ?",
            Long.class, companyId, code);
        return ids.isEmpty() ? null : ids.get(0);
    }

    @Transactional
    public TemplateDTO.RemoveResult removeItems(Long templateId, List<Long> itemIds) {
        List<Long> ids = distinct(itemIds);
        int removed = 0;
        for (int from = 0; from < ids.size(); from += CHUNK) {
            List<Long> part = ids.subList(from, Math.min(ids.size(), from + CHUNK));
            List<Object> args = new ArrayList<>();
            args.add(templateId);
            args.addAll(part);
            removed += jdbc.update("DELETE FROM wh_template_items WHERE template_id = ? AND item_id IN (" + marks(part.size()) + ")", args.toArray());
        }
        TemplateDTO.RemoveResult r = new TemplateDTO.RemoveResult();
        r.setRemoved(removed);
        r.setItemCount(count(templateId));
        return r;
    }

    /** Hàng nêu trong danh sách đứng trước theo đúng thứ tự đó; hàng không nêu nối sau, giữ thứ tự cũ. */
    @Transactional
    public void reorderItems(Long templateId, List<Long> orderedItemIds) {
        List<long[]> current = new ArrayList<>();
        jdbc.query("SELECT item_id, sort_order FROM wh_template_items WHERE template_id = ? ORDER BY sort_order, item_id",
            rs -> { current.add(new long[]{rs.getLong(1), rs.getInt(2)}); }, templateId);
        Set<Long> inTemplate = new HashSet<>();
        for (long[] c : current) inTemplate.add(c[0]);
        List<Long> order = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long id : distinct(orderedItemIds)) if (inTemplate.contains(id) && seen.add(id)) order.add(id);
        for (long[] c : current) if (seen.add(c[0])) order.add(c[0]);
        Map<Long, Integer> old = new HashMap<>();
        for (long[] c : current) old.put(c[0], (int) c[1]);
        List<Object[]> updates = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            if (old.get(order.get(i)) != i) updates.add(new Object[]{i, templateId, order.get(i)});
        }
        if (!updates.isEmpty()) {
            jdbc.batchUpdate("UPDATE wh_template_items SET sort_order = ? WHERE template_id = ? AND item_id = ?", updates);
        }
    }

    /** Đặt thứ tự rõ ràng cho một hàng đã có trong mẫu (dùng khi nhập Excel có cột thứ tự). */
    @Transactional
    public void setSortOrder(Long templateId, Long itemId, int sortOrder) {
        jdbc.update("UPDATE wh_template_items SET sort_order = ? WHERE template_id = ? AND item_id = ?", sortOrder, templateId, itemId);
    }

    /** Đổi loại phiếu của mẫu: hàng đang có phải còn hợp lệ với loại mới (nhập / chuyển / tồn không nhận sản phẩm có BOM). */
    @Transactional(readOnly = true)
    public void checkExistingForDocType(Long templateId, DocType docType) {
        if (docType == DocType.ISSUE) return;
        List<String> codes = jdbc.queryForList(
            "SELECT i.code FROM wh_template_items ti JOIN wh_items i ON i.id = ti.item_id AND i.deleted = 0 "
                + "WHERE ti.template_id = ? AND i.own_stock = 0 AND EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id) LIMIT 1",
            String.class, templateId);
        if (!codes.isEmpty()) throw WhAccess.bad("error.warehouse.bom_product_no_stock|" + codes.get(0));
    }

    public long count(Long templateId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM wh_template_items WHERE template_id = ?", Long.class, templateId);
        return n == null ? 0 : n;
    }

    // ── Nội bộ ────────────────────────────────────────────────────────────

    private VoucherTemplate getOrThrow(User user, Long id) {
        return templates.findByIdAndCompanyId(id, WhAccess.companyId(user))
            .orElseThrow(() -> WhAccess.notFound("error.warehouse.template_not_found"));
    }

    private record ItemInfo(Long id, String code, boolean active) {}

    private Map<Long, ItemInfo> loadItems(Long companyId, List<Long> ids) {
        Map<Long, ItemInfo> out = new HashMap<>();
        for (int from = 0; from < ids.size(); from += CHUNK) {
            List<Long> part = ids.subList(from, Math.min(ids.size(), from + CHUNK));
            List<Object> args = new ArrayList<>();
            args.add(companyId);
            args.addAll(part);
            jdbc.query("SELECT id, code, active FROM wh_items WHERE company_id = ? AND deleted = 0 AND id IN (" + marks(part.size()) + ")",
                rs -> { out.put(rs.getLong(1), new ItemInfo(rs.getLong(1), rs.getString(2), rs.getBoolean(3))); }, args.toArray());
        }
        return out;
    }

    private void checkBom(DocType docType, Collection<ItemInfo> items) {
        if (docType == DocType.ISSUE || items.isEmpty()) return;
        List<ItemInfo> list = new ArrayList<>(items);
        for (int from = 0; from < list.size(); from += CHUNK) {
            List<ItemInfo> part = list.subList(from, Math.min(list.size(), from + CHUNK));
            List<Object> args = new ArrayList<>();
            for (ItemInfo i : part) args.add(i.id());
            List<Long> withBom = jdbc.queryForList(
                "SELECT DISTINCT b.product_id FROM wh_bom_lines b JOIN wh_items p ON p.id = b.product_id AND p.own_stock = 0 WHERE b.product_id IN (" + marks(part.size()) + ")", Long.class, args.toArray());
            if (!withBom.isEmpty()) {
                String code = part.stream().filter(i -> i.id().equals(withBom.get(0))).map(ItemInfo::code).findFirst().orElse("?");
                throw WhAccess.bad("error.warehouse.bom_product_no_stock|" + code);
            }
        }
    }

    private static List<Long> distinct(List<Long> ids) {
        if (ids == null) return List.of();
        LinkedHashSet<Long> set = new LinkedHashSet<>();
        for (Long id : ids) if (id != null) set.add(id);
        return new ArrayList<>(set);
    }

    private static String marks(int n) {
        return String.join(",", Collections.nCopies(n, "?"));
    }
}
