package com.bosskin.controller.ops;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.company.PositionRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.bosskin.repository.shift.WorkShiftRepository;
import com.bosskin.service.excel.UniversalExcelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.context.i18n.LocaleContextHolder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private final UniversalExcelService universalExcelService;

    /** Các loại dữ liệu có bảng nhập trong Thiết lập nhanh (khoá module Excel). */
    private static final Set<String> QUICK_TYPES = Set.of("department", "position", "salary_grade", "shift", "employee");

    public record Step(String key, boolean done, long count) {}

    /** {@code counts}: số dòng đã có theo loại dữ liệu (khoá module Excel) để màn nhập báo "đã có N". */
    public record Progress(List<Step> steps, int done, int total, Map<String, Long> counts) {}

    @GetMapping("/progress")
    public ResponseEntity<Progress> progress(@AuthenticationPrincipal User user) {
        if (!user.hasPermission("EXCEL_IMPORT")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        CompanyFeatures.require(user, CompanyFeatures.DATA_EXCEL);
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
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("department", departments);
        counts.put("position", (long) positions);
        counts.put("salary_grade", (long) grades);
        counts.put("shift", (long) shifts);
        counts.put("employee", employees);
        return ResponseEntity.ok(new Progress(steps, done, steps.size(), counts));
    }

    /**
     * Cột của các bảng nhập (khoá + nhãn theo ngôn ngữ request). Không lọc theo quyền xuất / nhập từng loại như {@code /excel/meta}
     * để bảng luôn có tiêu đề; quyền thật vẫn kiểm ở bước xem trước / lưu (/excel/rows/*).
     */
    @GetMapping("/columns")
    public ResponseEntity<Map<String, List<UniversalExcelService.ColumnMeta>>> columns(@AuthenticationPrincipal User user) {
        if (!user.hasPermission("EXCEL_IMPORT")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        CompanyFeatures.require(user, CompanyFeatures.DATA_EXCEL);
        Map<String, UniversalExcelService.ExportMeta> meta =
            universalExcelService.getExportMeta(user.getCompanyId(), LocaleContextHolder.getLocale(), QUICK_TYPES);
        Map<String, List<UniversalExcelService.ColumnMeta>> out = new LinkedHashMap<>();
        meta.forEach((type, m) -> out.put(type, m.columns()));
        return ResponseEntity.ok(out);
    }
}
