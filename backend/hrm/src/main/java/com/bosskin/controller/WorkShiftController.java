package com.bosskin.controller;

import com.bosskin.dto.ShiftDTO;
import com.bosskin.dto.EmployeeDTO;
import com.bosskin.entity.User;
import com.bosskin.repository.DepartmentRepository;
import com.bosskin.service.DeptScopeService;
import com.bosskin.service.EmployeeService;
import com.bosskin.service.WorkShiftService;
import com.bosskin.service.ShiftExcelService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.context.i18n.LocaleContextHolder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/shifts")
@RequiredArgsConstructor
public class WorkShiftController {

    private final WorkShiftService shiftService;
    private final DeptScopeService deptScopeService;
    private final EmployeeService employeeService;
    private final ShiftExcelService shiftExcelService;
    private final com.bosskin.service.CompanySettingService companySettingService;
    private final DepartmentRepository departmentRepository;
    private final com.bosskin.repository.EmployeeRepository employeeRepository;
    private final com.bosskin.service.EmployeeScopeGuard scopeGuard;
    private final com.bosskin.service.WorkLocationService locationService;

    // ── Export / Import Excel ────────────────────────────────────────────

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) List<Long> departmentIds) {
        requireShiftView(user);
        LocalDate dateFrom, dateTo;
        if (from != null && to != null) {
            dateFrom = LocalDate.parse(from);
            dateTo = LocalDate.parse(to);
        } else {
            LocalDate now = com.bosskin.core.CompanyZone.today();
            int y = year != null ? year : now.getYear();
            int m = month != null ? month : now.getMonthValue();
            int cutoffDay = companySettingService.getByCompanyId(user.getCompany().getId())
                .getPayroll().getPayrollCutoffDay();
            com.bosskin.core.PayrollPeriod period = com.bosskin.core.PayrollPeriod.of(y, m, cutoffDay);
            dateFrom = period.from();
            dateTo = period.to();
        }
        // Áp dụng scope của user: nếu user không xem được toàn công ty → lọc theo scope
        Set<Long> userScope = deptScopeService.resolvedScopes(user.getId(), "SHIFT_VIEW");
        List<Long> effectiveDeptIds = (departmentIds != null && !departmentIds.isEmpty()) ? departmentIds : null;
        // Người bị giới hạn phạm vi: lọc theo từng nhân viên trong service (danh sách phòng ban rỗng không được hiểu là "tất cả")
        Long selfEmployeeId = user.getEmployeeId();
        return shiftExcelService.export(user.getCompany().getId(), dateFrom, dateTo, effectiveDeptIds, LocaleContextHolder.getLocale(), userScope, selfEmployeeId);
    }

    @GetMapping("/export-list")
    public ResponseEntity<byte[]> exportList(@AuthenticationPrincipal User user) {
        requireShiftView(user);
        return shiftExcelService.exportShiftListOnly(user.getCompany().getId(), LocaleContextHolder.getLocale());
    }

    @PostMapping("/preview-import")
    public ResponseEntity<List<com.bosskin.service.ShiftExcelService.ShiftDiff>> previewImport(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        return ResponseEntity.ok(shiftExcelService.previewImport(user.getCompany().getId(), file));
    }

    @PostMapping("/import")
    public ResponseEntity<Map<String, Integer>> importExcel(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        return ResponseEntity.ok(shiftExcelService.importFromExcel(user.getCompany().getId(), file));
    }

    @PostMapping("/preview-import-assignments")
    public ResponseEntity<com.bosskin.service.ShiftExcelService.ImportPreviewBundle> previewImportAssignments(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        return ResponseEntity.ok(shiftExcelService.previewAssignments(user.getCompany().getId(), user.getId(), file));
    }

    @PostMapping("/import-assignments")
    public ResponseEntity<Map<String, Integer>> importAssignments(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        return ResponseEntity.ok(shiftExcelService.importAssignments(user.getCompany().getId(), user.getId(), file));
    }

    // ── Shift templates ─────────────────────────────────────────────────

    @GetMapping
    public List<ShiftDTO.ShiftResponse> list(@AuthenticationPrincipal User user) {
        requireShiftView(user);
        List<ShiftDTO.ShiftResponse> shifts = shiftService.listShifts(user.getCompany().getId());
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "SHIFT_VIEW");
        if (scope.isEmpty()) {
            return shifts;
        }

        boolean selfOnly = scope.contains(DeptScopeService.SCOPE_SELF_ONLY);
        Set<Long> deptScope = scope.stream()
            .filter(id -> id != null && id > 0)
            .collect(java.util.stream.Collectors.toSet());

        java.util.LinkedHashMap<Long, ShiftDTO.ShiftResponse> merged = new java.util.LinkedHashMap<>();

        if (!deptScope.isEmpty()) {
            shifts.stream()
                .filter(s -> s.getDepartments() != null && s.getDepartments().stream().anyMatch(d -> deptScope.contains(d.getId())))
                .forEach(s -> merged.put(s.getId(), s));
        }

        if (selfOnly && user.getEmployeeId() != null) {
            shiftService.listAssignedShiftsForEmployee(user.getCompany().getId(), user.getEmployeeId())
                .forEach(s -> merged.put(s.getId(), s));
        }

        return new java.util.ArrayList<>(merged.values());
    }

    @GetMapping("/department/{deptId}")
    public List<ShiftDTO.ShiftResponse> listByDept(
            @PathVariable Long deptId,
            @AuthenticationPrincipal User user) {
        requireShiftView(user);
        departmentRepository.findByIdAndCompanyId(deptId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.department.not_found"));
        Set<Long> selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(deptId));
        if (selectedDeptScope.isEmpty()) {
            return List.of();
        }
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "SHIFT_VIEW");
        if (!scope.isEmpty()) {
            Set<Long> deptScope = scope.stream()
                .filter(id -> id != null && id > 0)
                .collect(java.util.stream.Collectors.toSet());
            if (deptScope.isEmpty()) {
                return List.of();
            }
            deptScope.retainAll(selectedDeptScope);
            if (deptScope.isEmpty()) {
                return List.of();
            }
            return shiftService.listByDepartments(deptScope, user.getCompany().getId());
        }
        return shiftService.listByDepartments(selectedDeptScope, user.getCompany().getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftDTO.ShiftResponse create(
            @Valid @RequestBody ShiftDTO.ShiftRequest req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        return shiftService.createShift(user.getCompany().getId(), req);
    }

    @PutMapping("/{id}")
    public ShiftDTO.ShiftResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ShiftDTO.ShiftRequest req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        return shiftService.updateShift(id, user.getCompany().getId(), req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        shiftService.deleteShift(id, user.getCompany().getId());
    }

    // ── Assignments ─────────────────────────────────────────────────────

    @GetMapping("/assignments")
    public List<ShiftDTO.AssignResponse> assignments(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        requireShiftView(user);
        return shiftService.listAssignments(user.getCompany().getId(), from, to,
            deptScopeService.resolvedScopes(user.getId(), "SHIFT_VIEW"),
            user.getEmployeeId());
    }

    @GetMapping("/assignments/employee/{empId}")
    public List<ShiftDTO.AssignResponse> assignmentsByEmployee(
            @PathVariable Long empId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        requireShiftView(user);
        com.bosskin.entity.Employee target = employeeRepository.findByIdAndCompanyId(empId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        if (!WorkShiftService.inShiftScope(target, deptScopeService.resolvedScopes(user.getId(), "SHIFT_VIEW"),
                user.getEmployeeId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
        return shiftService.listAssignmentsByEmployee(empId, user.getCompany().getId(), from, to);
    }

    @GetMapping("/employees")
    public List<EmployeeDTO.Response> employeesInShiftScope(@AuthenticationPrincipal User user) {
        requireShiftView(user);
        return employeeService.findAllForShiftScope(user.getCompany().getId(), user.getId());
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftDTO.AssignResponse assign(
            @Valid @RequestBody ShiftDTO.AssignRequest req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        requireEmployeesInShiftScope(user, List.of(req.getEmployeeId()));
        applyDirectLocation(user, req.getDirectLocation(), req::setWorkLocationId);
        requireLocationAssign(user, req.getWorkLocationId());
        return shiftService.assign(user.getCompany().getId(), req, user.getId());
    }

    @PostMapping("/assignments/bulk")
    public ResponseEntity<Map<String, Integer>> bulkAssign(
            @Valid @RequestBody ShiftDTO.BulkAssignRequest req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        requireEmployeesInShiftScope(user, req.getEmployeeIds());
        applyDirectLocation(user, req.getDirectLocation(), req::setWorkLocationId);
        requireLocationAssign(user, req.getWorkLocationId());
        int count = shiftService.bulkAssign(user.getCompany().getId(), req, user.getId());
        return ResponseEntity.ok(Map.of("assigned", count));
    }

    /** V83: tạo / tìm lại địa điểm nhập trực tiếp tại ca (tên + vị trí + bán kính, không vào danh mục) → trả id để gắn vào phân ca. */
    @PostMapping("/locations/direct")
    public com.bosskin.dto.WorkLocationDTO.Response directLocation(
            @RequestBody com.bosskin.dto.WorkLocationDTO.DirectLocation req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        requireLocationAssignPermission(user);
        return locationService.resolveDirectResponse(user.getCompany().getId(), req);
    }

    /** V35: gán / bỏ địa điểm cho một phân ca đã có (SHIFT_MANAGE + WORK_LOCATION_ASSIGN, trong phạm vi SHIFT_VIEW). */
    @PatchMapping("/assignments/{id}/location")
    public ShiftDTO.AssignResponse setLocation(
            @PathVariable Long id,
            @RequestBody com.bosskin.dto.WorkLocationDTO.SetLocationRequest req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        requireLocationAssignPermission(user);
        scopeGuard.require(user, shiftService.employeeOfAssignment(id, user.getCompany().getId()), "SHIFT_VIEW");
        applyDirectLocation(user, req.getDirectLocation(), req::setWorkLocationId);
        return shiftService.setLocation(id, user.getCompany().getId(), req.getWorkLocationId());
    }

    /** V35: gán / bỏ địa điểm cho các phân ca đã có của nhiều nhân viên trong một khoảng ngày. */
    @PostMapping("/assignments/location")
    public ResponseEntity<Map<String, Integer>> bulkSetLocation(
            @Valid @RequestBody com.bosskin.dto.WorkLocationDTO.BulkSetLocationRequest req,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        requireLocationAssignPermission(user);
        requireEmployeesInShiftScope(user, req.getEmployeeIds());
        applyDirectLocation(user, req.getDirectLocation(), req::setWorkLocationId);
        int count = shiftService.bulkSetLocation(user.getCompany().getId(), req);
        return ResponseEntity.ok(Map.of("updated", count));
    }

    @DeleteMapping("/assignments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignmentById(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        scopeGuard.require(user, shiftService.employeeOfAssignment(id, user.getCompany().getId()), "SHIFT_VIEW");
        shiftService.deleteAssignmentById(id, user.getCompany().getId());
    }

    @DeleteMapping("/assignments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignment(
            @RequestParam Long employeeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate workDate,
            @AuthenticationPrincipal User user) {
        requireShiftManage(user);
        requireEmployeesInShiftScope(user, List.of(employeeId));
        shiftService.deleteAssignment(employeeId, workDate, user.getCompany().getId());
    }

    /** Ghi / xoá phân ca chỉ trên nhân viên trong phạm vi SHIFT_VIEW của người gọi (ghi kế thừa phạm vi của xem). */
    private void requireEmployeesInShiftScope(User user, List<Long> employeeIds) {
        if (employeeIds == null) return;
        for (Long id : employeeIds) {
            com.bosskin.entity.Employee e = employeeRepository.findByIdAndCompanyId(id, user.getCompany().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
            scopeGuard.require(user, e, "SHIFT_VIEW");
        }
    }

    /** Gắn địa điểm vào phân ca cần WORK_LOCATION_ASSIGN (kèm WORK_LOCATION_VIEW) và công ty đang bật chức năng; locationId null = không gắn. */
    /** V83: địa điểm nhập trực tiếp tại ca → dòng địa điểm ẩn (gộp theo tên + vị trí + bán kính), thay cho workLocationId. */
    private void applyDirectLocation(User user, com.bosskin.dto.WorkLocationDTO.DirectLocation direct,
                                     java.util.function.Consumer<Long> setId) {
        if (direct == null) return;
        requireLocationAssignPermission(user);
        setId.accept(locationService.resolveDirect(user.getCompany().getId(), direct));
    }

    private void requireLocationAssign(User user, Long locationId) {
        if (locationId != null) requireLocationAssignPermission(user);
    }

    private void requireLocationAssignPermission(User user) {
        if (user == null || !user.hasPermission("WORK_LOCATION_VIEW") || !user.hasPermission("WORK_LOCATION_ASSIGN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        locationService.requireShiftEnabled(user);
    }

    private void requireShiftView(User user) {
        if (user == null || (!user.hasPermission("SHIFT_VIEW") && !user.hasPermission("SHIFT_MANAGE"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private void requireShiftManage(User user) {
        if (user == null || !user.hasPermission("SHIFT_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
