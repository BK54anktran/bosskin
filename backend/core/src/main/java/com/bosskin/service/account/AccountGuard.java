package com.bosskin.service.account;
import com.bosskin.service.company.CompanyService;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.role.GrantGuard;


import com.bosskin.entity.account.User;
import com.bosskin.security.SysAdminImpersonateUser;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * V30 — tài khoản admin đầu tiên của công ty (id nhỏ nhất, tạo cùng công ty) là quyền cao nhất: người dùng công ty,
 * kể cả Admin khác, không tác động lên nó được (vai trò, quyền riêng, phạm vi, khoá / mở, đặt lại mật khẩu, gỡ 2FA).
 * System admin (impersonate) vẫn xử lý được. Tự đổi của chính mình do {@link GrantGuard#requireNotSelf} lo.
 */
@Component
@RequiredArgsConstructor
public class AccountGuard {

    private final UserRepository userRepository;
    private final GrantGuard grantGuard;
    private final DeptScopeService deptScopeService;
    private final com.bosskin.core.AccountDirectory accountDirectory;

    public boolean isFirstAdmin(User target) {
        if (target == null || target.getId() == null || target.getCompany() == null) return false;
        return userRepository.findFirstByCompanyIdOrderByIdAsc(target.getCompany().getId())
            .map(first -> first.getId().equals(target.getId())).orElse(false);
    }

    /**
     * Đặt lại mật khẩu / gỡ 2FA / khoá-mở tài khoản chỉ được áp lên người có quyền không vượt quyền của người gọi
     * (nếu không, người có USER_MANAGE đổi mật khẩu của một Admin khác rồi đăng nhập bằng tài khoản đó).
     * Quyền tự phục vụ (hậu tố {@code _SELF}) và bộ quyền mặc định của nhân viên không tính vì ai cũng có.
     */
    public void requireNotHigherPrivileged(User caller, User target) {
        if (SysAdminImpersonateUser.isFullPower(caller) || target == null) return;
        var targetCodes = target.getPermissions().stream()
            .filter(c -> c != null && !c.endsWith("_SELF") && !CompanyService.defaultEmployeePermissions().contains(c))
            .collect(java.util.stream.Collectors.toSet());
        grantGuard.requireCanGrant(caller, targetCodes);
    }

    /** Đích phải nằm trong phạm vi phòng ban USER_MANAGE của người gọi (rỗng = cả công ty; tài khoản không gắn nhân viên chỉ phạm vi cả công ty mới thấy). */
    public void requireInUserManageScope(User caller, User target) {
        if (SysAdminImpersonateUser.isFullPower(caller) || target == null) return;
        java.util.Set<Long> scope = deptScopeService.resolvedScopes(caller.getId(), "USER_MANAGE");
        if (scope == null || scope.isEmpty()) return;
        var emp = accountDirectory.personOf(target);
        boolean ok;
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY)) {
            ok = emp != null && caller.getEmployeeId() != null && caller.getEmployeeId().equals(emp.id());
        } else {
            ok = emp != null && emp.departmentId() != null && scope.contains(emp.departmentId());
        }
        if (!ok) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "error.permission.department_scope");
        }
    }

    /** 403 {@code error.user.first_admin_locked} nếu {@code target} là admin đầu tiên và người gọi không phải system admin. */
    public void requireNotFirstAdmin(User caller, User target) {
        grantGuard.requireNotFirstAdmin(caller, isFirstAdmin(target));
    }
}
