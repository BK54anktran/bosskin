package com.bosskin.security;

import com.bosskin.audit.LoginEventService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chống dò mật khẩu (S10): sai mật khẩu quá {@code maxFailures} lần trong cửa sổ
 * {@code window} thì tạm khoá đăng nhập tài khoản đó trong {@code lockDuration}.
 *
 * <p>Bộ đếm lưu ở bảng {@code login_attempts} (V77) nên dùng chung giữa mọi bản API sau cân bằng tải: sai ở bản này,
 * bản kia cũng thấy khoá. Mọi thay đổi chạy trong giao dịch riêng ({@code REQUIRES_NEW}) — lượt sai phải được ghi
 * kể cả khi giao dịch đăng nhập bên ngoài bị huỷ vì ném lỗi. Thời điểm lưu theo UTC.
 */
@Component
public class LoginAttemptService {

    private record Attempts(int failures, Instant lockedUntil) {}

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final int maxFailures;
    private final Duration window;
    private final Duration lockDuration;
    /** Chỉ để giảm tần suất ghi nhật ký "bị chặn" (tối đa 1 dòng / phút / tài khoản / bản API). */
    private final Map<String, Instant> lastBlockedLogged = new ConcurrentHashMap<>();

    /** Nhật ký đăng nhập (V58); không bắt buộc để test đơn vị dựng bằng tay vẫn chạy. */
    @Autowired(required = false)
    private LoginEventService events;

    @Autowired
    public LoginAttemptService(
        JdbcTemplate jdbc,
        PlatformTransactionManager txManager,
        @Value("${app.security.login.max-failures:5}") int maxFailures,
        @Value("${app.security.login.window-minutes:15}") long windowMinutes,
        @Value("${app.security.login.lock-minutes:15}") long lockMinutes
    ) {
        this(jdbc, txManager, Clock.systemUTC(), maxFailures, Duration.ofMinutes(windowMinutes), Duration.ofMinutes(lockMinutes));
    }

    LoginAttemptService(JdbcTemplate jdbc, PlatformTransactionManager txManager, Clock clock, int maxFailures,
                        Duration window, Duration lockDuration) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(txManager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
        this.maxFailures = maxFailures;
        this.window = window;
        this.lockDuration = lockDuration;
    }

    private static LocalDateTime utc(Instant i) { return LocalDateTime.ofInstant(i, ZoneOffset.UTC); }

    private Attempts load(String key) {
        List<Attempts> rows = jdbc.query("SELECT failures, locked_until FROM login_attempts WHERE email_key = ?",
            (rs, n) -> {
                LocalDateTime l = rs.getObject("locked_until", LocalDateTime.class);
                return new Attempts(rs.getInt("failures"), l == null ? null : l.toInstant(ZoneOffset.UTC));
            }, key);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Gọi trước khi kiểm mật khẩu: ném 429 nếu tài khoản đang bị tạm khoá. */
    public void checkNotLocked(String email) {
        Attempts a = load(key(email));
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
        LocalDateTime now = utc(clock.instant());
        LocalDateTime lock = utc(clock.instant().plus(lockDuration));
        LocalDateTime windowEdge = utc(clock.instant().minus(window));
        String k = key(email);
        Attempts after = tx.execute(s -> {
            // Một câu lệnh nguyên tử (hai bản sai cùng lúc không mất lượt đếm). MySQL gán cột theo thứ tự trái → phải
            // và dùng giá trị mới của cột đứng trước, nên đặt locked_until → failures → window_start (mỗi cột còn thấy giá trị cũ của cột sau).
            jdbc.update("""
                INSERT INTO login_attempts (email_key, failures, window_start, locked_until) VALUES (?, 1, ?, ?)
                ON DUPLICATE KEY UPDATE
                  locked_until = IF(IF(window_start < ?, 1, failures + 1) >= ?, ?, IF(window_start < ?, NULL, locked_until)),
                  failures = IF(window_start < ?, 1, failures + 1),
                  window_start = IF(window_start < ?, ?, window_start)
                """, k, now, maxFailures <= 1 ? lock : null,
                windowEdge, maxFailures, lock, windowEdge, windowEdge, windowEdge, now);
            return load(k);
        });
        if (events != null && after != null) {
            events.record(LoginEventService.LOGIN_FAILED, email, reason, after.failures() + "/" + maxFailures);
            if (after.failures() == maxFailures) {
                events.record(LoginEventService.ACCOUNT_LOCKED, email, reason,
                    "Khoá đến " + after.lockedUntil() + " (UTC) sau " + maxFailures + " lần sai");
            }
        }
    }

    /** Đăng nhập đúng: xoá bộ đếm sai. */
    public void recordSuccess(String email) {
        String k = key(email);
        if (load(k) == null) return;              // phần lớn lượt đăng nhập đúng không có bộ đếm: khỏi mở giao dịch ghi
        tx.executeWithoutResult(s -> jdbc.update("DELETE FROM login_attempts WHERE email_key = ?", k));
    }

    /**
     * Gỡ khoá / bộ đếm sai của một tài khoản (quản trị đặt lại mật khẩu). Ghi nhật ký LOCK_CLEARED khi thật sự có gì để gỡ.
     * @return true nếu tài khoản đang có bộ đếm sai hoặc đang bị khoá
     */
    public boolean unlock(String email, String actorEmail) {
        String k = key(email);
        Attempts removed = load(k);
        if (removed == null) return false;
        tx.executeWithoutResult(s -> jdbc.update("DELETE FROM login_attempts WHERE email_key = ?", k));
        if (events != null) {
            boolean locked = removed.lockedUntil() != null && clock.instant().isBefore(removed.lockedUntil());
            events.recordInTx(LoginEventService.LOCK_CLEARED, email, locked ? "was_locked" : "had_failures",
                removed.failures() + " lần sai trước đó", actorEmail);
        }
        return true;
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

    /** Dọn bộ đếm đã hết cửa sổ và hết khoá (idempotent). */
    @Scheduled(cron = "0 58 3 * * *")
    public void purgeStale() {
        LocalDateTime now = utc(clock.instant());
        jdbc.update("DELETE FROM login_attempts WHERE window_start < ? AND (locked_until IS NULL OR locked_until < ?)",
            utc(clock.instant().minus(window)), now);
    }

    private static String key(String email) {
        String k = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return k.length() > 190 ? k.substring(0, 190) : k;
    }
}
