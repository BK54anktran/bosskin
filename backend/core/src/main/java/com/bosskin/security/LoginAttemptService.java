package com.bosskin.security;

import com.bosskin.audit.LoginEventService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chống dò mật khẩu (S10): sai mật khẩu quá {@code maxFailures} lần trong cửa sổ
 * {@code window} thì tạm khoá đăng nhập tài khoản đó trong {@code lockDuration}.
 *
 * Lưu trong bộ nhớ của một instance — đủ cho Elastic Beanstalk 1 instance.
 * Khi chạy nhiều instance cần chuyển sang bộ đếm dùng chung (DB/Redis) hoặc WAF.
 */
@Component
public class LoginAttemptService {

    private record Attempts(int failures, Instant windowStart, Instant lockedUntil) {}

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maxFailures;
    private final Duration window;
    private final Duration lockDuration;
    private final Map<String, Instant> lastBlockedLogged = new ConcurrentHashMap<>();

    /** Nhật ký đăng nhập (V58); không bắt buộc để test đơn vị dựng bằng tay vẫn chạy. */
    @Autowired(required = false)
    private LoginEventService events;

    @org.springframework.beans.factory.annotation.Autowired
    public LoginAttemptService(
        @Value("${app.security.login.max-failures:5}") int maxFailures,
        @Value("${app.security.login.window-minutes:15}") long windowMinutes,
        @Value("${app.security.login.lock-minutes:15}") long lockMinutes
    ) {
        this(Clock.systemUTC(), maxFailures, Duration.ofMinutes(windowMinutes), Duration.ofMinutes(lockMinutes));
    }

    LoginAttemptService(Clock clock, int maxFailures, Duration window, Duration lockDuration) {
        this.clock = clock;
        this.maxFailures = maxFailures;
        this.window = window;
        this.lockDuration = lockDuration;
    }

    /** Gọi trước khi kiểm mật khẩu: ném 429 nếu tài khoản đang bị tạm khoá. */
    public void checkNotLocked(String email) {
        Attempts a = attempts.get(key(email));
        if (a != null && a.lockedUntil() != null && clock.instant().isBefore(a.lockedUntil())) {
            logBlocked(email, a.lockedUntil());
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "error.auth.too_many_attempts");
        }
    }

    public void recordFailure(String email) {
        recordFailure(email, "bad_credentials");
    }

    /** {@code reason}: bad_credentials (sai mật khẩu) | 2fa_invalid_code (sai mã 2FA). */
    public void recordFailure(String email, String reason) {
        Instant now = clock.instant();
        Attempts after = attempts.compute(key(email), (k, a) -> {
            if (a == null || now.isAfter(a.windowStart().plus(window))) {
                a = new Attempts(0, now, null);
            }
            int failures = a.failures() + 1;
            Instant lockedUntil = failures >= maxFailures ? now.plus(lockDuration) : a.lockedUntil();
            return new Attempts(failures, a.windowStart(), lockedUntil);
        });
        if (events != null) {
            events.record(LoginEventService.LOGIN_FAILED, email, reason, after.failures() + "/" + maxFailures);
            if (after.failures() == maxFailures) {
                events.record(LoginEventService.ACCOUNT_LOCKED, email, reason,
                    "Khoá đến " + after.lockedUntil() + " (UTC) sau " + maxFailures + " lần sai");
            }
        }
    }

    /** Đăng nhập đúng: xoá bộ đếm sai. */
    public void recordSuccess(String email) {
        attempts.remove(key(email));
    }

    /**
     * Gỡ khoá / bộ đếm sai của một tài khoản (quản trị đặt lại mật khẩu). Ghi nhật ký LOCK_CLEARED khi thật sự có gì để gỡ.
     * @return true nếu tài khoản đang có bộ đếm sai hoặc đang bị khoá
     */
    public boolean unlock(String email, String actorEmail) {
        Attempts removed = attempts.remove(key(email));
        boolean had = removed != null;
        if (had && events != null) {
            boolean locked = removed.lockedUntil() != null && clock.instant().isBefore(removed.lockedUntil());
            events.recordInTx(LoginEventService.LOCK_CLEARED, email, locked ? "was_locked" : "had_failures",
                removed.failures() + " lần sai trước đó", actorEmail);
        }
        return had;
    }

    /** Chặn thì ghi nhật ký nhưng tối đa 1 dòng / phút / tài khoản để kẻ dò mật khẩu không làm phình bảng. */
    private void logBlocked(String email, Instant lockedUntil) {
        if (events == null) return;
        Instant now = clock.instant();
        String k = key(email);
        Instant last = lastBlockedLogged.get(k);
        if (last != null && now.isBefore(last.plusSeconds(60))) return;
        lastBlockedLogged.put(k, now);
        events.record(LoginEventService.LOGIN_BLOCKED, email, "locked", "Còn khoá đến " + lockedUntil + " (UTC)");
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
