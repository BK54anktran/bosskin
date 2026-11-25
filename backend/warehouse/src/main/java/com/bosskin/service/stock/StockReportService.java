package com.bosskin.service.stock;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.stock.StockDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.warehouse.WhAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

/**
 * Báo cáo Nhập – Xuất – Tồn theo kỳ, tính từ sổ kho (nguồn sự thật). Tồn đầu kỳ = tồn sau dòng sổ cuối trước kỳ, tồn cuối kỳ = tồn sau dòng sổ cuối trong / trước hết kỳ;
 * giá trị tồn = tồn × giá vốn bình quân sau dòng đó ({@code avg_cost_after}); giá trị nhập / xuất = Σ số lượng × đơn giá của dòng sổ.
 * Lọc theo công ty và phạm vi kho của người xem; giá trị chỉ trả khi có quyền xem giá vốn.
 */
@Service
@RequiredArgsConstructor
public class StockReportService {

    private final NamedParameterJdbcTemplate named;
    private final WhAccess access;

    private static final int MAX_PAGE = 500;
    /** Số dòng tối đa của một lần xuất Excel (cùng quy tắc với các loại chỉ xuất khác của Kho). */
    public static final int MAX_EXPORT = 50_000;

    @Transactional(readOnly = true)
    public StockDTO.Report report(User user, LocalDate from, LocalDate to, Long warehouseId, Long itemId, String keyword, String kind, String group, String groupBy, int page, int size) {
        return load(user, from, to, warehouseId, itemId, keyword, kind, group, groupBy, page, Math.min(size, MAX_PAGE));
    }

    /** Toàn bộ dòng báo cáo (tối đa {@link #MAX_EXPORT}) cho xuất Excel — cùng truy vấn, quyền và phạm vi kho với màn hình. */
    @Transactional(readOnly = true)
    public StockDTO.Report exportAll(User user, LocalDate from, LocalDate to, Long warehouseId, String groupBy) {
        return load(user, from, to, warehouseId, null, null, null, null, groupBy, 0, MAX_EXPORT);
    }

    private StockDTO.Report load(User user, LocalDate from, LocalDate to, Long warehouseId, Long itemId, String keyword, String kind, String group, String groupBy, int page, int size) {
        access.requireView(user);
        if (from == null || to == null || to.isBefore(from)) throw WhAccess.bad("error.warehouse.report_range_invalid");
        boolean byItem = "item".equalsIgnoreCase(groupBy);
        size = Math.max(1, size);
        page = Math.max(0, page);
        boolean cost = access.canSeeCost(user);
        MapSqlParameterSource p = new MapSqlParameterSource("c", WhAccess.companyId(user))
            .addValue("from", Timestamp.valueOf(from.atStartOfDay())).addValue("to", Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        StringBuilder mw = new StringBuilder(" WHERE m.company_id = :c AND m.moved_at < :to");
        StringBuilder iw = new StringBuilder(" WHERE i.deleted = 0");
        if (!access.scope(user, warehouseId, "m.warehouse_id", mw, p)) return empty(from, to, byItem, cost, page, size);
        if (itemId != null) { mw.append(" AND m.item_id = :item"); p.addValue("item", itemId); }
        if (kind != null && !kind.isBlank()) { iw.append(" AND i.kind = :kind"); p.addValue("kind", kind); }
        if (group != null && !group.isBlank()) { iw.append(" AND i.item_group = :grp"); p.addValue("grp", group); }
        if (keyword != null && !keyword.isBlank()) {
            iw.append(" AND (i.code LIKE :kw OR i.name LIKE :kw)");
            p.addValue("kw", "%" + keyword.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        // Gộp theo hàng trên MỌI kho: chuyển kho là việc nội bộ (kho đi và kho đến cùng nằm trong báo cáo) nên không tính vào nhập / xuất.
        // Người chỉ thấy một phần kho (hoặc đang lọc một kho) thì chuyển kho vẫn là nhập / xuất thật của phạm vi họ thấy.
        String notTransfer = byItem && warehouseId == null && access.visibleWarehouseIds(user) == null ? " AND d.doc_type <> 'TRANSFER'" : "";
        // Mỗi (kho, hàng): cộng nhập / xuất trong kỳ + id dòng sổ cuối trước kỳ và cuối kỳ (một lượt quét sổ)
        String detail = "SELECT i.id AS item_id, i.code AS icode, i.name AS iname, i.unit AS unit, w.id AS warehouse_id, w.code AS wcode, "
            + "COALESCE(o.balance_after, 0) AS open_q, COALESCE(o.balance_after * o.avg_cost_after, 0) AS open_v, "
            + "x.in_q, x.in_v, x.out_q, x.out_v, "
            + "COALESCE(c.balance_after, 0) AS close_q, COALESCE(c.balance_after * c.avg_cost_after, 0) AS close_v "
            + "FROM (SELECT m.warehouse_id, m.item_id, "
            + "COALESCE(SUM(CASE WHEN m.moved_at >= :from AND m.quantity_delta > 0" + notTransfer + " THEN m.quantity_delta END), 0) AS in_q, "
            + "COALESCE(SUM(CASE WHEN m.moved_at >= :from AND m.quantity_delta > 0" + notTransfer + " THEN m.quantity_delta * m.unit_cost END), 0) AS in_v, "
            + "COALESCE(SUM(CASE WHEN m.moved_at >= :from AND m.quantity_delta < 0" + notTransfer + " THEN -m.quantity_delta END), 0) AS out_q, "
            + "COALESCE(SUM(CASE WHEN m.moved_at >= :from AND m.quantity_delta < 0" + notTransfer + " THEN -m.quantity_delta * m.unit_cost END), 0) AS out_v, "
            + "MAX(CASE WHEN m.moved_at < :from THEN m.id END) AS open_id, MAX(m.id) AS close_id "
            + "FROM wh_stock_movements m JOIN wh_documents d ON d.id = m.document_id" + mw + " GROUP BY m.warehouse_id, m.item_id) x "
            + "LEFT JOIN wh_stock_movements o ON o.id = x.open_id LEFT JOIN wh_stock_movements c ON c.id = x.close_id "
            + "JOIN wh_items i ON i.id = x.item_id JOIN wh_warehouses w ON w.id = x.warehouse_id" + iw
            + " AND (x.in_q <> 0 OR x.out_q <> 0 OR COALESCE(o.balance_after, 0) <> 0 OR COALESCE(c.balance_after, 0) <> 0)";
        String sums = "SUM(open_q) AS open_q, SUM(open_v) AS open_v, SUM(in_q) AS in_q, SUM(in_v) AS in_v, SUM(out_q) AS out_q, SUM(out_v) AS out_v, SUM(close_q) AS close_q, SUM(close_v) AS close_v";
        String grouped = byItem
            ? "SELECT item_id, icode, iname, unit, NULL AS warehouse_id, NULL AS wcode, " + sums + " FROM (" + detail + ") t GROUP BY item_id, icode, iname, unit"
            : detail;
        Long total = named.queryForObject("SELECT COUNT(*) FROM (" + grouped + ") g", p, Long.class);
        StockDTO.ReportRow totals = named.queryForObject("SELECT " + sums + " FROM (" + grouped + ") g", p, (rs, n) -> row(rs, cost, true));
        p.addValue("limit", size).addValue("offset", page * size);
        List<StockDTO.ReportRow> rows = named.query("SELECT * FROM (" + grouped + ") g ORDER BY icode, wcode LIMIT :limit OFFSET :offset", p, (rs, n) -> row(rs, cost, false));
        return StockDTO.Report.builder().from(from).to(to).groupBy(byItem ? "item" : "warehouse").costVisible(cost).totals(totals).rows(WhPage.of(rows, page, size, total == null ? 0 : total)).build();
    }

    private static StockDTO.Report empty(LocalDate from, LocalDate to, boolean byItem, boolean cost, int page, int size) {
        return StockDTO.Report.builder().from(from).to(to).groupBy(byItem ? "item" : "warehouse").costVisible(cost).totals(StockDTO.ReportRow.builder().openingQty(BigDecimal.ZERO)
            .inQty(BigDecimal.ZERO).outQty(BigDecimal.ZERO).closingQty(BigDecimal.ZERO).build()).rows(WhPage.of(List.of(), page, size, 0)).build();
    }

    private static StockDTO.ReportRow row(java.sql.ResultSet rs, boolean cost, boolean totals) throws java.sql.SQLException {
        StockDTO.ReportRow.ReportRowBuilder b = StockDTO.ReportRow.builder().openingQty(rs.getBigDecimal("open_q")).inQty(rs.getBigDecimal("in_q"))
            .outQty(rs.getBigDecimal("out_q")).closingQty(rs.getBigDecimal("close_q"));
        if (!totals) {
            b.itemId(rs.getLong("item_id")).itemCode(rs.getString("icode")).itemName(rs.getString("iname")).unit(rs.getString("unit"));
            if (rs.getObject("warehouse_id") != null) b.warehouseId(rs.getLong("warehouse_id")).warehouseCode(rs.getString("wcode"));
        }
        if (cost) b.openingValue(money(rs.getBigDecimal("open_v"))).inValue(money(rs.getBigDecimal("in_v"))).outValue(money(rs.getBigDecimal("out_v"))).closingValue(money(rs.getBigDecimal("close_v")));
        return b.build();
    }

    private static BigDecimal money(BigDecimal v) { return v == null ? BigDecimal.ZERO : v.setScale(2, java.math.RoundingMode.HALF_UP); }
}
