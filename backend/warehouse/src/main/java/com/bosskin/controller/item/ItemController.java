package com.bosskin.controller.item;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.item.ItemDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.item.ItemKind;
import com.bosskin.service.item.BomService;
import com.bosskin.service.item.ItemCodeService;
import com.bosskin.service.item.ItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** API hàng, mã phụ và định mức (tính năng WH_ITEMS). Chỉ nhận request rồi gọi service: kiểm quyền và phạm vi nằm trong service. */
@RestController
@RequestMapping("/api/v1/warehouse/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;
    private final ItemCodeService codeService;
    private final BomService bomService;

    @GetMapping
    public WhPage<ItemDTO.Response> list(@AuthenticationPrincipal User user,
                                         @RequestParam(required = false) ItemKind kind,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String group,
                                         @RequestParam(required = false) Boolean active,
                                         @RequestParam(required = false) Long warehouseId,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "50") int size) {
        return itemService.list(user, kind, keyword, group, active, warehouseId, page, size);
    }

    @GetMapping("/groups")
    public List<String> groups(@AuthenticationPrincipal User user) { return itemService.groups(user); }

    @GetMapping("/search")
    public List<ItemDTO.Hit> search(@AuthenticationPrincipal User user,
                                    @RequestParam(required = false) String q,
                                    @RequestParam(required = false) ItemKind kind,
                                    @RequestParam(required = false) Long warehouseId,
                                    @RequestParam(required = false) Integer limit) {
        return itemService.search(user, q, kind, warehouseId, limit);
    }

    @GetMapping("/by-code")
    public List<ItemDTO.Hit> byCode(@AuthenticationPrincipal User user, @RequestParam String code) {
        return itemService.byCode(user, code);
    }

    @GetMapping("/{id}")
    public ItemDTO.Response get(@AuthenticationPrincipal User user, @PathVariable Long id) { return itemService.get(user, id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemDTO.Response create(@AuthenticationPrincipal User user, @RequestBody ItemDTO.Upsert req) {
        return itemService.create(user, req);
    }

    @PutMapping("/{id}")
    public ItemDTO.Response update(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody ItemDTO.Upsert req) {
        return itemService.update(user, id, req);
    }

    @PatchMapping("/{id}/active")
    public ItemDTO.Response setActive(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody ItemDTO.ActiveRequest req) {
        return itemService.setActive(user, id, req.isActive());
    }

    @GetMapping("/{id}/codes")
    public List<ItemDTO.CodeDTO> codes(@AuthenticationPrincipal User user, @PathVariable Long id) { return codeService.get(user, id); }

    @PutMapping("/{id}/codes")
    public List<ItemDTO.CodeDTO> replaceCodes(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody ItemDTO.CodesRequest req) {
        return codeService.replace(user, id, req);
    }

    @GetMapping("/{id}/bom")
    public List<ItemDTO.BomLineResponse> bom(@AuthenticationPrincipal User user, @PathVariable Long id) { return bomService.get(user, id); }

    @PutMapping("/{id}/bom")
    public List<ItemDTO.BomLineResponse> replaceBom(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody ItemDTO.BomRequest req) {
        return bomService.replace(user, id, req);
    }
}
