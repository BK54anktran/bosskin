package com.bosskin.controller.voucher;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.voucher.TemplateDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.voucher.DocType;
import com.bosskin.service.voucher.template.TemplateItemService;
import com.bosskin.service.voucher.template.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Mẫu phiếu (hợp đồng: docs/thiet-ke/warehouse-api.md). Controller chỉ nhận request và gọi service; quyền kiểm trong service
 * (xem: WAREHOUSE_VIEW; ghi: WAREHOUSE_MANAGE).
 */
@RestController
@RequestMapping("/api/v1/warehouse/voucher-templates")
@RequiredArgsConstructor
public class VoucherTemplateController {

    private final TemplateService service;
    private final TemplateItemService itemService;

    @GetMapping
    public List<TemplateDTO.Response> list(@AuthenticationPrincipal User user,
                                           @RequestParam(required = false) DocType docType,
                                           @RequestParam(required = false) Boolean active,
                                           @RequestParam(required = false) String keyword) {
        return service.list(user, docType, active, keyword);
    }

    @PostMapping
    public ResponseEntity<TemplateDTO.Response> create(@AuthenticationPrincipal User user, @RequestBody TemplateDTO.Upsert req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(user, req));
    }

    @GetMapping("/{id}")
    public TemplateDTO.Response get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return service.get(user, id);
    }

    @PutMapping("/{id}")
    public TemplateDTO.Response update(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody TemplateDTO.Upsert req) {
        return service.update(user, id, req);
    }

    @PatchMapping("/{id}/active")
    public TemplateDTO.Response setActive(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody TemplateDTO.ActiveRequest req) {
        return service.setActive(user, id, req.isActive());
    }

    @PostMapping("/{id}/clone")
    public ResponseEntity<TemplateDTO.Response> clone(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.clone(user, id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        service.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    // ── Hàng của mẫu ──────────────────────────────────────────────────────

    @GetMapping("/{id}/items")
    public WhPage<TemplateDTO.ItemRow> items(@AuthenticationPrincipal User user, @PathVariable Long id,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "50") int size) {
        return service.listItems(user, id, page, size);
    }

    @PostMapping("/{id}/items")
    public TemplateDTO.AddResult addItems(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody TemplateDTO.ItemIds req) {
        return itemService.add(user, id, req.getItemIds());
    }

    @DeleteMapping("/{id}/items")
    public TemplateDTO.RemoveResult removeItems(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody TemplateDTO.ItemIds req) {
        return itemService.remove(user, id, req.getItemIds());
    }

    @PutMapping("/{id}/items/order")
    public TemplateDTO.AddResult reorder(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody TemplateDTO.ItemIds req) {
        return itemService.reorder(user, id, req.getItemIds());
    }
}
