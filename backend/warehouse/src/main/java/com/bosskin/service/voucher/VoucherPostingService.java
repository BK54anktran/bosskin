package com.bosskin.service.voucher;

import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.core.StockMath;
import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.DocStatus;
import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.Voucher;
import com.bosskin.repository.voucher.VoucherRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Ghi sổ và huỷ phiếu (thiết kế mục 2). Ghi sổ chạy trong MỘT giao dịch: khoá dòng tồn theo thứ tự (kho, hàng) tăng dần, KHÔNG chặn thiếu tồn
 * (tồn thành số âm), tách dòng xuất sản phẩm có định mức thành vật tư (bản chụp), giá vốn bình quân di động ({@link StockMath}), ghi sổ kho bằng chèn hàng loạt.
 * Phiếu tồn KHÔNG tạo dòng sổ và KHÔNG đổi tồn. Huỷ phiếu = phiếu đảo cùng loại ghi sổ ngay (phiếu tồn huỷ trực tiếp).
 */
@Service
@RequiredArgsConstructor
public class VoucherPostingService {

    private static final int CHUNK = 500;

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final VoucherService vouchers;
    private final VoucherRepository voucherRepo;
    private final VoucherNumbering numbering;
    private final VoucherFieldService fieldService;
    private final AuditService audit;
    private final WhAccess access;
    private final Clock clock;

    /** Một thao tác trên tồn của (kho, hàng). {@code fixedCost} = giá nhập cố định (nhập); {@code costFrom} = lấy giá của thao tác có chỉ số này (chuyển kho). */
    private record Op(long warehouseId, long itemId, Long lineId, Long partKey, BigDecimal delta, BigDecimal fixedCost, Integer costFrom) {}

    private record Key(long warehouseId, long itemId) {}

    private record Line(long id, long itemId, String code, BigDecimal quantity, BigDecimal unitCost, boolean hasBom, boolean ownStock) {}

    // ───── Ghi sổ ─────

    @Transactional
    public VoucherDTO.Detail post(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_POST);
        Voucher v = vouchers.loadOperable(user, id);
        lock(v.getId());
        v = voucherRepo.findById(v.getId()).orElseThrow();
        if (v.getStatus() != DocStatus.DRAFT) throw WhAccess.bad("error.warehouse.doc_not_draft");
        // Dòng chưa nhập số lượng bị bỏ khỏi phiếu
        List<Long> blanks = jdbc.queryForList("SELECT id FROM wh_document_lines WHERE document_id = ? AND quantity IS NULL", Long.class, v.getId());
        if (!blanks.isEmpty()) {
            named.update("DELETE FROM wh_document_field_values WHERE document_id = :d AND line_id IN (:ids)", new MapSqlParameterSource("d", v.getId()).addValue("ids", blanks));
            named.update("DELETE FROM wh_document_lines WHERE document_id = :d AND id IN (:ids)", new MapSqlParameterSource("d", v.getId()).addValue("ids", blanks));
        }
        List<Line> lines = jdbc.query("SELECT l.id, l.item_id, i.code, l.quantity, l.unit_cost, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) AS has_bom "
            + "FROM wh_document_lines l JOIN wh_items i ON i.id = l.item_id WHERE l.document_id = ? ORDER BY l.sort_order, l.id",
            (rs, i) -> new Line(rs.getLong("id"), rs.getLong("item_id"), rs.getString("code"), rs.getBigDecimal("quantity"), rs.getBigDecimal("unit_cost"), rs.getBoolean("has_bom"), rs.getBoolean("own_stock")), v.getId());
        if (lines.isEmpty()) throw WhAccess.bad("error.warehouse.doc_empty");
        fieldService.requireFilled(v.getId(), lines.stream().map(Line::id).toList());
        LocalDateTime now = LocalDateTime.now(clock);

        if (v.getDocType() == DocType.COUNT) {
            postCount(v, lines);
        } else {
            postMovements(user, v, lines, now);
        }
        jdbc.update("UPDATE wh_documents SET status = 'POSTED', posted_by = ?, posted_at = ?, line_count = ? WHERE id = ?", user.getId(), Timestamp.valueOf(now), lines.size(), v.getId());
        audit.log("WH_DOC_POST").entity("WH_DOCUMENT", v.getId()).summary(v.getDocNo()).save();
        return vouchers.detail(user, voucherRepo.findById(v.getId()).orElseThrow());
    }

    /** Phiếu tồn: chỉ chụp tồn sổ sách để đối chiếu; mỗi (kho, ngày) một phiếu hiệu lực. */
    private void postCount(Voucher v, List<Line> lines) {
        for (Line l : lines) if (l.hasBom() && !l.ownStock()) throw WhAccess.bad("error.warehouse.bom_product_no_stock|" + l.code());
        Map<Long, BigDecimal> book = new HashMap<>();
        named.query("SELECT item_id, quantity FROM wh_stock_balances WHERE warehouse_id = :w AND item_id IN (:ids)",
            new MapSqlParameterSource("w", v.getWarehouseId()).addValue("ids", lines.stream().map(Line::itemId).toList()), rs -> { book.put(rs.getLong("item_id"), rs.getBigDecimal("quantity")); });
        List<Object[]> upd = new ArrayList<>();
        for (Line l : lines) upd.add(new Object[]{book.getOrDefault(l.itemId(), BigDecimal.ZERO), l.id()});
        jdbc.batchUpdate("UPDATE wh_document_lines SET book_quantity = ? WHERE id = ?", upd);
        Integer dup = jdbc.queryForObject("SELECT COUNT(*) FROM wh_documents WHERE company_id = ? AND doc_type = 'COUNT' AND status = 'POSTED' AND deleted = 0 AND warehouse_id = ? AND doc_date = ? AND id <> ?",
            Integer.class, v.getCompanyId(), v.getWarehouseId(), java.sql.Date.valueOf(v.getDocDate()), v.getId());
        if (dup != null && dup > 0) throw WhAccess.bad("error.warehouse.count_exists|" + v.getDocDate());
    }

    private void postMovements(User user, Voucher v, List<Line> lines, LocalDateTime now) {
        Map<Long, BigDecimal> bom = new HashMap<>();
        List<Op> ops = new ArrayList<>();
        // Vật tư của từng dòng xuất sản phẩm có định mức (bản chụp). Sản phẩm có tồn riêng: lấy tối đa tồn riêng, chỉ phần thiếu mới trừ vật tư.
        Map<Long, List<StockMath.Part>> partsOfLine = new HashMap<>();
        Map<Long, StockMath.OwnSplit> splitOfLine = new HashMap<>();
        if (v.getDocType() == DocType.ISSUE) {
            List<Long> products = lines.stream().filter(Line::hasBom).map(Line::itemId).distinct().toList();
            Map<Long, List<StockMath.BomEntry>> boms = new HashMap<>();
            if (!products.isEmpty()) {
                named.query("SELECT product_id, item_id, quantity FROM wh_bom_lines WHERE product_id IN (:ids) ORDER BY id", new MapSqlParameterSource("ids", products),
                    rs -> { boms.computeIfAbsent(rs.getLong("product_id"), k -> new ArrayList<>()).add(new StockMath.BomEntry(rs.getLong("item_id"), rs.getBigDecimal("quantity"))); });
            }
            Map<Key, StockMath.State> locked = Map.of();
            if (lines.stream().anyMatch(l -> l.hasBom() && l.ownStock())) {
                // Quyết định tách cần tồn riêng đã khoá: khoá trước TOÀN BỘ hàng + vật tư liên quan theo thứ tự (kho, hàng), cùng thứ tự với persist → không khoá chéo
                TreeSet<Long> ids = new TreeSet<>();
                for (Line l : lines) ids.add(l.itemId());
                for (List<StockMath.BomEntry> es : boms.values()) for (StockMath.BomEntry e : es) ids.add(e.itemId());
                TreeMap<Long, TreeSet<Long>> byWh = new TreeMap<>();
                byWh.put(v.getWarehouseId(), ids);
                locked = lockAndRead(v.getCompanyId(), byWh);
            }
            List<Object[]> bomQty = new ArrayList<>();
            for (Line l : lines) {
                if (!l.hasBom()) continue;
                BigDecimal viaBom = l.quantity();
                if (l.ownStock()) {
                    StockMath.State st = locked.get(new Key(v.getWarehouseId(), l.itemId()));
                    StockMath.OwnSplit sp = StockMath.splitOwnStock(st == null ? null : st.quantity(), l.quantity());
                    splitOfLine.put(l.id(), sp);
                    viaBom = sp.bom();
                }
                if (viaBom.signum() > 0) partsOfLine.put(l.id(), StockMath.explodeBom(viaBom, boms.get(l.itemId())));
                bomQty.add(new Object[]{viaBom, l.id()});
            }
            if (!bomQty.isEmpty()) jdbc.batchUpdate("UPDATE wh_document_lines SET bom_quantity = ? WHERE id = ?", bomQty);
        }
        for (Line l : lines) {
            switch (v.getDocType()) {
                case RECEIPT -> {
                    if (l.unitCost() == null || l.unitCost().signum() < 0) throw WhAccess.bad("error.warehouse.cost_required|" + l.code());
                    ops.add(new Op(v.getWarehouseId(), l.itemId(), l.id(), null, l.quantity(), l.unitCost().setScale(StockMath.COST_SCALE, RoundingMode.HALF_UP), null));
                }
                case ISSUE -> {
                    if (l.hasBom()) {
                        StockMath.OwnSplit sp = splitOfLine.get(l.id());
                        if (sp != null && sp.own().signum() > 0) ops.add(new Op(v.getWarehouseId(), l.itemId(), l.id(), null, sp.own().negate(), null, null));
                        for (StockMath.Part p : partsOfLine.getOrDefault(l.id(), List.of())) ops.add(new Op(v.getWarehouseId(), p.itemId(), l.id(), p.itemId(), p.quantity().negate(), null, null));
                    } else {
                        ops.add(new Op(v.getWarehouseId(), l.itemId(), l.id(), null, l.quantity().negate(), null, null));
                    }
                }
                case TRANSFER -> {
                    if (l.hasBom() && !l.ownStock()) throw WhAccess.bad("error.warehouse.bom_product_no_stock|" + l.code());
                    ops.add(new Op(v.getWarehouseId(), l.itemId(), l.id(), null, l.quantity().negate(), null, null));
                    ops.add(new Op(v.getToWarehouseId(), l.itemId(), l.id(), null, l.quantity(), null, ops.size() - 1));
                }
                default -> throw new IllegalStateException();
            }
        }
        persist(user, v, ops, lines, partsOfLine, now);
    }

    // ───── Huỷ ─────

    @Transactional
    public VoucherDTO.CancelResult cancel(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_POST);
        Voucher v = vouchers.loadOperable(user, id);
        lock(v.getId());
        v = voucherRepo.findById(v.getId()).orElseThrow();
        if (v.getStatus() != DocStatus.POSTED) throw WhAccess.bad("error.warehouse.doc_not_posted");
        if (v.getReversesId() != null) throw WhAccess.bad("error.warehouse.doc_reversal_locked");
        // Tắt "có tồn riêng" xong mà huỷ phiếu từng động tới tồn riêng của sản phẩm → tồn lại khác 0 trong khi công tắc tắt
        List<String> offCodes = jdbc.queryForList("SELECT DISTINCT i.code FROM wh_stock_movements m JOIN wh_items i ON i.id = m.item_id WHERE m.document_id = ? AND m.part_id IS NULL "
            + "AND i.own_stock = 0 AND EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = i.id) LIMIT 1", String.class, v.getId());
        if (!offCodes.isEmpty()) throw WhAccess.bad("error.warehouse.bom_own_stock_off|" + offCodes.get(0));
        LocalDateTime now = LocalDateTime.now(clock);
        Voucher reversal = null;
        if (v.getDocType() != DocType.COUNT) {
            reversal = voucherRepo.save(Voucher.builder().companyId(v.getCompanyId()).docType(v.getDocType())
                .docNo(numbering.next(v.getCompanyId(), v.getDocType(), CompanyZone.today().getYear())).docDate(CompanyZone.today()).warehouseId(v.getWarehouseId())
                .toWarehouseId(v.getToWarehouseId()).status(DocStatus.DRAFT).counterparty(v.getCounterparty()).reason("↩ " + v.getDocNo())
                .reversesId(v.getId()).createdBy(user.getId()).build());
            // Dòng đảo = bản sao dòng gốc; vật tư đã trừ cũng sao chép (chỉ để hiển thị), sổ kho đảo theo từng dòng sổ gốc
            jdbc.update("INSERT INTO wh_document_lines (company_id, document_id, item_id, quantity, bom_quantity, unit_cost, note, sort_order) SELECT company_id, ?, item_id, quantity, bom_quantity, unit_cost, note, sort_order FROM wh_document_lines WHERE document_id = ?",
                reversal.getId(), v.getId());
            jdbc.update("INSERT INTO wh_document_line_parts (company_id, document_id, line_id, item_id, quantity, unit_cost) "
                + "SELECT p.company_id, ?, nl.id, p.item_id, p.quantity, p.unit_cost FROM wh_document_line_parts p JOIN wh_document_lines ol ON ol.id = p.line_id "
                + "JOIN wh_document_lines nl ON nl.document_id = ? AND nl.item_id = ol.item_id WHERE p.document_id = ?", reversal.getId(), reversal.getId(), v.getId());
            Map<Long, Long> newLine = new HashMap<>();
            jdbc.query("SELECT ol.id AS old_id, nl.id AS new_id FROM wh_document_lines ol JOIN wh_document_lines nl ON nl.document_id = ? AND nl.item_id = ol.item_id WHERE ol.document_id = ?",
                rs -> { newLine.put(rs.getLong("old_id"), rs.getLong("new_id")); }, reversal.getId(), v.getId());
            List<Op> ops = new ArrayList<>();
            // Chuyển kho: hai dòng sổ gốc (đi / đến) → đảo ngược chiều; nhập → xuất theo giá bình quân hiện tại, xuất → nhập lại đúng giá đã xuất
            jdbc.query("SELECT warehouse_id, item_id, line_id, quantity_delta, unit_cost FROM wh_stock_movements WHERE document_id = ? ORDER BY id", rs -> {
                BigDecimal d = rs.getBigDecimal("quantity_delta");
                ops.add(new Op(rs.getLong("warehouse_id"), rs.getLong("item_id"), newLine.get(rs.getLong("line_id")), null, d.negate(),
                    d.signum() < 0 ? rs.getBigDecimal("unit_cost") : null, null));
            }, v.getId());
            persist(user, reversal, ops, List.of(), Map.of(), now);
            jdbc.update("UPDATE wh_documents SET status = 'POSTED', posted_by = ?, posted_at = ?, line_count = (SELECT COUNT(*) FROM wh_document_lines WHERE document_id = ?) WHERE id = ?",
                user.getId(), Timestamp.valueOf(now), reversal.getId(), reversal.getId());
        }
        jdbc.update("UPDATE wh_documents SET status = 'CANCELLED' WHERE id = ?", v.getId());
        audit.log("WH_DOC_CANCEL").entity("WH_DOCUMENT", v.getId()).summary(v.getDocNo()).save();
        Voucher orig = voucherRepo.findById(v.getId()).orElseThrow();
        return VoucherDTO.CancelResult.builder().voucher(vouchers.detail(user, orig))
            .reversal(reversal == null ? null : vouchers.detail(user, voucherRepo.findById(reversal.getId()).orElseThrow())).build();
    }

    // ───── Lõi: tính tồn / giá vốn rồi ghi ─────

    private void lock(Long docId) {
        jdbc.queryForObject("SELECT status FROM wh_documents WHERE id = ? FOR UPDATE", String.class, docId);
    }

    /** Tạo dòng tồn còn thiếu rồi khoá (FOR UPDATE) theo thứ tự (kho, hàng) tăng dần; trả trạng thái tồn hiện tại. Gọi lại trong cùng giao dịch thì chỉ đọc lại. */
    private Map<Key, StockMath.State> lockAndRead(Long companyId, TreeMap<Long, TreeSet<Long>> byWarehouse) {
        List<Object[]> seed = new ArrayList<>();
        for (Map.Entry<Long, TreeSet<Long>> e : byWarehouse.entrySet()) for (Long item : e.getValue()) seed.add(new Object[]{companyId, e.getKey(), item});
        jdbc.batchUpdate("INSERT IGNORE INTO wh_stock_balances (company_id, warehouse_id, item_id, quantity, avg_cost, cost_known) VALUES (?, ?, ?, 0, 0, 0)", seed);
        Map<Key, StockMath.State> state = new HashMap<>();
        for (Map.Entry<Long, TreeSet<Long>> e : byWarehouse.entrySet()) {
            List<Long> items = new ArrayList<>(e.getValue());
            for (int i = 0; i < items.size(); i += CHUNK) {
                named.query("SELECT item_id, quantity, avg_cost, cost_known FROM wh_stock_balances WHERE warehouse_id = :w AND item_id IN (:ids) ORDER BY item_id FOR UPDATE",
                    new MapSqlParameterSource("w", e.getKey()).addValue("ids", items.subList(i, Math.min(items.size(), i + CHUNK))),
                    rs -> { state.put(new Key(e.getKey(), rs.getLong("item_id")), new StockMath.State(rs.getBigDecimal("quantity"), rs.getBigDecimal("avg_cost"), rs.getBoolean("cost_known"))); });
            }
        }
        return state;
    }

    /**
     * Áp danh sách thao tác theo thứ tự: khoá dòng tồn (kho, hàng tăng dần), tính bằng StockMath, ghi sổ kho + tồn, chụp vật tư và giá vốn dòng xuất.
     */
    private void persist(User user, Voucher v, List<Op> ops, List<Line> lines, Map<Long, List<StockMath.Part>> partsOfLine, LocalDateTime now) {
        if (ops.isEmpty()) return;
        // 1) đảm bảo có dòng tồn rồi khoá theo thứ tự (kho, hàng)
        TreeMap<Long, TreeSet<Long>> byWarehouse = new TreeMap<>();
        for (Op o : ops) byWarehouse.computeIfAbsent(o.warehouseId(), k -> new TreeSet<>()).add(o.itemId());
        Map<Key, StockMath.State> state = lockAndRead(v.getCompanyId(), byWarehouse);
        Map<Long, BigDecimal> price = new HashMap<>();
        Set<Long> allItems = new HashSet<>();
        for (Op o : ops) allItems.add(o.itemId());
        named.query("SELECT id, purchase_price FROM wh_items WHERE id IN (:ids)", new MapSqlParameterSource("ids", allItems), rs -> { price.put(rs.getLong("id"), rs.getBigDecimal("purchase_price")); });

        // 2) tính tuần tự
        BigDecimal[] cost = new BigDecimal[ops.size()];
        BigDecimal[] after = new BigDecimal[ops.size()];
        for (int i = 0; i < ops.size(); i++) {
            Op o = ops.get(i);
            Key k = new Key(o.warehouseId(), o.itemId());
            StockMath.State s = state.get(k);
            if (o.delta().signum() > 0) {
                BigDecimal c = o.fixedCost() != null ? o.fixedCost() : o.costFrom() != null ? cost[o.costFrom()] : StockMath.issueCost(s, price.get(o.itemId()));
                cost[i] = c;
                s = StockMath.receive(s, o.delta(), c);
            } else {
                cost[i] = StockMath.issueCost(s, price.get(o.itemId()));
                s = StockMath.issue(s, o.delta().negate());
            }
            state.put(k, s);
            after[i] = s.quantity();
        }

        // 3) chụp vật tư của dòng xuất sản phẩm có định mức (cần giá vốn đã tính), rồi lấy id để gắn vào sổ kho
        Map<String, Long> partId = new HashMap<>();
        if (!partsOfLine.isEmpty()) {
            List<Object[]> parts = new ArrayList<>();
            for (int i = 0; i < ops.size(); i++) {
                Op o = ops.get(i);
                if (o.partKey() != null) parts.add(new Object[]{v.getCompanyId(), v.getId(), o.lineId(), o.itemId(), o.delta().negate(), cost[i]});
            }
            jdbc.batchUpdate("INSERT INTO wh_document_line_parts (company_id, document_id, line_id, item_id, quantity, unit_cost) VALUES (?, ?, ?, ?, ?, ?)", parts);
            jdbc.query("SELECT id, line_id, item_id FROM wh_document_line_parts WHERE document_id = ?", rs -> { partId.put(rs.getLong("line_id") + ":" + rs.getLong("item_id"), rs.getLong("id")); }, v.getId());
        }

        // 4) ghi sổ kho (chỉ thêm) + cập nhật tồn
        Timestamp ts = Timestamp.valueOf(now);
        List<Object[]> moves = new ArrayList<>(ops.size());
        for (int i = 0; i < ops.size(); i++) {
            Op o = ops.get(i);
            Long pid = o.partKey() == null ? null : partId.get(o.lineId() + ":" + o.itemId());
            moves.add(new Object[]{v.getCompanyId(), o.warehouseId(), o.itemId(), v.getId(), o.lineId(), pid, o.delta(), cost[i], after[i], ts, user.getId()});
        }
        jdbc.batchUpdate("INSERT INTO wh_stock_movements (company_id, warehouse_id, item_id, document_id, line_id, part_id, quantity_delta, unit_cost, balance_after, moved_at, created_by) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", moves);
        List<Object[]> bal = new ArrayList<>(state.size());
        for (Map.Entry<Key, StockMath.State> e : state.entrySet()) {
            StockMath.State s = e.getValue();
            bal.add(new Object[]{s.quantity(), s.avgCost(), s.known(), e.getKey().warehouseId(), e.getKey().itemId()});
        }
        jdbc.batchUpdate("UPDATE wh_stock_balances SET quantity = ?, avg_cost = ?, cost_known = ? WHERE warehouse_id = ? AND item_id = ?", bal);

        // 5) giá vốn của dòng xuất (hiển thị trị giá): đơn giá bình quân của dòng
        if (v.getDocType() == DocType.ISSUE && !lines.isEmpty()) {
            Map<Long, BigDecimal> value = new HashMap<>();
            for (int i = 0; i < ops.size(); i++) {
                Op o = ops.get(i);
                if (o.lineId() != null && o.delta().signum() < 0) value.merge(o.lineId(), o.delta().negate().multiply(cost[i]), BigDecimal::add);
            }
            List<Object[]> upd = new ArrayList<>();
            for (Line l : lines) {
                BigDecimal total = value.get(l.id());
                if (total != null && l.quantity().signum() > 0) upd.add(new Object[]{total.divide(l.quantity(), 2, RoundingMode.HALF_UP), l.id()});
            }
            if (!upd.isEmpty()) jdbc.batchUpdate("UPDATE wh_document_lines SET unit_cost = ? WHERE id = ?", upd);
        }
    }
}
