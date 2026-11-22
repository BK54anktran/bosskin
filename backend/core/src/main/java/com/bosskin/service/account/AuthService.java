package com.bosskin.service.account;

import com.bosskin.dto.account.AuthDTO;
import com.bosskin.entity.sysadmin.SystemAdmin;
import com.bosskin.entity.account.User;
import com.bosskin.entity.account.UserSession;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.sysadmin.SystemAdminRepository;
import com.bosskin.repository.account.UserPermDeptScopeRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.repository.account.UserSessionRepository;
import com.bosskin.security.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository              userRepository;
    private final SystemAdminRepository       systemAdminRepository;
    private final com.bosskin.repository.notification.FcmTokenRepository fcmTokenRepository;
    private final UserSessionRepository       userSessionRepository;
    private final RememberLoginService        rememberLogin;
    private final UserPermDeptScopeRepository deptScopeRepo;
    private final CompanyRepository           companyRepository;
    private final java.time.Clock             clock;
    private final JwtUtil                     jwtUtil;
    private final PasswordEncoder             passwordEncoder;
    private final com.bosskin.security.LoginAttemptService loginAttemptService;
    private final org.springframework.transaction.PlatformTransactionManager txManager;
    private final com.bosskin.audit.LoginEventService loginEvents;
    private final TwoFactorService twoFactorService;
    private final com.bosskin.core.AccountDirectory accountDirectory;

    /** Bước C: system admin bắt buộc 2FA (tắt được bằng cấu hình, chỉ dùng cho test). */
    @org.springframework.beans.factory.annotation.Value("${app.security.require-sysadmin-2fa:true}")
    private boolean requireSysadmin2fa;

    // ── Company user login ──────────────────────────────────────────────
    public AuthDTO.LoginResponse login(AuthDTO.LoginRequest req) {
        return countingFailures(() -> doLogin(req));
    }

    /**
     * Lượt sai (mật khẩu / mã 2FA) được ghi SAU khi giao dịch đăng nhập kết thúc và đã trả kết nối CSDL.
     * Ghi ngay trong giao dịch thì mỗi lượt sai giữ hai kết nối cùng lúc (bộ đếm ghi ở giao dịch riêng) —
     * nhiều lượt sai dồn dập bằng cỡ pool sẽ chờ nhau, làm nghẽn cả các yêu cầu khác.
     */
    private <T> T countingFailures(java.util.function.Supplier<T> body) {
        try {
            return new org.springframework.transaction.support.TransactionTemplate(txManager).execute(s -> body.get());
        } catch (FailedAttempt e) {
            loginAttemptService.recordFailure(e.key, e.attemptReason);
            throw e;
        }
    }

    /** Sai mật khẩu / mã 2FA: với client vẫn là lỗi 401 như cũ; mang thêm khoá bộ đếm để ghi sau giao dịch. */
    private static final class FailedAttempt extends ResponseStatusException {
        private final String key;
        private final String attemptReason;

        FailedAttempt(String errorKey, String key, String attemptReason) {
            super(HttpStatus.UNAUTHORIZED, errorKey);
            this.key = key;
            this.attemptReason = attemptReason;
        }
    }

    private AuthDTO.LoginResponse doLogin(AuthDTO.LoginRequest req) {
        loginAttemptService.checkNotLocked(req.getEmail());
        User user = userRepository.findByEmail(req.getEmail()).orElse(null);

        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new FailedAttempt("error.auth.bad_credentials", req.getEmail(), "bad_credentials");
        }
        // Có 2FA thì chưa xoá bộ đếm: đúng mật khẩu chưa phải đăng nhập xong; bộ đếm chỉ xoá khi nhập đúng mã (verifyCompany),
        // nếu không kẻ biết mật khẩu có thể đăng nhập lại để reset và dò mã 2FA không giới hạn.
        if (!user.isTotpEnabled()) {
            loginAttemptService.recordSuccess(req.getEmail());
        }
        if (!user.isEnabled() || user.isDeleted()) {
            loginEvents.record(com.bosskin.audit.LoginEventService.LOGIN_REJECTED, user.getEmail(), "account_disabled", null);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.auth.account_disabled");
        }
        try {
            requireCompanyUsable(user.getCompanyId());
        } catch (ResponseStatusException e) {
            loginEvents.record(com.bosskin.audit.LoginEventService.LOGIN_REJECTED, user.getEmail(),
                String.valueOf(e.getReason()).replace("error.company.", ""), null);
            throw e;
        }

        String deviceId = req.getDeviceId() != null ? req.getDeviceId() : UUID.randomUUID().toString();
        // Bước C: đã bật 2FA → chờ mã; công ty bắt buộc 2FA với quản trị mà chưa cài → bắt cài
        if (user.isTotpEnabled()) {
            return challenge(user.getEmail(), "COMPANY", "VERIFY", deviceId);
        }
        if (user.getCompany().isRequireAdmin2fa() && user.hasPermission("ROLE_MANAGE")) {
            return challenge(user.getEmail(), "COMPANY", "SETUP", deviceId);
        }
        return issueCompanyTokens(user, deviceId);
    }

    private AuthDTO.LoginResponse challenge(String email, String account, String purpose, String deviceId) {
        return AuthDTO.LoginResponse.builder()
            .twoFactor("VERIFY".equals(purpose) ? "REQUIRED" : "SETUP_REQUIRED")
            .challengeToken(jwtUtil.generateChallengeToken(email, account, purpose, deviceId))
            .build();
    }

    private AuthDTO.LoginResponse issueCompanyTokens(User user, String deviceId) {
        loginEvents.record(com.bosskin.audit.LoginEventService.LOGIN_SUCCESS, user.getEmail(), null, null);
        String jti = jwtUtil.newJti();

        String accessToken  = jwtUtil.generateToken(user, deviceId);
        long ttlMs = rememberLogin.refreshTtlMs(user);
        String refreshToken = jwtUtil.generateRefreshToken(user, deviceId, jti, ttlMs);

        LocalDateTime expiresAt = LocalDateTime.ofInstant(
            Instant.now().plusMillis(ttlMs), ZoneId.systemDefault());

        userSessionRepository.save(UserSession.builder()
            .user(user)
            .jti(jti)
            .deviceId(deviceId)
            .expiresAt(expiresAt)
            .build());

        var person = accountDirectory.personOf(user);
        return AuthDTO.LoginResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(jwtUtil.getExpiration())
            .user(AuthDTO.UserInfo.builder()
                .id(user.getId())
                .email(user.getEmail())
                .type("COMPANY")
                .companyId(user.getCompany().getId())
                .companyName(user.getCompany().getName())
                .companyCode(user.getCompany().getCode())
                .companyDomain(user.getCompany().getDomain())
                .companyCurrency(user.getCompany().getCurrencyCode())
                .companyTimezone(user.getCompany().getTimezone())
                .companyUtcOffsetMinutes(com.bosskin.core.CompanyZone.utcOffsetMinutes(com.bosskin.core.CompanyZone.parseOrDefault(user.getCompany().getTimezone())))
                .modules(com.bosskin.core.CompanyFeatures.modulesOf(user.getCompany().disabledFeatureSet()))
                .features(com.bosskin.core.CompanyFeatures.enabledOf(user.getCompany().disabledFeatureSet()))
                .appModules(new java.util.ArrayList<>(user.getCompany().enabledModuleSet()))
                .fullName(person != null ? person.fullName() : null)
                .avatar(person != null ? person.avatar() : null)
                .employeeId(person != null ? person.id() : null)
                .permissions(user.getPermissions())
                .departmentScope(deptScopeRepo.findScopesMap(user.getId()))
                .mustChangePassword(user.isMustChangePassword())
                .build())
            .build();
    }

    // ── Refresh token ───────────────────────────────────────────────────
    @Transactional
    public AuthDTO.LoginResponse refresh(AuthDTO.RefreshRequest req) {
        String token = req.getRefreshToken();

        Claims claims = jwtUtil.extractAllClaimsIgnoreExpiry(token);
        if (claims.getExpiration().before(new java.util.Date())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.refresh_token_expired");
        }

        if (!"REFRESH".equals(claims.get("type"))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.invalid_refresh_token");
        }

        String jti      = (String) claims.get("jti");
        String deviceId = (String) claims.get("deviceId");
        String email    = claims.getSubject();

        UserSession session = userSessionRepository.findByJti(jti)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.invalid_refresh_token"));

        if (session.isRevoked()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.session_revoked");
        }
        if (req.getDeviceId() != null && !req.getDeviceId().equals(deviceId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.device_mismatch");
        }

        // Rotate: revoke old session, create new one
        session.setRevoked(true);
        userSessionRepository.save(session);

        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.user.not_found"));
        if (!user.isEnabled() || user.isDeleted()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.account_disabled");
        }
        // Công ty tắt ghi nhớ / người dùng đổi về mặc định: token cấp lúc đang bật dài hạn cũng phải hết hạn theo mức hiện tại.
        long ttlMs = rememberLogin.refreshTtlMs(user);
        if (session.getCreatedAt() != null
                && session.getCreatedAt().plus(java.time.Duration.ofMillis(ttlMs)).isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.refresh_token_expired");
        }

        requireCompanyUsable(user.getCompanyId());

        String newJti          = jwtUtil.newJti();
        String newAccessToken  = jwtUtil.generateToken(user, deviceId);
        String newRefreshToken = jwtUtil.generateRefreshToken(user, deviceId, newJti, ttlMs);

        LocalDateTime expiresAt = LocalDateTime.ofInstant(
            Instant.now().plusMillis(ttlMs), ZoneId.systemDefault());

        userSessionRepository.save(UserSession.builder()
            .user(user)
            .jti(newJti)
            .deviceId(deviceId)
            .expiresAt(expiresAt)
            .build());

        var person = accountDirectory.personOf(user);
        return AuthDTO.LoginResponse.builder()
            .accessToken(newAccessToken)
            .refreshToken(newRefreshToken)
            .tokenType("Bearer")
            .expiresIn(jwtUtil.getExpiration())
            .user(AuthDTO.UserInfo.builder()
                .id(user.getId())
                .email(user.getEmail())
                .type("COMPANY")
                .companyId(user.getCompany().getId())
                .companyName(user.getCompany().getName())
                .companyCode(user.getCompany().getCode())
                .companyDomain(user.getCompany().getDomain())
                .companyCurrency(user.getCompany().getCurrencyCode())
                .companyTimezone(user.getCompany().getTimezone())
                .companyUtcOffsetMinutes(com.bosskin.core.CompanyZone.utcOffsetMinutes(com.bosskin.core.CompanyZone.parseOrDefault(user.getCompany().getTimezone())))
                .modules(com.bosskin.core.CompanyFeatures.modulesOf(user.getCompany().disabledFeatureSet()))
                .features(com.bosskin.core.CompanyFeatures.enabledOf(user.getCompany().disabledFeatureSet()))
                .appModules(new java.util.ArrayList<>(user.getCompany().enabledModuleSet()))
                .fullName(person != null ? person.fullName() : null)
                .avatar(person != null ? person.avatar() : null)
                .employeeId(person != null ? person.id() : null)
                .permissions(user.getPermissions())
                .departmentScope(deptScopeRepo.findScopesMap(user.getId()))
                .mustChangePassword(user.isMustChangePassword())
                .build())
            .build();
    }

    // ── System admin login ──────────────────────────────────────────────
    /** Đăng xuất: thu hồi phiên refresh. Token sai/hết hạn thì bỏ qua (đăng xuất luôn thành công). */
    @org.springframework.transaction.annotation.Transactional
    public void logout(String refreshToken, String fcmToken) {
        if (fcmToken != null && !fcmToken.isBlank()) {
            fcmTokenRepository.deleteByToken(fcmToken);
        }
        if (refreshToken == null || refreshToken.isBlank()) return;
        try {
            Claims claims = jwtUtil.extractAllClaimsIgnoreExpiry(refreshToken);
            String jti = (String) claims.get("jti");
            if (jti == null) return;
            userSessionRepository.findByJti(jti).ifPresent(s -> {
                s.setRevoked(true);
                userSessionRepository.save(s);
            });
        } catch (Exception ignored) {
            // token hỏng: không có gì để thu hồi
        }
    }

    public AuthDTO.LoginResponse systemLogin(AuthDTO.LoginRequest req) {
        String attemptKey = "system:" + req.getEmail();
        loginAttemptService.checkNotLocked(attemptKey);
        SystemAdmin admin = systemAdminRepository.findByEmail(req.getEmail()).orElse(null);

        if (admin == null || !passwordEncoder.matches(req.getPassword(), admin.getPassword())) {
            loginAttemptService.recordFailure(attemptKey);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.bad_credentials");
        }
        if (!admin.isTotpEnabled()) {
            loginAttemptService.recordSuccess(attemptKey);
        }
        if (!admin.isEnabled()) {
            loginEvents.record(com.bosskin.audit.LoginEventService.LOGIN_REJECTED, attemptKey, "account_disabled", null);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.auth.account_disabled");
        }
        if (admin.isTotpEnabled()) {
            return challenge(admin.getEmail(), "SYSTEM", "VERIFY", null);
        }
        if (requireSysadmin2fa) {
            return challenge(admin.getEmail(), "SYSTEM", "SETUP", null);
        }
        return issueSystemTokens(admin);
    }

    private AuthDTO.LoginResponse issueSystemTokens(SystemAdmin admin) {
        loginEvents.record(com.bosskin.audit.LoginEventService.LOGIN_SUCCESS, "system:" + admin.getEmail(), null, null);
        return AuthDTO.LoginResponse.builder()
            .accessToken(jwtUtil.generateSystemToken(admin))
            .tokenType("Bearer")
            .expiresIn(jwtUtil.getExpiration())
            .user(AuthDTO.UserInfo.builder()
                .id(admin.getId())
                .email(admin.getEmail())
                .type("SYSTEM")
                .fullName(admin.getName())
                .build())
            .build();
    }

    // ── Bước C: bước 2 của đăng nhập ─────────────────────────────────────

    private io.jsonwebtoken.Claims requireChallenge(AuthDTO.TwoFactorRequest req, String account, String purpose) {
        io.jsonwebtoken.Claims c = req == null || req.getChallengeToken() == null
            ? null : jwtUtil.parseChallenge(req.getChallengeToken());
        if (c == null || !account.equals(c.get("account")) || !purpose.equals(c.get("purpose"))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.2fa.challenge_invalid");
        }
        return c;
    }

    /** Công ty bị khoá → error.company.inactive; dùng thử đã quá hạn → error.company.trial_expired (V57). */
    private void requireCompanyUsable(Long companyId) {
        if (!companyRepository.existsByIdAndActiveTrue(companyId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.inactive");
        }
        if (!companyRepository.existsUsable(companyId, java.time.LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.trial_expired");
        }
    }

    private User challengeUser(io.jsonwebtoken.Claims c) {
        User user = userRepository.findByEmail(c.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.2fa.challenge_invalid"));
        if (!user.isEnabled() || user.isDeleted() || !companyRepository.existsUsable(user.getCompanyId(), java.time.LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.auth.account_disabled");
        }
        return user;
    }

    private SystemAdmin challengeAdmin(io.jsonwebtoken.Claims c) {
        SystemAdmin admin = systemAdminRepository.findByEmail(c.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.2fa.challenge_invalid"));
        if (!admin.isEnabled()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.auth.account_disabled");
        return admin;
    }

    /** Nhập mã 2FA (hoặc mã dự phòng); sai nhiều lần bị khoá như sai mật khẩu. */
    public AuthDTO.LoginResponse verifyCompany(AuthDTO.TwoFactorRequest req) {
        return countingFailures(() -> doVerifyCompany(req));
    }

    private AuthDTO.LoginResponse doVerifyCompany(AuthDTO.TwoFactorRequest req) {
        var c = requireChallenge(req, "COMPANY", "VERIFY");
        loginAttemptService.checkNotLocked(c.getSubject());
        User user = challengeUser(c);
        if (!twoFactorService.check(user, req.getCode())) {
            throw new FailedAttempt("error.2fa.invalid_code", c.getSubject(), "2fa_invalid_code");
        }
        loginAttemptService.recordSuccess(c.getSubject());
        userRepository.save(user);
        return issueCompanyTokens(user, (String) c.get("deviceId"));
    }

    @Transactional
    public AuthDTO.TwoFactorSetupResponse setupCompany(AuthDTO.TwoFactorRequest req) {
        User user = challengeUser(requireChallenge(req, "COMPANY", "SETUP"));
        var setup = twoFactorService.beginSetup(user);
        userRepository.save(user);
        return setup;
    }

    @Transactional
    public AuthDTO.LoginResponse enableCompany(AuthDTO.TwoFactorRequest req) {
        var c = requireChallenge(req, "COMPANY", "SETUP");
        User user = challengeUser(c);
        List<String> codes = twoFactorService.enable(user, req.getCode());
        userRepository.save(user);
        var res = issueCompanyTokens(user, (String) c.get("deviceId"));
        res.setRecoveryCodes(codes);
        return res;
    }

    public AuthDTO.LoginResponse verifySystem(AuthDTO.TwoFactorRequest req) {
        return countingFailures(() -> doVerifySystem(req));
    }

    private AuthDTO.LoginResponse doVerifySystem(AuthDTO.TwoFactorRequest req) {
        var c = requireChallenge(req, "SYSTEM", "VERIFY");
        String key = "system:" + c.getSubject();
        loginAttemptService.checkNotLocked(key);
        SystemAdmin admin = challengeAdmin(c);
        if (!twoFactorService.check(admin, req.getCode())) {
            throw new FailedAttempt("error.2fa.invalid_code", key, "2fa_invalid_code");
        }
        loginAttemptService.recordSuccess(key);
        systemAdminRepository.save(admin);
        return issueSystemTokens(admin);
    }

    @Transactional
    public AuthDTO.TwoFactorSetupResponse setupSystem(AuthDTO.TwoFactorRequest req) {
        SystemAdmin admin = challengeAdmin(requireChallenge(req, "SYSTEM", "SETUP"));
        var setup = twoFactorService.beginSetup(admin);
        systemAdminRepository.save(admin);
        return setup;
    }

    @Transactional
    public AuthDTO.LoginResponse enableSystem(AuthDTO.TwoFactorRequest req) {
        SystemAdmin admin = challengeAdmin(requireChallenge(req, "SYSTEM", "SETUP"));
        List<String> codes = twoFactorService.enable(admin, req.getCode());
        systemAdminRepository.save(admin);
        var res = issueSystemTokens(admin);
        res.setRecoveryCodes(codes);
        return res;
    }
}
