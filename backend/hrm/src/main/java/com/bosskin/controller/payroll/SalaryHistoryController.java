package com.bosskin.controller.payroll;

import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.payroll.SalaryHistory;
import com.bosskin.entity.account.User;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.SalaryHistoryRepository;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.bosskin.service.employee.EmployeeScopeGuard;

@RestController
@RequestMapping("/api/v1/salary-histories")
@RequiredArgsConstructor
public class SalaryHistoryController {

    private final SalaryHistoryRepository salaryHistoryRepository;
    private final EmployeeRepository      employeeRepository;
    private final com.bosskin.service.employee.EmployeeScopeGuard scopeGuard;

    @GetMapping
    public ResponseEntity<List<SalaryHistoryDTO>> getByEmployee(
        @AuthenticationPrincipal User user,
        @RequestParam Long employeeId
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        Employee target = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        scopeGuard.require(user, target, "PAYROLL_VIEW");
        List<SalaryHistoryDTO> result = salaryHistoryRepository
            .findByEmployeeIdOrderByEffectiveDateDesc(employeeId)
            .stream().map(SalaryHistoryDTO::from).toList();
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<SalaryHistoryDTO> create(
        @AuthenticationPrincipal User user,
        @RequestBody SalaryHistoryRequest body
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        Employee employee = employeeRepository.findByIdAndCompanyId(body.getEmployeeId(), user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        requireViewable(user);
        scopeGuard.require(user, employee, "PAYROLL_VIEW");
        SalaryHistory sh = SalaryHistory.builder()
            .employee(employee)
            .baseSalary(body.getBaseSalary())
            .effectiveDate(body.getEffectiveDate())
            .note(body.getNote())
            .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(SalaryHistoryDTO.from(salaryHistoryRepository.save(sh)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SalaryHistoryDTO> update(
        @PathVariable Long id,
        @AuthenticationPrincipal User user,
        @RequestBody SalaryHistoryRequest body
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        SalaryHistory sh = salaryHistoryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_history.not_found"));
        if (!sh.getEmployee().getCompany().getId().equals(user.getCompany().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        requireViewable(user);
        scopeGuard.require(user, sh.getEmployee(), "PAYROLL_VIEW");
        if (body.getBaseSalary() != null) sh.setBaseSalary(body.getBaseSalary());
        if (body.getEffectiveDate() != null) sh.setEffectiveDate(body.getEffectiveDate());
        sh.setNote(body.getNote());
        return ResponseEntity.ok(SalaryHistoryDTO.from(salaryHistoryRepository.save(sh)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
        @PathVariable Long id,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        SalaryHistory sh = salaryHistoryRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_history.not_found"));
        if (!sh.getEmployee().getCompany().getId().equals(user.getCompany().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        requireViewable(user);
        scopeGuard.require(user, sh.getEmployee(), "PAYROLL_VIEW");
        salaryHistoryRepository.delete(sh);
        return ResponseEntity.noContent().build();
    }

    /** Sửa / xoá cần xem được trước (PAYROLL_VIEW là điều kiện tiên quyết). */
    private void requireViewable(User user) {
        requirePermission(user, "PAYROLL_VIEW");
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SalaryHistoryRequest {
        private Long       employeeId;
        private BigDecimal baseSalary;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate  effectiveDate;
        private String     note;
    }

    @Getter @Builder
    public static class SalaryHistoryDTO {
        private Long       id;
        private Long       employeeId;
        private String     employeeName;
        private BigDecimal baseSalary;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate  effectiveDate;
        private String     note;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        private LocalDateTime createdAt;

        public static SalaryHistoryDTO from(SalaryHistory sh) {
            return SalaryHistoryDTO.builder()
                .id(sh.getId())
                .employeeId(sh.getEmployee().getId())
                .employeeName(sh.getEmployee().getFullName())
                .baseSalary(sh.getBaseSalary())
                .effectiveDate(sh.getEffectiveDate())
                .note(sh.getNote())
                .createdAt(sh.getCreatedAt())
                .build();
        }
    }
}
