package com.bosskin.service;

import com.bosskin.dto.ProfileDTO;
import com.bosskin.entity.Employee;
import com.bosskin.entity.ProfileEditRequest;
import com.bosskin.entity.User;
import com.bosskin.repository.EmployeeRepository;
import com.bosskin.repository.ProfileEditRequestRepository;
import com.bosskin.repository.UserRepository;
import com.bosskin.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@lombok.extern.slf4j.Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileService {

    private final EmployeeRepository employeeRepository;
    private final ProfileEditRequestRepository editRequestRepository;
    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final DeptScopeService deptScopeService;
    private final com.bosskin.audit.AuditService audit;
    private final com.bosskin.audit.LoginEventService loginEvents;
    private final FcmService fcmService;
    private final PushService pushService;
    private final EmployeeNotifier employeeNotifier;
    private final com.bosskin.repository.FcmTokenRepository fcmTokenRepository;

    public ProfileDTO.ProfileResponse getMyProfile(User user) {
        if (user == null || user.getId() == null) {
            // tài khoản không gắn bản ghi người dùng (vd. system admin đăng nhập thay): chỉ trả phần tài khoản
            return ProfileDTO.ProfileResponse.builder()
                    .workEmail(user != null ? user.getEmail() : null)
                    .canEdit(false)
                    .build();
        }
        return employeeRepository.findByUserIdFetch(user.getId())
                .map(emp -> toProfileResponse(emp, user.hasPermission("EMPLOYEE_UPDATE")))
                .orElse(ProfileDTO.ProfileResponse.builder()
                        .workEmail(user.getEmail())
                        .canEdit(user.hasPermission("EMPLOYEE_UPDATE"))
                        .build());
    }

    @Transactional
    public ProfileDTO.ProfileResponse adminUpdate(User user, ProfileDTO.AdminUpdateRequest req) {
        requirePermission(user, "EMPLOYEE_UPDATE");
        Employee emp = getEmployeeOrThrow(user);
        if (req.getFullName()     != null) emp.setFullName(req.getFullName());
        if (req.getGender()       != null) emp.setGender(req.getGender());
        if (req.getDateOfBirth()  != null) emp.setDateOfBirth(req.getDateOfBirth());
        if (req.getPhone()        != null) emp.setPhone(req.getPhone());
        if (req.getPersonalEmail()!= null) emp.setPersonalEmail(req.getPersonalEmail());
        if (req.getAvatar()       != null) emp.setAvatar(req.getAvatar());
        return toProfileResponse(employeeRepository.save(emp), true);
    }

    @Transactional
    public ProfileDTO.ProfileResponse updateAvatar(User user, String avatarUrl) {
        Employee emp = getEmployeeOrThrow(user);
        emp.setAvatar(avatarUrl);
        return toProfileResponse(employeeRepository.save(emp),
                user.hasPermission("EMPLOYEE_UPDATE"));
    }

    /** Báo người có quyền sửa nhân viên (trừ người gửi) khi có yêu cầu sửa hồ sơ mới. Lỗi gửi không làm hỏng việc gửi yêu cầu. */
    private void notifyEditRequest(User sender, Employee emp) {
        try {
            for (User u : userRepository.findByCompanyId(sender.getCompanyId())) {
                if (!u.isEnabled() || u.getId().equals(sender.getId()) || !u.hasPermission("EMPLOYEE_UPDATE")) continue;
                var loc = com.bosskin.i18n.AppText.localeOf(u.getLanguage());
                pushService.notifyUser(u, "PROFILE_EDIT", com.bosskin.i18n.AppText.msgIn(loc, "push.profileEdit.title"),
                    com.bosskin.i18n.AppText.msgIn(loc, "push.profileEdit.body", emp.getFullName()), null);
            }
        } catch (RuntimeException ex) {
            log.warn("Không gửi được thông báo yêu cầu sửa hồ sơ: {}", ex.getMessage());
        }
    }

    @Transactional
    public ProfileDTO.EditRequestResponse submitEditRequest(User user, ProfileDTO.EditRequestCreate req) {
        Employee emp = getEmployeeOrThrow(user);

        // Nếu không có trường nào thì báo lỗi
        if (req.getFullName() == null && req.getGender() == null
                && req.getDateOfBirth() == null && req.getPhone() == null
                && req.getPersonalEmail() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.profile.nothing_to_change");
        }

        ProfileEditRequest request = ProfileEditRequest.builder()
                .employee(emp)
                .fullName(req.getFullName())
                .gender(req.getGender())
                .dateOfBirth(req.getDateOfBirth())
                .phone(req.getPhone())
                .personalEmail(req.getPersonalEmail())
                .build();
        var saved = editRequestRepository.save(request);
        notifyEditRequest(user, emp);
        return toEditRequestResponse(saved);
    }

    public List<ProfileDTO.EditRequestResponse> getEditRequests(User user, String statusStr, Long departmentId) {
        requirePermission(user, "EMPLOYEE_UPDATE");
        ProfileEditRequest.Status status = statusStr != null
                ? ProfileEditRequest.Status.valueOf(statusStr.toUpperCase())
                : null;
        Set<Long> selectedDeptScope = null;
        if (departmentId != null) {
            selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
            if (selectedDeptScope.isEmpty()) {
                return List.of();
            }
        }
        Set<Long> finalSelectedDeptScope = selectedDeptScope;
        Set<Long> scope = updateScope(user);
        return editRequestRepository.findByCompanyId(user.getCompany().getId(), status)
                .stream()
                .filter(r -> inScope(user, scope, r.getEmployee()))
                .filter(r -> finalSelectedDeptScope == null
                    || (r.getEmployee() != null
                        && r.getEmployee().getDepartment() != null
                        && finalSelectedDeptScope.contains(r.getEmployee().getDepartment().getId())))
                .map(this::toEditRequestResponse)
                .collect(Collectors.toList());
    }

    public ProfileDTO.PendingCount getPendingCount(User user) {
        requirePermission(user, "EMPLOYEE_UPDATE");
        Set<Long> scope = updateScope(user);
        long count = scope.isEmpty()
            ? editRequestRepository.countByEmployee_Company_IdAndStatus(user.getCompany().getId(), ProfileEditRequest.Status.PENDING)
            : editRequestRepository.findByCompanyId(user.getCompany().getId(), ProfileEditRequest.Status.PENDING).stream()
                .filter(r -> inScope(user, scope, r.getEmployee())).count();
        return ProfileDTO.PendingCount.builder().count(count).build();
    }

    @Transactional
    public void changePassword(User user, ProfileDTO.ChangePasswordRequest req) {
        com.bosskin.core.PasswordPolicy.require(req.getNewPassword());
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.confirm_mismatch");
        }
        User account = userRepository.findById(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.not_found"));
        if (!passwordEncoder.matches(req.getCurrentPassword(), account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.current_wrong");
        }
        if (passwordEncoder.matches(req.getNewPassword(), account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.same_as_current");
        }
        account.setPassword(passwordEncoder.encode(req.getNewPassword()));
        account.setMustChangePassword(false);
        userRepository.save(account);
        userSessionRepository.revokeAllByUserId(account.getId());
        loginEvents.recordInTx(com.bosskin.audit.LoginEventService.PASSWORD_CHANGED, account.getEmail(), "self_change", null, null);
    }

    @Transactional
    public ProfileDTO.EditRequestResponse approveRequest(Long requestId, User admin) {
        requirePermission(admin, "EMPLOYEE_UPDATE");
        ProfileEditRequest req = getRequestOrThrow(requestId, admin.getCompany().getId());
        requirePending(req);
        requireCanProcess(admin, req);

        Employee emp = req.getEmployee();
        // D11: giữ giá trị cũ để xem lại / đối chiếu sau khi duyệt
        req.setOldFullName(emp.getFullName());
        req.setOldGender(emp.getGender());
        req.setOldDateOfBirth(emp.getDateOfBirth());
        req.setOldPhone(emp.getPhone());
        req.setOldPersonalEmail(emp.getPersonalEmail());
        if (req.getFullName()     != null) emp.setFullName(req.getFullName());
        if (req.getGender()       != null) emp.setGender(req.getGender());
        if (req.getDateOfBirth()  != null) emp.setDateOfBirth(req.getDateOfBirth());
        if (req.getPhone()        != null) emp.setPhone(req.getPhone());
        if (req.getPersonalEmail()!= null) emp.setPersonalEmail(req.getPersonalEmail());
        if (req.getAvatarUrl()    != null) emp.setAvatar(req.getAvatarUrl());
        employeeRepository.save(emp);

        req.setStatus(ProfileEditRequest.Status.APPROVED);
        req.setProcessedBy(admin);
        req.setProcessedAt(com.bosskin.core.CompanyZone.now());
        audit.log("PROFILE_EDIT_APPROVE").entity("EMPLOYEE", emp.getId()).summary(emp.getEmployeeCode())
            .detail(com.bosskin.audit.AuditService.map(
                "before", changedFields(req, true), "after", changedFields(req, false))).save();
        employeeNotifier.notify(emp, "REQUEST_RESULT", "profileApproved", java.util.Map.of("kind", "PROFILE"));
        return toEditRequestResponse(editRequestRepository.save(req));
    }

    @Transactional
    public ProfileDTO.EditRequestResponse rejectRequest(Long requestId, User admin,
                                                        ProfileDTO.ProcessRequest body) {
        requirePermission(admin, "EMPLOYEE_UPDATE");
        ProfileEditRequest req = getRequestOrThrow(requestId, admin.getCompany().getId());
        requirePending(req);
        requireCanProcess(admin, req);
        req.setStatus(ProfileEditRequest.Status.REJECTED);
        req.setProcessedBy(admin);
        req.setProcessedAt(com.bosskin.core.CompanyZone.now());
        req.setAdminNote(body.getAdminNote());
        audit.log("PROFILE_EDIT_REJECT").entity("EMPLOYEE", req.getEmployee().getId())
            .summary(req.getEmployee().getEmployeeCode()).save();
        employeeNotifier.notify(req.getEmployee(), "REQUEST_RESULT", "profileRejected", java.util.Map.of("kind", "PROFILE"));
        return toEditRequestResponse(editRequestRepository.save(req));
    }

    @Transactional
    public ProfileDTO.NotificationSettingsResponse updateNotificationSettings(
            User user, ProfileDTO.NotificationSettingsRequest req) {
        User u = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.not_found"));
        if (req.getFcmToken() != null && !req.getFcmToken().isBlank()) {
            pushService.registerToken(u.getId(), req.getFcmToken());
        }
        u.setShiftReminderMinutes(req.getShiftReminderMinutes());
        u.setCheckInOutNotifMinutes(req.getCheckInOutNotifMinutes());
        if (req.getLateAlert() != null) u.setNotifLateAlert(req.getLateAlert());
        if (req.getEarlyLeaveAlert() != null) u.setNotifEarlyLeaveAlert(req.getEarlyLeaveAlert());
        if (req.getAbsentMinutes() != null) {
            if (req.getAbsentMinutes() < User.MIN_ABSENT_MINUTES || req.getAbsentMinutes() > User.MAX_ABSENT_MINUTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.profile.absent_minutes_invalid");
            }
            u.setNotifAbsentMinutes(req.getAbsentMinutes());
        }
        if (req.getAbsentAlert() != null) u.setNotifAbsentAlert(req.getAbsentAlert());
        if (req.getMissedCheckoutMinutes() != null) {
            if (req.getMissedCheckoutMinutes() < User.MIN_ABSENT_MINUTES || req.getMissedCheckoutMinutes() > User.MAX_ABSENT_MINUTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.profile.missed_checkout_minutes_invalid");
            }
            u.setNotifMissedCheckoutMinutes(req.getMissedCheckoutMinutes());
        }
        if (req.getMissedCheckoutAlert() != null) u.setNotifMissedCheckoutAlert(req.getMissedCheckoutAlert());
        if (req.getCategories() != null) req.getCategories().forEach((k, v) -> { if (v != null) u.setNotificationCategory(k, v); });
        userRepository.save(u);
        return toNotificationSettingsResponse(u);
    }

    /**
     * Gửi một thông báo thử tới thiết bị đang nhận thông báo của chính người gọi (token đọc lại từ DB, không nhận token từ client).
     * Chạy ngoài transaction chỉ-đọc của lớp: FCM báo token chết thì {@code FcmService} phải gỡ token (ghi DB),
     * và không giữ kết nối DB trong lúc gọi mạng.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void sendTestNotification(User user, ProfileDTO.NotificationTestRequest req) {
        User u = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.not_found"));
        String title = req != null && req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle().trim() : "BossKin";
        String body  = req != null && req.getBody()  != null && !req.getBody().isBlank()  ? req.getBody().trim()  : "Test";
        java.util.List<String> devices = pushService.tokensOf(u.getId());
        if (devices.isEmpty()) fcmService.sendTest(null, title, body); // báo lỗi "chưa có thiết bị"
        ResponseStatusException last = null;
        int ok = 0;
        for (String token : devices) {
            try { fcmService.sendTest(token, title, body); ok++; }
            catch (ResponseStatusException e) { last = e; }
        }
        if (ok == 0 && last != null) throw last;
        pushService.record(u.getId(), "TEST", title, body, null);
    }

    public ProfileDTO.NotificationSettingsResponse getNotificationSettings(User user) {
        return toNotificationSettingsResponse(user);
    }

    private ProfileDTO.NotificationSettingsResponse toNotificationSettingsResponse(User u) {
        int devices = fcmTokenRepository.findByUserId(u.getId()).size();
        return ProfileDTO.NotificationSettingsResponse.builder()
                .enabled(devices > 0)
                .deviceCount(devices)
                .shiftReminderMinutes(u.getShiftReminderMinutes())
                .checkInOutNotifMinutes(u.getCheckInOutNotifMinutes())
                .lateAlert(u.isNotifLateAlert())
                .earlyLeaveAlert(u.isNotifEarlyLeaveAlert())
                .absentAlert(u.isNotifAbsentAlert())
                .absentMinutes(u.effectiveAbsentMinutes())
                .missedCheckoutAlert(u.isNotifMissedCheckoutAlert())
                .missedCheckoutMinutes(u.effectiveMissedCheckoutMinutes())
                .manager(u.getEmployeeId() != null && employeeRepository.existsByManagerIdAndStatusNot(
                        u.getEmployeeId(), com.bosskin.entity.Employee.Status.INACTIVE))
                .available(availableNotifications(u))
                .categories(User.notifCategories().stream().collect(java.util.stream.Collectors.toMap(
                        c -> c, u::wantsNotification, (a, b) -> a, java.util.LinkedHashMap::new)))
                .build();
    }

    /** Mục thông báo nào hiện ở cài đặt: phải đủ quyền VÀ tính năng / cài đặt công ty đang bật, không hiện thừa. */
    private java.util.Map<String, Boolean> availableNotifications(User detached) {
        User u = detached.getId() == null ? detached // system admin đăng nhập thay: không có bản ghi người dùng
                : userRepository.findById(detached.getId()).orElse(detached); // bản đang quản lý: công ty / quyền là LAZY
        var co = u.getCompany();
        boolean emp = u.getEmployeeId() != null;
        boolean mgr = emp && employeeRepository.existsByManagerIdAndStatusNot(
                u.getEmployeeId(), com.bosskin.entity.Employee.Status.INACTIVE);
        java.util.function.Predicate<String> on = co::hasFeature;
        var m = new java.util.LinkedHashMap<String, Boolean>();
        m.put("SHIFT_REMINDER", emp && on.test(com.bosskin.core.CompanyFeatures.SHIFT_REMINDER));
        m.put("CHECK_IN_OUT", emp && on.test(com.bosskin.core.CompanyFeatures.ATT_SELF));
        m.put("REQUEST_RESULT", emp && (on.test(com.bosskin.core.CompanyFeatures.LEAVE_BASIC)
                || on.test(com.bosskin.core.CompanyFeatures.ATT_REQUEST) || on.test(com.bosskin.core.CompanyFeatures.SHIFT_SWAP)));
        m.put("PAYROLL", emp && on.test(com.bosskin.core.CompanyFeatures.PAY_BASIC));
        m.put("SHIFT_CHANGED", emp && on.test(com.bosskin.core.CompanyFeatures.SHIFT_SWAP));
        m.put("SHIFT_REGISTRATION", emp && co.shiftRegistrationActive() && u.hasPermission("SHIFT_REGISTRATION_SELF"));
        m.put("MANAGER_ATTENDANCE", mgr && on.test(com.bosskin.core.CompanyFeatures.ATT_SELF)
                && on.test(com.bosskin.core.CompanyFeatures.SHIFT_BASIC));
        m.put("TEAM_APPROVAL", mgr && co.effectiveApprovalMode() == com.bosskin.entity.Company.ApprovalMode.MANAGER_THEN_HR);
        m.put("CONTRACT_EXPIRING", u.hasPermission("CONTRACT_VIEW") && on.test(com.bosskin.core.CompanyFeatures.HR_CONTRACT_ALERT));
        m.put("DOCUMENT_EXPIRING", u.hasPermission("EMPLOYEE_DOCUMENT_VIEW") && on.test(com.bosskin.core.CompanyFeatures.HR_DOCUMENT_ALERT));
        m.put("PROFILE_EDIT", u.hasPermission("EMPLOYEE_UPDATE"));
        m.put("WORKFLOW", on.test(com.bosskin.core.CompanyFeatures.WORKFLOW) && co.workflowActive() && (u.hasPermission("WORKFLOW_SUBMIT") || u.hasPermission("WORKFLOW_VIEW") || u.hasPermission("WORKFLOW_MANAGE")));
        m.put("PIECE", co.pieceActive() && u.hasPermission("PIECE_SELF"));
        return m;
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private Employee getEmployeeOrThrow(User user) {
        return employeeRepository.findByUserIdFetch(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "error.user.employee_not_linked"));
    }

    private ProfileEditRequest getRequestOrThrow(Long id, Long companyId) {
        return editRequestRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "error.request.not_found"));
    }

    private Set<Long> updateScope(User user) {
        return deptScopeService.resolvedScopes(user.getId(), "EMPLOYEE_UPDATE");
    }

    /** D11: phạm vi phòng ban của quyền EMPLOYEE_UPDATE (rỗng = toàn công ty). */
    private static boolean inScope(User user, Set<Long> scope, Employee e) {
        if (scope.isEmpty()) return true;
        if (e == null) return false;
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY)
                && user.getEmployee() != null && user.getEmployee().getId().equals(e.getId())) return true;
        return e.getDepartment() != null && scope.contains(e.getDepartment().getId());
    }

    /** D11: chỉ duyệt đơn trong phạm vi, và không tự duyệt đơn sửa hồ sơ của chính mình. */
    private void requireCanProcess(User admin, ProfileEditRequest req) {
        Employee e = req.getEmployee();
        if (admin.getEmployee() != null && e != null && admin.getEmployee().getId().equals(e.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.profile.cannot_process_own");
        if (!inScope(admin, updateScope(admin), e))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
    }

    /** Trường được yêu cầu sửa: giá trị cũ (before) hoặc mới (after) — cho nhật ký thao tác. */
    private static java.util.Map<String, Object> changedFields(ProfileEditRequest r, boolean before) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        if (r.getFullName() != null)      m.put("fullName", before ? r.getOldFullName() : r.getFullName());
        if (r.getGender() != null)        m.put("gender", before ? r.getOldGender() : r.getGender());
        if (r.getDateOfBirth() != null)   m.put("dateOfBirth", String.valueOf(before ? r.getOldDateOfBirth() : r.getDateOfBirth()));
        if (r.getPhone() != null)         m.put("phone", before ? r.getOldPhone() : r.getPhone());
        if (r.getPersonalEmail() != null) m.put("personalEmail", before ? r.getOldPersonalEmail() : r.getPersonalEmail());
        return m;
    }

    private void requirePending(ProfileEditRequest req) {
        if (req.getStatus() != ProfileEditRequest.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "error.request.already_processed");
        }
    }

    private void requirePermission(User user, String perm) {
        if (!user.hasPermission(perm)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }

    private ProfileDTO.ProfileResponse toProfileResponse(Employee e, boolean canEdit) {
        return ProfileDTO.ProfileResponse.builder()
                .id(e.getId())
                .employeeCode(e.getEmployeeCode())
                .fullName(e.getFullName())
                .workEmail(e.getEmail())
                .personalEmail(e.getPersonalEmail())
                .phone(e.getPhone())
                .avatar(e.getAvatar())
                .gender(e.getGender())
                .dateOfBirth(e.getDateOfBirth())
                .joinDate(e.getJoinDate())
                .departmentName(e.getDepartment().getName())
                .positionName(e.getPosition() != null ? e.getPosition().getName() : null)
                .status(e.getStatus())
                .canEdit(canEdit)
                .build();
    }

    private ProfileDTO.EditRequestResponse toEditRequestResponse(ProfileEditRequest r) {
        Employee emp = r.getEmployee();
        boolean snap = r.getStatus() == ProfileEditRequest.Status.APPROVED && r.getProcessedAt() != null;
        return ProfileDTO.EditRequestResponse.builder()
                .id(r.getId())
                .employeeId(emp.getId())
                .employeeCode(emp.getEmployeeCode())
                .employeeName(emp.getFullName())
                .departmentId(emp.getDepartment().getId())
                .departmentName(emp.getDepartment().getName())
                // D11: đơn đã duyệt hiện giá trị lúc trước khi duyệt, không phải giá trị đang có
                .currentFullName(snap ? r.getOldFullName() : emp.getFullName())
                .currentGender(snap ? r.getOldGender() : emp.getGender())
                .currentDateOfBirth(snap ? r.getOldDateOfBirth() : emp.getDateOfBirth())
                .currentPhone(snap ? r.getOldPhone() : emp.getPhone())
                .currentPersonalEmail(snap ? r.getOldPersonalEmail() : emp.getPersonalEmail())
                .requestedFullName(r.getFullName())
                .requestedGender(r.getGender())
                .requestedDateOfBirth(r.getDateOfBirth())
                .requestedPhone(r.getPhone())
                .requestedPersonalEmail(r.getPersonalEmail())
                .status(r.getStatus())
                .adminNote(r.getAdminNote())
                .createdAt(r.getCreatedAt())
                .processedAt(r.getUpdatedAt())
                .build();
    }
}
