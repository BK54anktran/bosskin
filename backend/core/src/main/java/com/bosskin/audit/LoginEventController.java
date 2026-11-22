package com.bosskin.audit;

import com.bosskin.entity.account.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Xem nhật ký đăng nhập & mật khẩu. Công ty: quyền AUDIT_VIEW, chỉ tài khoản của công ty mình. System admin: tất cả (kể cả email không tồn tại). */
@RestController
@RequiredArgsConstructor
public class LoginEventController {

    private final LoginEventRepository repo;

    public record LoginEventResponse(Long id, LocalDateTime createdAt, String eventType, String accountType, String email,
                                     Long userId, Long companyId, String actorEmail, String reason, String detail,
                                     String ip, String userAgent, String requestId) {
        static LoginEventResponse of(LoginEvent e) {
            return new LoginEventResponse(e.getId(), e.getCreatedAt(), e.getEventType(), e.getAccountType().name(), e.getEmail(),
                e.getUserId(), e.getCompanyId(), e.getActorEmail(), e.getReason(), e.getDetail(),
                e.getIp(), e.getUserAgent(), e.getRequestId());
        }
    }

    @GetMapping("/api/v1/login-events")
    public ResponseEntity<Page<LoginEventResponse>> companyEvents(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String email,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        if (user == null || !user.hasPermission("AUDIT_VIEW") || user.getCompanyId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(search(user.getCompanyId(), type, email, from, to, page, size));
    }

    @GetMapping("/admin/login-events")
    public ResponseEntity<Page<LoginEventResponse>> systemEvents(
        @RequestParam(required = false) Long companyId,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String email,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(search(companyId, type, email, from, to, page, size));
    }

    private Page<LoginEventResponse> search(Long companyId, String type, String email, LocalDate from, LocalDate to, int page, int size) {
        return repo.search(companyId, blank(type), lower(blank(email)),
                from != null ? from.atStartOfDay() : null,
                to != null ? to.plusDays(1).atStartOfDay() : null,
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200)))
            .map(LoginEventResponse::of);
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private static String lower(String s) { return s == null ? null : s.toLowerCase(java.util.Locale.ROOT); }
}
