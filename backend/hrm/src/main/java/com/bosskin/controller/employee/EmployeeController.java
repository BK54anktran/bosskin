package com.bosskin.controller.employee;

import com.bosskin.dto.employee.EmployeeDTO;
import com.bosskin.dto.PageResponse;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.service.employee.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService       employeeService;
    private final com.bosskin.audit.AuditService audit;

    @GetMapping
    public ResponseEntity<PageResponse<EmployeeDTO.Response>> getAll(
        @AuthenticationPrincipal User user,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) Employee.Status status
    ) {
        requirePermission(user, "EMPLOYEE_VIEW");
        return ResponseEntity.ok(employeeService.findAll(user.getCompany().getId(), user.getId(), page, size, search, departmentId, status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmployeeDTO.Response> getById(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requirePermission(user, "EMPLOYEE_VIEW");
        return ResponseEntity.ok(employeeService.findById(id, user.getCompany().getId(), user.getId()));
    }

    @PostMapping
    public ResponseEntity<EmployeeDTO.Response> create(
        @Valid @RequestBody EmployeeDTO.CreateRequest request,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "EMPLOYEE_CREATE");
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.create(request, user.getCompany().getId(), user.getId()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EmployeeDTO.Response> update(
        @PathVariable Long id,
        @Valid @RequestBody EmployeeDTO.UpdateRequest request,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "EMPLOYEE_UPDATE");
        return ResponseEntity.ok(employeeService.update(id, request, user.getCompany().getId(), user.getId()));
    }

    /** Gỡ thiết bị chấm công của nhân viên (V6). */
    @DeleteMapping("/{id}/device")
    public ResponseEntity<Void> unbindDevice(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requirePermission(user, "EMPLOYEE_UPDATE");
        employeeService.unbindDevice(id, user.getCompany().getId(), user.getId());
        audit.log("DEVICE_UNBIND").entity("EMPLOYEE", id).save();
        return ResponseEntity.noContent().build();
    }

    /** Nghỉ việc: không xoá hồ sơ (xem lại ở lọc "Đã nghỉ", cho đi làm lại được). */
    @PostMapping("/{id}/resign")
    public ResponseEntity<EmployeeDTO.Response> resign(@PathVariable Long id, @AuthenticationPrincipal User user,
                                                       @RequestBody(required = false) EmployeeDTO.ResignRequest body) {
        requirePermission(user, "EMPLOYEE_DELETE");
        var res = employeeService.resign(id, user.getCompany().getId(), user.getId(),
            body != null ? body.getLeaveDate() : null);
        audit.log("EMPLOYEE_RESIGN").entity("EMPLOYEE", id).summary(res.getFullName())
            .detail(Map.of("leaveDate", String.valueOf(res.getLeaveDate()))).save();
        return ResponseEntity.ok(res);
    }

    @PostMapping("/{id}/reinstate")
    public ResponseEntity<EmployeeDTO.Response> reinstate(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requirePermission(user, "EMPLOYEE_DELETE");
        var res = employeeService.reinstate(id, user.getCompany().getId(), user.getId());
        audit.log("EMPLOYEE_REINSTATE").entity("EMPLOYEE", id).summary(res.getFullName()).save();
        return ResponseEntity.ok(res);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requirePermission(user, "EMPLOYEE_DELETE");
        employeeService.delete(id, user.getCompany().getId(), user.getId());
        return ResponseEntity.noContent().build();
    }


    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
