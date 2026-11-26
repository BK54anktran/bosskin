package com.bosskin.service.voucher.template;

import com.bosskin.service.item.ItemRules;
import com.bosskin.audit.AuditService;
import com.bosskin.dto.WhPage;
import com.bosskin.dto.voucher.TemplateDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.*;
import com.bosskin.repository.voucher.TemplateFieldRepository;
import com.bosskin.repository.voucher.TemplateItemRepository;
import com.bosskin.repository.voucher.VoucherTemplateRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Mẫu phiếu: danh sách hàng có sẵn + trường tuỳ chọn ở đầu phiếu / trên dòng hàng (thiết kế: docs/thiet-ke/warehouse.md mục 4b).
 * Xem cần WAREHOUSE_VIEW, tạo / sửa / xoá / nhân bản cần WAREHOUSE_MANAGE. Sửa mẫu không đổi phiếu đã lập (phiếu chụp lại mẫu lúc lập).
 */
@Service
@RequiredArgsConstructor
public class TemplateService {

    static final int MAX_LIST = 200;

    private final VoucherTemplateRepository templates;
    private final TemplateFieldRepository fields;
    private final TemplateItemRepository items;
    private final TemplateItemService itemService;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final WhAccess access;

    // ── Đọc ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TemplateDTO.Response> list(User user, DocType docType, Boolean active, String keyword) {
        access.requireView(user);
        Long companyId = WhAccess.companyId(user);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : items.countByCompany(companyId)) counts.put((Long) row[0], (Long) row[1]);
        Map<Long, List<TemplateField>> byTemplate = new HashMap<>();
        for (TemplateField f : fields.findByCompanyIdOrderBySortOrderAscIdAsc(companyId)) {
            byTemplate.computeIfAbsent(f.getTemplateId(), k -> new ArrayList<>()).add(f);
        }
        return templates.findByCompanyIdOrderBySortOrderAscNameAsc(companyId).stream()
            .filter(t -> docType == null || t.getDocType() == docType)
            .filter(t -> active == null || t.isActive() == active)
            .filter(t -> kw.isEmpty() || t.getName().toLowerCase(Locale.ROOT).contains(kw) || t.getCode().toLowerCase(Locale.ROOT).contains(kw))
            .limit(MAX_LIST)
            .map(t -> toResponse(t, counts.getOrDefault(t.getId(), 0L), byTemplate.getOrDefault(t.getId(), List.of())))
            .toList();
    }

    @Transactional(readOnly = true)
    public TemplateDTO.Response get(User user, Long id) {
        access.requireView(user);
        VoucherTemplate t = getOrThrow(user, id);
        return toResponse(t, items.countByTemplateId(id), fields.findByTemplateIdOrderBySortOrderAscIdAsc(id));
    }

    @Transactional(readOnly = true)
    public WhPage<TemplateDTO.ItemRow> listItems(User user, Long id, int page, int size) {
        access.requireView(user);
        getOrThrow(user, id);
        return itemService.page(id, page, size);
    }

    // ── Ghi ───────────────────────────────────────────────────────────────

    @Transactional
    public TemplateDTO.Response create(User user, TemplateDTO.Upsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        validateHeader(req);
        TemplateFieldValidator.validate(req.getFields());
        String code = ItemRules.normalizeCode(req.getCode(), "error.warehouse.template_code_invalid");
        if (templates.existsByCompanyIdAndCode(WhAccess.companyId(user), code)) throw WhAccess.bad("error.warehouse.template_code_exists|" + code);
        VoucherTemplate t = VoucherTemplate.builder()
            .companyId(WhAccess.companyId(user))
            .code(code)
            .name(req.getName().trim())
            .docType(req.getDocType())
            .description(blankToNull(req.getDescription()))
            .sortOrder(req.getSortOrder())
            .active(req.getActive() == null || req.getActive())
            .build();
        t = templates.save(t);
        saveFields(t, req.getFields());
        audit.log("WH_TEMPLATE_CREATE").entity("WH_TEMPLATE", t.getId()).summary(t.getName() + " (" + t.getDocType() + ")").save();
        return toResponse(t, 0, fields.findByTemplateIdOrderBySortOrderAscIdAsc(t.getId()));
    }

    @Transactional
    public TemplateDTO.Response update(User user, Long id, TemplateDTO.Upsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate t = getOrThrow(user, id);
        validateHeader(req);
        TemplateFieldValidator.validate(req.getFields());
        if (t.getDocType() != req.getDocType()) {
            // Đã có phiếu dùng mẫu này thì khoá loại phiếu (phiếu cũ vẫn tham chiếu mẫu); chưa có thì cho đổi nếu hàng của mẫu còn hợp lệ với loại mới
            Integer used = jdbc.queryForObject("SELECT COUNT(*) FROM wh_documents WHERE template_id = ? AND deleted = 0", Integer.class, id);
            if (used != null && used > 0) throw WhAccess.bad("error.warehouse.template_doc_type_locked");
            itemService.checkExistingForDocType(id, req.getDocType());
        }
        if (req.getCode() != null && !req.getCode().isBlank()) {
            String code = ItemRules.normalizeCode(req.getCode(), "error.warehouse.template_code_invalid");
            if (!code.equals(t.getCode())) {
                if (templates.existsByCompanyIdAndCode(t.getCompanyId(), code)) throw WhAccess.bad("error.warehouse.template_code_exists|" + code);
                t.setCode(code);
            }
        }
        t.setName(req.getName().trim());
        t.setDocType(req.getDocType());
        t.setDescription(blankToNull(req.getDescription()));
        t.setSortOrder(req.getSortOrder());
        if (req.getActive() != null) t.setActive(req.getActive());
        templates.save(t);
        fields.deleteAll(fields.findByTemplateIdOrderBySortOrderAscIdAsc(id));
        fields.flush();
        saveFields(t, req.getFields());
        audit.log("WH_TEMPLATE_UPDATE").entity("WH_TEMPLATE", id).summary(t.getName() + " (" + t.getDocType() + ")").save();
        return toResponse(t, items.countByTemplateId(id), fields.findByTemplateIdOrderBySortOrderAscIdAsc(id));
    }

    @Transactional
    public TemplateDTO.Response setActive(User user, Long id, boolean active) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate t = getOrThrow(user, id);
        t.setActive(active);
        templates.save(t);
        audit.log("WH_TEMPLATE_ACTIVE").entity("WH_TEMPLATE", id).summary(t.getName() + (active ? " (dùng)" : " (ngừng dùng)")).save();
        return toResponse(t, items.countByTemplateId(id), fields.findByTemplateIdOrderBySortOrderAscIdAsc(id));
    }

    /** Nhân bản: sao cả hàng (đúng thứ tự) và trường, tên thêm " (bản sao)". */
    @Transactional
    public TemplateDTO.Response clone(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate src = getOrThrow(user, id);
        String name = src.getName() + " (bản sao)";
        if (name.length() > 120) name = name.substring(0, 120);
        VoucherTemplate copy = templates.save(VoucherTemplate.builder()
            .companyId(src.getCompanyId()).code(copyCode(src)).name(name).docType(src.getDocType()).description(src.getDescription())
            .sortOrder(src.getSortOrder()).active(src.isActive()).build());
        for (TemplateField f : fields.findByTemplateIdOrderBySortOrderAscIdAsc(id)) {
            fields.save(TemplateField.builder()
                .companyId(f.getCompanyId()).templateId(copy.getId()).scope(f.getScope()).code(f.getCode())
                .label(f.getLabel()).labelEn(f.getLabelEn()).fieldType(f.getFieldType()).required(f.isRequired())
                .options(f.getOptions()).minValue(f.getMinValue()).maxValue(f.getMaxValue())
                .showInPrint(f.isShowInPrint()).filterEnabled(f.isFilterEnabled()).sortOrder(f.getSortOrder()).build());
        }
        jdbc.update("INSERT INTO wh_template_items (company_id, template_id, item_id, sort_order) "
            + "SELECT company_id, ?, item_id, sort_order FROM wh_template_items WHERE template_id = ?", copy.getId(), id);
        audit.log("WH_TEMPLATE_CLONE").entity("WH_TEMPLATE", copy.getId()).summary(src.getName() + " → " + copy.getName()).save();
        return toResponse(copy, items.countByTemplateId(copy.getId()), fields.findByTemplateIdOrderBySortOrderAscIdAsc(copy.getId()));
    }

    /** Xoá mềm: phiếu đã lập từ mẫu vẫn giữ bản chụp của chính nó. */
    @Transactional
    public void delete(User user, Long id) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        VoucherTemplate t = getOrThrow(user, id);
        templates.delete(t);
        audit.log("WH_TEMPLATE_DELETE").entity("WH_TEMPLATE", id).summary(t.getName()).save();
    }

    // ── Nội bộ ────────────────────────────────────────────────────────────

    VoucherTemplate getOrThrow(User user, Long id) {
        return templates.findByIdAndCompanyId(id, WhAccess.companyId(user))
            .orElseThrow(() -> WhAccess.notFound("error.warehouse.template_not_found"));
    }

    /** Mã của bản sao: mã gốc + "-2", "-3"… (chưa dùng trong công ty), tối đa 30 ký tự. */
    private String copyCode(VoucherTemplate src) {
        for (int i = 2; ; i++) {
            String suffix = "-" + i;
            String base = src.getCode().length() + suffix.length() > 30 ? src.getCode().substring(0, 30 - suffix.length()) : src.getCode();
            if (!templates.existsByCompanyIdAndCode(src.getCompanyId(), base + suffix)) return base + suffix;
        }
    }

    private void validateHeader(TemplateDTO.Upsert req) {
        if (req.getName() == null || req.getName().isBlank() || req.getName().trim().length() > 120) {
            throw WhAccess.bad("error.warehouse.template_name_invalid");
        }
        if (req.getDocType() == null) throw WhAccess.bad("error.warehouse.template_doc_type_required");
        if (req.getDescription() != null && req.getDescription().length() > 255) {
            throw WhAccess.bad("error.warehouse.template_description_too_long");
        }
    }

    private void saveFields(VoucherTemplate t, List<TemplateDTO.FieldDef> defs) {
        if (defs == null) return;
        int order = 0;
        for (TemplateDTO.FieldDef d : defs) {
            FieldType type = d.getFieldType() == null ? FieldType.TEXT : d.getFieldType();
            fields.save(TemplateField.builder()
                .companyId(t.getCompanyId()).templateId(t.getId()).scope(d.getScope()).code(d.getCode().trim())
                .label(d.getLabel().trim()).labelEn(blankToNull(d.getLabelEn())).fieldType(type).required(d.isRequired())
                .options(type == FieldType.SELECT ? TemplateFieldValidator.optionsToJson(d.getOptions()) : null)
                .minValue(type == FieldType.NUMBER ? d.getMinValue() : null)
                .maxValue(type == FieldType.NUMBER ? d.getMaxValue() : null)
                .showInPrint(d.isShowInPrint()).filterEnabled(d.getScope() == FieldScope.HEADER && d.isFilterEnabled())
                .sortOrder(d.getSortOrder() != 0 ? d.getSortOrder() : order).build());
            order++;
        }
    }

    private TemplateDTO.Response toResponse(VoucherTemplate t, long itemCount, List<TemplateField> fs) {
        TemplateDTO.Response r = new TemplateDTO.Response();
        r.setId(t.getId());
        r.setCode(t.getCode());
        r.setName(t.getName());
        r.setDocType(t.getDocType());
        r.setDescription(t.getDescription());
        r.setSortOrder(t.getSortOrder());
        r.setActive(t.isActive());
        r.setItemCount(itemCount);
        r.setFields(fs.stream().map(TemplateService::toDef).collect(Collectors.toList()));
        return r;
    }

    static TemplateDTO.FieldDef toDef(TemplateField f) {
        TemplateDTO.FieldDef d = new TemplateDTO.FieldDef();
        d.setId(f.getId());
        d.setScope(f.getScope());
        d.setCode(f.getCode());
        d.setLabel(f.getLabel());
        d.setLabelEn(f.getLabelEn());
        d.setFieldType(f.getFieldType());
        d.setRequired(f.isRequired());
        d.setOptions(TemplateFieldValidator.optionsFromJson(f.getOptions()));
        d.setMinValue(f.getMinValue());
        d.setMaxValue(f.getMaxValue());
        d.setShowInPrint(f.isShowInPrint());
        d.setFilterEnabled(f.isFilterEnabled());
        d.setSortOrder(f.getSortOrder());
        return d;
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
