package com.bosskin.service.account;

import com.bosskin.dto.account.ChangePasswordRequest;
import com.bosskin.entity.account.User;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.repository.account.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Phần tài khoản của hồ sơ dùng chung mọi app (không gắn với nhân viên): tự đổi mật khẩu. */
@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.bosskin.audit.LoginEventService loginEvents;

    @Transactional
    public void changePassword(User user, ChangePasswordRequest req) {
        com.bosskin.core.PasswordPolicy.require(req.getNewPassword());
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.confirm_mismatch");
        }
        User account = userRepository.findById(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.not_found"));
        if (!passwordEncoder.matches(req.getCurrentPassword(), account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.current_wrong");
        }
        if (passwordEncoder.matches(req.getNewPassword(), account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.password.same_as_current");
        }
        account.setPassword(passwordEncoder.encode(req.getNewPassword()));
        account.setMustChangePassword(false);
        userRepository.save(account);
        userSessionRepository.revokeAllByUserId(account.getId());
        loginEvents.recordInTx(com.bosskin.audit.LoginEventService.PASSWORD_CHANGED, account.getEmail(), "self_change", null, null);
    }
}
