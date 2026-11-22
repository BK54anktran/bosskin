package com.bosskin.entity.shift;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.location.WorkLocation;


import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "shift_assignments")
@SQLDelete(sql = "UPDATE shift_assignments SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ShiftAssignment {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_id")
    private WorkShift shift;

    // ── Snapshot fields — copied from WorkShift at assign time ───────────────
    @Column(name = "snapshot_name", length = 100)
    private String snapshotName;

    @Column(name = "snapshot_code", length = 20)
    private String snapshotCode;

    @Column(name = "snapshot_start_time")
    private LocalTime snapshotStartTime;

    @Column(name = "snapshot_end_time")
    private LocalTime snapshotEndTime;

    @Column(name = "snapshot_break_start")
    private LocalTime snapshotBreakStart;

    @Column(name = "snapshot_break_end")
    private LocalTime snapshotBreakEnd;

    @Column(name = "snapshot_work_minutes")
    private Integer snapshotWorkMinutes;

    @Column(name = "snapshot_color", length = 7)
    private String snapshotColor;

    @Column(name = "snapshot_shift_type", length = 20)
    private String snapshotShiftType;

    @Column(name = "snapshot_required_minutes")
    private Integer snapshotRequiredMinutes;
    // ─────────────────────────────────────────────────────────────────────────

    /** V35: địa điểm làm việc của phân ca (null = chưa gắn / công ty không dùng). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "work_location_id")
    private WorkLocation workLocation;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(length = 255)
    private String note;

    @Column(name = "custom_start_time")
    private LocalTime customStartTime;

    @Column(name = "custom_end_time")
    private LocalTime customEndTime;

    @Column(name = "custom_break_start")
    private LocalTime customBreakStart;

    @Column(name = "custom_break_end")
    private LocalTime customBreakEnd;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "approved", nullable = false)
    @Builder.Default
    private boolean approved = false;

    @Column(name = "deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Column(name = "check_in_notif_sent_at")
    private LocalDateTime checkInNotifSentAt;

    @Column(name = "check_out_notif_sent_at")
    private LocalDateTime checkOutNotifSentAt;

    /** V41: đã báo quản lý nhân viên vắng (quá giờ vào ca mà chưa check-in) cho phân ca này. */
    @Column(name = "absent_alert_sent_at")
    private LocalDateTime absentAlertSentAt;

    /** V42: đã báo quản lý nhân viên quên check-out cho phân ca này. */
    @Column(name = "missed_checkout_alert_sent_at")
    private LocalDateTime missedCheckoutAlertSentAt;

    @PrePersist
    void prePersist() { createdAt = com.bosskin.core.CompanyZone.now(); }

    public boolean isCustom() {
        return shift == null && customStartTime != null;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    /** Dòng phân ca được dùng lại cho ca / giờ khác (xếp lại sau khi xoá, đổi ca hàng loạt) → nhắc lại theo giờ mới. */
    public void resetReminders() {
        reminderSentAt = null;
        checkInNotifSentAt = null;
        checkOutNotifSentAt = null;
    }

    // ── Giờ hiệu lực của phân ca (A11) ───────────────────────────────────────
    // Ưu tiên: giờ tuỳ chỉnh → ảnh chụp ca lúc phân (snapshot) → ca mẫu hiện tại.
    // Dùng snapshot để sửa ca mẫu không làm đổi hồi tố công các ngày đã phân.

    public LocalTime effectiveStartTime() {
        if (customStartTime != null) return customStartTime;
        if (snapshotStartTime != null) return snapshotStartTime;
        return shift != null ? shift.getStartTime() : null;
    }

    public LocalTime effectiveEndTime() {
        if (customEndTime != null) return customEndTime;
        if (snapshotEndTime != null) return snapshotEndTime;
        return shift != null ? shift.getEndTime() : null;
    }

    public LocalTime effectiveBreakStart() {
        if (customBreakStart != null) return customBreakStart;
        if (snapshotBreakStart != null) return snapshotBreakStart;
        return shift != null ? shift.getBreakStart() : null;
    }

    public LocalTime effectiveBreakEnd() {
        if (customBreakEnd != null) return customBreakEnd;
        if (snapshotBreakEnd != null) return snapshotBreakEnd;
        return shift != null ? shift.getBreakEnd() : null;
    }

    /** Phân ca là ca linh hoạt (không có giờ vào cố định); giờ tuỳ chỉnh và ca cũ chưa có loại coi là cố định. */
    public boolean isFlexible() {
        if (customStartTime != null) return false;
        if (snapshotShiftType != null) return WorkShift.ShiftType.FLEXIBLE.name().equals(snapshotShiftType);
        return shift != null && shift.isFlexible();
    }

    /** Số phút phải làm nếu phân ca là ca linh hoạt; null nếu ca cố định / giờ tuỳ chỉnh (Mốc 2b). */
    public Integer flexibleRequiredMinutes() {
        if (customStartTime != null) return null;
        if (snapshotShiftType != null) {
            return WorkShift.ShiftType.FLEXIBLE.name().equals(snapshotShiftType) ? snapshotRequiredMinutes : null;
        }
        return shift != null && shift.isFlexible() ? shift.getRequiredMinutes() : null;
    }

}
