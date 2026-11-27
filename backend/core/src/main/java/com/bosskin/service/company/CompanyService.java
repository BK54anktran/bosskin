package com.bosskin.service.company;

import com.bosskin.dto.company.CompanyResponse;
import com.bosskin.core.CompanyIdentity;
import com.bosskin.dto.company.CreateCompanyRequest;
import com.bosskin.dto.company.UpdateCompanyRequest;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.role.Permission;
import com.bosskin.entity.role.Role;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.role.PermissionRepository;
import com.bosskin.repository.role.RoleRepository;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.bosskin.service.demo.DemoDataService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompanyService {

    private final CompanyRepository    companyRepository;
    private final UserRepository       userRepository;
    private final com.bosskin.core.DepartmentMembers members;
    private final RoleRepository       roleRepository;
    private final com.bosskin.repository.role.RolePermDeptScopeRepository rolePermDeptScopeRepository;
    private final PermissionRepository permissionRepository;
    private final PasswordEncoder      passwordEncoder;
    private final java.util.List<com.bosskin.core.CompanyCreatedHook> companyCreatedHooks;
    private final com.bosskin.audit.AuditService audit;
    private final java.util.List<com.bosskin.core.CompanyResponseExtras> responseExtras;
    private final org.springframework.beans.factory.ObjectProvider<com.bosskin.service.demo.DemoDataService> demoData;

    public List<CompanyResponse> findAll() {
        return companyRepository.findAll().stream().map(this::toResponse).toList();
    }

    public CompanyResponse findById(Long id) {
        return toResponse(getOrThrow(id));
    }

    /** Quyền cấp sẵn cho vai trò mặc định "Nhân viên": do từng module khai báo ({@code FeatureModule.defaultEmployeePermissions}). */
    public static java.util.Set<String> defaultEmployeePermissions() {
        return com.bosskin.core.CompanyFeatures.defaultEmployeePermissions();
    }

    /** Số ngày dùng thử mặc định (đăng ký tự động từ trang giới thiệu, hoặc chuyển công ty sang dùng thử mà chưa có ngày). */
    public static final int TRIAL_DAYS = 30;

    @Transactional
    public CompanyResponse create(CreateCompanyRequest req) {
        com.bosskin.core.PasswordPolicy.require(req.getAdminPassword());
        // V22: mã công ty = tiền tố mã NV, đuôi email bắt buộc cho mọi tài khoản của công ty
        String code = CompanyIdentity.normalizeCode(req.getCode());
        requireCodeAvailable(code);
        String domain = CompanyIdentity.normalizeDomain(req.getDomain());
        if (domain == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.domain_required");
        }
        if (companyRepository.existsByDomainIgnoreCase(domain)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.domain_duplicate|" + domain);
        }
        String adminEmail = req.getAdminEmail().trim();
        if (!CompanyIdentity.emailMatches(domain, adminEmail)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.email.domain_mismatch|" + domain);
        }
        if (userRepository.existsByEmail(adminEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.email.in_use");
        }

        // 1. Tạo công ty
        Company company = new Company();
        company.setName(req.getName());
        company.setCode(code);
        company.setDomain(domain);
        company.setCurrencyCode(com.bosskin.core.CompanyCurrency.normalize(req.getCurrencyCode()));
        company.setTimezone(com.bosskin.core.CompanyZone.normalize(req.getTimezone()));
        company.setAddress(req.getAddress());
        company.setPhone(req.getPhone());
        company.setEmail(req.getCompanyEmail());
        company.setActive(true);
        company.setDisabledFeatures(com.bosskin.core.CompanyFeatures.format(com.bosskin.core.CompanyFeatures.DEFAULT_OFF));
        if (req.getPlan() == Company.Plan.TRIAL) {
            company.setPlan(Company.Plan.TRIAL);
            company.setTrialExpiresAt(req.getTrialExpiresAt());
        }
        company.setSignupEmail(req.getSignupEmail());
        company = companyRepository.save(company);

        // 2. Tạo role "Admin" cho công ty với toàn quyền
        List<Permission> allPermissions = permissionRepository.findAll();
        Role adminRole = new Role();
        adminRole.setCompany(company);
        var seedLocale = com.bosskin.i18n.AppText.localeOf(req.getLanguage());
        adminRole.setName(com.bosskin.i18n.AppText.msgIn(seedLocale, "default.role.admin.name"));
        adminRole.setDescription(com.bosskin.i18n.AppText.msgIn(seedLocale, "default.role.admin.desc"));
        // Admin KHÔNG phải vai trò mặc định: vai trò mặc định được gán tự động cho nhân viên mới (D1)
        adminRole.setDefault(false);
        adminRole.setSystem(true); // V30: khoá — công ty không sửa quyền / xoá được
        adminRole.setPermissions(new HashSet<>(allPermissions));
        adminRole = roleRepository.save(adminRole);

        // 2b. Vai trò mặc định cho nhân viên mới: chỉ tự chấm công và xin nghỉ
        Role employeeRole = new Role();
        employeeRole.setCompany(company);
        employeeRole.setName(com.bosskin.i18n.AppText.msgIn(seedLocale, "default.role.employee.name"));
        employeeRole.setDescription(com.bosskin.i18n.AppText.msgIn(seedLocale, "default.role.employee.desc"));
        employeeRole.setDefault(true);
        java.util.Set<String> defaultPerms = defaultEmployeePermissions();
        employeeRole.setPermissions(new HashSet<>(allPermissions.stream()
            .filter(p -> defaultPerms.contains(p.getCode()))
            .toList()));
        employeeRole = roleRepository.save(employeeRole);
        java.util.Map<String, java.util.List<Long>> selfOnly = new java.util.HashMap<>();
        for (String viewCode : com.bosskin.core.CompanyFeatures.defaultSelfOnlyViewPermissions())
            selfOnly.put(viewCode, java.util.List.of(DeptScopeService.SCOPE_SELF_ONLY));
        rolePermDeptScopeRepository.replaceAll(employeeRole.getId(), selfOnly);

        // 3. Tạo user admin đầu tiên
        User admin = User.builder()
            .email(adminEmail)
            .password(passwordEncoder.encode(req.getAdminPassword()))
            .mustChangePassword(!req.isAdminPasswordChosen())
            .company(company)
            .roles(Set.of(adminRole))
            .enabled(true)
            .build();
        userRepository.save(admin);

        // 3b. Module bật cho công ty (V74): theo yêu cầu, không có thì chỉ module bật mặc định (HRM)
        company.setEnabledModules(com.bosskin.core.CompanyFeatures.formatModules(
            req.getAppModules() != null ? req.getAppModules()
                : com.bosskin.core.CompanyFeatures.enabledModuleIds(null)));
        companyRepository.save(company);

        // 4. Dữ liệu mặc định do các module khác cấp (vd. nhân sự: loại tài liệu mặc định)
        for (com.bosskin.core.CompanyCreatedHook hook : companyCreatedHooks) {
            hook.onCompanyCreated(company.getId(), seedLocale);
        }

        // 5. Dữ liệu mẫu (tuỳ chọn): chạy nền SAU khi giao dịch tạo công ty đã commit; lỗi ở đây không bao giờ làm hỏng việc tạo công ty
        if (Boolean.TRUE.equals(req.getSampleData())) {
            final Long newId = company.getId();
            final java.util.Locale loc = seedLocale;
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override public void afterCommit() {
                        try {
                            demoData.getObject().startSeed(newId, null, loc, true);
                        } catch (RuntimeException e) {
                            org.slf4j.LoggerFactory.getLogger(CompanyService.class).warn("Không bắt đầu được dữ liệu mẫu cho công ty mới: {}", e.getClass().getSimpleName());
                        }
                    }
                });
        }

        return toResponse(company);
    }

    @Transactional
    public CompanyResponse update(Long id, UpdateCompanyRequest req) {
        Company company = getOrThrow(id);
        // V22: mã công ty là tiền tố mã NV → không đổi được (kể cả đổi sang mã của công ty khác)
        if (req.getCode() != null && !req.getCode().isBlank()
                && !req.getCode().trim().equalsIgnoreCase(company.getCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.code_immutable");
        }
        if (req.getName() != null) {
            if (req.getName().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.name_required");
            company.setName(req.getName().trim());
        }
        if (req.getDomain() != null) {
            String domain = CompanyIdentity.normalizeDomain(req.getDomain());
            if (domain == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.domain_required");
            }
            if (!domain.equalsIgnoreCase(company.getDomain())) {
                if (companyRepository.existsByDomainIgnoreCaseAndIdNot(domain, id)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.domain_duplicate|" + domain);
                }
                long outside = userRepository.countEmailOutsideDomain(id, domain);
                if (outside > 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "error.company.domain_accounts_mismatch|" + domain + "|" + outside);
                }
                company.setDomain(domain);
            }
        }
        if (req.getAddress()      != null) company.setAddress(req.getAddress());
        if (req.getPhone()        != null) company.setPhone(req.getPhone());
        if (req.getCompanyEmail() != null) company.setEmail(req.getCompanyEmail());
        if (req.getPlan() != null || req.getTrialExpiresAt() != null || req.isActiveUntilSet()) {
            String before = planLabel(company);
            if (req.getPlan() == Company.Plan.ACTIVE) {
                company.setPlan(Company.Plan.ACTIVE);
                company.setTrialExpiresAt(null);
            } else if (req.getPlan() == Company.Plan.TRIAL || company.getPlan() == Company.Plan.TRIAL) {
                company.setPlan(Company.Plan.TRIAL);
                company.setActiveUntil(null);
                if (req.getTrialExpiresAt() != null) company.setTrialExpiresAt(req.getTrialExpiresAt());
                else if (company.getTrialExpiresAt() == null) company.setTrialExpiresAt(com.bosskin.core.CompanyZone.today().plusDays(TRIAL_DAYS));
            }
            if (req.isActiveUntilSet() && company.getPlan() == Company.Plan.ACTIVE) company.setActiveUntil(req.getActiveUntil());
            String after = planLabel(company);
            if (!after.equals(before)) {
                audit.log("COMPANY_PLAN").company(id).entity("COMPANY", id)
                    .summary(company.getCode() + ": " + before + " → " + after)
                    .detail(com.bosskin.audit.AuditService.map("before", before, "after", after)).save();
            }
        }
        if (req.getAppModules() != null) {
            java.util.Set<String> before = company.enabledModuleSet();
            company.setEnabledModules(com.bosskin.core.CompanyFeatures.formatModules(req.getAppModules()));
            java.util.Set<String> after = company.enabledModuleSet();
            if (!after.equals(before)) {
                java.util.List<String> turnedOn = after.stream().filter(m -> !before.contains(m)).sorted().toList();
                java.util.List<String> turnedOff = before.stream().filter(m -> !after.contains(m)).sorted().toList();
                audit.log("COMPANY_APP_MODULES").company(id).entity("COMPANY", id)
                    .summary(company.getCode() + ": +" + turnedOn + " / -" + turnedOff)
                    .detail(com.bosskin.audit.AuditService.map("turnedOn", turnedOn, "turnedOff", turnedOff)).save();
            }
        }
        if (req.getCustomTableLimit() != null) {
            int limit = req.getCustomTableLimit();
            if (limit < 0 || limit > 200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.custom_table_limit_invalid");
            if (limit != company.getCustomTableLimit()) {
                audit.log("COMPANY_CUSTOM_TABLE_LIMIT").company(id).entity("COMPANY", id)
                    .summary(company.getCode() + ": " + company.getCustomTableLimit() + " → " + limit).save();
                company.setCustomTableLimit(limit);
            }
        }
        if (req.getFeatures() != null || req.getModules() != null) {
            java.util.Set<String> before = company.ownDisabledFeatureSet();
            java.util.Set<String> disabled = req.getFeatures() != null
                ? com.bosskin.core.CompanyFeatures.disabledFromEnabled(req.getFeatures())
                : com.bosskin.core.CompanyFeatures.disabledFromModules(req.getModules());
            company.setDisabledFeatures(com.bosskin.core.CompanyFeatures.format(disabled));
            if (!disabled.equals(before)) {
                java.util.List<String> turnedOff = disabled.stream().filter(c -> !before.contains(c)).sorted().toList();
                java.util.List<String> turnedOn = before.stream().filter(c -> !disabled.contains(c)).sorted().toList();
                audit.log("COMPANY_FEATURES").company(id).entity("COMPANY", id)
                    .summary(company.getCode() + ": +" + turnedOn.size() + " / -" + turnedOff.size())
                    .detail(com.bosskin.audit.AuditService.map("turnedOn", turnedOn, "turnedOff", turnedOff))
                    .save();
            }
        }
        return toResponse(companyRepository.save(company));
    }

    @Transactional
    public void toggleActive(Long id) {
        Company company = getOrThrow(id);
        if (company.getPurgedAt() != null) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.purged");
        company.setActive(!company.isActive());
        company.setDeactivatedAt(company.isActive() ? null : java.time.LocalDateTime.now());
        companyRepository.save(company);
    }

    /** Mã mới không trùng và không là tiền tố (hoặc nhận mã khác làm tiền tố) của mã công ty đã có. */
    private void requireCodeAvailable(String code) {
        for (String other : companyRepository.findAllCodes()) {
            String o = other.toUpperCase(java.util.Locale.ROOT);
            if (o.equals(code)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.code_duplicate");
            }
            if (o.startsWith(code) || code.startsWith(o)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.code_prefix_conflict|" + other);
            }
        }
    }

    private Company getOrThrow(Long id) {
        return companyRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
    }

    private java.util.Map<String, Object> responseExtras(Long companyId) {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        for (var e : responseExtras) m.putAll(e.extrasOf(companyId));
        return m;
    }

    private CompanyResponse toResponse(Company c) {
        String adminEmail = userRepository.findFirstByCompanyId(c.getId())
            .map(User::getEmail).orElse(null);
        long empCount = members.countInCompany(c.getId());
        return CompanyResponse.builder()
            .id(c.getId()).name(c.getName()).code(c.getCode())
            .domain(c.getDomain()).currencyCode(c.getCurrencyCode()).timezone(c.getTimezone()).address(c.getAddress())
            .phone(c.getPhone()).email(c.getEmail())
            .active(c.isActive()).plan(c.getPlan()).trialExpiresAt(c.getTrialExpiresAt()).activeUntil(c.getActiveUntil())
            .requireAdmin2fa(c.isRequireAdmin2fa())
            .customTableLimit(c.getCustomTableLimit())
            .extras(responseExtras(c.getId()))
            // Màn system admin hiện và lưu công tắc từng tính năng (không tính module) để bật lại module thì tính năng giữ nguyên
            .modules(com.bosskin.core.CompanyFeatures.modulesOf(c.ownDisabledFeatureSet()))
            .features(com.bosskin.core.CompanyFeatures.enabledOf(c.ownDisabledFeatureSet()))
            .appModules(new java.util.ArrayList<>(c.enabledModuleSet()))
            .availableModules(com.bosskin.core.CompanyFeatures.modules().stream().map(com.bosskin.core.CompanyFeatures.ModuleInfo::id).toList())
            .employeeCount(empCount)
            .adminEmail(adminEmail)
            .createdAt(c.getCreatedAt())
            .build();
    }

    /** Nhãn gói + ngày (cho nhật ký COMPANY_PLAN): TRIAL dùng trial_expires_at, ACTIVE dùng active_until. */
    private static String planLabel(Company c) {
        java.time.LocalDate d = c.getPlan() == Company.Plan.TRIAL ? c.getTrialExpiresAt() : c.getActiveUntil();
        return c.getPlan() + (d == null ? "" : " " + d);
    }
}
