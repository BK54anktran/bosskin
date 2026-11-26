package com.bosskin.service.item;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.item.ItemDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.item.BomLine;
import com.bosskin.entity.item.Item;
import com.bosskin.entity.item.ItemKind;
import com.bosskin.repository.item.BomLineRepository;
import com.bosskin.repository.item.ItemQuery;
import com.bosskin.repository.item.ItemRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Định mức vật tư một cấp: sản phẩm (PRODUCT) gồm các vật tư (ITEM) kèm số lượng cho 1 đơn vị sản phẩm. Thay cả danh sách; danh sách rỗng = bỏ định mức.
 * Sản phẩm có định mức mà tắt "có tồn riêng" thì không có tồn: không thêm định mức cho sản phẩm đang có tồn khác 0 (bật "có tồn riêng" thì được).
 */
@Service
@RequiredArgsConstructor
public class BomService {

    private final ItemService itemService;
    private final ItemRepository items;
    private final BomLineRepository bom;
    private final ItemQuery query;
    private final AuditService audit;
    private final WhAccess access;

    @Transactional(readOnly = true)
    public List<ItemDTO.BomLineResponse> get(User user, Long productId) {
        access.requireView(user);
        Item product = itemService.find(user, productId);
        List<BomLine> lines = bom.findByProductIdOrderByIdAsc(product.getId());
        Map<Long, Item> comps = items.findAllById(lines.stream().map(BomLine::getItemId).toList()).stream()
            .collect(Collectors.toMap(Item::getId, i -> i));
        List<ItemDTO.BomLineResponse> out = new ArrayList<>();
        for (BomLine l : lines) {
            Item c = comps.get(l.getItemId());
            if (c == null) continue;
            ItemDTO.BomLineResponse r = new ItemDTO.BomLineResponse();
            r.setItemId(c.getId());
            r.setItemCode(c.getCode());
            r.setItemName(c.getName());
            r.setUnit(c.getUnit());
            r.setQuantity(l.getQuantity());
            r.setNote(l.getNote());
            out.add(r);
        }
        return out;
    }

    @Transactional
    public List<ItemDTO.BomLineResponse> replace(User user, Long productId, ItemDTO.BomRequest req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Item product = itemService.find(user, productId);
        if (product.getKind() != ItemKind.PRODUCT) throw WhAccess.bad("error.warehouse.bom_not_product");
        List<ItemDTO.BomLineRequest> lines = req == null || req.getLines() == null ? List.of() : req.getLines();
        Map<Long, Item> comps = new HashMap<>();
        for (Item c : items.findByCompanyIdAndIdIn(user.getCompanyId(), lines.stream().map(ItemDTO.BomLineRequest::getItemId).filter(java.util.Objects::nonNull).toList())) {
            comps.put(c.getId(), c);
        }
        ItemRules.validateBomLines(lines, id -> comps.containsKey(id) ? comps.get(id).getCode() : String.valueOf(id));
        for (ItemDTO.BomLineRequest l : lines) {
            Item c = comps.get(l.getItemId());
            if (c == null) throw WhAccess.notFound("error.warehouse.item_not_found");
            if (c.getKind() != ItemKind.ITEM) throw WhAccess.bad("error.warehouse.bom_component_not_item|" + c.getCode());
        }
        boolean hadBom = bom.existsByProductId(product.getId());
        if (!lines.isEmpty() && !hadBom && !product.isOwnStock() && query.hasNonZeroStock(product.getId())) {
            throw WhAccess.bad("error.warehouse.bom_has_stock|" + product.getCode());
        }
        bom.deleteByProductId(product.getId());
        List<BomLine> rows = new ArrayList<>();
        for (ItemDTO.BomLineRequest l : lines) {
            rows.add(BomLine.builder().companyId(user.getCompanyId()).productId(product.getId()).itemId(l.getItemId())
                .quantity(l.getQuantity()).note(ItemRules.optionalText(l.getNote(), 255, "error.warehouse.note_invalid")).build());
        }
        bom.saveAll(rows);
        if (!lines.isEmpty() && !product.isOwnStock() && product.getMinStock() != null) {   // sản phẩm có định mức không có tồn riêng
            product.setMinStock(null);
            items.save(product);
        }
        audit.log("WH_BOM_UPDATE").entity("WH_ITEM", product.getId()).summary(product.getCode() + ": " + rows.size() + " vật tư").save();
        return get(user, productId);
    }
}
