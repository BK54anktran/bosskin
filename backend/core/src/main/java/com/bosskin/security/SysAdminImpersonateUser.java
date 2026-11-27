package com.bosskin.security;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Đại diện sysadmin đang impersonate một company.
 * Toàn quyền, không gắn với bất kỳ employee nào.
 */
public class SysAdminImpersonateUser extends User {

    private final Long overrideCompanyId;
    private final Set<String> allPermissions;
    private final Company overrideCompany;
    /** Khoá MCP: chỉ có đúng tập quyền trong token, không mặc định toàn quyền như impersonate thường. */
    private boolean restricted;

    public SysAdminImpersonateUser(String email, Long companyId, Company company, Set<String> allPermissions) {
        this.overrideCompanyId = companyId;
        this.overrideCompany = company;
        this.allPermissions = allPermissions;
        this.setEmail(email);
        this.setEnabled(true);
    }

    /**
     * Người dùng để GHI VÀO cột khoá ngoại tới {@code users} (người duyệt / xử lý): người dùng ảo của system admin / khoá MCP
     * không có bản ghi nên ghi vào sẽ lỗi khi lưu (transient) — trả null cho họ; việc đã làm vẫn có trong nhật ký hoạt động.
     */
    public static User persistedOrNull(User actor) {
        return actor == null || actor.getId() == null ? null : actor;
    }

    public SysAdminImpersonateUser restrictedToPermissions() {
        this.restricted = true;
        return this;
    }

    public boolean isRestricted() { return restricted; }

    /** System admin impersonate toàn quyền (khoá MCP bị giới hạn KHÔNG tính: nó chịu các chốt chặn như người dùng công ty). */
    public static boolean isFullPower(User caller) {
        return caller instanceof SysAdminImpersonateUser imp && !imp.isRestricted();
    }

    /**
     * Cổng "giữ vai trò X" (danh sách vai trò được xem / sửa của một đối tượng dữ liệu…): system admin và khoá MCP không có vai trò để so
     * nên đi thẳng qua; khoá MCP vẫn chỉ làm được việc mà mã quyền trong khoá cho phép ({@code hasPermission}). Chỉ dùng khi vai trò chỉ là
     * CỔNG VÀO của một mã quyền đã đủ (xem, sửa theo mã quyền). Nếu vai trò ghi là quyền NGOÀI mã quyền thì đường ghi không được dùng
     * hàm này mà chỉ cho {@link #isFullPower} đi thẳng.
     * KHÔNG dùng cho chốt chặn leo thang quyền (vai trò hệ thống, admin đầu tiên, sửa vai trò của chính mình): các chốt đó dùng {@link #isFullPower}.
     */
    public static boolean bypassesRoleGates(User caller) {
        return caller instanceof SysAdminImpersonateUser;
    }

    @Override
    public Long getCompanyId() {
        return overrideCompanyId;
    }

    @Override
    public Company getCompany() {
        return overrideCompany;
    }

    /** V26: toàn quyền trừ quyền thuộc tính năng công ty đang tắt. */
    @Override
    protected Set<String> companyDisabledFeatures() {
        return overrideCompany != null ? overrideCompany.disabledFeatureSet() : Set.of();
    }

    /** V74: module công ty đã bật (đăng nhập thay cũng theo công tắc module). */
    @Override
    public Set<String> enabledModules() {
        return overrideCompany != null ? overrideCompany.enabledModuleSet()
            : com.bosskin.core.CompanyFeatures.enabledModuleIds(null);
    }

    @Override
    public Set<String> getPermissions() {
        return com.bosskin.core.CompanyFeatures.filterByModules(
            com.bosskin.core.CompanyFeatures.filter(allPermissions, companyDisabledFeatures()), enabledModules());
    }

    @Override
    public boolean can(String permissionCode) {
        return permissionCode != null && hasPermission(permissionCode.trim().toUpperCase().replace('.', '_'));
    }

    @Override
    public boolean hasPermission(String permissionCode) {
        String module = com.bosskin.core.CompanyFeatures.moduleOfPermission(permissionCode);
        if (restricted && (permissionCode == null || !allPermissions.contains(permissionCode))) return false;
        if (module != null && !enabledModules().contains(module)) return false;
        String feature = com.bosskin.core.CompanyFeatures.featureOfPermission(permissionCode);
        return feature == null || !companyDisabledFeatures().contains(feature);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return getPermissions().stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());
    }
}
