package com.bosskin.repository.item;

import com.bosskin.dto.item.ItemDTO;
import com.bosskin.entity.item.CodeType;
import com.bosskin.entity.item.ItemKind;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Truy vấn đọc của hàng bằng SQL trực tiếp (danh sách có tìm kiếm trên mã phụ, gợi ý tìm hàng, tra mã): tránh nạp thực thể, gọn khi có hàng nghìn mã.
 * Mọi truy vấn lọc theo công ty và bỏ hàng đã xoá mềm.
 */
@Repository
public class ItemQuery {

    private final NamedParameterJdbcTemplate jdbc;

    public ItemQuery(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final String COLS = "i.id, i.code, i.name, i.unit, i.kind, i.item_group, i.min_stock, i.purchase_price, i.description, "
        + "i.image_url, i.active, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id) AS has_bom";

    /** Chuỗi LIKE chứa {@code kw} đã chuẩn hoá (bỏ ký tự đặc biệt của LIKE). */
    public static String like(String normalized) {
        String esc = normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + esc + "%";
    }

    public Page<ItemDTO.Response> list(Long companyId, ItemKind kind, String normalizedKeyword, String group, Boolean active, Long warehouseId, Pageable pageable) {
        StringBuilder where = new StringBuilder(" WHERE i.company_id = :cid AND i.deleted = 0");
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId);
        if (kind != null) { where.append(" AND i.kind = :kind"); p.addValue("kind", kind.name()); }
        if (group != null && !group.isBlank()) { where.append(" AND i.item_group = :grp"); p.addValue("grp", group.trim()); }
        if (active != null) { where.append(" AND i.active = :active"); p.addValue("active", active ? 1 : 0); }
        if (normalizedKeyword != null && !normalizedKeyword.isBlank()) {
            where.append(" AND (i.search_text LIKE :kw OR EXISTS (SELECT 1 FROM wh_item_codes c WHERE c.item_id = i.id AND c.search_text LIKE :kw))");
            p.addValue("kw", like(normalizedKeyword));
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM wh_items i" + where, p, Long.class);
        p.addValue("lim", pageable.getPageSize()).addValue("off", pageable.getOffset());
        final boolean withStock = warehouseId != null;
        if (withStock) p.addValue("wid", warehouseId);
        String stockCol = withStock ? ", (SELECT s.quantity FROM wh_stock_balances s WHERE s.warehouse_id = :wid AND s.item_id = i.id) AS stock" : "";
        List<ItemDTO.Response> rows = jdbc.query(
            "SELECT " + COLS + stockCol + " FROM wh_items i" + where + " ORDER BY i.code LIMIT :lim OFFSET :off", p, (rs, n) -> mapResponse(rs, withStock));
        return new PageImpl<>(rows, pageable, total == null ? 0 : total);
    }

    private static ItemDTO.Response mapResponse(ResultSet rs, boolean withStock) throws SQLException {
        ItemDTO.Response r = new ItemDTO.Response();
        r.setId(rs.getLong("id"));
        r.setCode(rs.getString("code"));
        r.setName(rs.getString("name"));
        r.setUnit(rs.getString("unit"));
        r.setKind(ItemKind.valueOf(rs.getString("kind")));
        r.setItemGroup(rs.getString("item_group"));
        r.setMinStock(rs.getBigDecimal("min_stock"));
        r.setPurchasePrice(rs.getBigDecimal("purchase_price"));
        r.setDescription(rs.getString("description"));
        r.setImageUrl(rs.getString("image_url"));
        r.setActive(rs.getBoolean("active"));
        r.setHasBom(rs.getBoolean("has_bom"));
        r.setOwnStock(rs.getBoolean("own_stock"));
        if (withStock && (r.getKind() != ItemKind.PRODUCT || !r.isHasBom() || r.isOwnStock())) r.setStock(rs.getBigDecimal("stock"));
        return r;
    }

    private static ItemDTO.Hit mapHit(ResultSet rs, boolean withStock) throws SQLException {
        ItemDTO.Hit h = new ItemDTO.Hit();
        h.setId(rs.getLong("id"));
        h.setCode(rs.getString("code"));
        h.setName(rs.getString("name"));
        h.setUnit(rs.getString("unit"));
        h.setKind(ItemKind.valueOf(rs.getString("kind")));
        h.setHasBom(rs.getBoolean("has_bom"));
        h.setOwnStock(rs.getBoolean("own_stock"));
        if (withStock) h.setStock(rs.getBigDecimal("stock"));
        return h;
    }

    /**
     * Gợi ý tìm hàng đang dùng: khớp mã nội bộ, tên hoặc mã phụ (đã chuẩn hoá bỏ dấu). Sắp mã trùng hẳn trước, mã bắt đầu bằng trước, còn lại theo mã.
     *
     * @param warehouseId khác null thì kèm tồn của kho đó
     */
    public List<ItemDTO.Hit> search(Long companyId, String normalizedQ, String rawUpperQ, ItemKind kind, Long warehouseId, int limit) {
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId)
            .addValue("kw", like(normalizedQ))
            .addValue("raw", rawUpperQ)
            .addValue("rawPrefix", like(rawUpperQ).substring(1))   // bỏ % đầu: khớp tiền tố
            .addValue("lim", limit);
        StringBuilder sql = new StringBuilder("SELECT i.id, i.code, i.name, i.unit, i.kind, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id) AS has_bom");
        if (warehouseId != null) {
            sql.append(", (SELECT s.quantity FROM wh_stock_balances s WHERE s.warehouse_id = :wid AND s.item_id = i.id) AS stock");
            p.addValue("wid", warehouseId);
        }
        sql.append(" FROM wh_items i WHERE i.company_id = :cid AND i.deleted = 0 AND i.active = 1");
        if (kind != null) { sql.append(" AND i.kind = :kind"); p.addValue("kind", kind.name()); }
        sql.append(" AND (i.search_text LIKE :kw OR EXISTS (SELECT 1 FROM wh_item_codes c WHERE c.item_id = i.id AND c.search_text LIKE :kw))");
        sql.append(" ORDER BY CASE WHEN i.code = :raw THEN 0 WHEN i.code LIKE :rawPrefix THEN 1 ELSE 2 END, i.code LIMIT :lim");
        final boolean withStock = warehouseId != null;
        return jdbc.query(sql.toString(), p, (rs, n) -> mapHit(rs, withStock));
    }

    /** Mã phụ khớp {@code normalizedQ} của các hàng (để ghi nhãn "khớp mã …" cho gợi ý): id hàng → (mã, loại) đầu tiên. */
    public Map<Long, Object[]> matchedCodes(Long companyId, List<Long> itemIds, String normalizedQ) {
        Map<Long, Object[]> out = new LinkedHashMap<>();
        if (itemIds.isEmpty()) return out;
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId).addValue("ids", itemIds).addValue("kw", like(normalizedQ));
        jdbc.query("SELECT c.item_id, c.code, c.code_type FROM wh_item_codes c WHERE c.company_id = :cid AND c.item_id IN (:ids) "
                + "AND c.search_text LIKE :kw ORDER BY c.id", p, rs -> {
            out.putIfAbsent(rs.getLong("item_id"), new Object[]{rs.getString("code"), CodeType.valueOf(rs.getString("code_type"))});
        });
        return out;
    }

    /**
     * Tra đúng một mã (quét mã vạch / nhập theo mã nhà cung cấp): mã nội bộ trước, rồi mã vạch, rồi mã nhà cung cấp. Cùng một hàng chỉ xuất hiện một lần.
     */
    public List<ItemDTO.Hit> byCode(Long companyId, String code) {
        String c = code == null ? "" : code.trim();
        List<ItemDTO.Hit> out = new ArrayList<>();
        if (c.isEmpty()) return out;
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId).addValue("code", c);
        String base = "SELECT i.id, i.code, i.name, i.unit, i.kind, i.own_stock, EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id) AS has_bom "
            + "FROM wh_items i WHERE i.company_id = :cid AND i.deleted = 0 AND i.active = 1 AND ";
        add(out, jdbc.query(base + "i.code = :code ORDER BY i.id", p, (rs, n) -> mapHit(rs, false)), null, null);
        for (CodeType type : CodeType.values()) {
            p.addValue("type", type.name());
            List<ItemDTO.Hit> hits = jdbc.query(base + "EXISTS (SELECT 1 FROM wh_item_codes k WHERE k.item_id = i.id AND k.code_type = :type AND k.code = :code) ORDER BY i.id",
                p, (rs, n) -> mapHit(rs, false));
            add(out, hits, c, type);
        }
        return out;
    }

    private static void add(List<ItemDTO.Hit> out, List<ItemDTO.Hit> hits, String matchedCode, CodeType type) {
        for (ItemDTO.Hit h : hits) {
            if (out.stream().anyMatch(x -> x.getId().equals(h.getId()))) continue;
            h.setMatchedCode(matchedCode);
            h.setMatchedType(type);
            out.add(h);
        }
    }

    /** Hàng có phát sinh kho / chứng từ không (khoá đổi loại hàng, chặn thêm định mức). */
    public boolean hasActivity(Long itemId) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", itemId);
        Boolean b = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_stock_movements WHERE item_id = :id) "
            + "OR EXISTS (SELECT 1 FROM wh_stock_balances WHERE item_id = :id) "
            + "OR EXISTS (SELECT 1 FROM wh_document_lines WHERE item_id = :id) "
            + "OR EXISTS (SELECT 1 FROM wh_template_items WHERE item_id = :id)", p, Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    /** Tồn khác 0 ở bất kỳ kho nào (sản phẩm có định mức không có tồn riêng). */
    public boolean hasNonZeroStock(Long itemId) {
        Boolean b = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_stock_balances WHERE item_id = :id AND quantity <> 0)",
            new MapSqlParameterSource("id", itemId), Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    /** Tồn hiện tại của một hàng ở một kho (0 nếu chưa có). */
    public BigDecimal stockOf(Long warehouseId, Long itemId) {
        List<BigDecimal> l = jdbc.query("SELECT quantity FROM wh_stock_balances WHERE warehouse_id = :w AND item_id = :i",
            new MapSqlParameterSource("w", warehouseId).addValue("i", itemId), (rs, n) -> rs.getBigDecimal(1));
        return l.isEmpty() ? BigDecimal.ZERO : l.get(0);
    }
}
