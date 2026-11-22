package com.bosskin.controller.payroll;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.employee.EmployeeJobHistoryRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/salary-grades")
@RequiredArgsConstructor
public class SalaryGradeController {

    private final SalaryGradeRepository gradeRepo;
    private final DepartmentRepository departmentRepo;
    private final EmployeeRepository employeeRepo;
    private final EmployeeJobHistoryRepository jobHistoryRepo;
    private final com.bosskin.repository.company.CompanyRepository companyRepo;

    @GetMapping
    public ResponseEntity<List<SalaryGradeDTO>> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Long departmentId
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        Long companyId = user.getCompany().getId();
        List<SalaryGrade> grades = departmentId != null
                ? gradeRepo.findByDepartmentIdInOrDepartmentIsNull(collectSubtree(departmentId, companyId), companyId)
                : gradeRepo.findByCompanyId(companyId);
        return ResponseEntity.ok(grades.stream().map(SalaryGradeDTO::from).toList());
    }

    @PostMapping
    public ResponseEntity<SalaryGradeDTO> create(
            @AuthenticationPrincipal User user,
            @RequestBody SalaryGradeRequest body
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        Long companyId = user.getCompany().getId();
        Company company = user.getCompany();

        Department department = null;
        if (body.getDepartmentId() != null) {
            department = departmentRepo.findByIdAndCompanyId(body.getDepartmentId(), companyId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));
        }

        SalaryGrade.PayType payType;
        try {
            payType = SalaryGrade.PayType.valueOf(body.getPayType());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.salary_grade.invalid_pay_type");
        }

        boolean duplicate = body.getDepartmentId() != null
                ? gradeRepo.findByDepartmentIdAndCode(body.getDepartmentId(), body.getCode()).isPresent()
                : gradeRepo.findByCompanyIdAndDepartmentIsNullAndCode(companyId, body.getCode()).isPresent();
        if (duplicate) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.salary_grade.duplicate_code");

        if (payType == SalaryGrade.PayType.PIECE) requirePieceActive(companyId);
        SalaryGrade grade = SalaryGrade.builder()
                .company(company)
                .department(department)
                .code(body.getCode())
                .name(body.getName())
                .payType(payType)
                .baseRate(payType == SalaryGrade.PayType.PIECE && body.getBaseRate() == null ? BigDecimal.ZERO : body.getBaseRate())
                .baseOtRate(body.isBaseOtRateSet() ? otRateOf(body.getBaseOtRate()) : null)
                .pieceCoefficient(pieceCoefficientOf(body.getPieceCoefficient(), BigDecimal.ONE))
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(SalaryGradeDTO.from(gradeRepo.save(grade)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SalaryGradeDTO> update(
            @PathVariable Long id,
            @AuthenticationPrincipal User user,
            @RequestBody SalaryGradeRequest body
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        SalaryGrade grade = gradeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_grade.not_found"));
        requireSameCompany(grade, user);
        if (body.getName() != null) grade.setName(body.getName());
        if (body.getBaseRate() != null) grade.setBaseRate(body.getBaseRate());
        if (body.isBaseOtRateSet()) grade.setBaseOtRate(otRateOf(body.getBaseOtRate()));
        if (body.getPayType() != null) {
            SalaryGrade.PayType newType;
            try {
                newType = SalaryGrade.PayType.valueOf(body.getPayType());
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.salary_grade.invalid_pay_type");
            }
            if (newType == SalaryGrade.PayType.PIECE && grade.getPayType() != SalaryGrade.PayType.PIECE) requirePieceActive(user.getCompany().getId());
            grade.setPayType(newType);
        }
        if (body.getPieceCoefficient() != null) grade.setPieceCoefficient(pieceCoefficientOf(body.getPieceCoefficient(), grade.getPieceCoefficient()));
        return ResponseEntity.ok(SalaryGradeDTO.from(gradeRepo.save(grade)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        SalaryGrade grade = gradeRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_grade.not_found"));
        requireSameCompany(grade, user);
        // Bậc còn được NV / quá trình công tác dùng mà xoá mềm thì mọi chỗ nạp NV đó lỗi 500 (EntityNotFound)
        if (employeeRepo.countBySalaryGradeId(id) > 0 || jobHistoryRepo.countUsingSalaryGrade(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.salary_grade.in_use");
        }
        gradeRepo.delete(grade);
        return ResponseEntity.noContent().build();
    }

    /** BFS: collect departmentId + tất cả con cháu, chỉ trong phạm vi company */
    private List<Long> collectSubtree(Long rootId, Long companyId) {
        List<Long> result = new ArrayList<>();
        List<Long> frontier = new ArrayList<>();
        frontier.add(rootId);
        while (!frontier.isEmpty()) {
            result.addAll(frontier);
            List<Department> children = departmentRepo.findByParentIdInAndCompanyId(frontier, companyId);
            frontier = children.stream().map(Department::getId).collect(Collectors.toList());
        }
        return result;
    }

    /** Loại "theo sản phẩm" chỉ chọn được khi công ty bật lương theo sản phẩm (V68). */
    private void requirePieceActive(Long companyId) {
        // công ty của người dùng là LAZY — nạp lại bằng repository
        if (!companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::pieceActive).orElse(false)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.piece.disabled");
        }
    }

    /** Hệ số nhân đơn giá sản phẩm: > 0 và ≤ 10; null = giữ {@code fallback}. */
    private static BigDecimal pieceCoefficientOf(BigDecimal v, BigDecimal fallback) {
        if (v == null) return fallback;
        if (v.signum() <= 0 || v.compareTo(BigDecimal.TEN) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade.piece_coefficient_invalid");
        }
        return v;
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private void requireSameCompany(SalaryGrade grade, User user) {
        Long gradeCompanyId = grade.getCompany() != null ? grade.getCompany().getId()
                : (grade.getDepartment() != null ? grade.getDepartment().getCompany().getId() : null);
        if (gradeCompanyId != null && !gradeCompanyId.equals(user.getCompany().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private static BigDecimal otRateOf(BigDecimal v) {
        if (v == null) return null;
        if (v.signum() < 0 || v.compareTo(new BigDecimal("999999999999")) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade.base_rate_invalid");
        }
        return v.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SalaryGradeRequest {
        private Long departmentId;
        private String code;
        private String name;
        private String payType;
        private BigDecimal baseRate;
        /** Đơn giá giờ OT cơ bản (bậc theo giờ); chỉ ghi khi {@code baseOtRateSet = true} (null = bỏ, dùng đơn giá cơ bản). */
        private BigDecimal baseOtRate;
        private boolean baseOtRateSet;
        /** V68: hệ số nhân đơn giá sản phẩm (bậc loại PIECE); không gửi = giữ / 1. */
        private BigDecimal pieceCoefficient;
    }

    @Getter @Builder
    public static class SalaryGradeDTO {
        private Long id;
        private Long companyId;
        private Long departmentId;
        private String departmentName;
        private String code;
        private String name;
        private String payType;
        private BigDecimal baseRate;
        private BigDecimal baseOtRate;
        private BigDecimal pieceCoefficient;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        private LocalDateTime createdAt;

        public static SalaryGradeDTO from(SalaryGrade g) {
            return SalaryGradeDTO.builder()
                    .id(g.getId())
                    .companyId(g.getCompany() != null ? g.getCompany().getId() : null)
                    .departmentId(g.getDepartment() != null ? g.getDepartment().getId() : null)
                    .departmentName(g.getDepartment() != null ? g.getDepartment().getName() : null)
                    .code(g.getCode())
                    .name(g.getName())
                    .payType(g.getPayType().name())
                    .baseRate(g.getBaseRate())
                    .baseOtRate(g.getBaseOtRate())
                    .pieceCoefficient(g.getPieceCoefficient())
                    .createdAt(g.getCreatedAt())
                    .build();
        }
    }
}
