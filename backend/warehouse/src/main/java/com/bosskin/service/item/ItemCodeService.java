package com.bosskin.service.item;

import com.bosskin.audit.AuditService;
import com.bosskin.core.SearchText;
import com.bosskin.dto.item.ItemDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.item.Item;
import com.bosskin.entity.item.ItemCode;
import com.bosskin.repository.item.ItemCodeRepository;
import com.bosskin.service.warehouse.WhAccess;
import com.bosskin.warehouse.WarehouseFeatureModule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Mã phụ của hàng (mã nhà cung cấp, mã vạch): một hàng nhiều mã, thay cả danh sách. Mã vạch duy nhất cả công ty; mã nhà cung cấp duy nhất theo
 * (nhà cung cấp, mã); mỗi mã chỉ trỏ tới MỘT hàng (kiểm cả với các hàng khác trước khi ghi để báo lỗi rõ thay vì lỗi khoá duy nhất).
 */
@Service
@RequiredArgsConstructor
public class ItemCodeService {

    private final ItemService itemService;
    private final ItemCodeRepository codes;
    private final AuditService audit;
    private final WhAccess access;

    @Transactional(readOnly = true)
    public List<ItemDTO.CodeDTO> get(User user, Long itemId) {
        access.requireView(user);
        Item item = itemService.find(user, itemId);
        return ItemService.codeDtos(codes.findByItemIdOrderByIdAsc(item.getId()));
    }

    @Transactional
    public List<ItemDTO.CodeDTO> replace(User user, Long itemId, ItemDTO.CodesRequest req) {
        access.require(user, WarehouseFeatureModule.PERM_MANAGE);
        Item item = itemService.find(user, itemId);
        List<ItemDTO.CodeDTO> clean = ItemRules.validateCodes(req == null ? null : req.getCodes());
        Long cid = user.getCompanyId();
        for (ItemDTO.CodeDTO c : clean) {
            String key = ItemRules.codeKey(c.getCodeType(), c.getSupplier(), c.getCode());
            for (ItemCode other : codes.findByCompanyIdAndCode(cid, c.getCode())) {
                if (!other.getItemId().equals(item.getId())
                    && key.equals(ItemRules.codeKey(other.getCodeType(), other.getSupplier(), other.getCode()))) {
                    throw WhAccess.bad("error.warehouse.code_alias_exists|" + c.getCode());
                }
            }
        }
        codes.deleteByItemId(item.getId());
        List<ItemCode> rows = new ArrayList<>();
        for (ItemDTO.CodeDTO c : clean) {
            rows.add(ItemCode.builder().companyId(cid).itemId(item.getId()).codeType(c.getCodeType()).code(c.getCode())
                .supplier(c.getSupplier()).note(c.getNote()).searchText(SearchText.of(200, c.getCode(), c.getSupplier())).build());
        }
        List<ItemCode> saved = codes.saveAll(rows);
        audit.log("WH_CODES_UPDATE").entity("WH_ITEM", item.getId()).summary(item.getCode() + ": " + saved.size() + " mã phụ").save();
        return ItemService.codeDtos(saved);
    }
}
