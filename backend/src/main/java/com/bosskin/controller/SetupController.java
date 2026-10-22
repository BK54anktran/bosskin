package com.bosskin.controller;

import com.bosskin.entity.Employee;
import com.bosskin.entity.User;
import com.bosskin.repository.DepartmentRepository;
import com.bosskin.repository.EmployeeRepository;
import com.bosskin.repository.PositionRepository;
import com.bosskin.repository.SalaryGradeRepository;
import com.bosskin.repository.WorkShiftRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Thiết lập nhanh: tiến độ tính từ dữ liệu thật của công ty (không có bảng riêng) — bước nào đã có dữ liệu thì xong.
 * Chỉ người nhập được Excel (cùng quyền với màn Thiết lập nhanh) xem được.
 */
@RestController
@RequestMapping("/api/v1/setup")
@RequiredArgsConstructor
public class SetupController {

    private final DepartmentRepository departmentRepository;
    private final PositionRepository positionRepository;
    private final SalaryGradeRepository salaryGradeRepository;
    private final WorkShiftRepository workShiftRepository;
    private final EmployeeRepository employeeRepository;

    public record Step(String key, boolean done, long count) {}

    public record Progress(List<Step> steps, int done, int total) {}

    @GetMapping("/progress")
    public ResponseEntity<Progress> progress(@AuthenticationPrincipal User user) {
        if (!user.hasPermission("EXCEL_IMPORT")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        Long companyId = user.getCompanyId();
        long departments = departmentRepository.findByCompanyIdOrderByLevelAscNameAsc(companyId).stream()
            .filter(d -> !d.isUnassigned()).count();
        long positions = positionRepository.findByCompanyId(companyId).size();
        long grades = salaryGradeRepository.findByCompanyId(companyId).size();
        long shifts = workShiftRepository.findByCompanyIdAndActiveTrue(companyId).size();
        long employees = employeeRepository.countByCompanyIdAndStatusNot(companyId, Employee.Status.INACTIVE);

        List<Step> steps = List.of(
            new Step("company", true, 1),
            new Step("departments", departments > 0, departments),
            new Step("positions", positions > 0, positions),
            new Step("payShift", grades > 0 && shifts > 0, Math.min(grades, shifts)),
            new Step("employees", employees > 0, employees));
        int done = (int) steps.stream().filter(Step::done).count();
        return ResponseEntity.ok(new Progress(steps, done, steps.size()));
    }
}
