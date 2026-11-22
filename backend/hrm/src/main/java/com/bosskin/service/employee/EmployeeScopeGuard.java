package com.bosskin.service.employee;

import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import com.bosskin.service.company.DeptScopeService;

/**
 * Kiểm phạm vi phòng ban của người gọi với MỘT nhân viên / phòng ban đích. Phạm vi lấy theo quyền xem của module
 * (các quyền sửa / duyệt / xoá kế thừa phạm vi của quyền xem). Phạm vi rỗng = cả công ty; system admin (impersonate) không bị giới hạn.
 */
@Component
@RequiredArgsConstructor
public class EmployeeScopeGuard {

    private final DeptScopeService deptScopeService;

    /** 403 {@code error.permission.department_scope} nếu nhân viên đích nằm ngoài phạm vi {@code viewPermission} của người gọi. */
    public void require(User caller, Employee target, String viewPermission) {
        if (!inScope(caller, target, viewPermission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
        }
    }

    /** Như {@link #require} cho một phòng ban (vd. phòng ban sẽ chuyển nhân viên tới); phạm vi "chỉ bản thân" không chứa phòng ban nào. */
    public void requireDepartment(User caller, Long departmentId, String viewPermission) {
        Set<Long> scope = deptScopeService.resolvedScopes(caller.getId(), viewPermission);
        if (scope.isEmpty()) return;
        if (departmentId == null || !scope.contains(departmentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
        }
    }

    public boolean inScope(User caller, Employee target, String viewPermission) {
        Set<Long> scope = deptScopeService.resolvedScopes(caller.getId(), viewPermission);
        return inScope(scope, target, caller.getEmployeeId());
    }

    public static boolean inScope(Set<Long> scope, Employee target, Long selfEmployeeId) {
        if (scope == null || scope.isEmpty()) return true;
        if (target == null) return false;
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY) && target.getId().equals(selfEmployeeId)) return true;
        return target.getDepartment() != null && scope.contains(target.getDepartment().getId());
    }
}
