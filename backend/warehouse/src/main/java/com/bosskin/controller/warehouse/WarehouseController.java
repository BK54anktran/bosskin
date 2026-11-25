package com.bosskin.controller.warehouse;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.warehouse.WarehouseDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.warehouse.WarehouseService;
import com.bosskin.service.warehouse.WarehouseTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** API kho, người được gán vào kho và loại kho (tính năng WH_STOCK). Chỉ nhận request rồi gọi service: kiểm quyền và phạm vi nằm trong service. */
@RestController
@RequestMapping("/api/v1/warehouse")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;
    private final WarehouseTypeService typeService;

    // ── Kho ──────────────────────────────────────────────────────────────

    @GetMapping("/warehouses")
    public WhPage<WarehouseDTO.Response> list(@AuthenticationPrincipal User user,
                                              @RequestParam(required = false) Long typeId,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Boolean active,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "50") int size) {
        return warehouseService.list(user, typeId, keyword, active, page, size);
    }

    /** Tài khoản của công ty để chọn khi gán vào kho (đứng trước {id} để không bị nuốt). */
    @GetMapping("/warehouses/user-options")
    public List<WarehouseDTO.UserOption> userOptions(@AuthenticationPrincipal User user, @RequestParam(required = false) String keyword) {
        return warehouseService.userOptions(user, keyword);
    }

    @GetMapping("/warehouses/{id}")
    public WarehouseDTO.Response get(@AuthenticationPrincipal User user, @PathVariable Long id) { return warehouseService.get(user, id); }

    @PostMapping("/warehouses")
    @ResponseStatus(HttpStatus.CREATED)
    public WarehouseDTO.Response create(@AuthenticationPrincipal User user, @RequestBody WarehouseDTO.Upsert req) {
        return warehouseService.create(user, req);
    }

    @PutMapping("/warehouses/{id}")
    public WarehouseDTO.Response update(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody WarehouseDTO.Upsert req) {
        return warehouseService.update(user, id, req);
    }

    @PatchMapping("/warehouses/{id}/active")
    public WarehouseDTO.Response setActive(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody WarehouseDTO.ActiveRequest req) {
        return warehouseService.setActive(user, id, req.isActive());
    }

    @DeleteMapping("/warehouses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) { warehouseService.delete(user, id); }

    @GetMapping("/warehouses/{id}/members")
    public List<WarehouseDTO.Member> members(@AuthenticationPrincipal User user, @PathVariable Long id) { return warehouseService.members(user, id); }

    @PutMapping("/warehouses/{id}/members")
    public List<WarehouseDTO.Member> replaceMembers(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody WarehouseDTO.MembersRequest req) {
        return warehouseService.replaceMembers(user, id, req);
    }

    // ── Loại kho ─────────────────────────────────────────────────────────

    @GetMapping("/warehouse-types")
    public List<WarehouseDTO.TypeResponse> types(@AuthenticationPrincipal User user, @RequestParam(required = false) Boolean active) {
        return typeService.list(user, active);
    }

    @PostMapping("/warehouse-types")
    @ResponseStatus(HttpStatus.CREATED)
    public WarehouseDTO.TypeResponse createType(@AuthenticationPrincipal User user, @RequestBody WarehouseDTO.TypeUpsert req) {
        return typeService.create(user, req);
    }

    @PutMapping("/warehouse-types/{id}")
    public WarehouseDTO.TypeResponse updateType(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody WarehouseDTO.TypeUpsert req) {
        return typeService.update(user, id, req);
    }

    @PatchMapping("/warehouse-types/{id}/active")
    public WarehouseDTO.TypeResponse setTypeActive(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody WarehouseDTO.ActiveRequest req) {
        return typeService.setActive(user, id, req.isActive());
    }

    @DeleteMapping("/warehouse-types/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteType(@AuthenticationPrincipal User user, @PathVariable Long id) { typeService.delete(user, id); }
}
