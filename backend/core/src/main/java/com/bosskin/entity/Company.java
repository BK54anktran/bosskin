package com.bosskin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalTime;
import java.math.BigDecimal;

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

    @Column(name = "day_start_time", nullable = false)
    @Builder.Default
    private LocalTime dayStartTime = LocalTime.of(6, 0);

    @Column(name = "day_end_time", nullable = false)
    @Builder.Default
    private LocalTime dayEndTime = LocalTime.of(22, 0);

    @Column(name = "self_attendance_enabled", nullable = false)
    @Builder.Default
    private boolean selfAttendanceEnabled = true;

    @Column(name = "attendance_day_night_mode", nullable = false)
    @Builder.Default
    private boolean attendanceDayNightMode = false;

    @Column(name = "attendance_ot_enabled", nullable = false)
    @Builder.Default
    private boolean attendanceOtEnabled = true;

    @Column(name = "leave_hours_per_day", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal leaveHoursPerDay = BigDecimal.valueOf(8);

    @Column(name = "location_check_enabled", nullable = false)
    @Builder.Default
    private boolean locationCheckEnabled = false;

    /** Chỉ cho tự chấm công trên thiết bị đã gắn với nhân viên (V6). */
    @Column(name = "device_binding_enabled", nullable = false)
    @Builder.Default
    private boolean deviceBindingEnabled = false;

    /** V25: ngày không được xếp ca vẫn được chấm vào / ra (công không gắn ca, tính giờ theo giờ thực tế). */
    @Column(name = "check_in_without_shift", nullable = false)
    @Builder.Default
    private boolean checkInWithoutShift = false;

    /** V45: hiện ghim vị trí lúc tự chấm ở bảng công / theo ngày của quản lý; tắt thì API không trả toạ độ. */
    @Column(name = "show_punch_location", nullable = false)
    @Builder.Default
    private boolean showPunchLocation = true;

    /** V50: cho nhân viên nhập ghi chú lúc chấm vào / ra; tắt thì ẩn ô ghi chú + tab "Ghi chú", API bỏ qua ghi chú gửi lên. */
    @Column(name = "punch_note_enabled", nullable = false)
    @Builder.Default
    private boolean punchNoteEnabled = true;

    /** V34: quá số phút này từ lúc chấm vào không theo ca thì không chấm ra được nữa (NULL = 24 giờ). */
    @Column(name = "no_shift_max_session_minutes")
    private Integer noShiftMaxSessionMinutes;

    /** V34: tối đa số phút được tính công của một lượt không theo ca (NULL = không giới hạn). */
    @Column(name = "no_shift_max_counted_minutes")
    private Integer noShiftMaxCountedMinutes;

    /** Bước C — bắt buộc 2FA với người có quyền ROLE_MANAGE (system admin bật). */
    @Column(name = "require_admin_2fa", nullable = false)
    @Builder.Default
    private boolean requireAdmin2fa = false;

    @Column(name = "check_in_latitude")
    private Double checkInLatitude;

    @Column(name = "check_in_longitude")
    private Double checkInLongitude;

    @Column(name = "check_in_radius_meters", nullable = false)
    @Builder.Default
    private int checkInRadiusMeters = 100;

    @Column(name = "check_in_before_minutes", nullable = false)
    @Builder.Default
    private int checkInBeforeMinutes = 30;

    @Column(name = "check_in_after_minutes", nullable = false)
    @Builder.Default
    private int checkInAfterMinutes = 30;

    @Column(name = "check_out_before_minutes", nullable = false)
    @Builder.Default
    private int checkOutBeforeMinutes = 30;

    @Column(name = "check_out_after_minutes", nullable = false)
    @Builder.Default
    private int checkOutAfterMinutes = 30;

    @Column(name = "check_in_tolerance_minutes")
    private Integer checkInToleranceMinutes;

    @Column(name = "check_out_tolerance_minutes")
    private Integer checkOutToleranceMinutes;

    @Column(name = "rounding_check_in_minutes")
    private Integer roundingCheckInMinutes;

    @Column(name = "rounding_check_out_minutes")
    private Integer roundingCheckOutMinutes;

    @Column(name = "rounding_work_minutes")
    private Integer roundingWorkMinutes;

    @Column(name = "standard_work_days", nullable = false)
    @Builder.Default
    private int standardWorkDays = 22;

    /** Bước J: true = công chuẩn kỳ lương đếm theo lịch tuần + ngày lễ; false = số cố định standardWorkDays. */
    @Column(name = "standard_days_from_calendar", nullable = false)
    @Builder.Default
    private boolean standardDaysFromCalendar = false;

    /** Bước K: chế độ duyệt đơn nghỉ / sửa giờ / đổi ca. */
    public enum ApprovalMode { PERMISSION, MANAGER_THEN_HR }

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_mode", nullable = false, length = 20)
    @Builder.Default
    private ApprovalMode approvalMode = ApprovalMode.PERMISSION;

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
        if (byModule.isEmpty()) return own;
        java.util.Set<String> all = new java.util.HashSet<>(own);
        all.addAll(byModule);
        return java.util.Collections.unmodifiableSet(all);
    }

    /**
     * Công tắc của công ty đang TẮT (mặc định tắt: KPI, sản phẩm, khung giờ, địa điểm…) — tên theo mã tính năng tương ứng.
     * JwtAuthFilter nạp sẵn vào User để màn Xuất / Nhập Excel ẩn đúng loại dữ liệu mà không cần đọc công ty lazy.
     */
    public java.util.Set<String> inactiveSwitchSet() {
        java.util.Set<String> off = new java.util.HashSet<>();
        if (!kpiEnabled) off.add(com.bosskin.core.CompanyFeatures.KPI);
        if (!pieceEnabled) off.add(com.bosskin.core.CompanyFeatures.PIECE);
        if (!workflowEnabled) off.add(com.bosskin.core.CompanyFeatures.WORKFLOW);
        if (!timeBandEnabled) off.add(com.bosskin.core.CompanyFeatures.TIME_BAND);
        if (!shiftLocationEnabled) off.add(com.bosskin.core.CompanyFeatures.SHIFT_LOCATION);
        if (!shiftRegistrationEnabled) off.add(com.bosskin.core.CompanyFeatures.SHIFT_REGISTRATION);
        return off;
    }

    /** V26: tính năng còn bật cho công ty này. */
    public boolean hasFeature(String feature) {
        return !disabledFeatureSet().contains(feature);
    }

    // "Hiệu lực" = cài đặt đang bật VÀ tính năng của công ty còn bật. Cài đặt của tính năng tắt bị ẩn ở màn Cài đặt nên
    // không được áp lên người dùng (kẹt giá trị cũ không sửa được) và không được hưởng tính năng chưa đăng ký.
    public boolean locationCheckActive() {
        return locationCheckEnabled && hasFeature(com.bosskin.core.CompanyFeatures.ATT_GEOFENCE);
    }

    public boolean deviceBindingActive() {
        return deviceBindingEnabled && hasFeature(com.bosskin.core.CompanyFeatures.ATT_DEVICE);
    }

    public boolean checkInWithoutShiftActive() {
        return checkInWithoutShift && hasFeature(com.bosskin.core.CompanyFeatures.ATT_NOSHIFT);
    }

    public boolean shiftRegistrationActive() {
        return shiftRegistrationEnabled && hasFeature(com.bosskin.core.CompanyFeatures.SHIFT_REGISTRATION);
    }

    /** V55: công tắc công ty + tính năng WORKFLOW (system admin) đều bật. */
    public boolean workflowActive() {
        return workflowEnabled && hasFeature(com.bosskin.core.CompanyFeatures.WORKFLOW);
    }

    /** V65: công tắc công ty + tính năng KPI (system admin) đều bật. */
    public boolean kpiActive() {
        return kpiEnabled && hasFeature(com.bosskin.core.CompanyFeatures.KPI);
    }

    /** V68: công tắc công ty + tính năng PIECE (system admin) đều bật. */
    public boolean pieceActive() {
        return pieceEnabled && hasFeature(com.bosskin.core.CompanyFeatures.PIECE);
    }

    public boolean shiftLocationActive() {
        return shiftLocationEnabled && hasFeature(com.bosskin.core.CompanyFeatures.SHIFT_LOCATION);
    }

    public boolean timeBandActive() {
        return timeBandEnabled && hasFeature(com.bosskin.core.CompanyFeatures.TIME_BAND);
    }

    /** Chế độ duyệt hiệu lực: tính năng duyệt 2 cấp tắt → duyệt theo quyền như thường (tránh đơn kẹt chờ quản lý). */
    public ApprovalMode effectiveApprovalMode() {
        return hasFeature(com.bosskin.core.CompanyFeatures.HR_MANAGER_APPROVAL) ? approvalMode : ApprovalMode.PERMISSION;
    }

    /** V23: cho nhân viên đăng ký lịch làm việc theo đợt (ẩn menu / tab và chặn API khi tắt). */
    @Column(name = "shift_registration_enabled", nullable = false)
    @Builder.Default
    private boolean shiftRegistrationEnabled = false;

    /** V55: bật quy trình tự tạo (mặc định bật; tắt thì ẩn menu và chặn API). */
    @Column(name = "workflow_enabled", nullable = false)
    @Builder.Default
    private boolean workflowEnabled = true;

    /** V65: bật KPI tuỳ biến (mặc định tắt; tắt thì ẩn menu và chặn API, dữ liệu giữ nguyên). */
    @Column(name = "kpi_enabled", nullable = false)
    @Builder.Default
    private boolean kpiEnabled = false;

    /** V68: bật lương theo sản phẩm (mặc định tắt; tắt thì ẩn menu và chặn API, dữ liệu giữ nguyên). */
    @Column(name = "piece_enabled", nullable = false)
    @Builder.Default
    private boolean pieceEnabled = false;

    /** V35: gắn địa điểm làm việc vào phân ca (ẩn menu / tab và chặn API khi tắt). */
    @Column(name = "shift_location_enabled", nullable = false)
    @Builder.Default
    private boolean shiftLocationEnabled = false;

    /** V38: chia giờ công theo khung giờ + đơn giá theo khung ở bậc lương (tính năng TIME_BAND; chỉ Admin bật). */
    @Column(name = "time_band_enabled", nullable = false)
    @Builder.Default
    private boolean timeBandEnabled = false;

    /** Bước L: báo trước hợp đồng sắp hết hạn (ngày). */
    @Column(name = "contract_expiry_warning_days", nullable = false)
    @Builder.Default
    private int contractExpiryWarningDays = 30;

    @Column(name = "payroll_cutoff_day", nullable = false)
    @Builder.Default
    private int payrollCutoffDay = 1;

    /** Vùng lương tối thiểu 1–4 (NĐ 293/2025) — trần đóng BHTN = 20 × lương tối thiểu vùng (V13). */
    @Column(name = "min_wage_region", nullable = false)
    @Builder.Default
    private int minWageRegion = 1;

    /** Bước M — tỷ lệ bảo hiểm công ty đóng. */
    @Column(name = "employer_social_rate", nullable = false, precision = 6, scale = 4)
    @Builder.Default
    private java.math.BigDecimal employerSocialRate = new java.math.BigDecimal("0.1750");

    @Column(name = "employer_health_rate", nullable = false, precision = 6, scale = 4)
    @Builder.Default
    private java.math.BigDecimal employerHealthRate = new java.math.BigDecimal("0.0300");

    @Column(name = "employer_unemployment_rate", nullable = false, precision = 6, scale = 4)
    @Builder.Default
    private java.math.BigDecimal employerUnemploymentRate = new java.math.BigDecimal("0.0100");
}
