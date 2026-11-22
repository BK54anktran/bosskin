package com.bosskin.audit;

import com.bosskin.config.RequestIdFilter;
import com.bosskin.entity.sysadmin.SystemAdmin;
import com.bosskin.entity.account.User;
import com.bosskin.repository.sysadmin.SystemAdminRepository;
import com.bosskin.repository.account.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Nhật ký đăng nhập & mật khẩu (V58). Ghi lỗi không bao giờ làm hỏng đăng nhập.
 * <ul>
 *   <li>{@link #record}: giao dịch RIÊNG — dùng cho đăng nhập sai / bị chặn, vì yêu cầu đó ném lỗi 401/429 và giao dịch chính bị huỷ;</li>
 *   <li>{@link #recordInTx}: cùng giao dịch của thao tác (đổi / đặt lại mật khẩu) — thao tác huỷ thì dòng nhật ký cũng không còn.</li>
 * </ul>
 * Khoá tài khoản: email, system admin có tiền tố {@code system:} (cùng khoá với {@code LoginAttemptService}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginEventService {

    public static final String LOGIN_SUCCESS = "LOGIN_SUCCESS";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String LOGIN_BLOCKED = "LOGIN_BLOCKED";
    public static final String LOGIN_REJECTED = "LOGIN_REJECTED";
    public static final String ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    public static final String LOCK_CLEARED = "LOCK_CLEARED";
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
    public static final String PASSWORD_RESET = "PASSWORD_RESET";

    private static final String SYSTEM_PREFIX = "system:";

    private final LoginEventRepository repo;
    private final UserRepository userRepository;
    private final SystemAdminRepository systemAdminRepository;
    private final PlatformTransactionManager transactionManager;
    private final Clock clock;

    /** Ghi trong giao dịch riêng. {@code key} = email hoặc {@code system:email}. */
    public void record(String type, String key, String reason, String detail) {
        try {
            LoginEvent e = build(type, key, reason, detail, null);
            TransactionTemplate tt = new TransactionTemplate(transactionManager);
            tt.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            tt.executeWithoutResult(s -> repo.save(e));
        } catch (Exception ex) {
            log.warn("Không ghi được nhật ký đăng nhập {} ({}): {}", type, key, ex.toString());
        }
    }

    /** Ghi cùng giao dịch của thao tác đang chạy; {@code actorEmail} = người thao tác khi khác chủ tài khoản. */
    public void recordInTx(String type, String key, String reason, String detail, String actorEmail) {
        try {
            repo.save(build(type, key, reason, detail, actorEmail));
        } catch (Exception ex) {
            log.warn("Không ghi được nhật ký đăng nhập {} ({}): {}", type, key, ex.toString());
        }
    }

    private LoginEvent build(String type, String key, String reason, String detail, String actorEmail) {
        boolean system = key != null && key.startsWith(SYSTEM_PREFIX);
        String email = key == null ? null : (system ? key.substring(SYSTEM_PREFIX.length()) : key).trim().toLowerCase(Locale.ROOT);
        Long userId = null, companyId = null;
        if (email != null && !email.isEmpty()) {
            if (system) {
                userId = systemAdminRepository.findByEmail(email).map(SystemAdmin::getId).orElse(null);
            } else {
                User u = userRepository.findByEmail(email).orElse(null);
                if (u != null) { userId = u.getId(); companyId = u.getCompanyId(); }
            }
        }
        String ua = null;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            ua = cut(req.getHeader("User-Agent"), 255);
        }
        return LoginEvent.builder()
            .createdAt(LocalDateTime.now(clock))
            .eventType(type)
            .accountType(system ? LoginEvent.AccountType.SYSTEM_ADMIN : LoginEvent.AccountType.USER)
            .email(cut(email, 150)).userId(userId).companyId(companyId)
            .actorEmail(cut(actorEmail, 150))
            .reason(cut(reason, 60)).detail(cut(detail, 500))
            .ip(AuditService.clientIp()).userAgent(ua)
            .requestId(RequestIdFilter.current())
            .build();
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
