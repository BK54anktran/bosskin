package com.bosskin.controller.company;

import com.bosskin.dto.company.DepartmentDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.company.DepartmentService;
import com.bosskin.service.company.DeptScopeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/departments")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService    departmentService;
    private final DeptScopeService     deptScopeService;

    @GetMapping
    public ResponseEntity<List<DepartmentDTO.Response>> getTree(@AuthenticationPrincipal User user) {
        requirePermission(user, "DEPARTMENT_VIEW");
        return ResponseEntity.ok(departmentService.getTree(user.getCompany().getId(), user.getId()));
    }

    @GetMapping("/flat")
    public ResponseEntity<List<DepartmentDTO.FlatItem>> getFlat(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "DEPARTMENT_VIEW") String permission) {
        // Danh sách phòng ban để lọc theo phạm vi của một quyền khác (vd. ATTENDANCE_VIEW, SHIFT_VIEW): đủ quyền đó, không đòi DEPARTMENT_VIEW
        if (user == null || !(user.hasPermission("DEPARTMENT_VIEW")
                || (permission.endsWith("_VIEW") && user.hasPermission(permission)))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(departmentService.getFlat(user.getCompany().getId(), user.getId(), permission));
    }

    @PostMapping
    public ResponseEntity<DepartmentDTO.Response> create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody DepartmentDTO.CreateRequest req) {
        requirePermission(user, "DEPARTMENT_MANAGE");
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "DEPARTMENT_VIEW");
        if (!scope.isEmpty()) {
            if (req.getParentId() == null)
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.department.must_be_child_in_scope");
            if (!scope.contains(req.getParentId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.department.parent_out_of_scope");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(departmentService.create(user.getCompany().getId(), req));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DepartmentDTO.Response> update(
            @AuthenticationPrincipal User user,
            @PathVariable Long id,
            @Valid @RequestBody DepartmentDTO.CreateRequest req) {
        requirePermission(user, "DEPARTMENT_MANAGE");
        requireViewScope(user, id);
        return ResponseEntity.ok(departmentService.update(user.getCompany().getId(), id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        requirePermission(user, "DEPARTMENT_MANAGE");
        requireViewScope(user, id);
        departmentService.delete(user.getCompany().getId(), id);
        return ResponseEntity.noContent().build();
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    private void requireViewScope(User user, Long deptId) {
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "DEPARTMENT_VIEW");
        if (!scope.isEmpty() && !scope.contains(deptId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }
}
