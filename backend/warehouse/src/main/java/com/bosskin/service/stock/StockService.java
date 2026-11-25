package com.bosskin.service.stock;

import com.bosskin.core.AccountDirectory;
import com.bosskin.core.StockMath;
import com.bosskin.dto.WhPage;
import com.bosskin.dto.stock.StockDTO;
import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.*;

/** Tồn hiện tại, thẻ kho, mức dùng thực tế (so các phiếu tồn) và tổng quan. Mọi truy vấn lọc theo công ty và phạm vi kho của người dùng. */
@Service
@RequiredArgsConstructor
public class StockService {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final WhAccess access;
    private final AccountDirectory accounts;

    @Value("${warehouse.usage.unrecorded-threshold-percent:10}")
    private BigDecimal thresholdPercent;

    // ───── Tồn hiện tại ─────

    @Transactional(readOnly = true)
    public WhPage<StockDTO.Row> stock(User user, Long warehouseId, Long itemId, String keyword, String kind, String group, boolean belowMin, boolean negative,
                                      String groupBy, int page, int size) {
        access.requireView(user);
        size = Math.max(1, Math.min(size, 200));
        page = Math.max(0, page);
        boolean byItem = "item".equalsIgnoreCase(groupBy);
        MapSqlParameterSource p = new MapSqlParameterSource("c", WhAccess.companyId(user));
        StringBuilder w = new StringBuilder(" WHERE b.company_id = :c AND i.deleted = 0");
        if (!scope(user, warehouseId, "b.warehouse_id", w, p)) return WhPage.of(List.of(), page, size, 0);
        if (itemId != null) { w.append(" AND b.item_id = :item"); p.addValue("item", itemId); }
        if (kind != null && !kind.isBlank()) { w.append(" AND i.kind = :kind"); p.addValue("kind", kind.toUpperCase(Locale.ROOT)); }
        if (group != null && !group.isBlank()) { w.append(" AND i.item_group = :grp"); p.addValue("grp", group); }
        if (keyword != null && !keyword.isBlank()) {
            w.append(" AND (i.search_text LIKE :kw OR i.code LIKE :kwc)");
            p.addValue("kw", "%" + com.bosskin.core.SearchText.normalize(keyword) + "%").addValue("kwc", "%" + keyword.trim() + "%");
        }
        boolean cost = access.canSeeCost(user);
        String from = " FROM wh_stock_balances b JOIN wh_items i ON i.id = b.item_id JOIN wh_warehouses wh ON wh.id = b.warehouse_id";
        if (!byItem) {
            if (belowMin) w.append(" AND i.min_stock IS NOT NULL AND b.quantity < i.min_stock");
            if (negative) w.append(" AND b.quantity < 0");
            Long total = named.queryForObject("SELECT COUNT(*)" + from + w, p, Long.class);
            p.addValue("limit", size).addValue("offset", page * size);
            List<StockDTO.Row> rows = named.query("SELECT b.warehouse_id, wh.code AS wcode, wh.name AS wname, b.item_id, i.code, i.name, i.unit, i.kind, i.item_group, i.min_stock, "
                + "b.quantity, b.avg_cost, b.cost_known" + from + w + " ORDER BY i.code, wh.code LIMIT :limit OFFSET :offset", p, (rs, n) -> {
                BigDecimal q = rs.getBigDecimal("quantity");
                BigDecimal min = rs.getBigDecimal("min_stock");
                StockDTO.Row.RowBuilder rb = StockDTO.Row.builder().warehouseId(rs.getLong("warehouse_id")).warehouseCode(rs.getString("wcode")).warehouseName(rs.getString("wname"))
                    .itemId(rs.getLong("item_id")).itemCode(rs.getString("code")).itemName(rs.getString("name")).unit(rs.getString("unit")).kind(rs.getString("kind"))
                    .itemGroup(rs.getString("item_group")).quantity(q).minStock(min).status(status(q, min));
                if (cost) {
                    BigDecimal avg = rs.getBigDecimal("avg_cost");
                    rb.avgCost(avg).value(q.multiply(avg).setScale(2, RoundingMode.HALF_UP)).costKnown(rs.getBoolean("cost_known"));
                }
                return rb.build();
            });
            return WhPage.of(rows, page, size, total == null ? 0 : total);
        }
        // Gộp theo hàng: cộng mọi kho trong phạm vi
        String having = (belowMin ? " AND i.min_stock IS NOT NULL AND SUM(b.quantity) < i.min_stock" : "") + (negative ? " AND SUM(b.quantity) < 0" : "");
        String groupSql = " GROUP BY i.id, i.code, i.name, i.unit, i.kind, i.item_group, i.min_stock HAVING 1 = 1" + having;
        Long total = named.queryForObject("SELECT COUNT(*) FROM (SELECT i.id" + from + w + groupSql + ") t", p, Long.class);
        p.addValue("limit", size).addValue("offset", page * size);
        List<StockDTO.Row> rows = named.query("SELECT i.id, i.code, i.name, i.unit, i.kind, i.item_group, i.min_stock, SUM(b.quantity) AS q, SUM(b.quantity * b.avg_cost) AS val, MIN(b.cost_known) AS known"
            + from + w + groupSql + " ORDER BY i.code LIMIT :limit OFFSET :offset", p, (rs, n) -> {
            BigDecimal q = rs.getBigDecimal("q");
            BigDecimal min = rs.getBigDecimal("min_stock");
            StockDTO.Row.RowBuilder rb = StockDTO.Row.builder().itemId(rs.getLong("id")).itemCode(rs.getString("code")).itemName(rs.getString("name")).unit(rs.getString("unit"))
                .kind(rs.getString("kind")).itemGroup(rs.getString("item_group")).quantity(q).minStock(min).status(status(q, min));
            if (cost) {
                BigDecimal val = rs.getBigDecimal("val").setScale(2, RoundingMode.HALF_UP);
                rb.value(val).costKnown(rs.getBoolean("known")).avgCost(q.signum() > 0 ? val.divide(q, StockMath.COST_SCALE, RoundingMode.HALF_UP) : null);
            }
            return rb.build();
        });
        return WhPage.of(rows, page, size, total == null ? 0 : total);
    }

    private static String status(BigDecimal q, BigDecimal min) {
        if (q.signum() < 0) return "NEGATIVE";
        if (min != null && q.compareTo(min) < 0) return "BELOW_MIN";
        return "OK";
    }

    /**
     * Thêm điều kiện phạm vi kho vào {@code w}: kho được chọn (nếu có) phải nằm trong phạm vi, không thì chỉ lấy kho trong phạm vi.
     * @return false nếu người dùng không thấy kho nào (kết quả rỗng)
     */
    private boolean scope(User user, Long warehouseId, String col, StringBuilder w, MapSqlParameterSource p) {
        Set<Long> vis = access.visibleWarehouseIds(user);
        if (warehouseId != null) {
            if (vis != null && !vis.contains(warehouseId)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "error.warehouse.warehouse_forbidden|" + warehouseId);
            w.append(" AND ").append(col).append(" = :scopeWh");
            p.addValue("scopeWh", warehouseId);
            return true;
        }
        if (vis == null) return true;
        if (vis.isEmpty()) return false;
        w.append(" AND ").append(col).append(" IN (:scopeVis)");
        p.addValue("scopeVis", vis);
        return true;
    }

    // ───── Thẻ kho ─────

    @Transactional(readOnly = true)
    public StockDTO.Ledger ledger(User user, Long itemId, Long warehouseId, LocalDate from, LocalDate to, int page, int size) {
        access.requireView(user);
        if (itemId == null) throw WhAccess.bad("error.bad_request");
        size = Math.max(1, Math.min(size, 200));
        page = Math.max(0, page);
        Long companyId = WhAccess.companyId(user);
        List<VoucherDTO.Hit> hits = jdbc.query("SELECT id, code, name, unit, kind, EXISTS (SELECT 1 FROM wh_bom_lines bl WHERE bl.product_id = wh_items.id) AS has_bom FROM wh_items WHERE id = ? AND company_id = ? AND deleted = 0",
            (rs, n) -> VoucherDTO.Hit.builder().id(rs.getLong("id")).code(rs.getString("code")).name(rs.getString("name")).unit(rs.getString("unit")).kind(rs.getString("kind")).hasBom(rs.getBoolean("has_bom")).build(), itemId, companyId);
        if (hits.isEmpty()) throw WhAccess.notFound("error.warehouse.item_not_found");

        MapSqlParameterSource p = new MapSqlParameterSource("c", companyId).addValue("item", itemId);
        StringBuilder w = new StringBuilder(" WHERE m.company_id = :c AND m.item_id = :item");
        if (!scope(user, warehouseId, "m.warehouse_id", w, p)) {
            return StockDTO.Ledger.builder().item(hits.get(0)).opening(BigDecimal.ZERO).closing(BigDecimal.ZERO).entries(WhPage.of(List.of(), page, size, 0)).build();
        }
        String scopeSql = w.toString();
        Timestamp tFrom = from == null ? null : Timestamp.valueOf(from.atStartOfDay());
        Timestamp tTo = to == null ? null : Timestamp.valueOf(to.plusDays(1).atStartOfDay());
        // Tồn đầu kỳ: tồn sau dòng sổ cuối cùng của từng kho trước kỳ
        BigDecimal opening = BigDecimal.ZERO;
        if (tFrom != null) {
            MapSqlParameterSource op = new MapSqlParameterSource(p.getValues()).addValue("from", tFrom);
            opening = named.queryForObject("SELECT COALESCE(SUM(m.balance_after), 0) FROM wh_stock_movements m JOIN (SELECT m.warehouse_id, MAX(m.id) AS mid FROM wh_stock_movements m" + scopeSql
                + " AND m.moved_at < :from GROUP BY m.warehouse_id) x ON m.id = x.mid", op, BigDecimal.class);
        }
        StringBuilder rangeSql = new StringBuilder(scopeSql);
        if (tFrom != null) { rangeSql.append(" AND m.moved_at >= :from"); p.addValue("from", tFrom); }
        if (tTo != null) { rangeSql.append(" AND m.moved_at < :to"); p.addValue("to", tTo); }
        Long total = named.queryForObject("SELECT COUNT(*) FROM wh_stock_movements m" + rangeSql, p, Long.class);
        BigDecimal sumDelta = named.queryForObject("SELECT COALESCE(SUM(m.quantity_delta), 0) FROM wh_stock_movements m" + rangeSql, p, BigDecimal.class);
        // Xem mọi kho: "tồn sau" là tổng chạy của các kho → cần tổng các dòng đứng trước trang này
        BigDecimal prefix = BigDecimal.ZERO;
        boolean running = warehouseId == null;
        if (running && page > 0) {
            MapSqlParameterSource pp = new MapSqlParameterSource(p.getValues()).addValue("off", page * size);
            prefix = named.queryForObject("SELECT COALESCE(SUM(t.quantity_delta), 0) FROM (SELECT m.quantity_delta FROM wh_stock_movements m" + rangeSql + " ORDER BY m.id LIMIT :off) t", pp, BigDecimal.class);
        }
        p.addValue("limit", size).addValue("offset", page * size);
        boolean cost = access.canSeeCost(user);
        BigDecimal[] run = {opening.add(prefix)};
        List<StockDTO.LedgerRow> raw = named.query("SELECT m.id, m.document_id, d.doc_no, d.doc_type, d.doc_date, d.counterparty, d.reason, m.warehouse_id, w.code AS wcode, m.quantity_delta, "
            + "m.unit_cost, m.balance_after, m.created_by, u.email AS email, m.moved_at, pi.code AS product_code, pv.quantity AS prov_qty FROM wh_stock_movements m JOIN wh_documents d ON d.id = m.document_id "
            + "JOIN wh_warehouses w ON w.id = m.warehouse_id LEFT JOIN users u ON u.id = m.created_by LEFT JOIN wh_document_lines pl ON pl.id = m.line_id AND m.part_id IS NOT NULL "
            + "LEFT JOIN wh_items pi ON pi.id = pl.item_id LEFT JOIN wh_provisional_layers pv ON pv.movement_id = m.id" + rangeSql + " ORDER BY m.id LIMIT :limit OFFSET :offset", p, (rs, n) -> {
            BigDecimal delta = rs.getBigDecimal("quantity_delta");
            BigDecimal bal;
            if (running) { run[0] = run[0].add(delta); bal = run[0]; } else bal = rs.getBigDecimal("balance_after");
            String cp = rs.getString("counterparty");
            StockDTO.LedgerRow.LedgerRowBuilder b = StockDTO.LedgerRow.builder().movementId(rs.getLong("id")).docId(rs.getLong("document_id")).docNo(rs.getString("doc_no"))
                .docType(rs.getString("doc_type")).docDate(rs.getDate("doc_date").toLocalDate()).description(cp != null ? cp : rs.getString("reason")).warehouseId(rs.getLong("warehouse_id"))
                .warehouseCode(rs.getString("wcode")).inQty(delta.signum() > 0 ? delta : null).outQty(delta.signum() < 0 ? delta.negate() : null).balanceAfter(bal)
                .createdByName(rs.getString("email")).postedAt(rs.getTimestamp("moved_at").toLocalDateTime()).forProduct(rs.getString("product_code"));
            if (cost) {
                BigDecimal uc = rs.getBigDecimal("unit_cost");
                b.unitCost(uc).value(delta.abs().multiply(uc).setScale(2, RoundingMode.HALF_UP));
                b.provisionalQty(rs.getBigDecimal("prov_qty"));
            }
            return b.build();
        });
        // Tên người ghi sổ: tên người gắn tài khoản nếu có (nhân sự), không thì email
        Set<Long> ids = new HashSet<>();
        jdbc.query("SELECT DISTINCT created_by FROM (SELECT created_by FROM wh_stock_movements WHERE company_id = ? AND item_id = ? ORDER BY id DESC LIMIT 5000) t WHERE created_by IS NOT NULL", rs -> { ids.add(rs.getLong(1)); }, companyId, itemId);
        Map<Long, String> names = ids.isEmpty() ? Map.of() : accounts.displayNamesOf(ids);
        if (!names.isEmpty()) raw = relabel(raw, names, companyId);
        BigDecimal closing = opening.add(sumDelta);
        return StockDTO.Ledger.builder().item(hits.get(0)).opening(opening).closing(closing).entries(WhPage.of(raw, page, size, total == null ? 0 : total)).build();
    }

    /** Hiện tên người thay email khi nhân sự cung cấp được (tra theo email → id tài khoản). */
    private List<StockDTO.LedgerRow> relabel(List<StockDTO.LedgerRow> rows, Map<Long, String> names, Long companyId) {
        Map<String, Long> idByEmail = new HashMap<>();
        jdbc.query("SELECT id, email FROM users WHERE company_id = ?", rs -> { idByEmail.put(rs.getString("email"), rs.getLong("id")); }, companyId);
        List<StockDTO.LedgerRow> out = new ArrayList<>(rows.size());
        for (StockDTO.LedgerRow r : rows) {
            Long uid = idByEmail.get(r.getCreatedByName());
            String name = uid == null ? null : names.get(uid);
            out.add(name == null ? r : StockDTO.LedgerRow.builder().movementId(r.getMovementId()).docId(r.getDocId()).docNo(r.getDocNo()).docType(r.getDocType()).docDate(r.getDocDate())
                .description(r.getDescription()).warehouseId(r.getWarehouseId()).warehouseCode(r.getWarehouseCode()).inQty(r.getInQty()).outQty(r.getOutQty()).balanceAfter(r.getBalanceAfter())
                .unitCost(r.getUnitCost()).value(r.getValue()).createdByName(name).postedAt(r.getPostedAt()).forProduct(r.getForProduct()).provisionalQty(r.getProvisionalQty()).build());
        }
        return out;
    }

    // ───── Điều chỉnh giá vốn khi nhập bù ─────

    /** Danh sách điều chỉnh giá vốn hàng xuất (mới nhất trước). Cần quyền xem giá vốn; theo phạm vi kho của người xem. */
    public WhPage<StockDTO.CostAdjustment> costAdjustments(User user, Long warehouseId, Long itemId, LocalDate from, LocalDate to, int page, int size) {
        access.requireView(user);
        if (!access.canSeeCost(user)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.denied");
        size = Math.max(1, Math.min(size, 200));
        page = Math.max(0, page);
        MapSqlParameterSource p = new MapSqlParameterSource("c", WhAccess.companyId(user));
        StringBuilder w = new StringBuilder(" WHERE a.company_id = :c");
        if (!scope(user, warehouseId, "a.warehouse_id", w, p)) return WhPage.of(List.of(), page, size, 0);
        if (itemId != null) { w.append(" AND a.item_id = :item"); p.addValue("item", itemId); }
        if (from != null) { w.append(" AND a.created_at >= :from"); p.addValue("from", Timestamp.valueOf(from.atStartOfDay())); }
        if (to != null) { w.append(" AND a.created_at < :to"); p.addValue("to", Timestamp.valueOf(to.plusDays(1).atStartOfDay())); }
        Long total = named.queryForObject("SELECT COUNT(*) FROM wh_cost_adjustments a" + w, p, Long.class);
        p.addValue("limit", size).addValue("offset", page * size);
        List<StockDTO.CostAdjustment> rows = named.query("SELECT a.id, a.kind, a.warehouse_id, wh.code AS wcode, a.item_id, i.code AS icode, i.name AS iname, im.document_id AS issue_doc, idoc.doc_no AS issue_no, "
            + "rm.document_id AS receipt_doc, rdoc.doc_no AS receipt_no, a.quantity, a.provisional_cost, a.actual_cost, a.delta_value, a.created_at FROM wh_cost_adjustments a "
            + "JOIN wh_warehouses wh ON wh.id = a.warehouse_id JOIN wh_items i ON i.id = a.item_id JOIN wh_stock_movements im ON im.id = a.issue_movement_id JOIN wh_documents idoc ON idoc.id = im.document_id "
            + "LEFT JOIN wh_stock_movements rm ON rm.id = a.receipt_movement_id LEFT JOIN wh_documents rdoc ON rdoc.id = rm.document_id" + w + " ORDER BY a.id DESC LIMIT :limit OFFSET :offset", p,
            (rs, n) -> StockDTO.CostAdjustment.builder().id(rs.getLong("id")).kind(rs.getString("kind")).warehouseId(rs.getLong("warehouse_id")).warehouseCode(rs.getString("wcode"))
                .itemId(rs.getLong("item_id")).itemCode(rs.getString("icode")).itemName(rs.getString("iname")).issueDocId(rs.getLong("issue_doc")).issueDocNo(rs.getString("issue_no"))
                .receiptDocId(rs.getObject("receipt_doc") == null ? null : rs.getLong("receipt_doc")).receiptDocNo(rs.getString("receipt_no")).quantity(rs.getBigDecimal("quantity"))
                .provisionalCost(rs.getBigDecimal("provisional_cost")).actualCost(rs.getBigDecimal("actual_cost")).deltaValue(rs.getBigDecimal("delta_value"))
                .createdAt(rs.getTimestamp("created_at").toLocalDateTime()).build());
        return WhPage.of(rows, page, size, total == null ? 0 : total);
    }

    // ───── Mức dùng thực tế ─────

    private record Count(LocalDate date, BigDecimal qty) {}

    @Transactional(readOnly = true)
    public List<StockDTO.UsageRow> usage(User user, Long warehouseId, Long itemId, LocalDate from, LocalDate to, String groupBy, boolean warningsOnly) {
        access.requireView(user);
        if (from == null || to == null || to.isBefore(from)) throw WhAccess.bad("error.bad_request");
        Long companyId = WhAccess.companyId(user);
        if (warehouseId == null) {
            Set<Long> vis = access.visibleWarehouseIds(user);
            if (vis != null && vis.size() == 1) warehouseId = vis.iterator().next();
            else if (vis != null && vis.isEmpty()) return List.of();
            else throw WhAccess.bad("error.bad_request");
        }
        StringBuilder chk = new StringBuilder();
        if (!scope(user, warehouseId, "x", chk, new MapSqlParameterSource())) return List.of();
        // "count": theo từng cặp hai lần đếm liên tiếp (dùng cho danh sách cảnh báo); còn lại: theo kỳ ngày / tuần / tháng / quý / năm
        boolean pairs = "count".equalsIgnoreCase(groupBy);
        List<StockMath.Period> periods = pairs ? List.of() : StockMath.periods(from, to, StockMath.Group.parse(groupBy));

        // Các lần đếm đã chốt của kho tới hết kỳ, theo hàng, tăng dần theo ngày
        MapSqlParameterSource cp = new MapSqlParameterSource("c", companyId).addValue("w", warehouseId).addValue("to", java.sql.Date.valueOf(to));
        String itemSql = "";
        if (itemId != null) { itemSql = " AND l.item_id = :item"; cp.addValue("item", itemId); }
        Map<Long, List<Count>> counts = new HashMap<>();
        named.query("SELECT l.item_id, d.doc_date, l.quantity FROM wh_document_lines l JOIN wh_documents d ON d.id = l.document_id WHERE d.company_id = :c AND d.warehouse_id = :w "
            + "AND d.doc_type = 'COUNT' AND d.status = 'POSTED' AND d.deleted = 0 AND d.doc_date <= :to AND l.quantity IS NOT NULL" + itemSql + " ORDER BY d.doc_date", cp,
            rs -> { counts.computeIfAbsent(rs.getLong("item_id"), k -> new ArrayList<>()).add(new Count(rs.getDate("doc_date").toLocalDate(), rs.getBigDecimal("quantity"))); });
        if (counts.isEmpty()) return List.of();

        // Nhập thêm (nhập + chuyển đến − chuyển đi, kể cả phiếu đảo) và đã ghi nhận (xuất) theo ngày phiếu
        LocalDate minDate = counts.values().stream().map(l -> l.get(0).date()).min(Comparator.naturalOrder()).orElse(from);
        MapSqlParameterSource mp = new MapSqlParameterSource("c", companyId).addValue("w", warehouseId).addValue("min", java.sql.Date.valueOf(minDate)).addValue("to", java.sql.Date.valueOf(to));
        Map<Long, List<Object[]>> flows = new HashMap<>();   // item → {date, in(+/-), out(+)}
        named.query("SELECT m.item_id, d.doc_date, d.doc_type, SUM(m.quantity_delta) AS delta FROM wh_stock_movements m JOIN wh_documents d ON d.id = m.document_id "
            + "WHERE m.company_id = :c AND m.warehouse_id = :w AND d.doc_date > :min AND d.doc_date <= :to AND d.doc_type IN ('RECEIPT', 'TRANSFER', 'ISSUE')" + itemSql.replace("l.item_id", "m.item_id")
            + " GROUP BY m.item_id, d.doc_date, d.doc_type", mp.addValue("item", itemId), rs -> {
            BigDecimal delta = rs.getBigDecimal("delta");
            boolean issue = "ISSUE".equals(rs.getString("doc_type"));
            flows.computeIfAbsent(rs.getLong("item_id"), k -> new ArrayList<>()).add(new Object[]{rs.getDate("doc_date").toLocalDate(), issue ? BigDecimal.ZERO : delta, issue ? delta.negate() : BigDecimal.ZERO});
        });
        Map<Long, String[]> info = new HashMap<>();
        named.query("SELECT id, code, name, unit FROM wh_items WHERE id IN (:ids)", new MapSqlParameterSource("ids", counts.keySet()),
            rs -> { info.put(rs.getLong("id"), new String[]{rs.getString("code"), rs.getString("name"), rs.getString("unit")}); });

        List<StockDTO.UsageRow> out = new ArrayList<>();
        List<Long> itemIds = new ArrayList<>(counts.keySet());
        itemIds.sort(Comparator.comparing(id -> info.get(id)[0]));
        for (Long id : itemIds) {
            List<Count> cs = counts.get(id);
            String[] inf = info.get(id);
            List<Count[]> windows = new ArrayList<>();
            List<StockMath.Period> shown = new ArrayList<>();
            if (pairs) {
                for (int i = 1; i < cs.size(); i++) {
                    if (cs.get(i).date().isBefore(from) || cs.get(i).date().isAfter(to)) continue;
                    windows.add(new Count[]{cs.get(i - 1), cs.get(i)});
                    shown.add(new StockMath.Period(cs.get(i - 1).date(), cs.get(i).date()));
                }
            } else {
                for (StockMath.Period per : periods) { windows.add(new Count[]{last(cs, per.from()), last(cs, per.to())}); shown.add(per); }
            }
            for (int wi = 0; wi < windows.size(); wi++) {
                StockMath.Period per = shown.get(wi);
                Count c1 = windows.get(wi)[0];
                Count c2 = windows.get(wi)[1];
                StockDTO.UsageRow.UsageRowBuilder b = StockDTO.UsageRow.builder().itemId(id).itemCode(inf[0]).itemName(inf[1]).unit(inf[2]).periodFrom(per.from()).periodTo(per.to());
                if (c1 == null || c2 == null || !c2.date().isAfter(c1.date())) {
                    if (!warningsOnly) out.add(b.warning("NO_COUNT").build());
                    continue;
                }
                BigDecimal received = BigDecimal.ZERO, recorded = BigDecimal.ZERO;
                for (Object[] f : flows.getOrDefault(id, List.of())) {
                    LocalDate d = (LocalDate) f[0];
                    if (d.isAfter(c1.date()) && !d.isAfter(c2.date())) { received = received.add((BigDecimal) f[1]); recorded = recorded.add((BigDecimal) f[2]); }
                }
                StockMath.Usage u = StockMath.usage(c1.qty(), received, c2.qty(), recorded, thresholdPercent);
                if (warningsOnly && u.warning() == null) continue;
                out.add(b.countOpening(u.countOpening()).received(u.received()).countClosing(u.countClosing()).actualUsage(u.actualUsage()).recorded(u.recorded()).unrecorded(u.unrecorded())
                    .warning(u.warning() == null ? null : u.warning().name()).build());
            }
        }
        return out;
    }

    private static Count last(List<Count> sorted, LocalDate notAfter) {
        Count r = null;
        for (Count c : sorted) { if (c.date().isAfter(notAfter)) break; r = c; }
        return r;
    }

    // ───── Tổng quan ─────

    @Transactional(readOnly = true)
    public StockDTO.Overview overview(User user) {
        access.requireView(user);
        Long companyId = WhAccess.companyId(user);
        Set<Long> vis = access.visibleWarehouseIds(user);
        boolean manage = user.can(WarehouseFeatureModule.PERM_MANAGE);
        Long items = jdbc.queryForObject("SELECT COUNT(*) FROM wh_items WHERE company_id = ? AND deleted = 0 AND active = 1", Long.class, companyId);
        MapSqlParameterSource p = new MapSqlParameterSource("c", companyId);
        StringBuilder wc = new StringBuilder();
        StringBuilder dc = new StringBuilder();
        StringBuilder bc = new StringBuilder();
        boolean any = true;
        if (vis != null) {
            if (vis.isEmpty()) any = false;
            else { p.addValue("vis", vis); wc.append(manage ? "" : " AND id IN (:vis)"); dc.append(" AND (warehouse_id IN (:vis) OR to_warehouse_id IN (:vis))"); bc.append(" AND b.warehouse_id IN (:vis)"); }
        }
        long whCount = any || manage ? named.queryForObject("SELECT COUNT(*) FROM wh_warehouses WHERE company_id = :c AND deleted = 0 AND active = 1" + wc, p, Long.class) : 0;
        long drafts = any ? named.queryForObject("SELECT COUNT(*) FROM wh_documents WHERE company_id = :c AND deleted = 0 AND status = 'DRAFT'" + dc, p, Long.class) : 0;
        List<StockDTO.OverviewStock> below = any ? overviewList(p, bc, "b.quantity >= 0 AND i.min_stock IS NOT NULL AND b.quantity < i.min_stock") : List.of();
        List<StockDTO.OverviewStock> neg = any ? overviewList(p, bc, "b.quantity < 0") : List.of();
        return StockDTO.Overview.builder().itemCount(items == null ? 0 : items).warehouseCount(whCount).draftCount(drafts).belowMin(below).negative(neg).build();
    }

    private List<StockDTO.OverviewStock> overviewList(MapSqlParameterSource p, StringBuilder scope, String cond) {
        return named.query("SELECT i.id, i.code, i.name, i.unit, wh.code AS wcode, b.quantity, i.min_stock FROM wh_stock_balances b JOIN wh_items i ON i.id = b.item_id "
            + "JOIN wh_warehouses wh ON wh.id = b.warehouse_id WHERE b.company_id = :c AND i.deleted = 0 AND i.active = 1 AND " + cond + scope + " ORDER BY b.quantity LIMIT 20", p,
            (rs, n) -> StockDTO.OverviewStock.builder().itemId(rs.getLong("id")).itemCode(rs.getString("code")).itemName(rs.getString("name")).unit(rs.getString("unit"))
                .warehouseCode(rs.getString("wcode")).quantity(rs.getBigDecimal("quantity")).minStock(rs.getBigDecimal("min_stock")).build());
    }
}
