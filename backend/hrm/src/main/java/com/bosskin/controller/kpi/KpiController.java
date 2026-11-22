package com.bosskin.controller.kpi;

import com.bosskin.dto.kpi.KpiDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.role.RoleRepository;
import com.bosskin.service.kpi.KpiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import com.bosskin.service.kpi.KpiPayrollService;

/**
 * KPI tuỳ biến (V65). Mọi API cần một trong KPI_SELF / KPI_VIEW / KPI_MANAGE; dựng bộ, gán, đặt mục tiêu: KPI_MANAGE;
 * xem / ghi bản ghi do vai trò của từng bộ + phạm vi KPI_VIEW quyết định (xem {@link KpiService}). Công ty tắt KPI → 403 error.kpi.disabled.
 */
@RestController
@RequestMapping("/api/v1/kpi")
@RequiredArgsConstructor
public class KpiController {

    private final KpiService kpi;
    private final com.bosskin.service.kpi.KpiPayrollService kpiPayroll;
    private final RoleRepository roleRepository;

    @ModelAttribute
    void guard(@AuthenticationPrincipal User user) {
        if (user == null) return;
        kpi.requireEnabled(user);
        if (!(user.hasPermission("KPI_SELF") || user.hasPermission("KPI_VIEW") || user.hasPermission("KPI_MANAGE"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    @GetMapping("/sets")
    public List<KpiDTO.SetResponse> sets(@AuthenticationPrincipal User user) {
        return kpi.listSets(user);
    }

    @GetMapping("/sets/{id}")
    public KpiDTO.SetResponse set(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return kpi.getSet(user, id);
    }

    @PostMapping("/sets")
    @ResponseStatus(HttpStatus.CREATED)
    public KpiDTO.SetResponse create(@Valid @RequestBody KpiDTO.SetUpsert body, @AuthenticationPrincipal User user) {
        return kpi.createSet(user, body);
    }

    @PutMapping("/sets/{id}")
    public KpiDTO.SetResponse update(@PathVariable Long id, @Valid @RequestBody KpiDTO.SetUpsert body, @AuthenticationPrincipal User user) {
        return kpi.updateSet(user, id, body);
    }

    @DeleteMapping("/sets/{id}")
    public void delete(@PathVariable Long id, @AuthenticationPrincipal User user) {
        kpi.deleteSet(user, id);
    }

    /** Vai trò của công ty để chọn "được xem / được ghi" (KPI_MANAGE). */
    @GetMapping("/role-options")
    public List<Map<String, Object>> roleOptions(@AuthenticationPrincipal User user) {
        if (!KpiService.canManage(user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        return roleRepository.findByCompanyId(user.getCompanyId()).stream()
            .sorted(java.util.Comparator.comparing(com.bosskin.entity.role.Role::getName))
            .map(r -> Map.<String, Object>of("id", r.getId(), "name", r.getName(), "description", r.getDescription() == null ? "" : r.getDescription()))
            .toList();
    }

    @GetMapping("/sets/{id}/assignments")
    public List<KpiDTO.AssignmentResponse> assignments(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return kpi.listAssignments(user, id);
    }

    @PostMapping("/sets/{id}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public KpiDTO.AssignmentResponse assign(@PathVariable Long id, @Valid @RequestBody KpiDTO.AssignmentUpsert body, @AuthenticationPrincipal User user) {
        return kpi.assign(user, id, body);
    }

    @PostMapping("/sets/{id}/assignments/bulk")
    public KpiDTO.AssignmentBulkResult assignBulk(@PathVariable Long id, @Valid @RequestBody KpiDTO.AssignmentBulk body, @AuthenticationPrincipal User user) {
        return kpi.assignBulk(user, id, body);
    }

    @DeleteMapping("/assignments/{id}")
    public void unassign(@PathVariable Long id, @AuthenticationPrincipal User user) {
        kpi.unassign(user, id);
    }

    @GetMapping("/sets/{id}/targets")
    public List<KpiDTO.TargetResponse> targets(@PathVariable Long id, @RequestParam int year, @RequestParam int month,
                                               @AuthenticationPrincipal User user) {
        return kpi.listTargets(user, id, year, month);
    }

    @PutMapping("/sets/{id}/targets")
    public KpiDTO.TargetResponse setTargets(@PathVariable Long id, @Valid @RequestBody KpiDTO.TargetUpsert body, @AuthenticationPrincipal User user) {
        return kpi.setTargets(user, id, body);
    }

    /** Điểm / hệ số của từng nhân viên được gán ở một tháng tính (xem trước, không ghi). */
    @GetMapping("/sets/{id}/results")
    public KpiDTO.ResultPage results(@PathVariable Long id, @RequestParam int year, @RequestParam int month,
                                          @RequestParam(required = false) Long departmentId,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "25") int size,
                                          @AuthenticationPrincipal User user) {
        return kpiPayroll.results(user, id, year, month, departmentId, keyword, page, size);
    }

    @GetMapping("/sets/{id}/entries")
    public KpiDTO.PageResult<KpiDTO.EntryResponse> entries(@PathVariable Long id,
                                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                           @RequestParam(required = false) Long employeeId,
                                                           @RequestParam(required = false) Long departmentId,
                                                           @RequestParam(required = false) String keyword,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "50") int size,
                                                           @AuthenticationPrincipal User user) {
        return kpi.listEntries(user, id, from, to, employeeId, departmentId, keyword, page, size);
    }

    @PostMapping("/sets/{id}/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public KpiDTO.EntryResponse createEntry(@PathVariable Long id, @Valid @RequestBody KpiDTO.EntryUpsert body, @AuthenticationPrincipal User user) {
        return kpi.createEntry(user, id, body);
    }

    @PostMapping(value = "/sets/{id}/files", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public KpiDTO.FileView upload(@PathVariable Long id, @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
                                  @AuthenticationPrincipal User user) {
        return kpi.upload(user, id, file);
    }

    @GetMapping("/files/{id}/link")
    public com.bosskin.dto.storage.StorageLinkDTO fileLink(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return kpi.fileLink(user, id);
    }

    @PutMapping("/entries/{id}")
    public KpiDTO.EntryResponse updateEntry(@PathVariable Long id, @Valid @RequestBody KpiDTO.EntryUpsert body, @AuthenticationPrincipal User user) {
        return kpi.updateEntry(user, id, body);
    }

    @DeleteMapping("/entries/{id}")
    public void deleteEntry(@PathVariable Long id, @AuthenticationPrincipal User user) {
        kpi.deleteEntry(user, id);
    }
}
