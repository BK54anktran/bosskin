package com.bosskin.dto.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.Set;
import lombok.*;

import java.util.Set;

public class AuthDTO {

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class LoginRequest {
        @NotBlank @Email
        private String email;
        @NotBlank @Size(min = 6)
        private String password;
        private String deviceId;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class LoginResponse {
        private String accessToken;
        private String refreshToken;
        private String tokenType;
        private Long   expiresIn;
        private UserInfo user;
        /** Bước C: null = đăng nhập xong; REQUIRED = nhập mã 2FA; SETUP_REQUIRED = phải cài 2FA trước. */
        private String twoFactor;
        /** Phiếu chờ bước 2 (gửi kèm mã ở /2fa/verify hoặc /2fa/setup, /2fa/enable). */
        private String challengeToken;
        /** Mã dự phòng — chỉ trả một lần khi vừa bật 2FA. */
        private java.util.List<String> recoveryCodes;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UserInfo {
        private Long        id;
        private String      email;
        private String      type;          // COMPANY | SYSTEM
        private Long        companyId;
        private String      companyName;
        /** V22: mã công ty (tiền tố mã NV) và đuôi email bắt buộc của tài khoản trong công ty. */
        private String      companyCode;
        private String      companyDomain;
        /** V32: tiền tệ (mã ISO 4217) và múi giờ IANA của công ty; độ lệch UTC hiện tại (phút) để app hiển thị giờ công ty. */
        private String      companyCurrency;
        private String      companyTimezone;
        private Integer     companyUtcOffsetMinutes;
        /** V24 (tương thích app cũ): gói chức năng công ty đang bật = tính năng gốc của gói còn bật. */
        private java.util.List<String> modules;
        /** V26: tính năng công ty đang bật (core/CompanyFeatures) — FE ẩn menu / tab / nút của tính năng tắt. */
        private java.util.List<String> features;
        /** V74: module BẬT của công ty (HRM, SALES…); app kiểm để báo "công ty chưa kích hoạt module này". */
        private java.util.List<String> appModules;
        private String      fullName;
        private String      avatar;
        private Long        employeeId;
        private Set<String>              permissions;
        /** permCode → set of allowed deptIds (empty/absent = unrestricted) */
        private Map<String, Set<Long>>   departmentScope;
        /** true → phải đổi mật khẩu trước khi dùng các chức năng khác (V7). */
        private boolean     mustChangePassword;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class RefreshRequest {
        @NotBlank
        private String refreshToken;
        private String deviceId;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class LogoutRequest {
        private String refreshToken;
        /** FCM token của thiết bị đang đăng xuất — backend gỡ để máy không nhận thông báo của tài khoản cũ. */
        private String fcmToken;
    }

    /** Bước C — bước 2 khi đăng nhập / cài 2FA. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class TwoFactorRequest {
        private String challengeToken;
        /** Mã 6 số từ app, hoặc mã dự phòng dạng xxxx-xxxx. */
        private String code;
        /** Chỉ dùng khi tắt 2FA. */
        private String password;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TwoFactorSetupResponse {
        private String secret;
        private String otpauthUri;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TwoFactorStatus {
        private boolean enabled;
        /** Công ty bắt buộc 2FA với tài khoản này (không tắt được). */
        private boolean required;
        private int recoveryCodesLeft;
    }
}
