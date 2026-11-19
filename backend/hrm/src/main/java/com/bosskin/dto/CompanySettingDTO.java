package com.bosskin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

public class CompanySettingDTO {

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AttendanceSetting {
        private boolean dayNightMode;
        private boolean otEnabled;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime dayStartTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime dayEndTime;
        private boolean locationCheckEnabled;
        private boolean deviceBindingEnabled;
        private boolean checkInWithoutShift;
        private boolean showPunchLocation;
        private boolean punchNoteEnabled;
        private boolean facePunchEnabled;
        private boolean faceRequired;
        private boolean punchPhotoEnabled;
        private int punchPhotoDays;
        private Double faceMatchThreshold;
        private String faceOnMismatch;
        /** V92: kiểm tra IP mạng khi tự chấm công (chỉ gắn cờ) + danh sách IP / CIDR của công ty, mỗi mục một dòng. */
        private boolean ipCheckEnabled;
        private boolean ipCheckEnforced;
        private String allowedIps;
        /** Giờ tối đa của một lượt chấm không theo ca; null = 24. */
        private Double noShiftMaxSessionHours;
        /** Giờ tối đa được tính công của một lượt không theo ca; null = không giới hạn. */
        private Double noShiftMaxCountedHours;
        private Double checkInLatitude;
        private Double checkInLongitude;
        private int checkInRadiusMeters;
        private int checkInBeforeMinutes;
        private int checkInAfterMinutes;
        private int checkOutBeforeMinutes;
        private int checkOutAfterMinutes;
        private Integer checkInToleranceMinutes;
        private Integer checkOutToleranceMinutes;
        private Integer roundingCheckInMinutes;
        private Integer roundingCheckOutMinutes;
        private Integer roundingWorkMinutes;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class LeaveSetting {
        private BigDecimal hoursPerDay;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PayrollSetting {
        private int standardWorkDays;
        private int payrollCutoffDay;
        /** Vùng lương tối thiểu 1–4 (trần BHTN), V13. */
        private int minWageRegion;
        /** Bước J: công chuẩn đếm theo lịch tuần + ngày lễ thay cho số cố định. */
        private boolean standardDaysFromCalendar;
        /** Bước M: tỷ lệ BH công ty đóng, đơn vị % (17.5 = 17,5%). */
        private BigDecimal employerSocialPercent;
        private BigDecimal employerHealthPercent;
        private BigDecimal employerUnemploymentPercent;
    }

    /** V32: tiền tệ và múi giờ của công ty. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RegionalSetting {
        /** Mã ISO 4217 trong core/CompanyCurrency (VND, USD, THB…). */
        private String currencyCode;
        /** Múi giờ IANA, vd. Asia/Ho_Chi_Minh, Asia/Bangkok. */
        private String timezone;
    }

    /** Bước K: ai duyệt đơn nghỉ / sửa công / đổi ca. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ApprovalSetting {
        /** PERMISSION (mặc định: người có quyền duyệt + phạm vi) | MANAGER_THEN_HR. */
        private String mode;
    }

    /** Bước L: báo trước hợp đồng sắp hết hạn. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ContractSetting {
        private int expiryWarningDays;
    }

    /** V23: đăng ký lịch làm việc. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ShiftRegistrationSetting {
        private boolean enabled;
    }

    /** V82: quản lý địa điểm làm việc (menu + danh mục). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class WorkLocationsSetting {
        private boolean enabled;
    }

    /** V35: địa điểm làm việc trong phân ca. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ShiftLocationSetting {
        private boolean enabled;
    }

    /** V38: khung giờ tính công. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TimeBandSetting {
        private boolean enabled;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class WorkflowSetting {
        private boolean enabled;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class KpiSetting {
        private boolean enabled;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PieceSetting {
        private boolean enabled;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Response {
        private AttendanceSetting attendance;
        private LeaveSetting leaves;
        private PayrollSetting payroll;
        private RegionalSetting regional;
        private ApprovalSetting approval;
        private ContractSetting contract;
        private ShiftRegistrationSetting shiftRegistration;
        private ShiftLocationSetting shiftLocation;
        private WorkLocationsSetting workLocations;
        private TimeBandSetting timeBand;
        private WorkflowSetting workflow;
        private KpiSetting kpi;
        /** V68. Không gửi = giữ nguyên; gửi = cần quyền PIECE_MANAGE. */
        private PieceSetting piece;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AttendanceUpsert {
        @NotNull private Boolean dayNightMode;
        @NotNull private Boolean otEnabled;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime dayStartTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime dayEndTime;
        private Boolean locationCheckEnabled;
        private Boolean deviceBindingEnabled;
        private Boolean checkInWithoutShift;
        private Boolean showPunchLocation;
        private Boolean punchNoteEnabled;
        private Boolean facePunchEnabled;
        private Boolean faceRequired;
        private Boolean punchPhotoEnabled;
        private Integer punchPhotoDays;
        private Double faceMatchThreshold;
        private String faceOnMismatch;
        /** V92: null = giữ nguyên; allowedIps rỗng = xoá danh sách. */
        private Boolean ipCheckEnabled;
        private Boolean ipCheckEnforced;
        private String allowedIps;
        /** Gửi kèm {@code noShiftLimitsSet=true} để ghi đè (kể cả null = bỏ giới hạn). */
        private Boolean noShiftLimitsSet;
        private Double noShiftMaxSessionHours;
        private Double noShiftMaxCountedHours;
        private Double checkInLatitude;
        private Double checkInLongitude;
        private Integer checkInRadiusMeters;
        private Integer checkInBeforeMinutes;
        private Integer checkInAfterMinutes;
        private Integer checkOutBeforeMinutes;
        private Integer checkOutAfterMinutes;
        private Integer checkInToleranceMinutes;
        private Integer checkOutToleranceMinutes;
        private Integer roundingCheckInMinutes;
        private Integer roundingCheckOutMinutes;
        private Integer roundingWorkMinutes;
        /** Gửi kèm {@code roundingSet=true} để ghi đè cả ba mức làm tròn (kể cả null = không áp dụng). */
        private Boolean roundingSet;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class LeaveUpsert {
        @NotNull private BigDecimal hoursPerDay;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class PayrollUpsert {
        @NotNull private Integer standardWorkDays;
        @NotNull private Integer payrollCutoffDay;
        /** Không gửi = giữ nguyên. */
        private Integer minWageRegion;
        /** Không gửi = giữ nguyên. */
        private Boolean standardDaysFromCalendar;
        /** Bước M: tỷ lệ BH công ty đóng (%, 0–50). Không gửi = giữ nguyên. */
        private BigDecimal employerSocialPercent;
        private BigDecimal employerHealthPercent;
        private BigDecimal employerUnemploymentPercent;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ApprovalUpsert {
        @NotNull private String mode;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ContractUpsert {
        @NotNull private Integer expiryWarningDays;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class Upsert {
        @Valid @NotNull private AttendanceUpsert attendance;
        @Valid @NotNull private LeaveUpsert leaves;
        @Valid private PayrollUpsert payroll;
        /** Không gửi = giữ nguyên. */
        @Valid private ApprovalUpsert approval;
        /** Không gửi = giữ nguyên. */
        @Valid private ContractUpsert contract;
        /** V23. Không gửi = giữ nguyên. */
        private ShiftRegistrationSetting shiftRegistration;
        /** V35. Không gửi = giữ nguyên. */
        private ShiftLocationSetting shiftLocation;
        /** V82. Không gửi = giữ nguyên. */
        private WorkLocationsSetting workLocations;
        /** V38. Không gửi = giữ nguyên; gửi = cần quyền TIME_BAND_MANAGE. */
        private TimeBandSetting timeBand;
        /** V55. Không gửi = giữ nguyên. */
        private WorkflowSetting workflow;
        private KpiSetting kpi;
        /** V68. Không gửi = giữ nguyên; gửi = cần quyền PIECE_MANAGE. */
        private PieceSetting piece;
        /** V32. Không gửi = giữ nguyên. */
        private RegionalSetting regional;
    }
}
