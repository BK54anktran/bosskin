package com.bosskin.dto.company;

import lombok.*;

import java.time.LocalDateTime;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class CompanyResponse {
    private Long   id;
    private String name;
    private String code;
    private String domain;
    /** V32 */
    private String currencyCode;
    private String timezone;
    private String address;
    private String phone;
    private String email;
    private boolean active;
    /** V57 */
    private com.bosskin.entity.company.Company.Plan plan;
    private java.time.LocalDate trialExpiresAt;
    private java.time.LocalDate activeUntil;
    /** Bước C: bắt buộc 2FA với quản trị công ty. */
    private boolean requireAdmin2fa;
    /** V117: số bảng dữ liệu tuỳ biến tối đa của công ty. */
    private int customTableLimit;
    /** Trường bổ sung do module trả (vd. nhân sự: selfAttendanceEnabled) — đưa ra JSON phẳng. */
    @com.fasterxml.jackson.annotation.JsonIgnore
    private java.util.Map<String, Object> extras;
    /** V24 (tương thích): gói chức năng đang bật. */
    private java.util.List<String> modules;
    /** V26: tính năng đang bật. */
    private java.util.List<String> features;
    /** V74: module BẬT (HRM, SALES…) và danh sách module hệ thống có — cho màn system admin. */
    private java.util.List<String> appModules;
    private java.util.List<String> availableModules;
    private long   employeeCount;
    private String adminEmail;
    private LocalDateTime createdAt;

    @com.fasterxml.jackson.annotation.JsonAnyGetter
    public java.util.Map<String, Object> anyExtras() { return extras == null ? java.util.Map.of() : extras; }
}
