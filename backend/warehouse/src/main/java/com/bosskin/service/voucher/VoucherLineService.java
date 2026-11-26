package com.bosskin.service.voucher;

import com.bosskin.core.SearchText;
import com.bosskin.core.StockMath;
import com.bosskin.dto.WhPage;
import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.DocStatus;
import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.Voucher;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Dòng hàng của phiếu (quy mô lớn, thiết kế mục 6d): xem phân trang, thêm theo lô (cộng dồn), sửa, xoá, dán / nhập mã.
 * Mỗi hàng chỉ một dòng trong một phiếu; số lượng trống = chưa nhập (chỉ khi còn nháp).
 */
@Service
@RequiredArgsConstructor
public class VoucherLineService {

    public static final int MAX_LINES = 5000;
    public static final int MAX_BATCH = 500;

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final VoucherService vouchers;
    private final VoucherFieldService fieldService;
    private final WhAccess access;

    // ───── Xem ─────

    @Transactional(readOnly = true)
    public WhPage<VoucherDTO.Line> list(User user, Long docId, String keyword, boolean uncounted, int page, int size) {
        access.requireView(user);
        Voucher v = vouchers.loadReadable(user, docId);
        size = Math.max(1, Math.min(size, 200));
        page = Math.max(0, page);
        MapSqlParameterSource p = new MapSqlParameterSource("d", docId).addValue("wh", v.getWarehouseId());
        StringBuilder w = new StringBuilder(" WHERE l.document_id = :d");
        if (keyword != null && !keyword.isBlank()) {
            w.append(" AND (i.search_text LIKE :kw OR i.code LIKE :kwc)");
            p.addValue("kw", "%" + SearchText.normalize(keyword) + "%").addValue("kwc", "%" + keyword.trim() + "%");
        }
        if (uncounted) w.append(" AND l.quantity IS NULL");
        Long total = named.queryForObject("SELECT COUNT(*) FROM wh_document_lines l JOIN wh_items i ON i.id = l.item_id" + w, p, Long.class);
        p.addValue("limit", size).addValue("offset", page * size);
        List<LineRow> rows = named.query("SELECT l.id, l.item_id, i.code, i.name, i.unit, i.kind, i.own_stock, l.quantity, l.book_quantity, l.unit_cost, l.note, l.sort_order, b.quantity AS stock, "
            + "EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) AS has_bom FROM wh_document_lines l JOIN wh_items i ON i.id = l.item_id "
            + "LEFT JOIN wh_stock_balances b ON b.warehouse_id = :wh AND b.item_id = l.item_id" + w + " ORDER BY l.sort_order, l.id LIMIT :limit OFFSET :offset", p,
            (rs, i) -> new LineRow(rs.getLong("id"), rs.getLong("item_id"), rs.getString("code"), rs.getString("name"), rs.getString("unit"), rs.getString("kind"),
                rs.getBoolean("own_stock"), rs.getBigDecimal("quantity"), rs.getBigDecimal("book_quantity"), rs.getBigDecimal("unit_cost"), rs.getString("note"), rs.getInt("sort_order"),
                rs.getBigDecimal("stock"), rs.getBoolean("has_bom")));
        List<Long> ids = rows.stream().map(LineRow::id).toList();
        Map<Long, Map<String, Object>> fv = fieldService.lineValues(docId, ids);
        boolean posted = v.getStatus() != DocStatus.DRAFT;
        Map<Long, List<VoucherDTO.Part>> parts = posted ? snapshotParts(ids) : draftParts(v.getWarehouseId(), rows);
        boolean cost = access.canSeeCost(user);
        List<VoucherDTO.Line> out = new ArrayList<>(rows.size());
        for (LineRow r : rows) {
            List<VoucherDTO.Part> ps = parts.get(r.id());
            boolean neg = !posted && v.getDocType() == DocType.ISSUE && willBeNegative(r, ps, draftStocks.get());
            out.add(VoucherDTO.Line.builder().id(r.id()).itemId(r.itemId()).itemCode(r.code()).itemName(r.name()).unit(r.unit()).kind(r.kind()).hasBom(r.hasBom()).ownStock(r.ownStock())
                .quantity(r.quantity()).bookQuantity(r.bookQuantity()).unitCost(cost ? r.unitCost() : null).note(r.note()).sortOrder(r.sortOrder())
                .stock(r.hasBom() && !r.ownStock() ? null : (r.stock() == null ? BigDecimal.ZERO : r.stock())).willBeNegative(neg)
                .fields(fv.getOrDefault(r.id(), Map.of())).parts(ps == null ? List.of() : ps).build());
        }
        draftStocks.remove();
        return WhPage.of(out, page, size, total == null ? 0 : total);
    }

    private record LineRow(long id, long itemId, String code, String name, String unit, String kind, boolean ownStock, BigDecimal quantity, BigDecimal bookQuantity, BigDecimal unitCost,
                           String note, int sortOrder, BigDecimal stock, boolean hasBom) {}

    /** Tồn hiện tại của vật tư trong định mức (khoá = id vật tư), dùng để đánh dấu dòng sẽ âm tồn. */
    private final ThreadLocal<Map<Long, BigDecimal>> draftStocks = ThreadLocal.withInitial(HashMap::new);

    private Map<Long, List<VoucherDTO.Part>> draftParts(Long warehouseId, List<LineRow> rows) {
        List<Long> products = rows.stream().filter(LineRow::hasBom).map(LineRow::itemId).distinct().toList();
        Map<Long, List<VoucherDTO.Part>> out = new HashMap<>();
        if (products.isEmpty()) return out;
        Map<Long, BigDecimal> qtyByProduct = new HashMap<>();
        Map<Long, List<Long>> linesOfProduct = new HashMap<>();
        for (LineRow r : rows) if (r.hasBom()) { qtyByProduct.put(r.id(), bomQuantity(r)); linesOfProduct.computeIfAbsent(r.itemId(), k -> new ArrayList<>()).add(r.id()); }
        named.query("SELECT bl.product_id, bl.item_id, i.code, i.name, i.unit, bl.quantity, b.quantity AS stock FROM wh_bom_lines bl JOIN wh_items i ON i.id = bl.item_id "
                + "LEFT JOIN wh_stock_balances b ON b.warehouse_id = :wh AND b.item_id = bl.item_id WHERE bl.product_id IN (:ids) ORDER BY bl.id",
            new MapSqlParameterSource("wh", warehouseId).addValue("ids", products), rs -> {
                long product = rs.getLong("product_id");
                BigDecimal per = rs.getBigDecimal("quantity");
                BigDecimal stock = rs.getBigDecimal("stock");
                draftStocks.get().put(rs.getLong("item_id"), stock == null ? BigDecimal.ZERO : stock);
                for (Long lineId : linesOfProduct.getOrDefault(product, List.of())) {
                    BigDecimal q = qtyByProduct.get(lineId);
                    if (q != null && q.signum() == 0) continue;   // tồn riêng đủ: không trừ vật tư
                    out.computeIfAbsent(lineId, k -> new ArrayList<>()).add(VoucherDTO.Part.builder().itemId(rs.getLong("item_id")).itemCode(rs.getString("code"))
                        .itemName(rs.getString("name")).unit(rs.getString("unit")).quantity(q == null ? per : StockMath.explodeBom(q, List.of(new StockMath.BomEntry(0L, per))).get(0).quantity()).build());
                }
            });
        return out;
    }

    /** Số lượng của dòng phải trừ theo định mức: sản phẩm có tồn riêng chỉ trừ phần vượt tồn riêng (tồn âm coi như 0); chưa nhập số lượng → null. */
    private static BigDecimal bomQuantity(LineRow r) {
        if (r.quantity() == null || !r.ownStock()) return r.quantity();
        return StockMath.splitOwnStock(r.stock(), r.quantity()).bom();
    }

    private Map<Long, List<VoucherDTO.Part>> snapshotParts(List<Long> lineIds) {
        Map<Long, List<VoucherDTO.Part>> out = new HashMap<>();
        if (lineIds.isEmpty()) return out;
        named.query("SELECT p.line_id, p.item_id, i.code, i.name, i.unit, p.quantity FROM wh_document_line_parts p JOIN wh_items i ON i.id = p.item_id WHERE p.line_id IN (:ids) ORDER BY p.id",
            new MapSqlParameterSource("ids", lineIds), rs -> {
                out.computeIfAbsent(rs.getLong("line_id"), k -> new ArrayList<>()).add(VoucherDTO.Part.builder().itemId(rs.getLong("item_id")).itemCode(rs.getString("code"))
                    .itemName(rs.getString("name")).unit(rs.getString("unit")).quantity(rs.getBigDecimal("quantity")).build());
            });
        return out;
    }

    private boolean willBeNegative(LineRow r, List<VoucherDTO.Part> parts, Map<Long, BigDecimal> stocks) {
        if (r.quantity() == null) return false;
        if (!r.hasBom()) return (r.stock() == null ? BigDecimal.ZERO : r.stock()).subtract(r.quantity()).signum() < 0;
        if (parts == null) return false;
        for (VoucherDTO.Part p : parts) {
            if (stocks.getOrDefault(p.getItemId(), BigDecimal.ZERO).subtract(p.getQuantity()).signum() < 0) return true;
        }
        return false;
    }

    @Transactional(readOnly = true)
    public VoucherDTO.LineSummary summary(User user, Long docId) {
        access.requireView(user);
        Voucher v = vouchers.loadReadable(user, docId);
        Map<String, Object> m = jdbc.queryForMap("SELECT COUNT(*) AS cnt, COALESCE(SUM(l.quantity), 0) AS total, SUM(l.quantity IS NULL) AS uncounted, "
            + "SUM(CASE WHEN l.quantity IS NOT NULL AND NOT EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) AND COALESCE(b.quantity, 0) - l.quantity < 0 THEN 1 ELSE 0 END) AS neg "
            + "FROM wh_document_lines l JOIN wh_items i ON i.id = l.item_id LEFT JOIN wh_stock_balances b ON b.warehouse_id = ? AND b.item_id = l.item_id WHERE l.document_id = ?",
            v.getWarehouseId(), docId);
        boolean issueDraft = v.getDocType() == DocType.ISSUE && v.getStatus() == DocStatus.DRAFT;
        return VoucherDTO.LineSummary.builder().lineCount(((Number) m.get("cnt")).longValue()).totalQuantity((BigDecimal) m.get("total"))
            .uncountedCount(m.get("uncounted") == null ? 0 : ((Number) m.get("uncounted")).longValue())
            .negativeCount(issueDraft && m.get("neg") != null ? ((Number) m.get("neg")).longValue() : 0).build();
    }

    // ───── Thêm / sửa / xoá ─────

    @Transactional
    public VoucherDTO.LinesResult add(User user, Long docId, VoucherDTO.AddLines req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = vouchers.loadWritable(user, docId);
        if (req == null || req.getLines() == null || req.getLines().isEmpty()) return VoucherDTO.LinesResult.builder().lineCount(v.getLineCount()).build();
        if (req.getLines().size() > MAX_BATCH) throw WhAccess.bad("error.warehouse.doc_too_many_lines|" + MAX_BATCH);
        return addInputs(v, req.getLines());
    }

    @Transactional
    public VoucherDTO.LinesResult applyPaste(User user, Long docId, VoucherDTO.PasteApplyRequest req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = vouchers.loadWritable(user, docId);
        List<VoucherDTO.LineInput> inputs = new ArrayList<>();
        if (req != null && req.getRows() != null) {
            for (VoucherDTO.ApplyRow r : req.getRows()) {
                VoucherDTO.LineInput in = new VoucherDTO.LineInput();
                in.setItemId(r.getItemId()); in.setQuantity(r.getQuantity()); in.setUnitCost(r.getUnitCost()); in.setNote(r.getNote());
                inputs.add(in);
            }
        }
        if (inputs.isEmpty()) return VoucherDTO.LinesResult.builder().lineCount(v.getLineCount()).build();
        VoucherDTO.LinesResult total = null;
        for (int i = 0; i < inputs.size(); i += MAX_BATCH) {
            VoucherDTO.LinesResult r = addInputs(v, inputs.subList(i, Math.min(inputs.size(), i + MAX_BATCH)));
            total = total == null ? r : VoucherDTO.LinesResult.builder().added(total.getAdded() + r.getAdded()).merged(total.getMerged() + r.getMerged()).lineCount(r.getLineCount()).build();
        }
        return total;
    }

    private VoucherDTO.LinesResult addInputs(Voucher v, List<VoucherDTO.LineInput> inputs) {
        // Gộp trùng trong chính yêu cầu
        Map<Long, VoucherDTO.LineInput> merged = new LinkedHashMap<>();
        for (VoucherDTO.LineInput in : inputs) {
            if (in.getItemId() == null) throw WhAccess.bad("error.bad_request");
            VoucherDTO.LineInput cur = merged.get(in.getItemId());
            if (cur == null) { merged.put(in.getItemId(), in); continue; }
            if (in.getQuantity() != null) cur.setQuantity(cur.getQuantity() == null ? in.getQuantity() : cur.getQuantity().add(in.getQuantity()));
            if (in.getUnitCost() != null) cur.setUnitCost(in.getUnitCost());
            if (in.getNote() != null) cur.setNote(in.getNote());
            if (in.getFields() != null) cur.setFields(in.getFields());
        }
        Map<Long, ItemRef> items = loadItems(v.getCompanyId(), merged.keySet());
        for (Long id : merged.keySet()) {
            ItemRef it = items.get(id);
            if (it == null) throw WhAccess.notFound("error.warehouse.item_not_found");
            if (!it.active()) throw WhAccess.bad("error.warehouse.item_not_found");
            if (it.hasBom() && !it.ownStock() && v.getDocType() != DocType.ISSUE) throw WhAccess.bad("error.warehouse.bom_product_no_stock|" + it.code());
            checkQuantity(v.getDocType(), merged.get(id).getQuantity());
        }
        Map<Long, long[]> existing = new HashMap<>();   // item_id → {line id}
        Map<Long, BigDecimal> existingQty = new HashMap<>();
        named.query("SELECT id, item_id, quantity FROM wh_document_lines WHERE document_id = :d AND item_id IN (:ids)",
            new MapSqlParameterSource("d", v.getId()).addValue("ids", merged.keySet()), rs -> {
                existing.put(rs.getLong("item_id"), new long[]{rs.getLong("id")});
                existingQty.put(rs.getLong("item_id"), rs.getBigDecimal("quantity"));
            });
        long count = lineCount(v.getId());
        long fresh = merged.keySet().stream().filter(id -> !existing.containsKey(id)).count();
        if (count + fresh > MAX_LINES) throw WhAccess.bad("error.warehouse.doc_too_many_lines|" + MAX_LINES);
        Integer maxOrder = jdbc.queryForObject("SELECT COALESCE(MAX(sort_order), 0) FROM wh_document_lines WHERE document_id = ?", Integer.class, v.getId());
        int order = maxOrder == null ? 0 : maxOrder;
        int added = 0, mergedCount = 0;
        List<Object[]> inserts = new ArrayList<>();
        List<Object[]> updates = new ArrayList<>();
        for (Map.Entry<Long, VoucherDTO.LineInput> e : merged.entrySet()) {
            VoucherDTO.LineInput in = e.getValue();
            BigDecimal qty = in.getQuantity() == null ? null : in.getQuantity().setScale(StockMath.QTY_SCALE, RoundingMode.HALF_UP);
            BigDecimal cost = in.getUnitCost();
            if (cost == null && v.getDocType() == DocType.RECEIPT) cost = items.get(e.getKey()).purchasePrice();
            if (existing.containsKey(e.getKey())) {
                BigDecimal prev = existingQty.get(e.getKey());
                BigDecimal sum = qty == null ? prev : (prev == null ? qty : prev.add(qty));
                updates.add(new Object[]{sum, cost, in.getNote(), existing.get(e.getKey())[0]});
                mergedCount++;
            } else {
                inserts.add(new Object[]{v.getCompanyId(), v.getId(), e.getKey(), qty, cost, in.getNote(), ++order});
                added++;
            }
        }
        if (!inserts.isEmpty()) jdbc.batchUpdate("INSERT INTO wh_document_lines (company_id, document_id, item_id, quantity, unit_cost, note, sort_order) VALUES (?, ?, ?, ?, ?, ?, ?)", inserts);
        if (!updates.isEmpty()) jdbc.batchUpdate("UPDATE wh_document_lines SET quantity = ?, unit_cost = COALESCE(?, unit_cost), note = COALESCE(?, note) WHERE id = ?", updates);
        if (merged.values().stream().anyMatch(in -> in.getFields() != null && !in.getFields().isEmpty())) {
            Map<Long, Long> lineIds = new HashMap<>();
            named.query("SELECT id, item_id FROM wh_document_lines WHERE document_id = :d AND item_id IN (:ids)", new MapSqlParameterSource("d", v.getId()).addValue("ids", merged.keySet()),
                rs -> { lineIds.put(rs.getLong("item_id"), rs.getLong("id")); });
            for (Map.Entry<Long, VoucherDTO.LineInput> e : merged.entrySet()) {
                if (e.getValue().getFields() != null) fieldService.save(v.getCompanyId(), v.getId(), lineIds.get(e.getKey()), e.getValue().getFields());
            }
        }
        long total = refreshCount(v.getId());
        return VoucherDTO.LinesResult.builder().added(added).merged(mergedCount).lineCount(total).build();
    }

    @Transactional
    public VoucherDTO.Line patch(User user, Long docId, Long lineId, VoucherDTO.PatchLine req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = vouchers.loadWritable(user, docId);
        Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM wh_document_lines WHERE id = ? AND document_id = ?", Integer.class, lineId, docId);
        if (exists == null || exists == 0) throw WhAccess.notFound("error.warehouse.doc_not_found");
        if (req.isQuantitySet()) {
            checkQuantity(v.getDocType(), req.getQuantity());
            jdbc.update("UPDATE wh_document_lines SET quantity = ? WHERE id = ?", req.getQuantity() == null ? null : req.getQuantity().setScale(StockMath.QTY_SCALE, RoundingMode.HALF_UP), lineId);
        }
        if (req.isUnitCostSet()) jdbc.update("UPDATE wh_document_lines SET unit_cost = ? WHERE id = ?", req.getUnitCost(), lineId);
        if (req.isNoteSet()) jdbc.update("UPDATE wh_document_lines SET note = ? WHERE id = ?", req.getNote() == null || req.getNote().isBlank() ? null : req.getNote().trim(), lineId);
        if (req.getFields() != null) fieldService.save(v.getCompanyId(), v.getId(), lineId, req.getFields());
        return list(user, docId, null, false, 0, 200).getContent().stream().filter(l -> l.getId().equals(lineId)).findFirst().orElse(null);
    }

    @Transactional
    public void delete(User user, Long docId, Long lineId) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = vouchers.loadWritable(user, docId);
        deleteLines(v, List.of(lineId));
    }

    @Transactional
    public void deleteMany(User user, Long docId, VoucherDTO.DeleteLines req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = vouchers.loadWritable(user, docId);
        if (req != null && req.getLineIds() != null && !req.getLineIds().isEmpty()) deleteLines(v, req.getLineIds());
    }

    private void deleteLines(Voucher v, List<Long> lineIds) {
        MapSqlParameterSource p = new MapSqlParameterSource("d", v.getId()).addValue("ids", lineIds);
        named.update("DELETE FROM wh_document_field_values WHERE document_id = :d AND line_id IN (:ids)", p);
        named.update("DELETE FROM wh_document_lines WHERE document_id = :d AND id IN (:ids)", p);
        refreshCount(v.getId());
    }

    // ───── Dán / nhập mã ─────

    @Transactional(readOnly = true)
    public VoucherDTO.PastePreview pastePreview(User user, Long docId, VoucherDTO.PastePreviewRequest req) {
        access.requireView(user);
        Voucher v = vouchers.loadReadable(user, docId);
        List<VoucherDTO.PasteRow> rows = req == null || req.getRows() == null ? List.of() : req.getRows();
        List<VoucherDTO.PasteResultRow> out = new ArrayList<>(rows.size());
        int ok = 0, nf = 0, amb = 0;
        for (int i = 0; i < rows.size(); i++) {
            VoucherDTO.PasteRow r = rows.get(i);
            String code = r.getCode() == null ? "" : r.getCode().trim();
            VoucherDTO.PasteResultRow.PasteResultRowBuilder b = VoucherDTO.PasteResultRow.builder().index(i).code(code);
            if (code.isEmpty() || (r.getQuantity() != null && !quantityOk(v.getDocType(), r.getQuantity()))) {
                out.add(b.status("INVALID").message("quantity").build());
                continue;
            }
            List<Match> matches = resolve(v.getCompanyId(), code);
            if (matches.isEmpty()) { nf++; out.add(b.status("NOT_FOUND").build()); continue; }
            if (matches.size() > 1) {
                amb++;
                List<VoucherDTO.Hit> cands = new ArrayList<>();
                for (Match m : matches) cands.add(m.hit());
                out.add(b.status("AMBIGUOUS").candidates(cands).build());
                continue;
            }
            Match m = matches.get(0);
            if (m.hit().isHasBom() && !m.hit().isOwnStock() && v.getDocType() != DocType.ISSUE) {
                out.add(b.status("INVALID").itemId(m.hit().getId()).itemCode(m.hit().getCode()).itemName(m.hit().getName()).message("bom_product_no_stock").build());
                continue;
            }
            ok++;
            out.add(b.status("OK").itemId(m.hit().getId()).itemCode(m.hit().getCode()).itemName(m.hit().getName()).matchedType(m.type()).build());
        }
        return VoucherDTO.PastePreview.builder().validCount(ok).notFoundCount(nf).ambiguousCount(amb).rows(out).build();
    }

    private record Match(VoucherDTO.Hit hit, String type) {}

    /** Tra mã theo thứ tự: mã nội bộ → mã vạch → mã nhà cung cấp; dừng ở bước đầu tiên có kết quả. */
    private List<Match> resolve(Long companyId, String code) {
        List<Match> m = items("SELECT i.id, i.code, i.name, i.unit, i.kind, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) AS has_bom FROM wh_items i "
            + "WHERE i.company_id = ? AND i.deleted = 0 AND i.active = 1 AND i.code = ?", "CODE", companyId, code);
        if (!m.isEmpty()) return m;
        for (String type : new String[]{"BARCODE", "SUPPLIER"}) {
            m = items("SELECT DISTINCT i.id, i.code, i.name, i.unit, i.kind, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) AS has_bom FROM wh_item_codes c "
                + "JOIN wh_items i ON i.id = c.item_id WHERE c.company_id = ? AND i.deleted = 0 AND i.active = 1 AND c.code_type = '" + type + "' AND c.code = ?", type, companyId, code);
            if (!m.isEmpty()) return m;
        }
        return List.of();
    }

    private List<Match> items(String sql, String type, Object... args) {
        return jdbc.query(sql, (rs, i) -> new Match(VoucherDTO.Hit.builder().id(rs.getLong("id")).code(rs.getString("code")).name(rs.getString("name")).unit(rs.getString("unit"))
            .kind(rs.getString("kind")).hasBom(rs.getBoolean("has_bom")).ownStock(rs.getBoolean("own_stock")).matchedType(type.equals("CODE") ? null : type).build(), type), args);
    }

    // ───── Tiện ích ─────

    private record ItemRef(long id, String code, boolean active, boolean hasBom, boolean ownStock, BigDecimal purchasePrice) {}

    private Map<Long, ItemRef> loadItems(Long companyId, Collection<Long> ids) {
        Map<Long, ItemRef> out = new HashMap<>();
        named.query("SELECT i.id, i.code, i.active, i.purchase_price, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) AS has_bom FROM wh_items i "
                + "WHERE i.company_id = :c AND i.deleted = 0 AND i.id IN (:ids)", new MapSqlParameterSource("c", companyId).addValue("ids", ids),
            rs -> { out.put(rs.getLong("id"), new ItemRef(rs.getLong("id"), rs.getString("code"), rs.getBoolean("active"), rs.getBoolean("has_bom"), rs.getBoolean("own_stock"), rs.getBigDecimal("purchase_price"))); });
        return out;
    }

    private static boolean quantityOk(DocType type, BigDecimal q) {
        return type == DocType.COUNT ? q.signum() >= 0 : q.signum() > 0;
    }

    private static void checkQuantity(DocType type, BigDecimal q) {
        if (q != null && !quantityOk(type, q)) throw WhAccess.bad("error.warehouse.field_invalid|quantity");
    }

    private long lineCount(Long docId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM wh_document_lines WHERE document_id = ?", Long.class, docId);
        return n == null ? 0 : n;
    }

    private long refreshCount(Long docId) {
        long n = lineCount(docId);
        jdbc.update("UPDATE wh_documents SET line_count = ? WHERE id = ?", n, docId);
        return n;
    }
}
