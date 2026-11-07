package com.bosskin.controller;

import com.bosskin.dto.ChangePasswordRequest;
import com.bosskin.entity.User;
import com.bosskin.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tài khoản dùng chung mọi app. Giữ đường dẫn {@code /api/v1/profile/password} vì {@code JwtAuthFilter} chỉ cho tài khoản bị ép đổi mật khẩu
 * gọi {@code /api/v1/auth/*}, {@code GET /api/v1/profile} và đúng đường dẫn này.
 */
@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PatchMapping("/password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal User user, @Valid @RequestBody ChangePasswordRequest req) {
        accountService.changePassword(user, req);
        return ResponseEntity.noContent().build();
    }
}
