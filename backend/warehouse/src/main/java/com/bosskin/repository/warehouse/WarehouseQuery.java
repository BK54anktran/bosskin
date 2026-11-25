package com.bosskin.repository.warehouse;

import com.bosskin.dto.warehouse.WarehouseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Truy vấn đọc của kho bằng SQL trực tiếp: danh sách theo phạm vi, người được gán, kiểm tra kho / loại kho đang được dùng. */
@Repository
public class WarehouseQuery {

    private final NamedParameterJdbcTemplate jdbc;

    public WarehouseQuery(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final String COLS = "w.id, w.code, w.name, w.address, w.type_id, t.name AS type_name, w.note, w.active, "
        + "(SELECT COUNT(*) FROM wh_user_warehouses u WHERE u.warehouse_id = w.id) AS member_count";
    private static final String FROM = " FROM wh_warehouses w LEFT JOIN wh_warehouse_types t ON t.id = w.type_id AND t.deleted = 0";

    /**
     * Danh sách kho của công ty.
     *
     * @param visibleIds null = mọi kho; còn lại chỉ các kho này (rỗng → danh sách rỗng)
     */
    public Page<WarehouseDTO.Response> list(Long companyId, Set<Long> visibleIds, Long typeId, String keyword, Boolean active, Pageable pageable) {
        if (visibleIds != null && visibleIds.isEmpty()) return new PageImpl<>(List.of(), pageable, 0);
        StringBuilder where = new StringBuilder(" WHERE w.company_id = :cid AND w.deleted = 0");
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId);
        if (visibleIds != null) { where.append(" AND w.id IN (:vis)"); p.addValue("vis", visibleIds); }
        if (typeId != null) { where.append(" AND w.type_id = :tid"); p.addValue("tid", typeId); }
        if (active != null) { where.append(" AND w.active = :act"); p.addValue("act", active ? 1 : 0); }
        if (keyword != null && !keyword.isBlank()) {
            // collation utf8mb4_unicode_ci: không phân biệt hoa thường và dấu
            where.append(" AND (w.code LIKE :kw OR w.name LIKE :kw OR w.address LIKE :kw)");
            p.addValue("kw", ItemLike.like(keyword.trim()));
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*)" + FROM + where, p, Long.class);
        p.addValue("lim", pageable.getPageSize()).addValue("off", pageable.getOffset());
        List<WarehouseDTO.Response> rows = jdbc.query("SELECT " + COLS + FROM + where + " ORDER BY w.code LIMIT :lim OFFSET :off", p, (rs, n) -> {
            WarehouseDTO.Response r = new WarehouseDTO.Response();
            r.setId(rs.getLong("id"));
            r.setCode(rs.getString("code"));
            r.setName(rs.getString("name"));
            r.setAddress(rs.getString("address"));
            long tid = rs.getLong("type_id");
            r.setTypeId(rs.wasNull() ? null : tid);
            r.setTypeName(rs.getString("type_name"));
            r.setNote(rs.getString("note"));
            r.setActive(rs.getBoolean("active"));
            r.setMemberCount(rs.getLong("member_count"));
            return r;
        });
        return new PageImpl<>(rows, pageable, total == null ? 0 : total);
    }

    public long memberCount(Long warehouseId) {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM wh_user_warehouses WHERE warehouse_id = :w", new MapSqlParameterSource("w", warehouseId), Long.class);
        return c == null ? 0 : c;
    }

    /** Kho đã có phát sinh (sổ kho, tồn, phiếu) thì không xoá, chỉ ngừng dùng. */
    public boolean warehouseInUse(Long warehouseId) {
        Boolean b = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_stock_movements WHERE warehouse_id = :w) "
            + "OR EXISTS (SELECT 1 FROM wh_stock_balances WHERE warehouse_id = :w) "
            + "OR EXISTS (SELECT 1 FROM wh_documents WHERE warehouse_id = :w OR to_warehouse_id = :w)", new MapSqlParameterSource("w", warehouseId), Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    /** Loại kho đang được kho nào dùng. */
    public boolean typeInUse(Long typeId) {
        Boolean b = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM wh_warehouses WHERE type_id = :t AND deleted = 0)", new MapSqlParameterSource("t", typeId), Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    /** Người được gán kho: (id tài khoản, email). */
    public List<long[]> memberIds(Long warehouseId) {
        return jdbc.query("SELECT user_id FROM wh_user_warehouses WHERE warehouse_id = :w ORDER BY user_id", new MapSqlParameterSource("w", warehouseId),
            (rs, n) -> new long[]{rs.getLong(1)});
    }

    public List<WarehouseDTO.Member> members(Long companyId, Long warehouseId) {
        return jdbc.query("SELECT u.id, u.email FROM wh_user_warehouses w JOIN users u ON u.id = w.user_id "
                + "WHERE w.warehouse_id = :w AND u.company_id = :cid AND u.deleted = 0 ORDER BY u.email",
            new MapSqlParameterSource("w", warehouseId).addValue("cid", companyId), (rs, n) -> {
                WarehouseDTO.Member m = new WarehouseDTO.Member();
                m.setUserId(rs.getLong("id"));
                m.setEmail(rs.getString("email"));
                m.setName(rs.getString("email"));
                return m;
            });
    }

    /** Tài khoản đang dùng của công ty để chọn gán kho (tối đa 50). */
    public List<WarehouseDTO.UserOption> userOptions(Long companyId, String keyword) {
        MapSqlParameterSource p = new MapSqlParameterSource("cid", companyId);
        String filter = "";
        if (keyword != null && !keyword.isBlank()) { filter = " AND u.email LIKE :kw"; p.addValue("kw", ItemLike.like(keyword.trim())); }
        return jdbc.query("SELECT u.id, u.email FROM users u WHERE u.company_id = :cid AND u.deleted = 0 AND u.enabled = 1" + filter
            + " ORDER BY u.email LIMIT 50", p, (rs, n) -> {
            WarehouseDTO.UserOption o = new WarehouseDTO.UserOption();
            o.setId(rs.getLong("id"));
            o.setEmail(rs.getString("email"));
            o.setName(rs.getString("email"));
            return o;
        });
    }

    /** Trong {@code ids}, các id là tài khoản đang dùng của công ty. */
    public Set<Long> validUserIds(Long companyId, Collection<Long> ids) {
        if (ids.isEmpty()) return Set.of();
        List<Long> found = jdbc.query("SELECT id FROM users WHERE company_id = :cid AND deleted = 0 AND enabled = 1 AND id IN (:ids)",
            new MapSqlParameterSource("cid", companyId).addValue("ids", ids), (rs, n) -> rs.getLong(1));
        return new java.util.HashSet<>(found);
    }

    /** Chuỗi LIKE chứa từ khoá (thoát ký tự đặc biệt). */
    static final class ItemLike {
        static String like(String s) {
            return "%" + s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        }
    }
}
