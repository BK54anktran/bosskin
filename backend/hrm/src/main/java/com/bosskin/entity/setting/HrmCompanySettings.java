package com.bosskin.entity.setting;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Cài đặt của công ty thuộc nhân sự: chấm công, làm tròn, vị trí, ca không xếp ca, kỳ lương, bảo hiểm công ty đóng, cảnh báo hợp đồng
 * và các công tắc KPI / sản phẩm / quy trình / khung giờ / địa điểm / đăng ký lịch. Cùng bảng {@code companies} với {@code Company} của lõi
 * nhưng CHỈ map cột của nhân sự (không giao cột với lõi) — lõi không biết các cột này. Dòng luôn đã có (lõi tạo công ty; mọi cột có DEFAULT
 * trong CSDL, khớp giá trị mặc định ở đây — kiểm bằng {@code tools/ops/check_db_defaults.py}); entity này chỉ đọc / sửa, không tạo dòng.
 */
@Entity
@Table(name = "companies")
@Getter
@Setter
@NoArgsConstructor
public class HrmCompanySettings {

    @Id
    @Column(name = "id")
    private Long id;

    /** Bước K: chế độ duyệt đơn nghỉ / sửa giờ / đổi ca. */
    public enum ApprovalMode { PERMISSION, MANAGER_THEN_HR }

    @Column(name = "day_start_time", nullable = false)
    private LocalTime dayStartTime = LocalTime.of(6, 0);

    @Column(name = "day_end_time", nullable = false)
    private LocalTime dayEndTime = LocalTime.of(22, 0);

    @Column(name = "self_attendance_enabled", nullable = false)
    private boolean selfAttendanceEnabled = true;

    @Column(name = "attendance_day_night_mode", nullable = false)
    private boolean attendanceDayNightMode = false;

    @Column(name = "attendance_ot_enabled", nullable = false)
    private boolean attendanceOtEnabled = true;

    @Column(name = "leave_hours_per_day", nullable = false, precision = 10, scale = 2)
    private BigDecimal leaveHoursPerDay = BigDecimal.valueOf(8);

    @Column(name = "location_check_enabled", nullable = false)
    private boolean locationCheckEnabled = false;

    /** Chỉ cho tự chấm công trên thiết bị đã gắn với nhân viên (V6). */
    @Column(name = "device_binding_enabled", nullable = false)
    private boolean deviceBindingEnabled = false;

    /** V25: ngày không được xếp ca vẫn được chấm vào / ra (công không gắn ca, tính giờ theo giờ thực tế). */
    @Column(name = "check_in_without_shift", nullable = false)
    private boolean checkInWithoutShift = false;

    /** V121: sai số GPS tối đa (mét) mà tự chấm công chấp nhận khi có kiểm vị trí (50–1000). */
    @Column(name = "gps_max_accuracy_meters", nullable = false)
    private int gpsMaxAccuracyMeters = 150;

    /** V120: bật nút "Đánh dấu có mặt" ở Chấm công (không cần ca, không cần giờ vào / ra; tính 1 ngày công, giờ công 0). */
    @Column(name = "manual_present_enabled", nullable = false)
    private boolean manualPresentEnabled = false;

    /** V45: hiện ghim vị trí lúc tự chấm ở bảng công / theo ngày của quản lý; tắt thì API không trả toạ độ. */
    @Column(name = "show_punch_location", nullable = false)
    private boolean showPunchLocation = true;

    /** V50: cho nhân viên nhập ghi chú lúc chấm vào / ra; tắt thì ẩn ô ghi chú + tab "Ghi chú", API bỏ qua ghi chú gửi lên. */
    @Column(name = "punch_note_enabled", nullable = false)
    private boolean punchNoteEnabled = true;

    /** V89: chấm công bằng khuôn mặt (mặc định tắt). */
    @Column(name = "face_punch_enabled", nullable = false)
    private boolean facePunchEnabled = false;

    /** V91: lưu ảnh chụp lúc chấm công khuôn mặt (mặc định tắt). */
    @Column(name = "punch_photo_enabled", nullable = false)
    private boolean punchPhotoEnabled = false;

    /** V91: số ngày giữ ảnh chấm công, quá hạn tự xoá (7–365). */
    @Column(name = "punch_photo_days", nullable = false)
    private int punchPhotoDays = 90;

    /** V90: bắt buộc có mẫu khuôn mặt mới tự chấm công được (mặc định không). */
    @Column(name = "face_required", nullable = false)
    private boolean faceRequired = false;

    /** V89: khoảng cách Euclid tối đa coi là khớp (0,30–0,80). */
    @Column(name = "face_match_threshold", nullable = false, precision = 4, scale = 3)
    private java.math.BigDecimal faceMatchThreshold = new java.math.BigDecimal("0.500");

    /** V89: FLAG = cho chấm nhưng gắn cờ; BLOCK = chặn. */
    @Column(name = "face_on_mismatch", nullable = false, length = 10)
    private String faceOnMismatch = "FLAG";

    /** V92: kiểm tra IP mạng khi tự chấm công, chỉ gắn cờ (mặc định tắt). */
    @Column(name = "ip_check_enabled", nullable = false)
    private boolean ipCheckEnabled = false;

    /** V94: bật = chấm công từ IP ngoài danh sách bị từ chối (tắt = chỉ gắn cờ). */
    @Column(name = "ip_check_enforced", nullable = false)
    private boolean ipCheckEnforced = false;

    /** V92: danh sách IP / CIDR được phép của công ty, mỗi mục một dòng (NULL = chưa khai báo). */
    @Column(name = "allowed_ips")
    private String allowedIps;

    /** V34: quá số phút này từ lúc chấm vào không theo ca thì không chấm ra được nữa (NULL = 24 giờ). */
    @Column(name = "no_shift_max_session_minutes")
    private Integer noShiftMaxSessionMinutes;

    /** V34: tối đa số phút được tính công của một lượt không theo ca (NULL = không giới hạn). */
    @Column(name = "no_shift_max_counted_minutes")
    private Integer noShiftMaxCountedMinutes;

    @Column(name = "check_in_latitude")
    private Double checkInLatitude;

    @Column(name = "check_in_longitude")
    private Double checkInLongitude;

    @Column(name = "check_in_radius_meters", nullable = false)
    private int checkInRadiusMeters = 100;

    @Column(name = "check_in_before_minutes", nullable = false)
    private int checkInBeforeMinutes = 30;

    @Column(name = "check_in_after_minutes", nullable = false)
    private int checkInAfterMinutes = 30;

    @Column(name = "check_out_before_minutes", nullable = false)
    private int checkOutBeforeMinutes = 30;

    @Column(name = "check_out_after_minutes", nullable = false)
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
    private int standardWorkDays = 22;

    /** Bước J: true = công chuẩn kỳ lương đếm theo lịch tuần + ngày lễ; false = số cố định standardWorkDays. */
    @Column(name = "standard_days_from_calendar", nullable = false)
    private boolean standardDaysFromCalendar = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_mode", nullable = false, length = 20)
    private ApprovalMode approvalMode = ApprovalMode.PERMISSION;

    /** V23: cho nhân viên đăng ký lịch làm việc theo đợt (ẩn menu / tab và chặn API khi tắt). */
    @Column(name = "shift_registration_enabled", nullable = false)
    private boolean shiftRegistrationEnabled = false;

    /** V55: bật quy trình tự tạo (mặc định bật; tắt thì ẩn menu và chặn API). */
    @Column(name = "workflow_enabled", nullable = false)
    private boolean workflowEnabled = true;

    /** V65: bật KPI tuỳ biến (mặc định tắt; tắt thì ẩn menu và chặn API, dữ liệu giữ nguyên). */
    @Column(name = "kpi_enabled", nullable = false)
    private boolean kpiEnabled = false;

    /** V68: bật lương theo sản phẩm (mặc định tắt; tắt thì ẩn menu và chặn API, dữ liệu giữ nguyên). */
    @Column(name = "piece_enabled", nullable = false)
    private boolean pieceEnabled = false;

    /** V82: quản lý địa điểm làm việc (menu + danh mục địa điểm, đánh dấu địa điểm đã lưu lúc chấm công). */
    @Column(name = "work_locations_enabled", nullable = false)
    private boolean workLocationsEnabled = false;

    /** V35: gắn địa điểm làm việc vào phân ca (chỉ có hiệu lực khi đã bật quản lý địa điểm). */
    @Column(name = "shift_location_enabled", nullable = false)
    private boolean shiftLocationEnabled = false;

    /** Bước L: báo trước hợp đồng sắp hết hạn (ngày). */
    @Column(name = "contract_expiry_warning_days", nullable = false)
    private int contractExpiryWarningDays = 30;

    @Column(name = "payroll_cutoff_day", nullable = false)
    private int payrollCutoffDay = 1;

    /** Vùng lương tối thiểu 1–4 (NĐ 293/2025) — trần đóng BHTN = 20 × lương tối thiểu vùng (V13). */
    @Column(name = "min_wage_region", nullable = false)
    private int minWageRegion = 1;

    /** Bước M — tỷ lệ bảo hiểm công ty đóng. */
    @Column(name = "employer_social_rate", nullable = false, precision = 6, scale = 4)
    private java.math.BigDecimal employerSocialRate = new java.math.BigDecimal("0.1750");

    @Column(name = "employer_health_rate", nullable = false, precision = 6, scale = 4)
    private java.math.BigDecimal employerHealthRate = new java.math.BigDecimal("0.0300");

    @Column(name = "employer_unemployment_rate", nullable = false, precision = 6, scale = 4)
    private java.math.BigDecimal employerUnemploymentRate = new java.math.BigDecimal("0.0100");
}
