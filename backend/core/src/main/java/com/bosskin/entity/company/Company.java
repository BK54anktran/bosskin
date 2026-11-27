package com.bosskin.entity.company;
import com.bosskin.entity.BaseEntity;


import jakarta.persistence.*;
import lombok.*;


@Entity
@Table(name = "companies")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Company extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "domain", length = 100)
    private String domain;

    /** V80: công ty cho phép tài khoản tự chọn "ghi nhớ đăng nhập lâu" (30 ngày / 90 ngày / vĩnh viễn). */
    @Column(name = "remember_login_enabled", nullable = false)
    @Builder.Default
    private boolean rememberLoginEnabled = false;

    /** V32: mã tiền tệ ISO 4217 của công ty (xem CompanyCurrency). */
    @Column(name = "currency_code", nullable = false, length = 3)
    @Builder.Default
    private String currencyCode = "VND";

    /** V32: múi giờ IANA của công ty — chấm công, ca và ngày công tính theo giờ địa phương này. */
    @Column(name = "timezone", nullable = false, length = 40)
    @Builder.Default
    private String timezone = "Asia/Ho_Chi_Minh";

    @Column(name = "logo", length = 255)
    private String logo;

    @Column(name = "address", columnDefinition = "TEXT")
    private String address;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "email", length = 100)
    private String email;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    /** V57: ACTIVE = đang sử dụng; TRIAL = dùng thử, hết hạn ở {@link #trialExpiresAt} thì khoá đăng nhập (giữ dữ liệu). */
    @Enumerated(EnumType.STRING)
    @Column(name = "plan", nullable = false, length = 10)
    @Builder.Default
    private Plan plan = Plan.ACTIVE;

    @Column(name = "trial_expires_at")
    private java.time.LocalDate trialExpiresAt;

    /** V79: ngày sử dụng đến của công ty ACTIVE (chỉ theo dõi, không khoá khi hết). */
    @Column(name = "active_until")
    private java.time.LocalDate activeUntil;

    /** V57: email khách đăng ký dùng thử (unique). */
    @Column(name = "signup_email", length = 150)
    private String signupEmail;

    /** V73: lúc công ty bị vô hiệu hoá (NULL khi đang hoạt động); mốc bắt đầu đếm hạn xoá dữ liệu. */
    @Column(name = "deactivated_at")
    private java.time.LocalDateTime deactivatedAt;

    /** V73: lúc đã xoá dữ liệu công ty (RetentionService); dòng này chỉ còn mã / đuôi, đã ẩn danh. */
    @Column(name = "purged_at")
    private java.time.LocalDateTime purgedAt;

    public enum Plan { ACTIVE, TRIAL }

    /** Dùng thử đã quá hạn tính tới {@code today} (ngày hết hạn còn dùng được hết ngày đó). */
    public boolean trialExpired(java.time.LocalDate today) {
        return plan == Plan.TRIAL && trialExpiresAt != null && trialExpiresAt.isBefore(today);
    }

    /** Bước C — bắt buộc 2FA với người có quyền ROLE_MANAGE (system admin bật). */
    @Column(name = "require_admin_2fa", nullable = false)
    @Builder.Default
    private boolean requireAdmin2fa = false;

    /** V117: số bảng dữ liệu tuỳ biến tối đa (system admin đặt, 0–200; 0 = không tạo thêm được). */
    @Column(name = "custom_table_limit", nullable = false)
    @Builder.Default
    private int customTableLimit = 20;

    /** V26: tính năng đang tắt (core/CompanyFeatures), cách nhau dấu phẩy; NULL = bật hết. Thay disabled_modules của V24. */
    @Column(name = "disabled_features", length = 1000)
    private String disabledFeatures;

    /** V74: module BẬT (cách nhau dấu phẩy); NULL = mặc định (chỉ module khai báo defaultEnabled — hiện là HRM). */
    @Column(name = "enabled_modules", length = 200)
    private String enabledModules;

    /** Module đang bật (V74). */
    public java.util.Set<String> enabledModuleSet() {
        return com.bosskin.core.CompanyFeatures.enabledModuleIds(enabledModules);
    }

    /** Công tắc từng tính năng do system admin đặt (không tính module) — màn sửa công ty hiện và lưu đúng cái này. */
    public java.util.Set<String> ownDisabledFeatureSet() {
        return com.bosskin.core.CompanyFeatures.parse(disabledFeatures);
    }

    /** Tính năng TẮT hiệu lực = tắt riêng + mọi tính năng của module đang tắt. Mọi chỗ kiểm quyền / route / menu dùng tập này. */
    public java.util.Set<String> disabledFeatureSet() {
        java.util.Set<String> own = com.bosskin.core.CompanyFeatures.parse(disabledFeatures);
        java.util.Set<String> byModule = com.bosskin.core.CompanyFeatures.featuresOfDisabledModules(enabledModuleSet());
        java.util.Set<String> all = new java.util.HashSet<>(own);
        all.addAll(byModule);
        // Tính năng cần một tính năng đang tắt thì cũng tắt (dữ liệu cũ / mã thêm sau có thể lệch)
        return java.util.Collections.unmodifiableSet(com.bosskin.core.CompanyFeatures.closeOverRequires(all));
    }

    /** V26: tính năng còn bật cho công ty này. */
    public boolean hasFeature(String feature) {
        return !disabledFeatureSet().contains(feature);
    }

}
