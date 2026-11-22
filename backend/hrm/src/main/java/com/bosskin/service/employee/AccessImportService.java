package com.bosskin.service.employee;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.role.Permission;
import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
import com.bosskin.repository.role.PermissionRepository;
import com.bosskin.repository.role.RolePermDeptScopeRepository;
import com.bosskin.repository.role.RoleRepository;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import com.bosskin.service.account.AccountGuard;
import com.bosskin.service.role.GrantGuard;
import com.bosskin.service.role.PermissionConsistencyService;
import com.bosskin.service.role.RoleService;

/**
 * Nhập vai trò và gán vai trò cho người dùng qua Excel chung — Cùng các chặn leo thang quyền của màn hình ({@link GrantGuard}, {@link AccountGuard}):
 * cần ROLE_MANAGE / USER_MANAGE, chỉ cấp được quyền mình đang có, không sửa vai trò của chính mình, vai trò hệ thống + tài khoản admin đầu tiên bị khoá,
 * không gán vai trò cho chính mình, người nhận phải trong phạm vi USER_MANAGE. Phạm vi phòng ban theo từng quyền KHÔNG đổi qua Excel (giữ nguyên;
 * vai trò mới = cả công ty như mặc định của màn hình). Không xoá vai trò qua Excel. Lỗi bắt TRONG lớp này (gọi hàm cùng lớp) và mọi kiểm tra chạy
 * trước khi gọi {@link RoleService} nên không làm lượt nhập rollback-only. Không đi qua gói AI (chỉ Excel).
 */
@Service
@RequiredArgsConstructor
public class AccessImportService {

    public record RowOutcome(String error, String diff, boolean skipped) {
        static RowOutcome error(String e) { return new RowOutcome(e, null, false); }
    }

    private final RoleRepository roleRepository;
    private final RoleService roleService;
    private final PermissionRepository permissionRepository;
    private final PermissionConsistencyService permissionConsistency;
    private final RolePermDeptScopeRepository rolePermDeptScopeRepo;
    private final GrantGuard grantGuard;
    private final AccountGuard accountGuard;
    private final UserRepository userRepository;
    private final AuditService audit;

    /** Một vai trò. {@code permissions} null = giữ nguyên quyền (chỉ với vai trò đã có). */
    public RowOutcome importRole(User user, String name, String description, List<String> permissions, boolean dryRun) {
        try {
            if (!user.hasPermission("ROLE_MANAGE")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
            Long companyId = user.getCompany().getId();
            String nm = name == null ? "" : name.trim();
            if (nm.isEmpty() || nm.length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.role.name_invalid");
            Role cur = roleRepository.findByCompanyIdAndName(companyId, nm).orElse(null);
            Set<String> codes = null;
            if (permissions != null) {
                codes = permissionConsistency.normalizePermissionCodes(permissions);
                for (String c : codes) {
                    if (permissionRepository.findByCode(c).isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.permission.invalid_code|" + c);
                }
                grantGuard.requireCanGrant(user, codes);
            } else if (cur == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.role.import_permissions_required");
            }
            if (cur == null) {
                if (!dryRun) {
                    Role r = roleService.create(companyId, nm, blankToNull(description), List.copyOf(codes), null, null);
                    audit.log("ROLE_IMPORT").entity("ROLE", r.getId()).summary(nm).save();
                }
                return new RowOutcome(null, null, false);
            }
            Set<String> existingCodes = cur.getPermissions().stream().map(Permission::getCode).collect(Collectors.toCollection(TreeSet::new));
            Set<String> disabled = user.disabledFeatureSet();
            Set<String> finalCodes = codes == null ? existingCodes
                : permissionConsistency.keepHiddenFeaturePermissions(codes, existingCodes, disabled);
            String desc = description == null || description.isBlank() ? cur.getDescription() : description.trim();
            boolean same = new TreeSet<>(permissionConsistency.normalizePermissionCodes(finalCodes)).equals(new TreeSet<>(permissionConsistency.normalizePermissionCodes(existingCodes))) && java.util.Objects.equals(blankToNull(desc), blankToNull(cur.getDescription()));
            if (same) return new RowOutcome(null, "", false);
            // Bảo vệ chỉ áp khi THỰC SỰ có thay đổi (nhập lại nguyên file xuất, gồm cả vai trò hệ thống / vai trò của mình, vẫn là "không đổi")
            grantGuard.requireRoleEditable(user, cur);
            grantGuard.requireNotOwnRole(user, cur.getId());
            if (!dryRun) {
                var before = existingCodes;
                Role r = roleService.update(cur.getId(), companyId, null, desc, codes == null ? null : List.copyOf(finalCodes), null, null);
                if (codes != null) {
                    var current = rolePermDeptScopeRepo.findScopesMap(r.getId());
                    rolePermDeptScopeRepo.replaceAll(r.getId(), permissionConsistency.filterScopesByPermissionCodes(current, finalCodes));
                }
                audit.log("ROLE_IMPORT").entity("ROLE", r.getId()).summary(nm)
                    .detail(AuditService.map("before", before, "after", new TreeSet<>(finalCodes))).save();
            }
            return new RowOutcome(null, "excel.col.role.permissions", false);
        } catch (ResponseStatusException e) {
            return RowOutcome.error(e.getReason());
        }
    }

    /** Thay trọn bộ vai trò của một tài khoản (như PUT /users/{id}/roles). */
    public RowOutcome importUserRoles(User caller, String email, List<String> roleNames, boolean dryRun) {
        try {
            if (!caller.hasPermission("USER_MANAGE")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
            Long companyId = caller.getCompany().getId();
            User target = userRepository.findByEmailAndCompanyId(email == null ? "" : email.trim(), companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.not_found|" + (email == null ? "" : email.trim())));
            accountGuard.requireInUserManageScope(caller, target);
            Set<Role> newRoles = new HashSet<>();
            for (String n : roleNames) {
                if (n.isBlank()) continue;
                newRoles.add(roleRepository.findByCompanyIdAndName(companyId, n.trim())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.role.not_found|" + n.trim())));
            }
            Set<String> before = target.getRoles().stream().map(Role::getName).collect(Collectors.toCollection(TreeSet::new));
            Set<String> after = newRoles.stream().map(Role::getName).collect(Collectors.toCollection(TreeSet::new));
            if (before.equals(after)) return new RowOutcome(null, "", false);
            // Bảo vệ chỉ áp khi THỰC SỰ có thay đổi
            grantGuard.requireNotSelf(caller, target.getId());
            accountGuard.requireNotFirstAdmin(caller, target);
            grantGuard.requireCanGrantRoles(caller, newRoles);
            if (!dryRun) {
                target.setRoles(newRoles);
                userRepository.save(target);
                audit.log("USER_ROLES").entity("USER", target.getId()).summary(target.getEmail())
                    .detail(AuditService.map("before", before, "after", after, "via", "excel")).save();
            }
            return new RowOutcome(null, "excel.col.userRole.roles:" + String.join(";", before) + "→" + String.join(";", after), false);
        } catch (ResponseStatusException e) {
            return RowOutcome.error(e.getReason());
        }
    }

    /** Tài khoản nằm trong phạm vi USER_MANAGE của người gọi (để xuất không lộ tài khoản ngoài phạm vi). */
    public boolean inManageScope(User caller, User target) {
        try {
            accountGuard.requireInUserManageScope(caller, target);
            return true;
        } catch (ResponseStatusException e) {
            return false;
        }
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
