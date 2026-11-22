package com.bosskin.dto.company;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class CreateCompanyRequest {

    /** Tạo kèm dữ liệu mẫu (chạy nền sau khi công ty lập xong; bật công tắc tính năng của công ty mới để thấy đủ màn). Không gửi = không tạo. */
    private Boolean sampleData;

    @NotBlank
    private String name;

    @NotBlank
    @Size(min = 2, max = 20)
    private String code;

    private String domain;
    private String address;
    private String phone;
    private String companyEmail;

    // Tài khoản admin đầu tiên của công ty
    @NotBlank @Email
    private String adminEmail;

    @NotBlank @Size(min = 6)
    private String adminPassword;

    private String adminFullName;

    /** Ngôn ngữ của dữ liệu mặc định tạo sẵn (tên vai trò, loại tài liệu): "vi" | "en"; trống = vi. */
    private String language;

    /** V32: tiền tệ (ISO 4217) và múi giờ IANA; trống = VND, Asia/Ho_Chi_Minh. */
    private String currencyCode;
    private String timezone;

    /** V57: dùng thử (TRIAL) + ngày hết hạn; trống = ACTIVE. */
    private com.bosskin.entity.company.Company.Plan plan;
    private java.time.LocalDate trialExpiresAt;
    /** V57: email khách đăng ký dùng thử (unique). */
    private String signupEmail;
    /** V57: mật khẩu admin do chính khách đặt (kích hoạt dùng thử) → không bắt đổi lại ở lần đăng nhập đầu. */
    private boolean adminPasswordChosen;

    /** V74: module BẬT cho công ty mới; không gửi = chỉ các module bật mặc định (HRM). */
    private java.util.List<String> appModules;
}
