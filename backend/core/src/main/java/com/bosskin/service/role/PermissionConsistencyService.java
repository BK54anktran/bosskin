package com.bosskin.service.role;

import com.bosskin.entity.role.Permission;
import com.bosskin.repository.role.PermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PermissionConsistencyService {

    private final PermissionRepository permissionRepository;

    /** Quyền dùng cho chính mình, không cần (và không kéo theo) quyền xem của nhóm — do từng module khai báo ({@code FeatureModule.noViewRequiredPermissions}). */
    private static Set<String> noViewRequired() { return com.bosskin.core.CompanyFeatures.noViewRequiredPermissions(); }

    public Set<String> normalizePermissionCodes(Collection<String> requestedCodes) {
        if (requestedCodes == null || requestedCodes.isEmpty()) {
            return new LinkedHashSet<>();
        }

        Map<String, Permission> byCode = permissionRepository.findAll().stream()
            .collect(Collectors.toMap(Permission::getCode, Function.identity()));

        Set<String> selected = requestedCodes.stream()
            .filter(Objects::nonNull)
            .filter(byCode::containsKey)
            .collect(Collectors.toCollection(LinkedHashSet::new));

        if (selected.isEmpty()) {
            return selected;
        }

        Map<String, String> moduleViewCode = byCode.values().stream()
            .filter(p -> p.getCode() != null && p.getCode().endsWith("_VIEW"))
            .collect(Collectors.toMap(
                Permission::getModule,
                Permission::getCode,
                // Prefer the canonical "<MODULE>_VIEW" code over sub-module variants
                (a, b) -> {
                    String moduleOfA = byCode.get(a) != null ? byCode.get(a).getModule() : "";
                    if ((moduleOfA + "_VIEW").equals(a)) return a;
                    String moduleOfB = byCode.get(b) != null ? byCode.get(b).getModule() : "";
                    if ((moduleOfB + "_VIEW").equals(b)) return b;
                    return a;
                }
            ));

        Set<String> modulesNeedingView = new LinkedHashSet<>();
        for (String code : selected) {
            Permission p = byCode.get(code);
            if (p != null && !code.endsWith("_VIEW") && !noViewRequired().contains(code)) {
                modulesNeedingView.add(p.getModule());
            }
        }
        for (String module : modulesNeedingView) {
            String viewCode = moduleViewCode.get(module);
            if (viewCode != null) {
                selected.add(viewCode);
            }
        }

        Set<String> selectedViews = selected.stream()
            .filter(code -> code.endsWith("_VIEW"))
            .collect(Collectors.toSet());

        return selected.stream()
            .filter(code -> {
                if (code.endsWith("_VIEW") || noViewRequired().contains(code)) {
                    return true;
                }
                Permission p = byCode.get(code);
                if (p == null) {
                    return false;
                }
                String viewCode = moduleViewCode.get(p.getModule());
                return viewCode == null || selectedViews.contains(viewCode);
            })
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * V26: quyền của tính năng công ty đã tắt không hiện ở màn Phân quyền, nên người dùng không thể gửi lên. Khi lưu, giữ nguyên
     * những quyền đó đang có (bật lại tính năng không bị mất quyền đã cấp).
     */
    public Set<String> keepHiddenFeaturePermissions(Collection<String> submitted, Collection<String> existing, Set<String> disabledFeatures) {
        Set<String> result = new LinkedHashSet<>(submitted == null ? Set.<String>of() : submitted);
        if (disabledFeatures == null || disabledFeatures.isEmpty() || existing == null) return result;
        for (String code : existing) {
            String feature = com.bosskin.core.CompanyFeatures.featureOfPermission(code);
            if (feature != null && disabledFeatures.contains(feature)) result.add(code);
        }
        return result;
    }

    /** V26: như trên cho phạm vi phòng ban — giữ phạm vi của quyền đang bị ẩn. */
    public Map<String, List<Long>> keepHiddenFeatureScopes(Map<String, List<Long>> submitted,
                                                            Map<String, ? extends Collection<Long>> existing, Set<String> disabledFeatures) {
        Map<String, List<Long>> result = new LinkedHashMap<>(submitted == null ? Map.<String, List<Long>>of() : submitted);
        if (disabledFeatures == null || disabledFeatures.isEmpty() || existing == null) return result;
        existing.forEach((code, ids) -> {
            String feature = com.bosskin.core.CompanyFeatures.featureOfPermission(code);
            if (feature != null && disabledFeatures.contains(feature)) result.put(code, new java.util.ArrayList<>(ids));
        });
        return result;
    }

    public Map<String, List<Long>> filterScopesByPermissionCodes(
        Map<String, ? extends Collection<Long>> rawScopes,
        Collection<String> allowedCodes
    ) {
        Map<String, List<Long>> result = new LinkedHashMap<>();
        if (rawScopes == null || rawScopes.isEmpty()) {
            return result;
        }
        Set<String> allowedSet = allowedCodes == null
            ? new LinkedHashSet<>()
            : allowedCodes.stream().filter(Objects::nonNull).collect(Collectors.toSet());

        rawScopes.forEach((perm, ids) -> {
            if (!allowedSet.contains(perm)) {
                return;
            }
            List<Long> cleanIds = ids == null
                ? List.of()
                : ids.stream().filter(Objects::nonNull).distinct().toList();
            result.put(perm, cleanIds);
        });
        return result;
    }
}
