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

    /**
     * Chỉ giữ mã quyền có thật. Không tự thêm quyền "Xem" và không bỏ quyền phụ thuộc: quyền phụ thuộc ({@code permissions.required_rule})
     * mà thiếu quyền cha thì chỉ bị vô hiệu hoá khi tính quyền hiệu lực ({@code User#getPermissions}), bật lại quyền cha là dùng lại được.
     */
    public Set<String> normalizePermissionCodes(Collection<String> requestedCodes) {
        if (requestedCodes == null || requestedCodes.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Set<String> known = permissionRepository.findAll().stream()
            .map(Permission::getCode)
            .collect(Collectors.toSet());
        return requestedCodes.stream()
            .filter(Objects::nonNull)
            .filter(known::contains)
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
