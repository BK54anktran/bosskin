package com.bosskin.entity.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Thuộc tính chấm công của phòng ban (vị trí, dung sai, làm tròn, lịch làm việc). Cùng bảng {@code departments} với {@code Department}
 * của lõi nhưng CHỈ map cột của nhân sự; dòng luôn đã có (lõi tạo phòng ban, cột có DEFAULT trong CSDL) — entity này chỉ đọc / sửa.
 */
@Entity
@Table(name = "departments")
@Getter
@Setter
@NoArgsConstructor
public class HrmDepartmentSettings {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "check_in_latitude")
    private Double checkInLatitude;

    @Column(name = "check_in_longitude")
    private Double checkInLongitude;

    @Column(name = "check_in_radius_meters", nullable = false)
    private int checkInRadiusMeters = 100;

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

    /** V92: danh sách IP / CIDR được phép của phòng, mỗi mục một dòng; NULL = lấy của phòng cha → công ty. */
    @Column(name = "allowed_ips")
    private String allowedIps;

    /** Bước J: lịch làm việc tuần riêng của phòng; null = theo phòng cha → lịch mặc định công ty. */
    @Column(name = "work_calendar_id")
    private Long workCalendarId;
}
