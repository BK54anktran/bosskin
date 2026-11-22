package com.bosskin.dto.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Tự đổi mật khẩu (mọi app dùng chung; cũng là lối thoát của tài khoản bị ép đổi mật khẩu lần đầu). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {
    @NotBlank @Size(min = 6, max = 100)
    private String currentPassword;

    @NotBlank @Size(min = 6, max = 100)
    private String newPassword;

    @NotBlank @Size(min = 6, max = 100)
    private String confirmPassword;
}
