package com.bosskin.service.voucher;

import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.voucher.CountAdjustDTO;
import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.DocStatus;
import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.Voucher;
import com.bosskin.repository.voucher.VoucherRepository;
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
 * Điều chỉnh chênh lệch tồn từ phiếu tồn (đếm) đã ghi sổ. Không có loại phiếu riêng: chênh lệch thừa thành phiếu NHẬP, thiếu thành phiếu XUẤT
 * (cả hai ở trạng thái NHÁP, liên kết với phiếu tồn qua bảng {@code wh_count_adjustments}). Bước xác nhận chính là bước ghi sổ nháp — người dùng xem lại, sửa
 * (nhập đơn giá cho hàng thừa chưa có giá vốn) rồi ghi sổ; ghi sổ / huỷ / in / phạm vi kho dùng nguyên cơ chế của phiếu thường.
 * Chênh lệch tính theo tồn sổ sách HIỆN TẠI (không phải lúc đếm) để điều chỉnh xong thì tồn khớp số đếm.
 */
@Service
@RequiredArgsConstructor
public class CountAdjustmentService {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final VoucherService vouchers;
    private final VoucherRepository voucherRepo;
    private final VoucherNumbering numbering;
    private final AuditService audit;
    private final WhAccess access;

    private record Row(long itemId, String code, String name, String unit, BigDecimal counted, BigDecimal bookAtCount, BigDecimal current, BigDecimal avgCost, boolean costKnown, BigDecimal purchasePrice) {}

    @Transactional(readOnly = true)
    public CountAdjustDTO.Preview preview(User user, Long countDocId) {
        access.requireView(user);
        Voucher count = loadCount(user, countDocId);
        boolean cost = access.canSeeCost(user);
        Set<Long> done = adjustedItems(count.getId());
        List<CountAdjustDTO.Line> lines = new ArrayList<>();
        for (Row r : rows(count)) {
            BigDecimal variance = r.counted().subtract(r.current()).setScale(3, RoundingMode.HALF_UP);
            CountAdjustDTO.Line.LineBuilder b = CountAdjustDTO.Line.builder().itemId(r.itemId()).itemCode(r.code()).itemName(r.name()).unit(r.unit()).counted(r.counted())
                .bookAtCount(r.bookAtCount()).currentBook(r.current()).variance(variance).alreadyAdjusted(done.contains(r.itemId()));
            if (cost) {
                BigDecimal unit = unitCost(r);
                b.unitCost(unit).value(unit == null ? null : variance.multiply(unit).setScale(2, RoundingMode.HALF_UP));
            }
            lines.add(b.build());
        }
        return CountAdjustDTO.Preview.builder().countDocId(count.getId()).countDocNo(count.getDocNo()).countDate(count.getDocDate()).warehouseId(count.getWarehouseId())
            .costVisible(cost).lines(lines).build();
    }

    @Transactional
    public CountAdjustDTO.Result create(User user, Long countDocId, CountAdjustDTO.Request req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        // Khoá phiếu tồn TRƯỚC khi đọc gì khác: hai người bấm điều chỉnh cùng lúc thì người sau thấy các hàng đã điều chỉnh (không tạo phiếu đôi)
        jdbc.queryForObject("SELECT status FROM wh_documents WHERE id = ? FOR UPDATE", String.class, countDocId);
        Voucher count = loadCount(user, countDocId);
        Set<Long> only = req == null || req.getItemIds() == null || req.getItemIds().isEmpty() ? null : new HashSet<>(req.getItemIds());
        Set<Long> done = adjustedItems(count.getId());
        List<Row> surplus = new ArrayList<>(), shortage = new ArrayList<>();
        Map<Long, BigDecimal> variance = new HashMap<>();
        int skipped = 0;
        for (Row r : rows(count)) {
            BigDecimal v = r.counted().subtract(r.current()).setScale(3, RoundingMode.HALF_UP);
            if (only != null && !only.contains(r.itemId())) continue;
            if (v.signum() == 0 || done.contains(r.itemId())) { skipped++; continue; }
            variance.put(r.itemId(), v);
            (v.signum() > 0 ? surplus : shortage).add(r);
        }
        VoucherDTO.Detail receipt = surplus.isEmpty() ? null : draft(user, count, DocType.RECEIPT, surplus, variance);
        VoucherDTO.Detail issue = shortage.isEmpty() ? null : draft(user, count, DocType.ISSUE, shortage, variance);
        return CountAdjustDTO.Result.builder().receipt(receipt).issue(issue).skipped(skipped).build();
    }

    /** Tạo một phiếu nháp (nhập hoặc xuất) với các dòng chênh lệch. */
    private VoucherDTO.Detail draft(User user, Voucher count, DocType type, List<Row> rows, Map<Long, BigDecimal> variance) {
        Voucher v = voucherRepo.save(Voucher.builder().companyId(count.getCompanyId()).docType(type)
            .docNo(numbering.next(count.getCompanyId(), type, CompanyZone.today().getYear())).docDate(CompanyZone.today()).warehouseId(count.getWarehouseId())
            .status(DocStatus.DRAFT).reason("⇄ " + count.getDocNo()).createdBy(user.getId()).build());
        jdbc.update("INSERT INTO wh_count_adjustments (company_id, count_document_id, adjustment_document_id) VALUES (?, ?, ?)", v.getCompanyId(), count.getId(), v.getId());
        List<Object[]> ins = new ArrayList<>(rows.size());
        int order = 0;
        for (Row r : rows) {
            BigDecimal q = variance.get(r.itemId()).abs();
            // Hàng thừa: đơn giá gợi ý = giá vốn hiện tại (hoặc giá nhập mặc định); chưa có thì để trống để người dùng nhập trước khi ghi sổ
            ins.add(new Object[]{v.getCompanyId(), v.getId(), r.itemId(), q, type == DocType.RECEIPT ? unitCost(r) : null, order++});
        }
        jdbc.batchUpdate("INSERT INTO wh_document_lines (company_id, document_id, item_id, quantity, unit_cost, sort_order) VALUES (?, ?, ?, ?, ?, ?)", ins);
        jdbc.update("UPDATE wh_documents SET line_count = ? WHERE id = ?", rows.size(), v.getId());
        audit.log("WH_DOC_CREATE").entity("WH_DOCUMENT", v.getId()).summary(v.getDocNo() + " ⇄ " + count.getDocNo()).save();
        return vouchers.detail(user, voucherRepo.findById(v.getId()).orElseThrow());
    }

    private Voucher loadCount(User user, Long id) {
        Voucher v = vouchers.loadOperable(user, id);
        if (v.getDocType() != DocType.COUNT) throw WhAccess.bad("error.warehouse.not_a_count");
        if (v.getStatus() != DocStatus.POSTED) throw WhAccess.bad("error.warehouse.doc_not_posted");
        return v;
    }

    /** Dòng của phiếu tồn kèm tồn sổ sách hiện tại (chưa có dòng tồn = 0). */
    private List<Row> rows(Voucher count) {
        return jdbc.query("SELECT l.item_id, i.code, i.name, i.unit, l.quantity, COALESCE(l.book_quantity, 0) AS book_q, COALESCE(b.quantity, 0) AS cur_q, COALESCE(b.avg_cost, 0) AS avg_cost, "
            + "COALESCE(b.cost_known, 0) AS known, i.purchase_price FROM wh_document_lines l JOIN wh_items i ON i.id = l.item_id "
            + "LEFT JOIN wh_stock_balances b ON b.warehouse_id = ? AND b.item_id = l.item_id WHERE l.document_id = ? AND l.quantity IS NOT NULL ORDER BY l.sort_order, l.id",
            (rs, n) -> new Row(rs.getLong("item_id"), rs.getString("code"), rs.getString("name"), rs.getString("unit"), rs.getBigDecimal("quantity"), rs.getBigDecimal("book_q"),
                rs.getBigDecimal("cur_q"), rs.getBigDecimal("avg_cost"), rs.getBoolean("known"), rs.getBigDecimal("purchase_price")), count.getWarehouseId(), count.getId());
    }

    private static BigDecimal unitCost(Row r) {
        if (r.costKnown()) return r.avgCost();
        return r.purchasePrice();
    }

    /** Hàng đã có phiếu điều chỉnh còn hiệu lực (không tính phiếu đã huỷ / đã xoá) từ phiếu tồn này. */
    private Set<Long> adjustedItems(Long countDocId) {
        Set<Long> ids = new HashSet<>();
        named.query("SELECT DISTINCT l.item_id FROM wh_count_adjustments a JOIN wh_documents d ON d.id = a.adjustment_document_id JOIN wh_document_lines l ON l.document_id = d.id "
            + "WHERE a.count_document_id = :s AND d.status <> 'CANCELLED' AND d.deleted = 0", new MapSqlParameterSource("s", countDocId), rs -> { ids.add(rs.getLong(1)); });
        return ids;
    }
}
