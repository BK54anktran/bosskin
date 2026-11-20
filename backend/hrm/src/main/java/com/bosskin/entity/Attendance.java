package com.bosskin.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
// Unique thật nằm ở DB: uq_attendance_slot(employee_id, date, slot_key) — xem V1__baseline.sql
@Table(name = "attendances")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Attendance extends BaseEntity {

    public enum Status { PRESENT, ABSENT, LATE, HALF_DAY, LEAVE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "company", "position", "department"})
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_assignment_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private ShiftAssignment shiftAssignment;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "check_in")
    private LocalDateTime checkIn;

    @Column(name = "check_out")
    private LocalDateTime checkOut;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private Status status;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Column(name = "approved", nullable = false)
    @Builder.Default
    private boolean approved = false;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private User approvedBy;

    @Column(name = "snap_actual_hours")
    private Double snapActualHours;

    @Column(name = "snap_day_hours")
    private Double snapDayHours;

    @Column(name = "snap_day_ot")
    private Double snapDayOt;

    @Column(name = "snap_night_hours")
    private Double snapNightHours;

    @Column(name = "snap_night_ot")
    private Double snapNightOt;

    /** V38: giờ theo khung giờ công lúc duyệt, phút: {"CODE":{"m":thường,"ot":tăng ca}}; NULL = không có (tính năng tắt lúc duyệt / công cũ). */
    @Column(name = "snap_band_hours", columnDefinition = "text")
    private String snapBandHours;

    /**
     * V95: phút làm việc theo TỪNG Ô 1 GIỜ lúc duyệt: {"<giờ>":{"m":thường,"ot":tăng ca}}; giờ = số giờ kể từ 00:00 ngày công
     * (25 = 01–02h ngày hôm sau, âm = trước 00:00), "x" = có phút nhưng không biết giờ nào. NULL = chưa có (công cũ chưa bù).
     * Không phụ thuộc cấu hình khung giờ nên sửa khung / giá không phải tính lại công.
     */
    @Column(name = "snap_hour_minutes", columnDefinition = "text")
    private String snapHourMinutes;

    @Column(name = "work_flags", length = 120)
    private String workFlags;

    // ── Admin override fields ─────────────────────────────────────────────────
    /** Giờ vào / ra sửa tay: ngày giờ đầy đủ (V27) — ngày chọn theo {@link com.bosskin.core.AttendanceTimes}. */
    @Column(name = "override_check_in")
    private LocalDateTime overrideCheckInAt;

    @Column(name = "override_check_out")
    private LocalDateTime overrideCheckOutAt;

    // Giao diện HH:mm cho code cũ (Excel, Tổng quan, DTO…): đọc trả giờ trong ngày, ghi tự chọn ngày theo ngày công + ca + giờ thật.

    public LocalTime getOverrideCheckIn() {
        return overrideCheckInAt != null ? overrideCheckInAt.toLocalTime() : null;
    }

    public LocalTime getOverrideCheckOut() {
        return overrideCheckOutAt != null ? overrideCheckOutAt.toLocalTime() : null;
    }

    public void setOverrideCheckIn(LocalTime time) {
        overrideCheckInAt = time == null ? null
            : com.bosskin.core.AttendanceTimes.resolveIn(date, time, overrideShiftStart());
    }

    /** Đặt sau giờ vào (nếu cần đặt cả hai thì gọi {@link #setOverrideTimes}): giờ ra tính theo giờ vào sửa tay, không có thì giờ vào thật. */
    public void setOverrideCheckOut(LocalTime time) {
        overrideCheckOutAt = time == null ? null
            : com.bosskin.core.AttendanceTimes.resolveOut(date, time,
                overrideCheckInAt != null ? overrideCheckInAt : checkIn, overrideShiftStart(), overrideShiftEnd());
    }

    public void setOverrideTimes(LocalTime in, LocalTime out) {
        setOverrideCheckIn(in);
        setOverrideCheckOut(out);
    }

    /** Khoảng vào → ra (sửa tay hoặc giờ thật) phải dương và dưới 24 giờ. */
    public boolean overrideSpanValid() {
        return com.bosskin.core.AttendanceTimes.validSpan(
            overrideCheckInAt != null ? overrideCheckInAt : checkIn,
            overrideCheckOutAt != null ? overrideCheckOutAt : checkOut);
    }

    /**
     * Bản ghi sửa tay tạo từ bảng công thường chưa gắn ca dù ngày đó nhân viên có đúng một ca; người gọi đặt "gợi ý ca" này trước khi
     * đặt giờ để chọn ngày đúng (vd. ca đêm đến muộn 00:30 → hôm sau). Chỉ dùng lúc đặt giờ, không lưu.
     */
    public void setShiftHint(LocalTime start, LocalTime end) {
        this.shiftHintStart = start;
        this.shiftHintEnd = end;
    }

    @Transient
    private LocalTime shiftHintStart;
    @Transient
    private LocalTime shiftHintEnd;

    private LocalTime overrideShiftStart() {
        return shiftAssignment != null ? shiftAssignment.effectiveStartTime() : shiftHintStart;
    }

    private LocalTime overrideShiftEnd() {
        return shiftAssignment != null ? shiftAssignment.effectiveEndTime() : shiftHintEnd;
    }

    @Column(name = "override_break_minutes")
    private Integer overrideBreakMinutes;

    @Column(name = "override_ot_day_minutes")
    private Integer overrideOtDayMinutes;

    @Column(name = "override_ot_night_minutes")
    private Integer overrideOtNightMinutes;

    @Column(name = "override_note", length = 255)
    private String overrideNote;
    // ─────────────────────────────────────────────────────────────────────────

    /** Thứ tự lượt vào / ra của các dòng công không gắn ca trong ngày (0, 1, 2…); dòng gắn ca luôn 0. */
    @Column(name = "punch_no", nullable = false)
    @Builder.Default
    private int punchNo = 0;

    @Column(name = "deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deleted_by_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private User deletedBy;

    @Column(name = "check_in_latitude")
    private Double checkInLatitude;

    @Column(name = "check_in_longitude")
    private Double checkInLongitude;

    @Column(name = "check_out_latitude")
    private Double checkOutLatitude;

    @Column(name = "check_out_longitude")
    private Double checkOutLongitude;

    /** V81: địa điểm làm việc đã lưu mà toạ độ lúc tự chấm vào / ra nằm trong bán kính (gần nhất nếu nhiều vòng chồng nhau); null = không rơi vào địa điểm nào. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "check_in_location_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private WorkLocation checkInLocation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "check_out_location_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private WorkLocation checkOutLocation;

    /** Ghi chú nhân viên nhập lúc tự chấm vào / ra (V37). */
    @Column(name = "check_in_note", length = 255)
    private String checkInNote;

    /** V91: khoá tệp ảnh chụp lúc chấm vào / ra (kho tệp riêng tư; NULL = không có / đã quá hạn bị xoá). */
    @Column(name = "check_in_photo_key", length = 255)
    private String checkInPhotoKey;
    @Column(name = "check_out_photo_key", length = 255)
    private String checkOutPhotoKey;

    /** V89: kết quả so khớp khuôn mặt lúc chấm vào / ra (MATCH | MISMATCH | NO_TEMPLATE; NULL = không áp dụng). */
    @Column(name = "check_in_face_result", length = 12)
    private String checkInFaceResult;
    @Column(name = "check_in_face_distance", precision = 5, scale = 3)
    private java.math.BigDecimal checkInFaceDistance;
    @Column(name = "check_out_face_result", length = 12)
    private String checkOutFaceResult;
    @Column(name = "check_out_face_distance", precision = 5, scale = 3)
    private java.math.BigDecimal checkOutFaceDistance;

    /** V92: IP máy gọi lúc tự chấm + kết quả so với danh sách IP được phép (MATCH | MISMATCH; NULL = không áp dụng). Chỉ gắn cờ, không chặn. */
    @Column(name = "check_in_ip", length = 45)
    private String checkInIp;
    @Column(name = "check_in_ip_result", length = 10)
    private String checkInIpResult;
    @Column(name = "check_out_ip", length = 45)
    private String checkOutIp;
    @Column(name = "check_out_ip_result", length = 10)
    private String checkOutIpResult;

    @Column(name = "check_out_note", length = 255)
    private String checkOutNote;

    private static final com.fasterxml.jackson.databind.ObjectMapper BAND_JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    /** Giờ theo khung đã lưu: mã khung → {phút thường, phút tăng ca}; rỗng nếu chưa có / hỏng. */
    public java.util.Map<String, int[]> readBandMinutes() {
        java.util.Map<String, int[]> out = new java.util.LinkedHashMap<>();
        if (snapBandHours == null || snapBandHours.isBlank()) return out;
        try {
            var root = BAND_JSON.readTree(snapBandHours);
            root.fields().forEachRemaining(e ->
                out.put(e.getKey(), new int[]{e.getValue().path("m").asInt(0), e.getValue().path("ot").asInt(0)}));
        } catch (Exception ignored) {
            out.clear();
        }
        return out;
    }

    /** Phút theo ô giờ đã lưu: khoá ô ("12", "25", "x") → {phút thường, phút tăng ca}; rỗng nếu chưa có / hỏng. */
    public java.util.Map<String, int[]> readHourMinutes() {
        return parseMinutes(snapHourMinutes);
    }

    public void writeHourMinutes(java.util.Map<String, int[]> minutes) {
        snapHourMinutes = toMinutesJson(minutes);
    }

    private static java.util.Map<String, int[]> parseMinutes(String json) {
        java.util.Map<String, int[]> out = new java.util.LinkedHashMap<>();
        if (json == null || json.isBlank()) return out;
        try {
            BAND_JSON.readTree(json).fields().forEachRemaining(e ->
                out.put(e.getKey(), new int[]{e.getValue().path("m").asInt(0), e.getValue().path("ot").asInt(0)}));
        } catch (Exception ignored) {
            out.clear();
        }
        return out;
    }

    private static String toMinutesJson(java.util.Map<String, int[]> minutes) {
        if (minutes == null || minutes.isEmpty()) return null;
        var root = BAND_JSON.createObjectNode();
        minutes.forEach((code, m) -> root.putObject(code).put("m", m[0]).put("ot", m[1]));
        return root.toString();
    }

    /** Lưu giờ theo khung (null / rỗng → xoá). */
    public void writeBandMinutes(java.util.Map<String, int[]> minutes) {
        if (minutes == null || minutes.isEmpty()) { snapBandHours = null; return; }
        var root = BAND_JSON.createObjectNode();
        minutes.forEach((code, m) -> root.putObject(code).put("m", m[0]).put("ot", m[1]));
        snapBandHours = root.toString();
    }
}
