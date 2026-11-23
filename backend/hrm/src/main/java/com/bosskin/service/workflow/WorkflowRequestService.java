package com.bosskin.service.workflow;
import com.bosskin.entity.account.User;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.employee.EmployeeJobHistory;
import com.bosskin.entity.workflow.WorkflowAction;
import com.bosskin.entity.workflow.WorkflowApprover;
import com.bosskin.entity.workflow.WorkflowFile;
import com.bosskin.entity.workflow.WorkflowRequest;
import com.bosskin.entity.workflow.WorkflowTemplate;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.workflow.WorkflowActionRepository;
import com.bosskin.repository.workflow.WorkflowApproverRepository;
import com.bosskin.repository.workflow.WorkflowFileRepository;
import com.bosskin.repository.workflow.WorkflowRequestRepository;
import com.bosskin.repository.workflow.WorkflowTemplateRepository;


import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.audit.AuditService;
import com.bosskin.dto.document.DocumentDTO;
import com.bosskin.dto.workflow.WorkflowDTO;
import com.bosskin.entity.*;
import com.bosskin.i18n.AppText;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.document.DocumentService;
import com.bosskin.service.storage.DocumentStorageService;
import com.bosskin.service.document.HrmStorageCategoryResolver;
import com.bosskin.service.employee.JobHistoryService;
import com.bosskin.service.notification.PushService;

/**
 * Đơn theo quy trình tự tạo (V52): gửi, duyệt tuần tự, từ chối, yêu cầu bổ sung, gửi lại, huỷ.
 * Người duyệt mỗi bước tính từ định nghĩa bước (quản lý trực tiếp, cấp trên N, vai trò, người cụ thể), luôn loại người gửi
 * (không tự duyệt đơn của mình) và phải có ít nhất một người — nếu không thì không cho gửi / sang bước để đơn không bị kẹt.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkflowRequestService {

    private static final int MAX_FILES_PER_FIELD = 10;

    private final WorkflowRequestRepository requests;
    private final WorkflowTemplateRepository templates;
    private final WorkflowApproverRepository approvers;
    private final WorkflowActionRepository actions;
    private final WorkflowFileRepository files;
    private final WorkflowTemplateService templateService;
    private final WorkflowSourceService sources;
    private final JobHistoryService jobHistoryService;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final DocumentStorageService storage;
    private final PushService pushService;
    private final ObjectMapper mapper;
    private final AuditService audit;
    private final DeptScopeService deptScopeService;

    // ── Gửi / sửa / huỷ ─────────────────────────────────────────────────────

    @Transactional
    public WorkflowDTO.Detail submit(User user, WorkflowDTO.SubmitBody body) {
        Long companyId = user.getCompanyId();
        WorkflowTemplate t = templates.findByIdAndCompanyId(body.getTemplateId(), companyId)
            .filter(WorkflowTemplate::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.workflow.template_not_found"));
        if (!templateService.canSubmit(user, t)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.workflow.submit_role_denied");
        List<WorkflowDTO.FieldDef> fields = templateService.fields(t.getFieldsJson());
        List<WorkflowDTO.StepDef> steps = templateService.steps(t.getStepsJson());
        Long employeeId = user.getEmployeeId();
        for (WorkflowDTO.StepDef s : steps) if (!isAction(s)) requireApprovers(s, companyId, employeeId, user.getId());
        Map<String, Object> values = cleanValues(fields, body.getValues(), user, null, companyId);

        WorkflowRequest r = requests.save(WorkflowRequest.builder()
            .companyId(companyId).templateId(t.getId()).templateName(t.getName()).templateVersion(t.getVersion())
            .fieldsJson(t.getFieldsJson()).stepsJson(t.getStepsJson())
            .requesterUserId(user.getId()).requesterEmployeeId(employeeId).requesterName(nameOf(user))
            .valuesJson(templateService.json(values)).build());
        attachFiles(r, fields, values, user);
        record(r, 0, user, WorkflowAction.Type.SUBMIT, null);
        openStep(r, 0, steps);
        audit.log("WORKFLOW_SUBMIT").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    @Transactional
    public WorkflowDTO.Detail resubmit(User user, Long id, WorkflowDTO.ResubmitBody body) {
        WorkflowRequest r = getForUpdate(id, user.getCompanyId());
        requireRequester(user, r);
        if (r.getStatus() != WorkflowRequest.Status.NEEDS_INFO) throw conflict("error.workflow.not_editable");
        List<WorkflowDTO.FieldDef> fields = templateService.fields(r.getFieldsJson());
        Map<String, Object> values = cleanValues(fields, body.getValues(), user, r.getId(), r.getCompanyId());
        List<WorkflowDTO.StepDef> allSteps = templateService.steps(r.getStepsJson());
        // đổi ô mà bước hành động dùng (nhân viên / giá trị / ngày) → các bước đã duyệt không còn đúng, duyệt lại từ bước đầu
        boolean actionInputChanged = changedActionInputs(readValues(r.getValuesJson()), values, allSteps);
        r.setValuesJson(templateService.json(values));
        if (actionInputChanged) r.setCurrentStep(0);
        // tệp đã gắn mà bị bỏ khỏi đơn thì gỡ khỏi đơn
        Set<Long> keep = fileIds(fields, values);
        for (WorkflowFile f : files.findByRequestId(r.getId())) if (!keep.contains(f.getId())) files.delete(f);
        attachFiles(r, fields, values, user);
        r.setStatus(WorkflowRequest.Status.PENDING);
        requests.save(r);
        record(r, r.getCurrentStep(), user, WorkflowAction.Type.RESUBMIT, null);
        openStep(r, r.getCurrentStep(), templateService.steps(r.getStepsJson()));
        audit.log("WORKFLOW_RESUBMIT").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    @Transactional
    public WorkflowDTO.Detail cancel(User user, Long id, String note) {
        WorkflowRequest r = getForUpdate(id, user.getCompanyId());
        requireRequester(user, r);
        if (r.getStatus() != WorkflowRequest.Status.PENDING && r.getStatus() != WorkflowRequest.Status.NEEDS_INFO) {
            throw conflict("error.workflow.not_pending");
        }
        r.setStatus(WorkflowRequest.Status.CANCELLED);
        r.setFinishedAt(LocalDateTime.now());
        requests.save(r);
        record(r, r.getCurrentStep(), user, WorkflowAction.Type.CANCEL, clean(note));
        audit.log("WORKFLOW_CANCEL").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    // ── Duyệt ───────────────────────────────────────────────────────────────

    @Transactional
    public WorkflowDTO.Detail approve(User user, Long id, String note) {
        WorkflowRequest r = pendingFor(user, id);
        record(r, r.getCurrentStep(), user, WorkflowAction.Type.APPROVE, clean(note));
        advance(r, user, templateService.steps(r.getStepsJson()), r.getCurrentStep() + 1);
        audit.log("WORKFLOW_APPROVE").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    @Transactional
    public WorkflowDTO.Detail reject(User user, Long id, String note) {
        WorkflowRequest r = pendingFor(user, id);
        r.setStatus(WorkflowRequest.Status.REJECTED);
        r.setFinishedAt(LocalDateTime.now());
        requests.save(r);
        record(r, r.getCurrentStep(), user, WorkflowAction.Type.REJECT, clean(note));
        notifyRequester(r, "workflowRejected", clean(note));
        audit.log("WORKFLOW_REJECT").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    @Transactional
    public WorkflowDTO.Detail requestInfo(User user, Long id, String note) {
        if (clean(note) == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.note_required");
        WorkflowRequest r = pendingFor(user, id);
        r.setStatus(WorkflowRequest.Status.NEEDS_INFO);
        requests.save(r);
        record(r, r.getCurrentStep(), user, WorkflowAction.Type.REQUEST_INFO, clean(note));
        notifyRequester(r, "workflowNeedsInfo", clean(note));
        audit.log("WORKFLOW_REQUEST_INFO").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    /** Thực thi lại bước hành động đã lỗi (người có WORKFLOW_MANAGE), sau khi sửa nguyên nhân (ví dụ chức vụ không thuộc phòng ban). */
    @Transactional
    public WorkflowDTO.Detail retryAction(User user, Long id) {
        WorkflowRequest r = getForUpdate(id, user.getCompanyId());
        if (!user.hasPermission("WORKFLOW_MANAGE") || !inViewScope(user, r)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        if (r.getStatus() != WorkflowRequest.Status.ACTION_FAILED) throw conflict("error.workflow.not_failed");
        r.setStatus(WorkflowRequest.Status.PENDING);
        advance(r, user, templateService.steps(r.getStepsJson()), r.getCurrentStep());
        audit.log("WORKFLOW_ACTION_RETRY").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName()).save();
        return detail(user, r);
    }

    // ── Đọc ─────────────────────────────────────────────────────────────────

    public WorkflowDTO.Detail get(User user, Long id) {
        WorkflowRequest r = getOrThrow(id, user.getCompanyId());
        requireVisible(user, r);
        return detail(user, r);
    }

    /** scope: mine (đơn tôi gửi) | pending (chờ tôi duyệt) | all (mọi đơn của công ty — WORKFLOW_MANAGE, lọc status tuỳ chọn). */
    public WorkflowDTO.PageResult<WorkflowDTO.Summary> list(User user, String scope, String status, Long templateId, String keyword, int page, int size) {
        Long companyId = user.getCompanyId();
        String kw = keyword == null ? "" : keyword.trim();
        WorkflowRequest.Status st = status == null || status.isBlank() ? null : parseStatus(status);
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<WorkflowRequest> p;
        switch (scope == null ? "mine" : scope) {
            case "pending" -> p = requests.searchPendingFor(companyId, user.getId(), templateId, kw, pr);
            case "all" -> {
                if (!user.hasPermission("WORKFLOW_VIEW")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
                Set<Long> deptScope = deptScopeService.resolvedScopes(user.getId(), "WORKFLOW_VIEW");
                Set<Long> depts = new HashSet<>(deptScope);
                depts.add(-999L);   // IN () rỗng không hợp lệ
                Set<Long> hidden = new HashSet<>(templateService.hiddenTemplateIds(user));
                hidden.add(-999L);
                p = requests.findForManage(companyId, st, templateId, kw,
                    deptScope.isEmpty(), user.getId(), depts, hidden, pr);
            }
            default -> p = requests.searchMine(companyId, user.getId(), st, templateId, kw, pr);
        }
        return WorkflowDTO.PageResult.<WorkflowDTO.Summary>builder()
            .content(p.getContent().stream().map(this::summary).toList()).total(p.getTotalElements()).build();
    }

    public long pendingCount(User user) {
        return requests.countPendingFor(user.getCompanyId(), user.getId());
    }

    // ── Tệp ─────────────────────────────────────────────────────────────────

    @Transactional
    public WorkflowDTO.FileView upload(User user, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.file_empty");
        if (file.getSize() > DocumentService.MAX_FILE_SIZE) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.file_too_large");
        String contentType = file.getContentType();
        if (contentType == null || !DocumentService.ALLOWED_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.invalid_type");
        }
        String fileName = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()
            ? "file" : file.getOriginalFilename().replaceAll("[\\\\/\\r\\n]", "_");
        if (fileName.length() > 255) fileName = fileName.substring(fileName.length() - 255);
        String key;
        try {
            key = storage.store(user.getCompanyId(), file.getBytes(), fileName, contentType, HrmStorageCategoryResolver.WORKFLOW, user.getId());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.s3.upload_failed");
        }
        WorkflowFile f = files.save(WorkflowFile.builder().companyId(user.getCompanyId()).uploadedBy(user.getId())
            .fileKey(key).fileName(fileName).contentType(contentType).fileSize(file.getSize())
            .createdAt(LocalDateTime.now()).build());
        return fileView(f);
    }

    /** Link ký tạm: người tải lên, người gửi / người được duyệt của đơn, hoặc WORKFLOW_MANAGE. */
    @Transactional
    public StorageLinkDTO fileLink(User user, Long fileId) {
        WorkflowFile f = files.findByIdAndCompanyId(fileId, user.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.workflow.file_not_found"));
        boolean ok = f.getUploadedBy().equals(user.getId());
        if (!ok && f.getRequestId() != null) {
            WorkflowRequest r = requests.findById(f.getRequestId()).orElse(null);
            ok = r != null && canSee(user, r);
        }
        if (!ok) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        audit.log("WORKFLOW_FILE_VIEW").entity("WORKFLOW_REQUEST", f.getRequestId()).summary(f.getFileName()).save();
        return storage.link(f.getFileKey(), f.getFileName(), f.getContentType());
    }

    // ── Nội bộ ──────────────────────────────────────────────────────────────

    private WorkflowRequest getOrThrow(Long id, Long companyId) {
        return requests.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.workflow.request_not_found"));
    }

    private WorkflowRequest getForUpdate(Long id, Long companyId) {
        return requests.findByIdAndCompanyIdForUpdate(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.workflow.request_not_found"));
    }

    private void requireRequester(User user, WorkflowRequest r) {
        if (!r.getRequesterUserId().equals(user.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    /** WORKFLOW_VIEW (xem mọi đơn) bị giới hạn theo phạm vi phòng ban của quyền (phòng ban của người gửi đơn); rỗng = toàn công ty. */
    private boolean inViewScope(User user, WorkflowRequest r) {
        if (!user.hasPermission("WORKFLOW_VIEW")) return false;
        if (templateService.hiddenTemplateIds(user).contains(r.getTemplateId())) return false;
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "WORKFLOW_VIEW");
        if (scope.isEmpty()) return true;
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY) && r.getRequesterUserId().equals(user.getId())) return true;
        Long deptId = r.getRequesterEmployeeId() == null ? null : employeeRepository.findById(r.getRequesterEmployeeId())
            .map(e -> e.getDepartment() == null ? null : e.getDepartment().getId()).orElse(null);
        return deptId != null && scope.contains(deptId);
    }

    private boolean canSee(User user, WorkflowRequest r) {
        return r.getRequesterUserId().equals(user.getId()) || inViewScope(user, r)
            || approvers.findByRequestId(r.getId()).stream().anyMatch(a -> a.getUserId().equals(user.getId()));
    }

    private void requireVisible(User user, WorkflowRequest r) {
        if (!canSee(user, r)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    /** Đơn đang chờ đúng người này duyệt ở bước hiện tại; người gửi không tự duyệt. */
    private WorkflowRequest pendingFor(User user, Long id) {
        WorkflowRequest r = getForUpdate(id, user.getCompanyId());
        if (r.getRequesterUserId().equals(user.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.workflow.cannot_process_own");
        if (r.getStatus() != WorkflowRequest.Status.PENDING) throw conflict("error.workflow.not_pending");
        if (!approvers.existsByRequestIdAndStepIndexAndUserId(r.getId(), r.getCurrentStep(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.workflow.not_approver");
        }
        return r;
    }

    private static boolean changedActionInputs(Map<String, Object> before, Map<String, Object> after, List<WorkflowDTO.StepDef> steps) {
        for (WorkflowDTO.StepDef s : steps) {
            if (!isAction(s) || s.getParams() == null) continue;
            for (String key : s.getParams().values()) {
                if (!String.valueOf(before.get(key)).equals(String.valueOf(after.get(key)))) return true;
            }
        }
        return false;
    }

    private static boolean isAction(WorkflowDTO.StepDef s) {
        return "ACTION".equals(s.getType());
    }

    /**
     * Sang bước {@code from}: chạy lần lượt các bước hành động liền nhau (dừng ở ACTION_FAILED nếu lỗi), rồi mở bước duyệt kế tiếp
     * hoặc hoàn tất đơn.
     */
    private void advance(WorkflowRequest r, User actor, List<WorkflowDTO.StepDef> steps, int from) {
        // Kiểm người duyệt của bước duyệt kế tiếp TRƯỚC khi chạy hành động: hành động ghi ở giao dịch riêng,
        // nếu để lỗi no_approver ném sau đó thì giao dịch duyệt rollback còn hành động đã áp (duyệt lại sẽ chạy lần hai).
        int next = from;
        while (next < steps.size() && isAction(steps.get(next))) next++;
        if (next < steps.size() && next > from
            && resolve(steps.get(next), r.getCompanyId(), r.getRequesterEmployeeId(), r.getRequesterUserId()).isEmpty()) {
            throw conflict("error.workflow.no_approver|" + steps.get(next).getName());
        }
        int n = from;
        while (n < steps.size() && isAction(steps.get(n))) {
            r.setCurrentStep(n);
            String error = runAction(r, steps.get(n), actor);
            if (error != null) {
                r.setStatus(WorkflowRequest.Status.ACTION_FAILED);
                requests.save(r);
                record(r, n, actor, WorkflowAction.Type.ACTION_FAILED, cut(error));
                audit.log("WORKFLOW_ACTION_FAILED").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName())
                    .detail(AuditService.map("step", steps.get(n).getName(), "error", error)).save();
                notifyManagers(r);
                return;
            }
            record(r, n, actor, WorkflowAction.Type.ACTION_DONE, null);
            audit.log("WORKFLOW_ACTION_DONE").entity("WORKFLOW_REQUEST", r.getId()).summary(r.getTemplateName())
                .detail(AuditService.map("step", steps.get(n).getName(), "action", steps.get(n).getAction())).save();
            n++;
        }
        if (n < steps.size()) {
            r.setCurrentStep(n);
            requests.save(r);
            openStep(r, n, steps);
        } else {
            r.setCurrentStep(Math.max(steps.size() - 1, 0));
            r.setStatus(WorkflowRequest.Status.APPROVED);
            r.setFinishedAt(LocalDateTime.now());
            requests.save(r);
            notifyRequester(r, "workflowApproved", null);
        }
    }

    /** Chạy một bước hành động; trả mã lỗi (null = xong). Ghi mốc công tác ở giao dịch riêng nên lỗi không làm hỏng việc duyệt. */
    private String runAction(WorkflowRequest r, WorkflowDTO.StepDef s, User actor) {
        try {
            Map<String, Object> values = readValues(r.getValuesJson());
            Map<String, String> p = s.getParams() == null ? Map.of() : s.getParams();
            Object emp = values.get(p.get("employee"));
            Object val = values.get(p.get("value"));
            Object date = values.get(p.get("date"));
            if (!(emp instanceof Number) || !(val instanceof Number) || date == null) return "error.workflow.value_invalid|" + s.getName();
            LocalDate from = LocalDate.parse(String.valueOf(date));
            String note = r.getTemplateName() + " #" + r.getId();
            Long e = ((Number) emp).longValue();
            Long v = ((Number) val).longValue();
            switch (s.getAction()) {
                case "SET_SALARY_GRADE" -> jobHistoryService.applyFromWorkflow(r.getCompanyId(), actor.getId(), e,
                    EmployeeJobHistory.ChangeType.SALARY_CHANGE, null, null, v, from, note);
                case "SET_POSITION" -> jobHistoryService.applyFromWorkflow(r.getCompanyId(), actor.getId(), e,
                    EmployeeJobHistory.ChangeType.PROMOTION, null, v, null, from, note);
                case "TRANSFER_DEPARTMENT" -> jobHistoryService.applyFromWorkflow(r.getCompanyId(), actor.getId(), e,
                    EmployeeJobHistory.ChangeType.TRANSFER, v, null, null, from, note);
                default -> { return "error.workflow.action_invalid|" + s.getName(); }
            }
            return null;
        } catch (ResponseStatusException ex) {
            return ex.getReason() != null ? ex.getReason() : "error.internal";
        } catch (RuntimeException ex) {
            log.warn("Hành động của đơn quy trình {} lỗi: {}", r.getId(), ex.getMessage());
            return "error.internal";
        }
    }

    private void notifyManagers(WorkflowRequest r) {
        try {
            for (User u : userRepository.findByCompanyId(r.getCompanyId())) {
                if (!u.isEnabled() || !u.hasPermission("WORKFLOW_MANAGE") || !inViewScope(u, r)) continue;
                var loc = AppText.localeOf(u.getLanguage());
                pushService.notifyUser(u, "WORKFLOW", AppText.msgIn(loc, "push.workflowActionFailed.title"),
                    AppText.msgIn(loc, "push.workflowActionFailed.body", r.getTemplateName(), r.getRequesterName()),
                    com.bosskin.hrm.NotificationRoutes.withRoute("WORKFLOW", Map.of("kind", "WORKFLOW", "requestId", String.valueOf(r.getId()))));
            }
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo lỗi hành động đơn quy trình {}: {}", r.getId(), ex.getMessage());
        }
    }

    private static String cut(String s) {
        return s.length() > 1000 ? s.substring(0, 1000) : s;
    }

    private void record(WorkflowRequest r, int step, User actor, WorkflowAction.Type type, String note) {
        actions.save(WorkflowAction.builder().requestId(r.getId()).stepIndex(step).actorUserId(actor.getId())
            .actorName(nameOf(actor)).action(type).note(note).createdAt(LocalDateTime.now()).build());
    }

    /** Chọn người duyệt của bước (thay dòng cũ nếu có) rồi báo họ. */
    private void openStep(WorkflowRequest r, int step, List<WorkflowDTO.StepDef> steps) {
        List<User> list = resolve(steps.get(step), r.getCompanyId(), r.getRequesterEmployeeId(), r.getRequesterUserId());
        if (list.isEmpty()) throw conflict("error.workflow.no_approver|" + steps.get(step).getName());
        approvers.deleteByRequestIdAndStepIndex(r.getId(), step);
        approvers.flush();
        for (User u : list) approvers.save(WorkflowApprover.builder().requestId(r.getId()).stepIndex(step).userId(u.getId()).build());
        for (User u : list) {
            try {
                var loc = AppText.localeOf(u.getLanguage());
                pushService.notifyUser(u, "WORKFLOW", AppText.msgIn(loc, "push.workflowPending.title"),
                    AppText.msgIn(loc, "push.workflowPending.body", r.getTemplateName(), r.getRequesterName()),
                    com.bosskin.hrm.NotificationRoutes.withRoute("WORKFLOW", Map.of("kind", "WORKFLOW", "requestId", String.valueOf(r.getId()))));
            } catch (RuntimeException ex) {
                log.warn("Không gửi được thông báo đơn quy trình cho {}: {}", u.getId(), ex.getMessage());
            }
        }
    }

    private void notifyRequester(WorkflowRequest r, String key, String note) {
        try {
            userRepository.findById(r.getRequesterUserId()).filter(User::isEnabled).ifPresent(u -> {
                var loc = AppText.localeOf(u.getLanguage());
                pushService.notifyUser(u, "WORKFLOW", AppText.msgIn(loc, "push." + key + ".title"),
                    AppText.msgIn(loc, "push." + key + ".body", r.getTemplateName(), note == null ? "" : note),
                    com.bosskin.hrm.NotificationRoutes.withRoute("WORKFLOW", Map.of("kind", "WORKFLOW", "requestId", String.valueOf(r.getId()))));
            });
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo kết quả đơn quy trình {}: {}", r.getId(), ex.getMessage());
        }
    }

    private void requireApprovers(WorkflowDTO.StepDef s, Long companyId, Long employeeId, Long requesterUserId) {
        if (resolve(s, companyId, employeeId, requesterUserId).isEmpty()) {
            throw conflict("error.workflow.no_approver|" + s.getName());
        }
    }

    /** Người duyệt của một bước (đang hoạt động, không gồm người gửi). */
    private List<User> resolve(WorkflowDTO.StepDef s, Long companyId, Long requesterEmployeeId, Long requesterUserId) {
        List<User> out = new ArrayList<>();
        switch (s.getKind()) {
            case "DIRECT_MANAGER", "MANAGER_LEVEL" -> {
                int level = "DIRECT_MANAGER".equals(s.getKind()) ? 1 : (s.getLevel() == null ? 1 : s.getLevel());
                Employee e = requesterEmployeeId == null ? null : employeeRepository.findById(requesterEmployeeId).orElse(null);
                Set<Long> seen = new HashSet<>();
                for (int i = 0; i < level && e != null; i++) {
                    if (!seen.add(e.getId())) { e = null; break; }
                    e = e.getManager();
                }
                if (e != null) userRepository.findByEmployeeId(e.getId()).ifPresent(out::add);
            }
            case "ROLE" -> userRepository.findByCompanyId(companyId).stream()
                .filter(u -> u.getRoles().stream().anyMatch(role -> role.getId().equals(s.getRoleId()))).forEach(out::add);
            default -> userRepository.findById(s.getUserId() == null ? -1L : s.getUserId())
                .filter(u -> companyId.equals(u.getCompanyId())).ifPresent(out::add);
        }
        // người duyệt phải có WORKFLOW_SUBMIT (không thì không mở được màn Quy trình để duyệt)
        return out.stream().filter(User::isEnabled).filter(u -> u.hasPermission("WORKFLOW_SUBMIT"))
            .filter(u -> !u.getId().equals(requesterUserId)).distinct().toList();
    }

    // ── Kiểm tra và chuẩn hoá giá trị ───────────────────────────────────────

    private Map<String, Object> cleanValues(List<WorkflowDTO.FieldDef> fields, Map<String, Object> in, User user, Long requestId, Long companyId) {
        Map<String, Object> raw = in == null ? Map.of() : in;
        Map<String, Object> out = new LinkedHashMap<>();
        for (WorkflowDTO.FieldDef f : fields) {
            Object v = raw.get(f.getKey());
            Object clean = switch (f.getType()) {
                case "TEXT" -> text(v, 255, f);
                case "TEXTAREA" -> text(v, 4000, f);
                case "NUMBER", "MONEY" -> number(v, f);
                case "DATE" -> date(v, f);
                case "SELECT" -> select(v, f, companyId);
                case "BOOL" -> v == null ? Boolean.FALSE : Boolean.valueOf(String.valueOf(v));
                case "EMPLOYEE" -> employee(v, f, user);
                default -> fileList(v, f, user, requestId, companyId);
            };
            boolean empty = clean == null || (clean instanceof List<?> l && l.isEmpty());
            if (empty && f.isRequired()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.field_required|" + f.getLabel());
            if (!empty) out.put(f.getKey(), clean);
        }
        return out;
    }

    private static String text(Object v, int max, WorkflowDTO.FieldDef f) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        if (s.length() > max) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        return s;
    }

    private static BigDecimal number(Object v, WorkflowDTO.FieldDef f) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try {
            BigDecimal n = new BigDecimal(String.valueOf(v).trim());
            if (n.abs().compareTo(new BigDecimal("1000000000000")) > 0 || ("MONEY".equals(f.getType()) && n.signum() < 0)) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
    }

    private static String date(Object v, WorkflowDTO.FieldDef f) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try {
            return LocalDate.parse(String.valueOf(v).trim()).toString();
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
    }

    /** Tự nhập → chuỗi nằm trong danh sách; lấy từ danh sách có sẵn của công ty → id (phải còn tồn tại). */
    private Object select(Object v, WorkflowDTO.FieldDef f, Long companyId) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        String s = String.valueOf(v).trim();
        String src = f.getSource();
        if (src != null && !WorkflowSourceService.CUSTOM.equals(src)) {
            try {
                Long id = Long.valueOf(s);
                if (sources.load(companyId, src).containsKey(id)) return id;
            } catch (NumberFormatException ignored) {
                // rơi xuống báo lỗi bên dưới
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
        if (f.getOptions() == null || !f.getOptions().contains(s)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
        return s;
    }

    private Long employee(Object v, WorkflowDTO.FieldDef f, User user) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try {
            Long id = Long.valueOf(String.valueOf(v).trim());
            if (!sources.employees(user).containsKey(id)) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
    }

    private List<Long> fileList(Object v, WorkflowDTO.FieldDef f, User user, Long requestId, Long companyId) {
        if (v == null) return List.of();
        if (!(v instanceof Collection<?> c)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        List<Long> ids = new ArrayList<>();
        try {
            for (Object o : c) ids.add(Long.valueOf(String.valueOf(o)));
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
        ids = ids.stream().distinct().toList();
        if (ids.size() > MAX_FILES_PER_FIELD) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.too_many_files|" + f.getLabel());
        List<WorkflowFile> found = files.findByIdInAndCompanyId(ids, companyId);
        for (WorkflowFile x : found) {
            boolean mine = x.getRequestId() == null ? x.getUploadedBy().equals(user.getId()) : x.getRequestId().equals(requestId);
            if (!mine) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        }
        if (found.size() != ids.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.value_invalid|" + f.getLabel());
        return ids;
    }

    @SuppressWarnings("unchecked")
    private static Set<Long> fileIds(List<WorkflowDTO.FieldDef> fields, Map<String, Object> values) {
        Set<Long> ids = new HashSet<>();
        for (WorkflowDTO.FieldDef f : fields) {
            if ("FILE".equals(f.getType()) && values.get(f.getKey()) instanceof List<?> l) l.forEach(o -> ids.add(((Number) o).longValue()));
        }
        return ids;
    }

    /** Gắn các tệp đã tải lên vào đơn (ô nào, đơn nào). */
    private void attachFiles(WorkflowRequest r, List<WorkflowDTO.FieldDef> fields, Map<String, Object> values, User user) {
        for (WorkflowDTO.FieldDef f : fields) {
            if (!"FILE".equals(f.getType()) || !(values.get(f.getKey()) instanceof List<?> l) || l.isEmpty()) continue;
            List<Long> ids = l.stream().map(o -> ((Number) o).longValue()).toList();
            for (WorkflowFile x : files.findByIdInAndCompanyId(ids, r.getCompanyId())) {
                x.setRequestId(r.getId());
                x.setFieldKey(f.getKey());
                files.save(x);
            }
        }
    }

    // ── Dựng phản hồi ───────────────────────────────────────────────────────

    private WorkflowDTO.Summary summary(WorkflowRequest r) {
        List<WorkflowDTO.StepDef> steps = templateService.steps(r.getStepsJson());
        String cur = r.getCurrentStep() < steps.size() ? steps.get(r.getCurrentStep()).getName() : null;
        return WorkflowDTO.Summary.builder().id(r.getId()).templateName(r.getTemplateName()).status(r.getStatus().name())
            .requesterUserId(r.getRequesterUserId()).requesterName(r.getRequesterName()).currentStep(r.getCurrentStep())
            .stepCount(steps.size()).currentStepName(cur).createdAt(r.getCreatedAt()).finishedAt(r.getFinishedAt()).build();
    }

    private WorkflowDTO.Detail detail(User user, WorkflowRequest r) {
        List<WorkflowDTO.FieldDef> fields = templateService.fields(r.getFieldsJson());
        List<WorkflowDTO.StepDef> steps = templateService.steps(r.getStepsJson());
        Map<String, Object> values = readValues(r.getValuesJson());
        List<WorkflowApprover> aps = approvers.findByRequestId(r.getId());
        List<WorkflowDTO.StepView> stepViews = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            final int idx = i;
            String state;
            if (r.getStatus() == WorkflowRequest.Status.APPROVED || i < r.getCurrentStep()) state = "DONE";
            else if (i > r.getCurrentStep()) state = "WAITING";
            else state = switch (r.getStatus()) {
                case REJECTED -> "REJECTED";
                case CANCELLED -> "CANCELLED";
                case ACTION_FAILED -> "FAILED";
                default -> "CURRENT";
            };
            List<String> names = aps.stream().filter(a -> a.getStepIndex() == idx)
                .map(a -> userRepository.findById(a.getUserId()).map(WorkflowTemplateService::displayName).orElse("?")).toList();
            stepViews.add(WorkflowDTO.StepView.builder().name(steps.get(i).getName()).kind(steps.get(i).getKind())
                .type(isAction(steps.get(i)) ? "ACTION" : "APPROVE").action(steps.get(i).getAction())
                .state(state).approvers(isAction(steps.get(i)) ? List.of() : names).build());
        }
        Map<String, String> labels = new LinkedHashMap<>();
        for (WorkflowDTO.FieldDef f : fields) {
            if ("SELECT".equals(f.getType()) && f.getSource() != null && !WorkflowSourceService.CUSTOM.equals(f.getSource())
                && values.get(f.getKey()) instanceof Number n) {
                String name = sources.load(r.getCompanyId(), f.getSource()).get(n.longValue());
                if (name != null) labels.put(f.getKey(), name);
            }
            if ("EMPLOYEE".equals(f.getType()) && values.get(f.getKey()) instanceof Number n) {
                employeeRepository.findByIdAndCompanyId(n.longValue(), r.getCompanyId())
                    .ifPresent(e -> labels.put(f.getKey(), e.getFullName()));
            }
        }
        boolean mine = r.getRequesterUserId().equals(user.getId());
        boolean canAct = !mine && r.getStatus() == WorkflowRequest.Status.PENDING
            && approvers.existsByRequestIdAndStepIndexAndUserId(r.getId(), r.getCurrentStep(), user.getId());
        return WorkflowDTO.Detail.builder().id(r.getId()).templateId(r.getTemplateId()).templateName(r.getTemplateName())
            .status(r.getStatus().name()).currentStep(r.getCurrentStep()).requesterUserId(r.getRequesterUserId())
            .requesterName(r.getRequesterName()).createdAt(r.getCreatedAt()).finishedAt(r.getFinishedAt())
            .fields(fields).values(values).valueLabels(labels).steps(stepViews)
            .actions(actions.findByRequestIdOrderByIdAsc(r.getId()).stream().map(a -> WorkflowDTO.ActionView.builder()
                .step(a.getStepIndex()).action(a.getAction().name()).actorName(a.getActorName()).note(a.getNote()).at(a.getCreatedAt()).build()).toList())
            .files(files.findByRequestId(r.getId()).stream().map(this::fileView).toList())
            .canAct(canAct).canResubmit(mine && r.getStatus() == WorkflowRequest.Status.NEEDS_INFO)
            .canCancel(mine && (r.getStatus() == WorkflowRequest.Status.PENDING || r.getStatus() == WorkflowRequest.Status.NEEDS_INFO))
            .canRetry(r.getStatus() == WorkflowRequest.Status.ACTION_FAILED && user.hasPermission("WORKFLOW_MANAGE") && inViewScope(user, r)).build();
    }

    private WorkflowDTO.FileView fileView(WorkflowFile f) {
        return WorkflowDTO.FileView.builder().id(f.getId()).fieldKey(f.getFieldKey()).fileName(f.getFileName())
            .contentType(f.getContentType()).size(f.getFileSize()).build();
    }

    private Map<String, Object> readValues(String j) {
        try { return mapper.readValue(j, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (JacksonException e) { throw new IllegalStateException(e); }
    }

    private String nameOf(User u) {
        return employeeRepository.findByUserIdFetch(u.getId()).map(Employee::getFullName).orElse(u.getEmail());
    }

    private static WorkflowRequest.Status parseStatus(String s) {
        try { return WorkflowRequest.Status.valueOf(s); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.workflow.status_invalid"); }
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ResponseStatusException conflict(String key) {
        return new ResponseStatusException(HttpStatus.CONFLICT, key);
    }
}
