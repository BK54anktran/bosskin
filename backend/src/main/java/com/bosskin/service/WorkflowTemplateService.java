package com.bosskin.service;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.WorkflowDTO;
import com.bosskin.entity.User;
import com.bosskin.entity.WorkflowTemplate;
import com.bosskin.repository.RoleRepository;
import com.bosskin.repository.UserRepository;
import com.bosskin.repository.WorkflowTemplateRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Mẫu đơn của quy trình tự tạo (V52). Xem: WORKFLOW_SUBMIT (chỉ mẫu đang dùng) hoặc WORKFLOW_MANAGE (mọi mẫu);
 * tạo / sửa / xoá: WORKFLOW_MANAGE. Công ty chỉ ghép từ ô và bước có sẵn — không có mã hay công thức tuỳ ý.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkflowTemplateService {

    private static final Pattern KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,39}");

    private final WorkflowTemplateRepository repository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final ObjectMapper mapper;
    private final AuditService audit;

    public List<WorkflowDTO.TemplateResponse> list(User user, boolean forSubmit) {
        Long companyId = user.getCompanyId();
        boolean all = !forSubmit && user.hasPermission("WORKFLOW_MANAGE");
        return (all ? repository.findByCompanyIdOrderByNameAsc(companyId)
            : repository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId))
            .stream().filter(t -> !forSubmit || canSubmit(user, t))
            .map(t -> toResponse(t, companyId)).toList();
    }

    /** Id vai trò lưu ở mẫu (JSON); rỗng = không giới hạn. */
    List<Long> roleIds(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    /** Id vai trò của mẫu còn tồn tại trong công ty (vai trò đã xoá bị bỏ để màn sửa mẫu không gửi lại id không hợp lệ). */
    private List<Long> liveRoles(String json, Long companyId) {
        List<Long> ids = roleIds(json);
        if (ids.isEmpty()) return ids;
        Set<Long> live = new HashSet<>();
        roleRepository.findByCompanyId(companyId).forEach(r -> live.add(r.getId()));
        return ids.stream().filter(live::contains).toList();
    }

    static boolean holdsAny(User user, Collection<Long> roleIds) {
        return user.getRoles().stream().anyMatch(r -> roleIds.contains(r.getId()));
    }

    /** Gửi được mẫu: đã có WORKFLOW_SUBMIT, và nếu mẫu giới hạn vai trò thì giữ ít nhất một vai trò đó. */
    public boolean canSubmit(User user, WorkflowTemplate t) {
        List<Long> ids = roleIds(t.getSubmitRoleIds());
        return ids.isEmpty() || holdsAny(user, ids);
    }

    /** Id các mẫu mà người này bị giới hạn không được xem đơn (mẫu giới hạn vai trò xem, người này không giữ vai trò nào, không có WORKFLOW_MANAGE). */
    public Set<Long> hiddenTemplateIds(User user) {
        if (user.hasPermission("WORKFLOW_MANAGE")) return Set.of();
        Set<Long> hidden = new HashSet<>();
        for (Object[] row : repository.findViewRestrictions(user.getCompanyId())) {
            List<Long> ids = roleIds((String) row[1]);
            if (!ids.isEmpty() && !holdsAny(user, ids)) hidden.add(((Number) row[0]).longValue());
        }
        return hidden;
    }

    /** Vai trò + người dùng đang hoạt động của công ty, để chọn người duyệt (không cần quyền xem vai trò / người dùng). */
    public WorkflowDTO.ApproverOptions approverOptions(User user) {
        Long companyId = user.getCompanyId();
        List<Map<String, Object>> roles = roleRepository.findByCompanyId(companyId).stream()
            .filter(r -> r.getPermissionCodes().contains("WORKFLOW_SUBMIT"))   // người duyệt phải vào được màn Quy trình
            .sorted(Comparator.comparing(com.bosskin.entity.Role::getName))
            .map(r -> Map.<String, Object>of("id", r.getId(), "name", r.getName(), "description", r.getDescription() == null ? "" : r.getDescription())).toList();
        List<Map<String, Object>> users = userRepository.findByCompanyId(companyId).stream().filter(User::isEnabled)
            .filter(u -> u.hasPermission("WORKFLOW_SUBMIT"))
            .map(u -> Map.<String, Object>of("id", u.getId(), "name", pickerLabel(u)))
            .sorted(Comparator.comparing(m -> String.valueOf(m.get("name")))).toList();
        return WorkflowDTO.ApproverOptions.builder().roles(roles).users(users).build();
    }

    public WorkflowDTO.TemplateResponse get(User user, Long id) {
        WorkflowTemplate t = getOrThrow(id, user.getCompanyId());
        if (!t.isActive() && !user.hasPermission("WORKFLOW_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.workflow.template_not_found");
        }
        return toResponse(t, user.getCompanyId());
    }

    @Transactional
    public WorkflowDTO.TemplateResponse create(User user, WorkflowDTO.TemplateUpsert req) {
        validate(user, req);
        WorkflowTemplate t = WorkflowTemplate.builder().companyId(user.getCompanyId()).createdBy(user.getId()).build();
        apply(t, req);
        t = repository.save(t);
        audit.log("WORKFLOW_TEMPLATE_CREATE").entity("WORKFLOW_TEMPLATE", t.getId()).summary(t.getName()).save();
        return toResponse(t, user.getCompanyId());
    }

    @Transactional
    public WorkflowDTO.TemplateResponse update(User user, Long id, WorkflowDTO.TemplateUpsert req) {
        WorkflowTemplate t = getOrThrow(id, user.getCompanyId());
        validate(user, req);
        apply(t, req);
        t.setVersion(t.getVersion() + 1);
        t = repository.save(t);
        audit.log("WORKFLOW_TEMPLATE_UPDATE").entity("WORKFLOW_TEMPLATE", t.getId()).summary(t.getName())
            .detail(AuditService.map("version", t.getVersion())).save();
        return toResponse(t, user.getCompanyId());
    }

    /** Xoá mềm: đơn đã gửi giữ bản chụp mẫu nên vẫn xem được. */
    @Transactional
    public void delete(User user, Long id) {
        WorkflowTemplate t = getOrThrow(id, user.getCompanyId());
        repository.delete(t);
        audit.log("WORKFLOW_TEMPLATE_DELETE").entity("WORKFLOW_TEMPLATE", t.getId()).summary(t.getName()).save();
    }

    private WorkflowTemplate getOrThrow(Long id, Long companyId) {
        return repository.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.workflow.template_not_found"));
    }

    private String roleIdsJson(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return json(ids.stream().distinct().toList());
    }

    private void apply(WorkflowTemplate t, WorkflowDTO.TemplateUpsert req) {
        t.setName(req.getName().trim());
        t.setDescription(req.getDescription() == null || req.getDescription().isBlank() ? null : req.getDescription().trim());
        t.setActive(req.isActive());
        t.setSubmitRoleIds(roleIdsJson(req.getSubmitRoleIds()));
        t.setViewRoleIds(roleIdsJson(req.getViewRoleIds()));
        t.setFieldsJson(json(req.getFields()));
        t.setStepsJson(json(req.getSteps().stream().peek(s -> s.setTargetName(null)).toList()));
    }

    private void validate(User user, WorkflowDTO.TemplateUpsert req) {
        Long companyId = user.getCompanyId();
        Set<Long> companyRoles = new HashSet<>();
        roleRepository.findByCompanyId(companyId).forEach(r -> companyRoles.add(r.getId()));
        for (List<Long> ids : java.util.Arrays.asList(req.getSubmitRoleIds(), req.getViewRoleIds())) {
            if (ids != null && !companyRoles.containsAll(ids)) throw bad("error.workflow.role_invalid");
        }
        Set<String> keys = new HashSet<>();
        for (WorkflowDTO.FieldDef f : req.getFields()) {
            String label = f.getLabel() == null ? "" : f.getLabel().trim();
            if (label.isEmpty() || label.length() > 100 || f.getType() == null || !WorkflowDTO.FIELD_TYPES.contains(f.getType())
                || f.getKey() == null || !KEY.matcher(f.getKey()).matches()) {
                throw bad("error.workflow.field_invalid|" + (label.isEmpty() ? "?" : label));
            }
            if (!keys.add(f.getKey())) throw bad("error.workflow.field_duplicate|" + label);
            f.setLabel(label);
            if ("SELECT".equals(f.getType())) {
                String src = f.getSource() == null || f.getSource().isBlank() ? WorkflowSourceService.CUSTOM : f.getSource();
                if (!WorkflowSourceService.CUSTOM.equals(src) && !WorkflowSourceService.SOURCES.contains(src)) {
                    throw bad("error.workflow.field_invalid|" + label);
                }
                f.setSource(src);
                if (!WorkflowSourceService.CUSTOM.equals(src)) {
                    f.setOptions(null);
                    continue;
                }
                List<String> opts = f.getOptions() == null ? List.of()
                    : f.getOptions().stream().filter(Objects::nonNull).map(String::trim).filter(o -> !o.isEmpty()).distinct().toList();
                if (opts.isEmpty() || opts.size() > 30 || opts.stream().anyMatch(o -> o.length() > 100)) {
                    throw bad("error.workflow.field_invalid|" + label);
                }
                f.setOptions(opts);
            } else {
                f.setOptions(null);
                f.setSource(null);
            }
        }
        int n = 0;
        boolean seenApprove = false;
        boolean hasAction = false;
        Map<String, WorkflowDTO.FieldDef> byKey = new HashMap<>();
        req.getFields().forEach(f -> byKey.put(f.getKey(), f));
        for (WorkflowDTO.StepDef s : req.getSteps()) {
            n++;
            String name = s.getName() == null ? "" : s.getName().trim();
            if (name.isEmpty() || name.length() > 100) throw bad("error.workflow.step_invalid|" + n);
            s.setName(name);
            if ("ACTION".equals(s.getType())) {
                // Hành động chỉ đứng sau ít nhất một bước duyệt; mọi ô tham chiếu phải có thật, đúng loại và bắt buộc (luôn có giá trị)
                String source = seenApprove ? WorkflowDTO.ACTIONS.get(s.getAction()) : null;
                Map<String, String> p = s.getParams() == null ? Map.of() : s.getParams();
                WorkflowDTO.FieldDef emp = byKey.get(p.get("employee"));
                WorkflowDTO.FieldDef val = byKey.get(p.get("value"));
                WorkflowDTO.FieldDef date = byKey.get(p.get("date"));
                if (source == null || emp == null || val == null || date == null
                    || !"EMPLOYEE".equals(emp.getType()) || !emp.isRequired()
                    || !"SELECT".equals(val.getType()) || !source.equals(val.getSource()) || !val.isRequired()
                    || !"DATE".equals(date.getType()) || !date.isRequired()) {
                    throw bad("error.workflow.action_invalid|" + n);
                }
                s.setParams(Map.of("employee", emp.getKey(), "value", val.getKey(), "date", date.getKey()));
                s.setKind(null); s.setLevel(null); s.setRoleId(null); s.setUserId(null);
                hasAction = true;
                continue;
            }
            s.setType("APPROVE"); s.setAction(null); s.setParams(null);
            seenApprove = true;
            if (s.getKind() == null || !WorkflowDTO.STEP_KINDS.contains(s.getKind())) {
                throw bad("error.workflow.step_invalid|" + n);
            }
            switch (s.getKind()) {
                case "DIRECT_MANAGER" -> { s.setLevel(null); s.setRoleId(null); s.setUserId(null); }
                case "MANAGER_LEVEL" -> {
                    if (s.getLevel() == null || s.getLevel() < 2 || s.getLevel() > 5) throw bad("error.workflow.step_invalid|" + n);
                    s.setRoleId(null); s.setUserId(null);
                }
                case "ROLE" -> {
                    if (s.getRoleId() == null || roleRepository.findByCompanyId(companyId).stream()
                        .noneMatch(r -> r.getId().equals(s.getRoleId()) && r.getPermissionCodes().contains("WORKFLOW_SUBMIT"))) {
                        throw bad("error.workflow.step_invalid|" + n);
                    }
                    s.setLevel(null); s.setUserId(null);
                }
                default -> {
                    if (s.getUserId() == null || userRepository.findById(s.getUserId())
                        .filter(u -> companyId.equals(u.getCompanyId()) && u.isEnabled() && u.hasPermission("WORKFLOW_SUBMIT")).isEmpty()) {
                        throw bad("error.workflow.step_invalid|" + n);
                    }
                    s.setLevel(null); s.setRoleId(null);
                }
            }
        }
        if (!seenApprove) throw bad("error.workflow.step_invalid|1");
        // Hành động đổi dữ liệu nhân sự: người dựng quy trình phải có quyền sửa nhân viên
        if (hasAction && !user.hasPermission("EMPLOYEE_UPDATE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.workflow.action_permission");
        }
    }

    WorkflowDTO.TemplateResponse toResponse(WorkflowTemplate t, Long companyId) {
        return WorkflowDTO.TemplateResponse.builder().id(t.getId()).name(t.getName()).description(t.getDescription())
            .active(t.isActive()).version(t.getVersion()).fields(fields(t.getFieldsJson()))
            .steps(namedSteps(steps(t.getStepsJson()), companyId))
            .submitRoleIds(liveRoles(t.getSubmitRoleIds(), companyId)).viewRoleIds(liveRoles(t.getViewRoleIds(), companyId)).createdAt(t.getCreatedAt()).build();
    }

    /** Điền tên vai trò / người cho các bước chỉ định cụ thể. */
    List<WorkflowDTO.StepDef> namedSteps(List<WorkflowDTO.StepDef> steps, Long companyId) {
        List<com.bosskin.entity.Role> roles = null;
        for (WorkflowDTO.StepDef s : steps) {
            if ("ROLE".equals(s.getKind()) && s.getRoleId() != null) {
                if (roles == null) roles = roleRepository.findByCompanyId(companyId);
                s.setTargetName(roles.stream().filter(r -> r.getId().equals(s.getRoleId())).map(com.bosskin.entity.Role::getName).findFirst().orElse(null));
            } else if ("USER".equals(s.getKind()) && s.getUserId() != null) {
                s.setTargetName(userRepository.findById(s.getUserId()).map(WorkflowTemplateService::pickerLabel).orElse(null));
            }
        }
        return steps;
    }

    /** Nhãn trong hộp chọn người: tên · mã nhân viên · phòng ban (tránh nhầm người trùng tên); tài khoản không gắn nhân viên → email. */
    static String pickerLabel(User u) {
        if (u.getEmployee() == null) return u.getEmail();
        var e = u.getEmployee();
        return e.getFullName() + " · " + e.getEmployeeCode() + (e.getDepartment() != null ? " · " + e.getDepartment().getName() : "");
    }

    static String displayName(User u) {
        return u.getEmployee() != null ? u.getEmployee().getFullName() : u.getEmail();
    }

    List<WorkflowDTO.FieldDef> fields(String j) {
        try { return mapper.readValue(j, new TypeReference<>() {}); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    List<WorkflowDTO.StepDef> steps(String j) {
        try { return mapper.readValue(j, new TypeReference<>() {}); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    String json(Object o) {
        try { return mapper.writeValueAsString(o); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    private static ResponseStatusException bad(String key) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, key);
    }
}
