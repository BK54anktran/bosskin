package com.bosskin.service.item;

import com.bosskin.audit.AuditService;
import com.bosskin.core.SearchText;
import com.bosskin.dto.WhPage;
import com.bosskin.dto.item.ItemDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.item.CodeType;
import com.bosskin.entity.item.Item;
import com.bosskin.entity.item.ItemCode;
import com.bosskin.entity.item.ItemKind;
import com.bosskin.repository.item.BomLineRepository;
import com.bosskin.repository.item.ItemCodeRepository;
import com.bosskin.repository.item.ItemQuery;
import com.bosskin.repository.item.ItemRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Hàng (sản phẩm / vật tư): tạo, sửa, ngừng dùng, tìm kiếm, tra mã. Mã không đổi sau khi tạo, duy nhất theo công ty; không đổi loại hàng khi đã có phát sinh
 * hoặc định mức; mọi truy vấn lọc theo công ty của người dùng. Mã phụ và định mức ở {@link ItemCodeService} / {@link BomService}.
 */
@Service
@RequiredArgsConstructor
public class ItemService {

    private static final int MAX_PAGE = 200;

    private final ItemRepository items;
    private final ItemCodeRepository codes;
    private final BomLineRepository bom;
    private final ItemQuery query;
    private final WhAccess access;
    private final AuditService audit;

    // ── Đọc ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    /** Có {@code warehouseId} và được thấy kho đó thì mỗi dòng kèm tồn ở kho đó (null với sản phẩm không có tồn riêng). */
    public WhPage<ItemDTO.Response> list(User user, ItemKind kind, String keyword, String group, Boolean active, Long warehouseId, int page, int size) {
        access.requireView(user);
        Set<Long> visible = warehouseId == null ? null : access.visibleWarehouseIds(user);
        Long wid = warehouseId != null && (visible == null || visible.contains(warehouseId)) ? warehouseId : null;
        int s = Math.max(1, Math.min(size <= 0 ? 50 : size, MAX_PAGE));
        return WhPage.of(query.list(user.getCompanyId(), kind, SearchText.normalize(keyword), group, active, wid, PageRequest.of(Math.max(page, 0), s)));
    }

    @Transactional(readOnly = true)
    public ItemDTO.Response get(User user, Long id) {
        access.requireView(user);
        Item item = find(user, id);
        ItemDTO.Response r = toResponse(item, bom.existsByProductId(item.getId()));
        r.setCodes(codeDtos(codes.findByItemIdOrderByIdAsc(item.getId())));
        return r;
    }

    @Transactional(readOnly = true)
    public List<String> groups(User user) {
        access.requireView(user);
        return items.findGroups(user.getCompanyId());
    }

    /** Gợi ý tìm hàng cho ô tìm (tối đa 20): không phân biệt hoa thường / dấu; có {@code warehouseId} và được thấy kho đó thì kèm tồn. */
    @Transactional(readOnly = true)
    public List<ItemDTO.Hit> search(User user, String q, ItemKind kind, Long warehouseId, Integer limit) {
        access.requireView(user);
        String qn = SearchText.normalize(q);
        if (qn.isEmpty()) return List.of();
        int lim = Math.max(1, Math.min(limit == null ? 20 : limit, 20));
        Long wid = null;
        if (warehouseId != null) {
            Set<Long> visible = access.visibleWarehouseIds(user);
            if (visible == null || visible.contains(warehouseId)) wid = warehouseId;
        }
        List<ItemDTO.Hit> hits = query.search(user.getCompanyId(), qn, q.trim().toUpperCase(Locale.ROOT), kind, wid, lim);
        // Nhãn "khớp mã …" khi hàng không khớp bằng mã / tên của chính nó mà khớp bằng mã phụ
        Map<Long, Object[]> matched = query.matchedCodes(user.getCompanyId(), hits.stream().map(ItemDTO.Hit::getId).toList(), qn);
        for (ItemDTO.Hit h : hits) {
            boolean own = SearchText.normalize(h.getCode()).contains(qn) || SearchText.normalize(h.getName()).contains(qn);
            Object[] m = matched.get(h.getId());
            if (!own && m != null) {
                h.setMatchedCode((String) m[0]);
                h.setMatchedType((CodeType) m[1]);
            }
        }
        return hits;
    }

    @Transactional(readOnly = true)
    public List<ItemDTO.Hit> byCode(User user, String code) {
        access.requireView(user);
        return query.byCode(user.getCompanyId(), code);
    }

    // ── Ghi ──────────────────────────────────────────────────────────────

    @Transactional
    public ItemDTO.Response create(User user, ItemDTO.Upsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Long cid = user.getCompanyId();
        String code = ItemRules.normalizeCode(req.getCode(), "error.warehouse.item_code_invalid");
        if (items.existsByCompanyIdAndCode(cid, code)) throw WhAccess.bad("error.warehouse.item_code_exists|" + code);
        Item item = Item.builder().companyId(cid).code(code).build();
        apply(item, req, true);
        item = items.save(item);
        audit.log("WH_ITEM_CREATE").entity("WH_ITEM", item.getId()).summary(item.getCode() + " — " + item.getName())
            .detail(AuditService.map("kind", item.getKind(), "unit", item.getUnit())).save();
        return toResponse(item, false);
    }

    @Transactional
    public ItemDTO.Response update(User user, Long id, ItemDTO.Upsert req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Item item = find(user, id);
        if (req.getCode() != null && !req.getCode().isBlank() && !item.getCode().equalsIgnoreCase(req.getCode().trim())) {
            throw WhAccess.bad("error.warehouse.item_code_immutable");
        }
        boolean hasBom = bom.existsByProductId(item.getId());
        ItemKind newKind = req.getKind() == null ? item.getKind() : req.getKind();
        if (newKind != item.getKind() && (hasBom || bom.existsByItemId(item.getId()) || query.hasActivity(item.getId()))) {
            throw WhAccess.bad("error.warehouse.item_kind_locked");
        }
        boolean wasOwn = item.isOwnStock();
        apply(item, req, false);
        // Tắt tồn riêng của sản phẩm có định mức: tồn riêng phải bằng 0 (nếu không sẽ có tồn mà không ai nhập / xuất được)
        if (wasOwn && !item.isOwnStock() && hasBom && query.hasNonZeroStock(item.getId())) throw WhAccess.bad("error.warehouse.bom_own_stock_nonzero|" + item.getCode());
        if (hasBom && !item.isOwnStock()) item.setMinStock(null);   // sản phẩm có định mức không có tồn riêng nên mức tối thiểu vô nghĩa
        item = items.save(item);
        audit.log("WH_ITEM_UPDATE").entity("WH_ITEM", item.getId()).summary(item.getCode() + " — " + item.getName()).save();
        return toResponse(item, hasBom);
    }

    @Transactional
    public ItemDTO.Response setActive(User user, Long id, boolean active) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Item item = find(user, id);
        item.setActive(active);
        items.save(item);
        audit.log("WH_ITEM_ACTIVE").entity("WH_ITEM", item.getId()).summary(item.getCode() + (active ? " bật dùng" : " ngừng dùng")).save();
        return toResponse(item, bom.existsByProductId(item.getId()));
    }

    // ── Dùng chung trong module ──────────────────────────────────────────

    /** Tìm hàng của công ty (404 error.warehouse.item_not_found). */
    Item find(User user, Long id) {
        return items.findByIdAndCompanyId(id, user.getCompanyId()).orElseThrow(() -> WhAccess.notFound("error.warehouse.item_not_found"));
    }

    private void apply(Item item, ItemDTO.Upsert req, boolean create) {
        item.setName(ItemRules.requireText(req.getName(), 150, "error.warehouse.item_name_required"));
        item.setUnit(ItemRules.requireText(req.getUnit(), 20, "error.warehouse.item_unit_required"));
        if (create) {
            if (req.getKind() == null) throw WhAccess.bad("error.warehouse.item_kind_required");
            item.setKind(req.getKind());
        } else if (req.getKind() != null) {
            item.setKind(req.getKind());
        }
        item.setItemGroup(ItemRules.optionalText(req.getItemGroup(), 60, "error.warehouse.item_group_invalid"));
        item.setMinStock(ItemRules.nonNegative(req.getMinStock(), "error.warehouse.quantity_invalid"));
        item.setPurchasePrice(ItemRules.nonNegative(req.getPurchasePrice(), "error.warehouse.price_invalid"));
        item.setDescription(ItemRules.optionalText(req.getDescription(), 255, "error.warehouse.item_description_invalid"));
        item.setImageUrl(ItemRules.optionalText(req.getImageUrl(), 255, "error.warehouse.item_image_invalid"));
        if (req.getActive() != null) item.setActive(req.getActive());
        if (req.getOwnStock() != null) item.setOwnStock(req.getOwnStock());
        if (item.getKind() != ItemKind.PRODUCT) item.setOwnStock(false);   // chỉ sản phẩm mới có công tắc tồn riêng
        item.setSearchText(SearchText.of(300, item.getCode(), item.getName()));
    }

    static ItemDTO.Response toResponse(Item i, boolean hasBom) {
        ItemDTO.Response r = new ItemDTO.Response();
        r.setId(i.getId());
        r.setCode(i.getCode());
        r.setName(i.getName());
        r.setUnit(i.getUnit());
        r.setKind(i.getKind());
        r.setItemGroup(i.getItemGroup());
        r.setMinStock(i.getMinStock());
        r.setPurchasePrice(i.getPurchasePrice());
        r.setDescription(i.getDescription());
        r.setImageUrl(i.getImageUrl());
        r.setActive(i.isActive());
        r.setHasBom(hasBom);
        r.setOwnStock(i.isOwnStock());
        return r;
    }

    static List<ItemDTO.CodeDTO> codeDtos(List<ItemCode> list) {
        List<ItemDTO.CodeDTO> out = new ArrayList<>();
        for (ItemCode c : list) {
            ItemDTO.CodeDTO d = new ItemDTO.CodeDTO();
            d.setId(c.getId());
            d.setCodeType(c.getCodeType());
            d.setCode(c.getCode());
            d.setSupplier(c.getSupplier());
            d.setNote(c.getNote());
            out.add(d);
        }
        return out;
    }
}
