package com.bosskin.controller.payroll;

import com.bosskin.dto.payroll.PayrollDTO;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.account.User;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.PayrollRepository;
import com.bosskin.repository.payroll.SalaryFormulaRepository;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.payroll.PayrollExcelService;
import com.bosskin.service.payroll.PayrollService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.bosskin.service.payroll.PayslipPdfService;

@RestController
@RequestMapping({"/api/v1/payrolls", "/api/v1/payroll"})
@RequiredArgsConstructor
public class PayrollController {

    private final PayrollService          payrollService;
    private final PayrollExcelService     payrollExcelService;
    private final com.bosskin.service.payroll.PayslipPdfService payslipPdfService;
    private final PayrollRepository       payrollRepository;
    private final EmployeeRepository      employeeRepository;
    private final DeptScopeService        deptScopeService;
    private final SalaryFormulaRepository salaryFormulaRepository;
    private final com.bosskin.audit.AuditService audit;

    @GetMapping
    public ResponseEntity<Page<PayrollDTO.Response>> getByMonth(
        @AuthenticationPrincipal User user,
        @RequestParam int year,
        @RequestParam int month,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) Payroll.Status status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        var pageable = PageRequest.of(page, size);
        Set<Long> selectedDeptScope = null;
        if (departmentId != null) {
            selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
            if (selectedDeptScope.isEmpty()) {
                return ResponseEntity.ok(Page.empty());
            }
        }
        Set<Long> scopeIds = deptScopeService.resolvedScopes(user.getId(), "PAYROLL_VIEW");
        Page<Payroll> payrolls;
        Long companyId = user.getCompany().getId();
        if (!scopeIds.isEmpty()) {
            Set<Long> deptScope = scopeIds.stream().filter(id -> id != null && id > 0).collect(Collectors.toSet());
            if (deptScope.isEmpty()) return ResponseEntity.ok(Page.empty());
            if (selectedDeptScope != null) {
                Set<Long> intersection = new HashSet<>(deptScope);
                intersection.retainAll(selectedDeptScope);
                if (intersection.isEmpty()) return ResponseEntity.ok(Page.empty());
                deptScope = intersection;
            }
            payrolls = payrollRepository.findByMonthWithDeptScope(year, month, companyId, deptScope, status, pageable);
        } else if (selectedDeptScope != null) {
            payrolls = payrollRepository.findByMonthWithDeptScope(year, month, companyId, selectedDeptScope, status, pageable);
        } else {
            payrolls = payrollRepository.findByMonthWithFilters(year, month, companyId, departmentId, status, pageable);
        }
        return ResponseEntity.ok(payrolls.map(PayrollDTO.Response::from));
    }

    @GetMapping("/export-payslips")
    public ResponseEntity<byte[]> exportPayslips(
        @AuthenticationPrincipal User user,
        @RequestParam int year,
        @RequestParam int month,
        @RequestParam(required = false) List<Long> ids
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        return payrollExcelService.exportPayslips(
            user.getCompany().getId(), user.getId(), year, month, ids
        );
    }

    /** Phiếu lương dạng PDF của nhiều người (theo id hoặc cả tháng), mỗi người một trang; chỉ phiếu trong phạm vi phòng ban được xem. */
    @GetMapping("/payslips-pdf")
    public ResponseEntity<byte[]> payslipsPdf(
        @AuthenticationPrincipal User user,
        @RequestParam int year,
        @RequestParam int month,
        @RequestParam(required = false) List<Long> ids
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        var f = payslipPdfService.forHrMany(user, year, month, ids);
        audit.log("PAYROLL_PDF").summary(f.filename()).detail(com.bosskin.audit.AuditService.map("year", year, "month", month, "count", ids == null ? null : ids.size())).save();
        return com.bosskin.print.PrintResponse.pdf(f);
    }

    /** Phiếu lương PDF của một người (quyền xem lương + phạm vi phòng ban). */
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> payslipPdf(@AuthenticationPrincipal User user, @PathVariable Long id) {
        requirePermission(user, "PAYROLL_VIEW");
        var f = payslipPdfService.forHr(user, id);
        audit.log("PAYROLL_PDF").entity("PAYROLL", id).summary(f.filename()).save();
        return com.bosskin.print.PrintResponse.pdf(f);
    }

    /** Link tải phiếu lương PDF nhiều người từ kho tệp (đệm theo nội dung); quyền + phạm vi như {@code /payslips-pdf}. */
    @GetMapping("/payslips-pdf-link")
    public ResponseEntity<com.bosskin.dto.storage.StorageLinkDTO> payslipsPdfLink(
        @AuthenticationPrincipal User user,
        @RequestParam int year,
        @RequestParam int month,
        @RequestParam(required = false) List<Long> ids
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        var link = payslipPdfService.linkForHrMany(user, year, month, ids);
        audit.log("PAYROLL_PDF").summary(link.getFileName()).detail(com.bosskin.audit.AuditService.map("year", year, "month", month, "count", ids == null ? null : ids.size())).save();
        return ResponseEntity.ok(link);
    }

    /** Link tải phiếu lương PDF một người từ kho tệp; quyền + phạm vi như {@code /{id}/pdf}. */
    @GetMapping("/{id}/pdf-link")
    public ResponseEntity<com.bosskin.dto.storage.StorageLinkDTO> payslipPdfLink(@AuthenticationPrincipal User user, @PathVariable Long id) {
        requirePermission(user, "PAYROLL_VIEW");
        var link = payslipPdfService.linkForHr(user, id);
        audit.log("PAYROLL_PDF").entity("PAYROLL", id).summary(link.getFileName()).save();
        return ResponseEntity.ok(link);
    }

    @PostMapping("/generate")
    public ResponseEntity<PayrollDTO.Response> generate(
        @AuthenticationPrincipal User user,
        @RequestBody Map<String, Object> body
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        Long employeeId = Long.valueOf(body.get("employeeId").toString());
        var employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        requireViewScope(user, employee.getDepartment().getId());
        Long formulaId = body.containsKey("formulaId") && body.get("formulaId") != null
            ? Long.valueOf(body.get("formulaId").toString()) : null;
        requireFormulaCompany(formulaId, user.getCompany().getId());
        Payroll p;
        if (body.get("from") != null && body.get("to") != null) {
            // V39: phiếu theo khoảng ngày tuỳ chọn
            java.time.LocalDate from, to;
            try {
                from = java.time.LocalDate.parse(body.get("from").toString());
                to = java.time.LocalDate.parse(body.get("to").toString());
            } catch (java.time.format.DateTimeParseException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.period_invalid");
            }
            p = payrollService.generateCustom(employeeId, from, to, formulaId);
        } else {
            int year  = Integer.parseInt(body.get("year").toString());
            int month = Integer.parseInt(body.get("month").toString());
            p = payrollService.generatePayroll(employeeId, year, month, formulaId);
        }
        auditPayroll("PAYROLL_GENERATE", p, com.bosskin.audit.AuditService.map("formulaId", formulaId));
        return ResponseEntity.status(HttpStatus.CREATED).body(PayrollDTO.Response.from(p));
    }

    /** Không tự sửa / duyệt / trả lương cho chính mình (giống công và phép). */
    private static void requireNotOwnPayroll(User user, Payroll p) {
        if (user.getEmployeeId() != null && p.getEmployee() != null
                && user.getEmployeeId().equals(p.getEmployee().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.payroll.cannot_process_own");
        }
    }

    /** Bước 2 — nhật ký thao tác bảng lương. */
    private void auditPayroll(String action, Payroll p, java.util.Map<String, Object> extra) {
        var d = com.bosskin.audit.AuditService.map(
            "employeeId", p.getEmployee().getId(), "year", p.getYear(), "month", p.getMonth(),
            "periodType", p.getPeriodType(), "periodFrom", p.getPeriodFrom(), "periodTo", p.getPeriodTo(),
            "status", p.getStatus(), "gross", p.getGrossSalary(), "net", p.getNetSalary());
        if (extra != null) d.putAll(extra);
        audit.log(action).entity("PAYROLL", p.getId())
            .summary(p.getEmployee().getFullName() + " · " + (p.getPeriodType() == Payroll.PeriodType.CUSTOM
                ? p.getPeriodFrom() + "→" + p.getPeriodTo() : p.getMonth() + "/" + p.getYear()) + " · NET " + String.format("%,.0f", p.getNetSalary()))
            .detail(d).save();
    }

    @PatchMapping("/{id}")
    public ResponseEntity<PayrollDTO.Response> patchDraft(
        @PathVariable Long id,
        @AuthenticationPrincipal User user,
        @RequestBody PayrollDTO.PatchRequest body
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        Payroll p = payrollRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        requireViewScope(user, p.getEmployee().getDepartment().getId());
        requireNotOwnPayroll(user, p);
        var before = com.bosskin.audit.AuditService.map("allowance", p.getAllowance(), "bonus", p.getBonus(),
            "otherDeductions", p.getOtherDeductions(), "net", p.getNetSalary());
        Payroll patched = payrollService.patchDraft(id, body.getAllowance(), body.getBonus(), body.getOtherDeductions(), body.getNote(), body.getCustomFormula());
        auditPayroll("PAYROLL_UPDATE", patched, com.bosskin.audit.AuditService.map("before", before,
            "after", com.bosskin.audit.AuditService.map("allowance", body.getAllowance(), "bonus", body.getBonus(),
                "otherDeductions", body.getOtherDeductions(), "note", body.getNote())));
        return ResponseEntity.ok(PayrollDTO.Response.from(patched));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<PayrollDTO.Response> approve(
        @PathVariable Long id,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "PAYROLL_APPROVE");
        Payroll p = payrollRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        requireViewScope(user, p.getEmployee().getDepartment().getId());
        requireNotOwnPayroll(user, p);
        Payroll approved = payrollService.approve(id, user.getId());
        auditPayroll("PAYROLL_APPROVE", approved, null);
        return ResponseEntity.ok(PayrollDTO.Response.from(approved));
    }

    @PostMapping("/{id}/pay")
    public ResponseEntity<PayrollDTO.Response> markAsPaid(
        @PathVariable Long id,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "PAYROLL_PAY");
        Payroll p = payrollRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        requireViewScope(user, p.getEmployee().getDepartment().getId());
        requireNotOwnPayroll(user, p);
        Payroll paid = payrollService.markAsPaid(id, user.getId());
        auditPayroll("PAYROLL_PAY", paid, null);
        return ResponseEntity.ok(PayrollDTO.Response.from(paid));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
        @PathVariable Long id,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        Payroll p = payrollRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        requireViewScope(user, p.getEmployee().getDepartment().getId());
        if (p.getStatus() != Payroll.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.delete_non_draft");
        }
        auditPayroll("PAYROLL_DELETE", p, null);
        payrollRepository.delete(p);
        return ResponseEntity.noContent().build();
    }

    /** V102: thêm nhanh một khoản (thu nhập / trợ cấp / khấu trừ) vào đúng phiếu lương nháp này. */
    @PostMapping("/{id}/manual-items")
    public ResponseEntity<PayrollDTO.Response> addManualItem(
        @PathVariable Long id,
        @AuthenticationPrincipal User user,
        @RequestBody PayrollDTO.ManualItemRequest body
    ) {
        Payroll p = loadForManualItem(id, user);
        Payroll updated = payrollService.addManualItem(p.getId(), body.getGroup(), body.getName(), body.getLabel(), body.getAmount());
        auditPayroll("PAYROLL_MANUAL_ITEM_ADD", updated, com.bosskin.audit.AuditService.map("group", body.getGroup(),
            "name", body.getName(), "label", body.getLabel(), "amount", body.getAmount(), "net", updated.getNetSalary()));
        return ResponseEntity.ok(PayrollDTO.Response.from(updated));
    }

    /** V102: bỏ khoản thêm nhanh khỏi phiếu nháp. */
    @DeleteMapping("/{id}/manual-items/{name}")
    public ResponseEntity<PayrollDTO.Response> removeManualItem(
        @PathVariable Long id,
        @PathVariable String name,
        @AuthenticationPrincipal User user
    ) {
        Payroll p = loadForManualItem(id, user);
        Payroll updated = payrollService.removeManualItem(p.getId(), name);
        auditPayroll("PAYROLL_MANUAL_ITEM_REMOVE", updated, com.bosskin.audit.AuditService.map("name", name, "net", updated.getNetSalary()));
        return ResponseEntity.ok(PayrollDTO.Response.from(updated));
    }

    private Payroll loadForManualItem(Long id, User user) {
        requirePermission(user, "PAYROLL_CREATE");
        Payroll p = payrollRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        requireViewScope(user, p.getEmployee().getDepartment().getId());
        requireNotOwnPayroll(user, p);
        return p;
    }

    @PostMapping("/{id}/recalculate")
    public ResponseEntity<PayrollDTO.Response> recalculate(
        @PathVariable Long id,
        @RequestBody(required = false) Map<String, Object> body,
        @AuthenticationPrincipal User user
    ) {
        requirePermission(user, "PAYROLL_CREATE");
        Payroll p = payrollRepository.findByIdAndCompanyId(id, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        requireViewScope(user, p.getEmployee().getDepartment().getId());
        if (p.getStatus() != Payroll.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.recalculate_non_draft");
        }
        Long formulaId = (body != null && body.containsKey("formulaId") && body.get("formulaId") != null)
            ? Long.valueOf(body.get("formulaId").toString()) : null;
        requireFormulaCompany(formulaId, user.getCompany().getId());
        Payroll recalculated = payrollService.recalculate(p.getId(), formulaId);
        auditPayroll("PAYROLL_RECALCULATE", recalculated, com.bosskin.audit.AuditService.map("formulaId", formulaId));
        return ResponseEntity.ok(PayrollDTO.Response.from(recalculated));
    }

    @GetMapping("/by-employee/{employeeId}")
    public ResponseEntity<List<PayrollDTO.Response>> getByEmployee(
        @AuthenticationPrincipal User user,
        @PathVariable Long employeeId,
        @RequestParam(required = false) Integer year
    ) {
        requirePermission(user, "PAYROLL_VIEW");
        var employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        requireViewScope(user, employee.getDepartment() != null ? employee.getDepartment().getId() : null);
        List<PayrollDTO.Response> result = payrollRepository.findSelfPayrolls(employeeId, year)
            .stream().map(PayrollDTO.Response::from).toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/self")
    public ResponseEntity<List<PayrollDTO.Response>> getSelf(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) Integer year
    ) {
        requirePermission(user, "ATTENDANCE_SELF");
        com.bosskin.core.CompanyModules.requireEnabled(user, com.bosskin.core.CompanyModules.PAYROLL);
        if (user.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.user.employee_not_linked");
        }
        Long employeeId = user.getEmployeeId();
        List<PayrollDTO.Response> result = payrollRepository.findSelfPayrolls(employeeId, year)
            .stream()
            .filter(p -> p.getStatus() != Payroll.Status.DRAFT)
            .map(PayrollDTO.Response::from).toList();
        return ResponseEntity.ok(result);
    }

    /** Nhân viên tải phiếu lương CỦA MÌNH (đã duyệt / chi trả) dạng PDF. */
    @GetMapping("/self/{id}/pdf")
    public ResponseEntity<byte[]> selfPayslipPdf(@AuthenticationPrincipal User user, @PathVariable Long id) {
        requirePermission(user, "ATTENDANCE_SELF");
        com.bosskin.core.CompanyModules.requireEnabled(user, com.bosskin.core.CompanyModules.PAYROLL);
        if (user.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.user.employee_not_linked");
        }
        return com.bosskin.print.PrintResponse.pdf(payslipPdfService.forSelf(user, id));
    }

    /** Link tải phiếu lương PDF CỦA MÌNH từ kho tệp (chỉ phiếu đã duyệt / chi trả). */
    @GetMapping("/self/{id}/pdf-link")
    public ResponseEntity<com.bosskin.dto.storage.StorageLinkDTO> selfPayslipPdfLink(@AuthenticationPrincipal User user, @PathVariable Long id) {
        requirePermission(user, "ATTENDANCE_SELF");
        com.bosskin.core.CompanyModules.requireEnabled(user, com.bosskin.core.CompanyModules.PAYROLL);
        if (user.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.user.employee_not_linked");
        }
        return ResponseEntity.ok(payslipPdfService.linkForSelf(user, id));
    }

    private void requirePermission(User user, String perm) {
        if (user == null || !user.hasPermission(normalizePermissionCode(perm))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private String normalizePermissionCode(String perm) {
        if (perm == null) return null;
        return perm.trim().toUpperCase().replace('.', '_');
    }

    private void requireViewScope(User user, Long deptId) {
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "PAYROLL_VIEW");
        if (!scope.isEmpty() && !scope.contains(deptId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
    }

    private void requireFormulaCompany(Long formulaId, Long companyId) {
        if (formulaId == null) return;
        var formula = salaryFormulaRepository.findById(formulaId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_formula.not_found"));
        var grade = formula.getSalaryGrade();
        Long gradeCompanyId = grade.getCompany() != null ? grade.getCompany().getId()
            : (grade.getDepartment() != null ? grade.getDepartment().getCompany().getId() : null);
        if (gradeCompanyId == null || !gradeCompanyId.equals(companyId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }
}
