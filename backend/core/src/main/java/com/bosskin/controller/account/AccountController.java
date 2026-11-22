package com.bosskin.controller.account;

import com.bosskin.dto.account.ChangePasswordRequest;
import com.bosskin.entity.account.User;
import com.bosskin.service.account.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bosskin.service.account.RememberLoginService;

/**
 * Tài khoản dùng chung mọi app. Giữ đường dẫn {@code /api/v1/profile/password} vì {@code JwtAuthFilter} chỉ cho tài khoản bị ép đổi mật khẩu
 * gọi {@code /api/v1/auth/*}, {@code GET /api/v1/profile} và đúng đường dẫn này.
 */
@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;
    private final com.bosskin.service.account.RememberLoginService rememberLogin;

    public record RememberLoginRequest(Integer days, String password) {}

    /** Ghi nhớ đăng nhập lâu của chính tài khoản (V80): {available = công ty có bật, days = lựa chọn hiện tại}. */
    @GetMapping("/remember-login")
    public ResponseEntity<com.bosskin.service.account.RememberLoginService.State> getRememberLogin(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(rememberLogin.get(user));
    }

    @PutMapping("/remember-login")
    public ResponseEntity<com.bosskin.service.account.RememberLoginService.State> setRememberLogin(
            @AuthenticationPrincipal User user, @RequestBody RememberLoginRequest req) {
        return ResponseEntity.ok(rememberLogin.set(user, req.days(), req.password()));
    }

    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal User user, @Valid @RequestBody ChangePasswordRequest req) {
        accountService.changePassword(user, req);
        return ResponseEntity.noContent().build();
    }
}
