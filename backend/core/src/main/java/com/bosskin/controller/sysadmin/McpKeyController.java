package com.bosskin.controller.sysadmin;

import com.bosskin.entity.role.Permission;
import com.bosskin.entity.sysadmin.McpApiKey;
import com.bosskin.entity.sysadmin.SystemAdmin;
import com.bosskin.repository.role.PermissionRepository;
import com.bosskin.service.sysadmin.McpKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/** Khoá MCP cho system admin (trang /admin, tab "Khoá MCP"): chọn công ty + quyền khi tạo; khoá thô chỉ trả về một lần. */
@RestController
@RequestMapping("/admin/mcp-keys")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@RequiredArgsConstructor
public class McpKeyController {

    private final McpKeyService service;
    private final PermissionRepository permissionRepository;

    public record CreateRequest(String name, List<Long> companyIds, List<String> permissions, LocalDateTime expiresAt) {}

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> list() {
        return ResponseEntity.ok(service.list().stream().map(McpKeyController::view).toList());
    }

    /** Danh mục quyền để chọn khi tạo khoá, đã xếp theo nhóm. */
    @GetMapping("/permissions")
    public ResponseEntity<List<Map<String, Object>>> permissions() {
        return ResponseEntity.ok(permissionRepository.findAll().stream()
            .sorted(Comparator.comparing(Permission::getModule).thenComparing(Permission::getCode))
            .map(p -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("code", p.getCode()); m.put("module", p.getModule()); m.put("description", p.getDescription());
                return m;
            }).toList());
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody CreateRequest body, @AuthenticationPrincipal SystemAdmin me) {
        var r = service.create(body.name(), body.companyIds(), body.permissions(), body.expiresAt(), me);
        Map<String, Object> out = view(r.getKey());
        out.put("key", r.getValue());
        return ResponseEntity.status(HttpStatus.CREATED).body(out);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @RequestBody CreateRequest body) {
        return ResponseEntity.ok(view(service.update(id, body.name(), body.companyIds(), body.permissions(), body.expiresAt())));
    }

    @PatchMapping("/{id}/enabled")
    public ResponseEntity<Map<String, Object>> enabled(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return ResponseEntity.ok(view(service.setEnabled(id, Boolean.TRUE.equals(body.get("enabled")))));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    private static Map<String, Object> view(McpApiKey k) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", k.getId()); m.put("name", k.getName()); m.put("keyPrefix", k.getKeyPrefix());
        m.put("ownerEmail", k.getOwnerEmail()); m.put("enabled", k.isEnabled());
        m.put("expiresAt", k.getExpiresAt()); m.put("lastUsedAt", k.getLastUsedAt()); m.put("createdAt", k.getCreatedAt());
        m.put("companyIds", new TreeSet<>(k.getCompanyIds())); m.put("permissions", new TreeSet<>(k.getPermissions()));
        return m;
    }
}
