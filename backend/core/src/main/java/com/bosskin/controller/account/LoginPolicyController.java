package com.bosskin.controller.account;

import com.bosskin.entity.account.User;
import com.bosskin.service.account.RememberLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Chính sách đăng nhập của công ty (V80): có cho tài khoản chọn "ghi nhớ đăng nhập lâu" hay không. */
@RestController
@RequestMapping("/api/v1/company/login-policy")
@RequiredArgsConstructor
public class LoginPolicyController {

    private final RememberLoginService rememberLogin;

    public record Policy(boolean rememberLoginEnabled) {}

    @GetMapping
    public ResponseEntity<Policy> get(@AuthenticationPrincipal User user) {
        if (user == null || user.getCompanyId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!user.hasPermission("COMPANY_SETTING_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(new Policy(rememberLogin.isCompanyEnabled(user.getCompanyId())));
    }

    @PutMapping
    public ResponseEntity<Policy> update(@AuthenticationPrincipal User user, @RequestBody Policy body) {
        if (user == null || user.getCompanyId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!user.hasPermission("COMPANY_SETTING_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(new Policy(rememberLogin.setCompanyEnabled(user.getCompanyId(), body.rememberLoginEnabled())));
    }
}
