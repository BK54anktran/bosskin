package com.bosskin.service.account;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/**
 * Ghi nhớ đăng nhập lâu (V80): công ty bật chức năng, từng tài khoản tự chọn 30 ngày / 90 ngày / vĩnh viễn.
 * Thời hạn tính trượt: mỗi lần app làm mới phiên là tính lại từ đầu. Đổi mật khẩu / khoá tài khoản vẫn thu hồi mọi phiên như cũ.
 */
@Service
@RequiredArgsConstructor
public class RememberLoginService {

    /** "Vĩnh viễn" lưu bằng 100 năm (giữ kiểu số nguyên, không cần giá trị đặc biệt). */
    public static final int FOREVER_DAYS = 36500;
    public static final Set<Integer> CHOICES = Set.of(30, 90, FOREVER_DAYS);
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.bosskin.audit.AuditService audit;

    @Value("${app.jwt.refresh-expiration}") private long defaultRefreshMs;

    public record State(boolean available, Integer days) {}

    /** Thời hạn refresh token áp cho tài khoản: mặc định, hoặc theo lựa chọn khi công ty bật. */
    public long refreshTtlMs(User user) {
        Integer d = user.getRememberLoginDays();
        if (d == null || !CHOICES.contains(d) || user.getCompany() == null || !allowed(user.getCompany())) {
            return defaultRefreshMs;
        }
        return Math.max(defaultRefreshMs, d * DAY_MS);
    }

    /** Công ty bật công tắc VÀ system admin chưa tắt tính năng cho công ty đó. */
    private static boolean allowed(Company c) {
        return c.isRememberLoginEnabled() && !c.disabledFeatureSet().contains(com.bosskin.core.CompanyFeatures.REMEMBER_LOGIN);
    }

    @Transactional(readOnly = true)
    public State get(User user) {
        Company c = companyOf(user);
        User account = load(user);
        return new State(allowed(c), account.getRememberLoginDays());
    }

    /** {@code days} null / 0 = tắt (về mặc định). Phải nhập lại mật khẩu hiện tại. */
    @Transactional
    public State set(User user, Integer days, String password) {
        Company c = companyOf(user);
        if (!allowed(c)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.remember_login.disabled");
        }
        Integer value = (days == null || days == 0) ? null : days;
        if (value != null && !CHOICES.contains(value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.remember_login.days_invalid");
        }
        User account = load(user);
        if (password == null || !passwordEncoder.matches(password, account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.current_wrong");
        }
        Integer before = account.getRememberLoginDays();
        account.setRememberLoginDays(value);
        userRepository.save(account);
        audit.log("REMEMBER_LOGIN_SET").company(c.getId()).entity("USER", account.getId())
            .summary(account.getEmail())
            .detail(com.bosskin.audit.AuditService.map("before", before, "after", value)).save();
        return new State(true, value);
    }

    @Transactional(readOnly = true)
    public boolean isCompanyEnabled(Long companyId) {
        return load(companyId).isRememberLoginEnabled();
    }

    /** Công ty bật / tắt chức năng (cần COMPANY_SETTING_MANAGE — controller kiểm). */
    @Transactional
    public boolean setCompanyEnabled(Long companyId, boolean enabled) {
        Company c = load(companyId);
        if (c.isRememberLoginEnabled() != enabled) {
            c.setRememberLoginEnabled(enabled);
            companyRepository.save(c);
            audit.log("COMPANY_LOGIN_POLICY").company(companyId).entity("COMPANY", companyId)
                .detail(com.bosskin.audit.AuditService.map("rememberLoginEnabled", enabled)).save();
        }
        return enabled;
    }

    private Company load(Long companyId) {
        return companyRepository.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
    }

    private Company companyOf(User user) {
        if (user == null || user.getId() == null || user.getCompanyId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.unauthorized");
        }
        return load(user.getCompanyId());
    }

    private User load(User user) {
        return userRepository.findById(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.not_found"));
    }
}
