package com.bosskin.entity.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Cài đặt thông báo chấm công / ca của tài khoản (nhắc ca, nhắc check-in / check-out, báo đi trễ / về sớm / vắng / quên check-out cho quản lý).
 * Cùng bảng {@code users} với {@link User} của lõi nhưng CHỈ map các cột của nhân sự (không giao với cột của lõi) — lõi không biết các cột này.
 * Dòng luôn đã có (do lõi tạo tài khoản; cột có DEFAULT trong CSDL); entity này chỉ đọc / sửa, không tạo dòng.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class HrmUserPrefs {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "shift_reminder_minutes")
    private Integer shiftReminderMinutes;

    @Column(name = "check_in_out_notif_minutes")
    private Integer checkInOutNotifMinutes;

    /** Quản lý: nhận báo khi nhân viên mình quản lý trực tiếp chấm công trễ (V33). */
    @Column(name = "notif_late_alert", nullable = false)
    private boolean notifLateAlert = false;

    /** Quản lý: nhận báo khi nhân viên mình quản lý trực tiếp check-out sớm hơn giờ kết thúc ca (V33). */
    @Column(name = "notif_early_leave_alert", nullable = false)
    private boolean notifEarlyLeaveAlert = false;

    /** Quản lý: nhận báo mỗi lần nhân viên mình quản lý trực tiếp check-in (V105). */
    @Column(name = "notif_check_in_alert", nullable = false)
    private boolean notifCheckInAlert = false;

    /** Quản lý: nhận báo mỗi lần nhân viên mình quản lý trực tiếp check-out (V105). */
    @Column(name = "notif_check_out_alert", nullable = false)
    private boolean notifCheckOutAlert = false;

    /** Quản lý: nhận báo khi nhân viên mình quản lý trực tiếp vắng — quá giờ vào ca {@link #notifAbsentMinutes} phút mà chưa check-in (V41). */
    @Column(name = "notif_absent_alert", nullable = false)
    private boolean notifAbsentAlert = false;

    /** Số phút chờ sau giờ vào ca trước khi báo vắng (5–120); null = {@link #DEFAULT_ABSENT_MINUTES}. */
    @Column(name = "notif_absent_minutes")
    private Integer notifAbsentMinutes;

    public static final int DEFAULT_ABSENT_MINUTES = 15;
    public static final int MIN_ABSENT_MINUTES = 5;
    public static final int MAX_ABSENT_MINUTES = 120;

    public int effectiveAbsentMinutes() {
        return notifAbsentMinutes != null ? notifAbsentMinutes : DEFAULT_ABSENT_MINUTES;
    }

    /** Quản lý: nhận báo khi nhân viên mình quản lý trực tiếp quên check-out — quá giờ ra ca {@link #notifMissedCheckoutMinutes} phút mà chưa check-out (V42). */
    @Column(name = "notif_missed_checkout_alert", nullable = false)
    private boolean notifMissedCheckoutAlert = false;

    /** Số phút chờ sau giờ ra ca trước khi báo quên check-out (5–120); null = {@link #DEFAULT_ABSENT_MINUTES}. */
    @Column(name = "notif_missed_checkout_minutes")
    private Integer notifMissedCheckoutMinutes;

    public int effectiveMissedCheckoutMinutes() {
        return notifMissedCheckoutMinutes != null ? notifMissedCheckoutMinutes : DEFAULT_ABSENT_MINUTES;
    }
}
