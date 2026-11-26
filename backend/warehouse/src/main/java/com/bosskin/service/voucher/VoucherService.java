package com.bosskin.service.voucher;

import com.bosskin.audit.AuditService;
import com.bosskin.core.AccountDirectory;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.WhPage;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Phiếu kho: lập (có thể từ mẫu), xem, sửa phần đầu, xoá nháp, danh sách có lọc, giá trị trường đầu phiếu. Dòng hàng ở {@link VoucherLineService}, ghi sổ ở {@link VoucherPostingService}. */
@Service
@RequiredArgsConstructor
public class VoucherService {

    private final VoucherRepository vouchers;
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final WhAccess access;
    private final VoucherNumbering numbering;
    private final VoucherFieldService fieldService;
    private final AuditService audit;
    private final AccountDirectory accounts;

    // ───── Lập phiếu ─────

    @Transactional
    public VoucherDTO.Detail create(User user, VoucherDTO.Create req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        if (req == null || req.getDocType() == null || req.getWarehouseId() == null) throw WhAccess.bad("error.bad_request");
        Long companyId = WhAccess.companyId(user);
        WarehouseRef wh = warehouse(companyId, req.getWarehouseId());
        access.requireWarehouse(user, wh.id(), wh.code());
        Long toId = null;
        if (req.getDocType() == DocType.TRANSFER) {
            if (req.getToWarehouseId() == null || req.getToWarehouseId().equals(req.getWarehouseId())) throw WhAccess.bad("error.warehouse.same_warehouse");
            WarehouseRef to = warehouse(companyId, req.getToWarehouseId());
            access.requireWarehouse(user, to.id(), to.code());
            toId = to.id();
        }
        LocalDate today = CompanyZone.today();
        LocalDate date = req.getDocDate() == null ? today : req.getDocDate();
        if (date.isAfter(today)) throw WhAccess.bad("error.warehouse.doc_date_future");

        Long templateId = null;
        String templateName = null;
        if (req.getTemplateId() != null) {
            List<Map<String, Object>> t = jdbc.queryForList("SELECT id, name, doc_type, active FROM wh_voucher_templates WHERE id = ? AND company_id = ? AND deleted = 0", req.getTemplateId(), companyId);
            if (t.isEmpty()) throw WhAccess.notFound("error.warehouse.template_not_found");
            if (!req.getDocType().name().equals(t.get(0).get("doc_type"))) throw WhAccess.bad("error.warehouse.template_doc_type_mismatch");
            templateId = req.getTemplateId();
            templateName = (String) t.get(0).get("name");
        }
        Voucher v = vouchers.save(Voucher.builder().companyId(companyId).docType(req.getDocType())
            .docNo(numbering.next(companyId, req.getDocType(), date.getYear())).docDate(date).warehouseId(wh.id()).toWarehouseId(toId)
            .status(DocStatus.DRAFT).counterparty(trim(req.getCounterparty(), 120)).reason(trim(req.getReason(), 255))
            .templateId(templateId).templateName(templateName).createdBy(user.getId()).build());
        if (templateId != null) snapshotTemplate(companyId, v, templateId);
        audit.log("WH_DOC_CREATE").entity("WH_DOCUMENT", v.getId()).summary(v.getDocNo()).save();
        return detail(user, v);
    }

    /** Chép hàng của mẫu thành dòng nháp (quantity trống, đúng thứ tự) và chụp cấu trúc trường vào phiếu. */
    private void snapshotTemplate(Long companyId, Voucher v, Long templateId) {
        jdbc.update("INSERT INTO wh_document_fields (company_id, document_id, scope, code, label, label_en, field_type, required, options, min_value, max_value, show_in_print, filter_enabled, sort_order) "
            + "SELECT ?, ?, scope, code, label, label_en, field_type, required, options, min_value, max_value, show_in_print, filter_enabled, sort_order FROM wh_template_fields WHERE template_id = ?",
            companyId, v.getId(), templateId);
        // Sản phẩm có định mức không có tồn riêng: chỉ phiếu xuất mới có dòng loại này
        int n = jdbc.update("INSERT INTO wh_document_lines (company_id, document_id, item_id, sort_order) "
            + "SELECT ?, ?, ti.item_id, ti.sort_order FROM wh_template_items ti JOIN wh_items i ON i.id = ti.item_id AND i.deleted = 0 AND i.active = 1 "
            + "WHERE ti.template_id = ? AND (? = 'ISSUE' OR i.own_stock = 1 OR NOT EXISTS (SELECT 1 FROM wh_bom_lines b WHERE b.product_id = i.id))",
            companyId, v.getId(), templateId, v.getDocType().name());
        jdbc.update("UPDATE wh_documents SET line_count = ? WHERE id = ?", n, v.getId());
        v.setLineCount(n);
    }

    // ───── Xem / sửa / xoá ─────

    @Transactional(readOnly = true)
    public VoucherDTO.Detail get(User user, Long id) {
        access.requireView(user);
        return detail(user, loadReadable(user, id));
    }

    @Transactional
    public VoucherDTO.Detail update(User user, Long id, VoucherDTO.UpdateHeader req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = loadWritable(user, id);
        Long companyId = v.getCompanyId();
        if (req.getWarehouseId() != null && !req.getWarehouseId().equals(v.getWarehouseId())) {
            WarehouseRef wh = warehouse(companyId, req.getWarehouseId());
            access.requireWarehouse(user, wh.id(), wh.code());
            v.setWarehouseId(wh.id());
        }
        if (v.getDocType() == DocType.TRANSFER) {
            Long to = req.getToWarehouseId() != null ? req.getToWarehouseId() : v.getToWarehouseId();
            if (to == null || to.equals(v.getWarehouseId())) throw WhAccess.bad("error.warehouse.same_warehouse");
            if (!to.equals(v.getToWarehouseId())) {
                WarehouseRef tw = warehouse(companyId, to);
                access.requireWarehouse(user, tw.id(), tw.code());
            }
            v.setToWarehouseId(to);
        }
        if (req.getDocDate() != null) {
            if (req.getDocDate().isAfter(CompanyZone.today())) throw WhAccess.bad("error.warehouse.doc_date_future");
            v.setDocDate(req.getDocDate());
        }
        v.setCounterparty(trim(req.getCounterparty(), 120));
        v.setReason(trim(req.getReason(), 255));
        vouchers.save(v);
        audit.log("WH_DOC_UPDATE").entity("WH_DOCUMENT", v.getId()).summary(v.getDocNo()).save();
        return detail(user, v);
    }

    @Transactional
    public void delete(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = loadWritable(user, id);
        jdbc.update("DELETE FROM wh_document_field_values WHERE document_id = ?", id);
        jdbc.update("DELETE FROM wh_document_fields WHERE document_id = ?", id);
        jdbc.update("DELETE FROM wh_document_lines WHERE document_id = ?", id);
        jdbc.update("UPDATE wh_documents SET deleted = 1 WHERE id = ?", id);
        audit.log("WH_DOC_DELETE").entity("WH_DOCUMENT", id).summary(v.getDocNo()).save();
    }

    @Transactional
    public VoucherDTO.Detail putHeaderValues(User user, Long id, VoucherDTO.HeaderValues req) {
        access.require(user, WarehouseFeatureModule.PERM_EDIT);
        Voucher v = loadWritable(user, id);
        fieldService.save(v.getCompanyId(), v.getId(), null, req == null ? null : req.getValues());
        return detail(user, v);
    }

    // ───── Tải phiếu có kiểm quyền ─────

    /** Phiếu của công ty người dùng, có ít nhất một kho trong phạm vi (xem). */
    public Voucher loadReadable(User user, Long id) {
        Voucher v = vouchers.findByIdAndCompanyId(id, WhAccess.companyId(user)).orElseThrow(() -> WhAccess.notFound("error.warehouse.doc_not_found"));
        Set<Long> vis = access.visibleWarehouseIds(user);
        if (vis != null && !vis.contains(v.getWarehouseId()) && (v.getToWarehouseId() == null || !vis.contains(v.getToWarehouseId()))) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "error.warehouse.warehouse_forbidden|" + codeOf(v.getWarehouseId()));
        }
        return v;
    }

    /** Phiếu thao tác được: cần quyền ở CẢ HAI kho (chuyển kho). */
    public Voucher loadOperable(User user, Long id) {
        Voucher v = vouchers.findByIdAndCompanyId(id, WhAccess.companyId(user)).orElseThrow(() -> WhAccess.notFound("error.warehouse.doc_not_found"));
        access.requireWarehouse(user, v.getWarehouseId(), codeOf(v.getWarehouseId()));
        if (v.getToWarehouseId() != null) access.requireWarehouse(user, v.getToWarehouseId(), codeOf(v.getToWarehouseId()));
        return v;
    }

    /** Phiếu nháp thao tác được (sửa / xoá / thêm dòng). */
    public Voucher loadWritable(User user, Long id) {
        Voucher v = loadOperable(user, id);
        if (v.getStatus() != DocStatus.DRAFT) throw WhAccess.bad("error.warehouse.doc_not_draft");
        return v;
    }

    private String codeOf(Long warehouseId) {
        List<String> r = jdbc.queryForList("SELECT code FROM wh_warehouses WHERE id = ?", String.class, warehouseId);
        return r.isEmpty() ? String.valueOf(warehouseId) : r.get(0);
    }

    // ───── Danh sách ─────

    @Transactional(readOnly = true)
    public WhPage<VoucherDTO.Summary> list(User user, DocType type, DocStatus status, Long warehouseId, LocalDate from, LocalDate to, String keyword,
                                           Long templateId, String fieldCode, String fieldValue, BigDecimal fieldFrom, BigDecimal fieldTo, LocalDate fieldDateFrom, LocalDate fieldDateTo,
                                           int page, int size) {
        access.requireView(user);
        size = Math.max(1, Math.min(size, 200));
        page = Math.max(0, page);
        MapSqlParameterSource p = new MapSqlParameterSource("company", WhAccess.companyId(user));
        StringBuilder w = new StringBuilder(" WHERE d.company_id = :company AND d.deleted = 0");
        Set<Long> vis = access.visibleWarehouseIds(user);
        if (vis != null) {
            if (vis.isEmpty()) return WhPage.of(List.of(), page, size, 0);
            w.append(" AND (d.warehouse_id IN (:vis) OR d.to_warehouse_id IN (:vis))");
            p.addValue("vis", vis);
        }
        if (type != null) { w.append(" AND d.doc_type = :type"); p.addValue("type", type.name()); }
        if (status != null) { w.append(" AND d.status = :status"); p.addValue("status", status.name()); }
        if (warehouseId != null) { w.append(" AND (d.warehouse_id = :wh OR d.to_warehouse_id = :wh)"); p.addValue("wh", warehouseId); }
        if (from != null) { w.append(" AND d.doc_date >= :from"); p.addValue("from", java.sql.Date.valueOf(from)); }
        if (to != null) { w.append(" AND d.doc_date <= :to"); p.addValue("to", java.sql.Date.valueOf(to)); }
        if (templateId != null) { w.append(" AND d.template_id = :tpl"); p.addValue("tpl", templateId); }
        if (keyword != null && !keyword.isBlank()) {
            w.append(" AND (d.doc_no LIKE :kw OR d.counterparty LIKE :kw OR d.reason LIKE :kw)");
            p.addValue("kw", "%" + keyword.trim() + "%");
        }
        if (fieldCode != null && !fieldCode.isBlank()) {
            w.append(" AND EXISTS (SELECT 1 FROM wh_document_field_values fv JOIN wh_document_fields ff ON ff.id = fv.field_id "
                + "WHERE fv.document_id = d.id AND fv.line_id IS NULL AND ff.code = :fcode AND ff.scope = 'HEADER' AND ff.filter_enabled = 1");
            p.addValue("fcode", fieldCode);
            if (fieldValue != null && !fieldValue.isBlank()) { w.append(" AND (fv.value_text = :fval OR CAST(fv.value_bool AS CHAR) = :fval)"); p.addValue("fval", fieldValue); }
            if (fieldFrom != null) { w.append(" AND fv.value_number >= :nfrom"); p.addValue("nfrom", fieldFrom); }
            if (fieldTo != null) { w.append(" AND fv.value_number <= :nto"); p.addValue("nto", fieldTo); }
            if (fieldDateFrom != null) { w.append(" AND fv.value_date >= :dfrom"); p.addValue("dfrom", java.sql.Date.valueOf(fieldDateFrom)); }
            if (fieldDateTo != null) { w.append(" AND fv.value_date <= :dto"); p.addValue("dto", java.sql.Date.valueOf(fieldDateTo)); }
            w.append(")");
        }
        Long total = named.queryForObject("SELECT COUNT(*) FROM wh_documents d" + w, p, Long.class);
        p.addValue("limit", size).addValue("offset", page * size);
        List<Row> rows = named.query(SELECT_SUMMARY + w + " ORDER BY d.doc_date DESC, d.id DESC LIMIT :limit OFFSET :offset", p, (rs, i) -> rowOf(rs));
        Map<Long, String> names = names(rows);
        List<VoucherDTO.Summary> content = new ArrayList<>(rows.size());
        for (Row r : rows) content.add(summary(r, names));
        return WhPage.of(content, page, size, total == null ? 0 : total);
    }

    // ───── Dựng phản hồi ─────

    private static final String SELECT_SUMMARY = "SELECT d.id, d.doc_no, d.doc_type, d.doc_date, d.warehouse_id, w.code AS wcode, w.name AS wname, d.to_warehouse_id, tw.name AS twname, "
        + "d.status, d.counterparty, d.reason, d.line_count, d.template_id, d.template_name, d.reverses_id, d.created_by, cu.email AS cemail, d.posted_by, pu.email AS pemail, "
        + "d.posted_at, d.source_type FROM wh_documents d JOIN wh_warehouses w ON w.id = d.warehouse_id LEFT JOIN wh_warehouses tw ON tw.id = d.to_warehouse_id "
        + "LEFT JOIN users cu ON cu.id = d.created_by LEFT JOIN users pu ON pu.id = d.posted_by";

    private record Row(long id, String docNo, String type, LocalDate date, long whId, String whCode, String whName, Long toId, String toName, String status, String counterparty,
                       String reason, int lineCount, Long templateId, String templateName, Long reversesId, Long createdBy, String createdEmail, Long postedBy, String postedEmail,
                       LocalDateTime postedAt, String sourceType) {}

    private Row rowOf(java.sql.ResultSet rs) throws java.sql.SQLException {
        java.sql.Timestamp pa = rs.getTimestamp("posted_at");
        return new Row(rs.getLong("id"), rs.getString("doc_no"), rs.getString("doc_type"), rs.getDate("doc_date").toLocalDate(), rs.getLong("warehouse_id"), rs.getString("wcode"),
            rs.getString("wname"), (Long) rs.getObject("to_warehouse_id"), rs.getString("twname"), rs.getString("status"), rs.getString("counterparty"), rs.getString("reason"),
            rs.getInt("line_count"), (Long) rs.getObject("template_id"), rs.getString("template_name"), (Long) rs.getObject("reverses_id"), (Long) rs.getObject("created_by"),
            rs.getString("cemail"), (Long) rs.getObject("posted_by"), rs.getString("pemail"), pa == null ? null : pa.toLocalDateTime(), rs.getString("source_type"));
    }

    /** Tên hiển thị của người lập / ghi sổ: tên người gắn với tài khoản (nếu module nhân sự có), không thì email. */
    private Map<Long, String> names(Collection<Row> rows) {
        Set<Long> ids = new HashSet<>();
        for (Row r : rows) { if (r.createdBy() != null) ids.add(r.createdBy()); if (r.postedBy() != null) ids.add(r.postedBy()); }
        return ids.isEmpty() ? Map.of() : accounts.displayNamesOf(ids);
    }

    /** Tra tên không ném lỗi khi id null (Map.of() không cho khoá null). */
    private static String name(Map<Long, String> names, Long id, String fallback) {
        String n = id == null ? null : names.get(id);
        return n != null ? n : fallback;
    }

    private VoucherDTO.Summary summary(Row r, Map<Long, String> names) {
        return VoucherDTO.Summary.builder().id(r.id()).docNo(r.docNo()).docType(DocType.valueOf(r.type())).docDate(r.date()).warehouseId(r.whId()).warehouseCode(r.whCode())
            .warehouseName(r.whName()).toWarehouseId(r.toId()).toWarehouseName(r.toName()).status(DocStatus.valueOf(r.status())).counterparty(r.counterparty()).reason(r.reason())
            .lineCount(r.lineCount()).templateId(r.templateId()).templateName(r.templateName()).reversesId(r.reversesId())
            .createdByName(name(names, r.createdBy(), r.createdEmail())).postedByName(name(names, r.postedBy(), r.postedEmail()))
            .postedAt(r.postedAt()).sourceType(r.sourceType()).build();
    }

    @Transactional(readOnly = true)
    public VoucherDTO.Detail detail(User user, Voucher v) {
        Row r = named.queryForObject(SELECT_SUMMARY + " WHERE d.id = :id", new MapSqlParameterSource("id", v.getId()), (rs, i) -> rowOf(rs));
        VoucherDTO.Summary s = summary(r, names(List.of(r)));
        boolean draft = v.getStatus() == DocStatus.DRAFT;
        boolean operable = operable(user, v);
        return VoucherDTO.Detail.builder().id(s.getId()).docNo(s.getDocNo()).docType(s.getDocType()).docDate(s.getDocDate()).warehouseId(s.getWarehouseId())
            .warehouseCode(s.getWarehouseCode()).warehouseName(s.getWarehouseName()).toWarehouseId(s.getToWarehouseId()).toWarehouseName(s.getToWarehouseName())
            .status(s.getStatus()).counterparty(s.getCounterparty()).reason(s.getReason()).lineCount(s.getLineCount()).templateId(s.getTemplateId())
            .templateName(s.getTemplateName()).reversesId(s.getReversesId()).createdByName(s.getCreatedByName()).postedByName(s.getPostedByName())
            .postedAt(s.getPostedAt()).sourceType(s.getSourceType()).fields(fieldService.toDtos(fieldService.defs(v.getId())))
            .headerValues(fieldService.headerValues(v.getId())).canEdit(draft && operable && user.can(WarehouseFeatureModule.PERM_EDIT))
            .canPost(operable && user.can(WarehouseFeatureModule.PERM_POST) && (draft || v.getStatus() == DocStatus.POSTED)).build();
    }

    private boolean operable(User user, Voucher v) {
        Set<Long> vis = access.visibleWarehouseIds(user);
        return vis == null || (vis.contains(v.getWarehouseId()) && (v.getToWarehouseId() == null || vis.contains(v.getToWarehouseId())));
    }

    // ───── Tiện ích ─────

    private record WarehouseRef(long id, String code) {}

    private WarehouseRef warehouse(Long companyId, Long id) {
        List<Map<String, Object>> r = jdbc.queryForList("SELECT id, code, active FROM wh_warehouses WHERE id = ? AND company_id = ? AND deleted = 0", id, companyId);
        if (r.isEmpty()) throw WhAccess.notFound("error.warehouse.warehouse_not_found");
        return new WarehouseRef(((Number) r.get(0).get("id")).longValue(), (String) r.get(0).get("code"));
    }

    private static String trim(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        return t.length() > max ? t.substring(0, max) : t;
    }
}
