package com.bosskin.controller.workflow;

import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.dto.document.DocumentDTO;
import com.bosskin.dto.workflow.WorkflowDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.workflow.WorkflowRequestService;
import com.bosskin.service.workflow.WorkflowSourceService;
import com.bosskin.service.workflow.WorkflowTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import com.bosskin.repository.company.CompanyRepository;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Quy trình tự tạo (V52).
 * Mẫu: GET đọc được với WORKFLOW_SUBMIT hoặc WORKFLOW_MANAGE; POST / PUT / DELETE: WORKFLOW_MANAGE.
 * Đơn: gửi / sửa / huỷ / tải tệp: WORKFLOW_SUBMIT; duyệt: người được chỉ định ở bước hiện tại (không cần quyền riêng);
 * xem mọi đơn (scope=all): WORKFLOW_VIEW (theo phạm vi phòng ban).
 */
@RestController
@RequestMapping("/api/v1/workflows")
@RequiredArgsConstructor
public class WorkflowController {

    private final WorkflowTemplateService templates;
    private final WorkflowRequestService requests;
    private final WorkflowSourceService sources;
    private final CompanyRepository companyRepository;

    /** V55: công ty tắt quy trình → mọi API của controller này trả 403 (chạy trước từng handler). */
    @ModelAttribute
    void requireEnabled(@AuthenticationPrincipal User user) {
        if (user == null || user.getCompanyId() == null) return;
        boolean on = companyRepository.findById(user.getCompanyId()).map(com.bosskin.core.HrmCompany::workflowActive).orElse(false);
        if (!on) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.workflow.disabled");
    }

    // ── Mẫu ─────────────────────────────────────────────────────────────────

    @GetMapping("/templates")
    public List<WorkflowDTO.TemplateResponse> listTemplates(@RequestParam(defaultValue = "false") boolean forSubmit,
                                                            @AuthenticationPrincipal User user) {
        requireAny(user, "WORKFLOW_SUBMIT", "WORKFLOW_MANAGE");
        return templates.list(user, forSubmit);
    }

    /** Danh sách có sẵn (phòng ban, chức vụ, bậc lương, loại phép, ca làm, địa điểm) cho ô "Chọn một" lấy từ nguồn. */
    @GetMapping("/source-options")
    public List<Map<String, Object>> sourceOptions(@RequestParam String source, @AuthenticationPrincipal User user) {
        requireAny(user, "WORKFLOW_SUBMIT", "WORKFLOW_MANAGE");
        if (!WorkflowSourceService.SOURCES.contains(source) && !"EMPLOYEE".equals(source)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.field_invalid|" + source);
        }
        return sources.options(user, source);
    }

    @GetMapping("/approver-options")
    public WorkflowDTO.ApproverOptions approverOptions(@AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_MANAGE");
        return templates.approverOptions(user);
    }

    @GetMapping("/templates/{id}")
    public WorkflowDTO.TemplateResponse getTemplate(@PathVariable Long id, @AuthenticationPrincipal User user) {
        requireAny(user, "WORKFLOW_SUBMIT", "WORKFLOW_MANAGE");
        return templates.get(user, id);
    }

    @PostMapping("/templates")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkflowDTO.TemplateResponse createTemplate(@Valid @RequestBody WorkflowDTO.TemplateUpsert req,
                                                       @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_MANAGE");
        return templates.create(user, req);
    }

    @PutMapping("/templates/{id}")
    public WorkflowDTO.TemplateResponse updateTemplate(@PathVariable Long id, @Valid @RequestBody WorkflowDTO.TemplateUpsert req,
                                                       @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_MANAGE");
        return templates.update(user, id, req);
    }

    @DeleteMapping("/templates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(@PathVariable Long id, @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_MANAGE");
        templates.delete(user, id);
    }

    // ── Đơn ─────────────────────────────────────────────────────────────────

    @GetMapping("/requests")
    public WorkflowDTO.PageResult<WorkflowDTO.Summary> listRequests(@RequestParam(defaultValue = "mine") String scope,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(required = false) Long templateId,
                                                                    @RequestParam(required = false) String keyword,
                                                                    @RequestParam(defaultValue = "0") int page,
                                                                    @RequestParam(defaultValue = "20") int size,
                                                                    @AuthenticationPrincipal User user) {
        if (!"pending".equals(scope)) requireAny(user, "WORKFLOW_SUBMIT", "WORKFLOW_VIEW", "WORKFLOW_MANAGE");
        return requests.list(user, scope, status, templateId, keyword, page, size);
    }

    @GetMapping("/requests/pending-count")
    public Map<String, Long> pendingCount(@AuthenticationPrincipal User user) {
        return Map.of("count", requests.pendingCount(user));
    }

    @GetMapping("/requests/{id}")
    public WorkflowDTO.Detail getRequest(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return requests.get(user, id);
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkflowDTO.Detail submit(@Valid @RequestBody WorkflowDTO.SubmitBody body, @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_SUBMIT");
        return requests.submit(user, body);
    }

    @PutMapping("/requests/{id}")
    public WorkflowDTO.Detail resubmit(@PathVariable Long id, @RequestBody WorkflowDTO.ResubmitBody body,
                                       @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_SUBMIT");
        return requests.resubmit(user, id, body);
    }

    @PostMapping("/requests/{id}/cancel")
    public WorkflowDTO.Detail cancel(@PathVariable Long id, @Valid @RequestBody(required = false) WorkflowDTO.NoteBody body,
                                     @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_SUBMIT");
        return requests.cancel(user, id, body == null ? null : body.getNote());
    }

    @PostMapping("/requests/{id}/approve")
    public WorkflowDTO.Detail approve(@PathVariable Long id, @Valid @RequestBody(required = false) WorkflowDTO.NoteBody body,
                                      @AuthenticationPrincipal User user) {
        return requests.approve(user, id, body == null ? null : body.getNote());
    }

    @PostMapping("/requests/{id}/reject")
    public WorkflowDTO.Detail reject(@PathVariable Long id, @Valid @RequestBody(required = false) WorkflowDTO.NoteBody body,
                                     @AuthenticationPrincipal User user) {
        return requests.reject(user, id, body == null ? null : body.getNote());
    }

    /** Thực thi lại bước hành động đã lỗi — WORKFLOW_MANAGE. */
    @PostMapping("/requests/{id}/retry-action")
    public WorkflowDTO.Detail retryAction(@PathVariable Long id, @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_MANAGE");
        return requests.retryAction(user, id);
    }

    @PostMapping("/requests/{id}/request-info")
    public WorkflowDTO.Detail requestInfo(@PathVariable Long id, @Valid @RequestBody(required = false) WorkflowDTO.NoteBody body,
                                          @AuthenticationPrincipal User user) {
        return requests.requestInfo(user, id, body == null ? null : body.getNote());
    }

    // ── Tệp ─────────────────────────────────────────────────────────────────

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public WorkflowDTO.FileView upload(@RequestParam("file") MultipartFile file, @AuthenticationPrincipal User user) {
        require(user, "WORKFLOW_SUBMIT");
        return requests.upload(user, file);
    }

    @GetMapping("/files/{id}/link")
    public StorageLinkDTO fileLink(@PathVariable Long id, @AuthenticationPrincipal User user) {
        return requests.fileLink(user, id);
    }

    private static void require(User user, String permission) {
        if (user == null || !user.hasPermission(permission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private static void requireAny(User user, String... permissions) {
        if (user != null) for (String p : permissions) if (user.hasPermission(p)) return;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }
}
