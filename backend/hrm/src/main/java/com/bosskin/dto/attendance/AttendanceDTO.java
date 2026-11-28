package com.bosskin.dto.attendance;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.attendance.AttendanceRequest;
import com.bosskin.entity.leave.LeaveRequest;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class AttendanceDTO {

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Response {
        private Long id;
        private Long employeeId;
        private String employeeCode;
        private String employeeFullName;
        private Long departmentId;
        private String departmentName;
        private LocalDate date;
        private LocalDateTime checkIn;
        private LocalDateTime checkOut;
        private Attendance.Status status;
        private String note;
        private boolean approved;
        /** Toạ độ lúc chấm vào / ra — chỉ điền ở lịch sử của chính mình ({@link #fromSelf}), các màn của quản lý không trả. */
        private Double checkInLatitude;
        private Double checkInLongitude;
        private Double checkOutLatitude;
        private Double checkOutLongitude;
        /** V81: tên / mã địa điểm đã lưu mà vị trí lúc tự chấm vào / ra nằm trong bán kính (null = không rơi vào địa điểm nào). */
        private String checkInSavedLocationName;
        private String checkInSavedLocationCode;
        private String checkOutSavedLocationName;
        private String checkOutSavedLocationCode;
        /** Ghi chú lúc chấm vào / ra (V37). */
        private String checkInNote;
        private String checkOutNote;
        /** Kết quả so khớp khuôn mặt (V89): MATCH | MISMATCH | NO_TEMPLATE; null = không áp dụng. */
        private String checkInFaceResult;
        private String checkOutFaceResult;
        /** V92: IP máy gọi lúc tự chấm + kết quả so với danh sách IP được phép (MATCH | MISMATCH; null = không áp dụng). */
        private String checkInIp;
        private String checkInIpResult;
        private String checkOutIp;
        private String checkOutIpResult;
        /** V91: lượt chấm có ảnh chụp (xem bằng GET /face/photos/{id}); khoá tệp không bao giờ trả ra. */
        private boolean checkInHasPhoto;
        private boolean checkOutHasPhoto;

        /** Công ty tắt "Quản lý địa điểm": bỏ tên địa điểm đã đánh dấu (còn toạ độ). */
        public void clearSavedLocation() {
            checkInSavedLocationName = null;
            checkInSavedLocationCode = null;
            checkOutSavedLocationName = null;
            checkOutSavedLocationCode = null;
        }

        public static Response fromSelf(Attendance a) {
            Response r = from(a);
            r.checkInLatitude = a.getCheckInLatitude();
            r.checkInLongitude = a.getCheckInLongitude();
            r.checkOutLatitude = a.getCheckOutLatitude();
            r.checkOutLongitude = a.getCheckOutLongitude();
            if (a.getCheckInLocation() != null) {
                r.checkInSavedLocationName = a.getCheckInLocation().getName();
                r.checkInSavedLocationCode = a.getCheckInLocation().getCode();
            }
            if (a.getCheckOutLocation() != null) {
                r.checkOutSavedLocationName = a.getCheckOutLocation().getName();
                r.checkOutSavedLocationCode = a.getCheckOutLocation().getCode();
            }
            return r;
        }

        public static Response from(Attendance a) {
            var employee = a.getEmployee();
            var department = employee != null ? employee.getDepartment() : null;
            return Response.builder()
                .id(a.getId())
                .employeeId(employee != null ? employee.getId() : null)
                .employeeCode(employee != null ? employee.getEmployeeCode() : null)
                .employeeFullName(employee != null ? employee.getFullName() : null)
                .departmentId(department != null ? department.getId() : null)
                .departmentName(department != null ? department.getName() : null)
                .date(a.getDate())
                .checkIn(a.getCheckIn())
                .checkOut(a.getCheckOut())
                .status(a.getStatus())
                .note(a.getNote())
                .approved(a.isApproved())
                .checkInNote(a.getCheckInNote())
                .checkOutNote(a.getCheckOutNote())
                .checkInFaceResult(a.getCheckInFaceResult())
                .checkOutFaceResult(a.getCheckOutFaceResult())
                .checkInIp(a.getCheckInIp())
                .checkInIpResult(a.getCheckInIpResult())
                .checkOutIp(a.getCheckOutIp())
                .checkOutIpResult(a.getCheckOutIpResult())
                .checkInHasPhoto(a.getCheckInPhotoKey() != null)
                .checkOutHasPhoto(a.getCheckOutPhotoKey() != null)
                .build();
        }
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ShiftSlot {
        private Long shiftAssignmentId;
        private String shiftName;
        private String shiftColor;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime shiftStart;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime shiftEnd;
        private int breakMinutes;

        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkIn;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkOut;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkInRaw;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkOutRaw;
        private boolean checkInRounded;
        private boolean checkOutRounded;
        private Attendance.Status status;

        @JsonFormat(pattern = "HH:mm")
        private LocalTime requestedCheckIn;
        private AttendanceRequest.Status requestedCheckInStatus;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime requestedCheckOut;
        private AttendanceRequest.Status requestedCheckOutStatus;
        private Integer requestedOvertimeMinutes;
        private AttendanceRequest.OvertimeScope requestedOvertimeScope;
        private AttendanceRequest.OvertimePeriod requestedOvertimePeriod;
        private AttendanceRequest.Status requestedOvertimeStatus;

        private double actualHours;
        private double regularDayHours;
        private double otDayHours;
        private double regularNightHours;
        private double otNightHours;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TimesheetRow {
        private LocalDate date;
        private String dayLabel;   // T2..CN
        /** Ngày nghỉ theo lịch làm việc của phòng hoặc ngày lễ (bước J). */
        private boolean weekend;
        /** Tên ngày lễ / nghỉ bù / làm bù nếu có (bước J). */
        private String holidayName;

        // Shift
        private Long shiftAssignmentId;
        private String shiftName;
        private String shiftColor;
        /** V35: địa điểm làm việc của phân ca (null = chưa gắn). */
        private String workLocationName;
        private String workLocationCode;
        private String workLocationColor;
        private String workLocationAddress;
        private Double workLocationLatitude;
        private Double workLocationLongitude;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime shiftStart;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime shiftEnd;
        private int breakMinutes;

        /** Ghi chú nhân viên nhập lúc tự chấm vào / ra (V37). */
        private String checkInNote;
        private String checkOutNote;
        /** Kết quả so khớp khuôn mặt (V89): MATCH | MISMATCH | NO_TEMPLATE; null = không áp dụng. */
        private String checkInFaceResult;
        private String checkOutFaceResult;
        /** V92: IP máy gọi lúc tự chấm + kết quả so với danh sách IP được phép (MATCH | MISMATCH; null = không áp dụng). */
        private String checkInIp;
        private String checkInIpResult;
        private String checkOutIp;
        private String checkOutIpResult;
        /** V91: lượt chấm có ảnh chụp (xem bằng GET /face/photos/{id}); khoá tệp không bao giờ trả ra. */
        private boolean checkInHasPhoto;
        private boolean checkOutHasPhoto;
        /** Toạ độ lúc nhân viên tự chấm vào / ra (null = chấm tay / không có vị trí). */
        private Double checkInLatitude;
        private Double checkInLongitude;
        private Double checkOutLatitude;
        private Double checkOutLongitude;
        /** V81: tên / mã địa điểm đã lưu mà vị trí lúc tự chấm vào / ra nằm trong bán kính (null = không rơi vào địa điểm nào). */
        private String checkInSavedLocationName;
        private String checkInSavedLocationCode;
        private String checkOutSavedLocationName;
        private String checkOutSavedLocationCode;

        // Actual attendance
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkIn;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkOut;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkInRaw;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkOutRaw;
        private boolean checkInRounded;
        private boolean checkOutRounded;
        private Attendance.Status status;

        @JsonFormat(pattern = "HH:mm")
        private LocalTime requestedCheckIn;
        private AttendanceRequest.Status requestedCheckInStatus;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime requestedCheckOut;
        private AttendanceRequest.Status requestedCheckOutStatus;
        private Integer requestedOvertimeMinutes;
        private AttendanceRequest.OvertimeScope requestedOvertimeScope;
        private AttendanceRequest.OvertimePeriod requestedOvertimePeriod;
        private AttendanceRequest.Status requestedOvertimeStatus;
        private List<AttendanceRequestDTO.Response> requests;
        private List<ShiftSlot> slots;

        // Attendance record ID (null if no record for this day)
        private Long attendanceId;
        private boolean approved;
        /** V120: dòng "đánh dấu có mặt" (không ca, không giờ). */
        private boolean manualPresent;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
        private LocalDateTime approvedAt;
        private String approvedByName;
        private String workFlags; // comma-separated: EARLY_IN,LATE_IN,EARLY_OUT,LATE_OUT,ON_TIME,OVERTIME,LEAVE

        // Computed hours
        private double actualHours;
        private double totalHours;
        private double regularDayHours;
        private double otDayHours;
        private double regularNightHours;
        private double otNightHours;

        // Leave info (approved leave for this day/slot)
        private Long leaveRequestId;
        private String leaveCode;
        private String leaveMode;   // DAY_RANGE or HOUR_RANGE
        private LeaveRequest.Status leaveStatus;
        private Boolean leaveApplied;
        private String leaveProcessedByName;
        private LocalDateTime leaveProcessedAt;
        private LocalDateTime leaveCreatedAt;
        private BigDecimal leaveAmount;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime leaveFromTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime leaveToTime;

        // Admin override
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime overrideCheckIn;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime overrideCheckOut;
        private Integer overrideBreakMinutes;
        private Integer overrideOtDayMinutes;
        private Integer overrideOtNightMinutes;
        private String overrideNote;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DayViewRow {
        private Long employeeId;
        private String employeeCode;
        private String employeeFullName;
        private Long departmentId;
        private String departmentName;
        private LocalDate date;
        private String dayLabel;   // T2..CN
        /** Ngày nghỉ theo lịch làm việc của phòng hoặc ngày lễ (bước J). */
        private boolean weekend;
        /** Tên ngày lễ / nghỉ bù / làm bù nếu có (bước J). */
        private String holidayName;

        // Shift
        private Long shiftAssignmentId;
        private String shiftName;
        private String shiftColor;
        /** V35: địa điểm làm việc của phân ca (null = chưa gắn). */
        private String workLocationName;
        private String workLocationCode;
        private String workLocationColor;
        private String workLocationAddress;
        private Double workLocationLatitude;
        private Double workLocationLongitude;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime shiftStart;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime shiftEnd;
        private int breakMinutes;

        /** Ghi chú nhân viên nhập lúc tự chấm vào / ra (V37). */
        private String checkInNote;
        private String checkOutNote;
        /** Kết quả so khớp khuôn mặt (V89): MATCH | MISMATCH | NO_TEMPLATE; null = không áp dụng. */
        private String checkInFaceResult;
        private String checkOutFaceResult;
        /** V92: IP máy gọi lúc tự chấm + kết quả so với danh sách IP được phép (MATCH | MISMATCH; null = không áp dụng). */
        private String checkInIp;
        private String checkInIpResult;
        private String checkOutIp;
        private String checkOutIpResult;
        /** V91: lượt chấm có ảnh chụp (xem bằng GET /face/photos/{id}); khoá tệp không bao giờ trả ra. */
        private boolean checkInHasPhoto;
        private boolean checkOutHasPhoto;
        /** Toạ độ lúc nhân viên tự chấm vào / ra (null = chấm tay / không có vị trí). */
        private Double checkInLatitude;
        private Double checkInLongitude;
        private Double checkOutLatitude;
        private Double checkOutLongitude;
        /** V81: tên / mã địa điểm đã lưu mà vị trí lúc tự chấm vào / ra nằm trong bán kính (null = không rơi vào địa điểm nào). */
        private String checkInSavedLocationName;
        private String checkInSavedLocationCode;
        private String checkOutSavedLocationName;
        private String checkOutSavedLocationCode;

        // Actual attendance
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkIn;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkOut;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkInRaw;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime checkOutRaw;
        private boolean checkInRounded;
        private boolean checkOutRounded;
        private Attendance.Status status;

        @JsonFormat(pattern = "HH:mm")
        private LocalTime requestedCheckIn;
        private AttendanceRequest.Status requestedCheckInStatus;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime requestedCheckOut;
        private AttendanceRequest.Status requestedCheckOutStatus;
        private Integer requestedOvertimeMinutes;
        private AttendanceRequest.OvertimeScope requestedOvertimeScope;
        private AttendanceRequest.OvertimePeriod requestedOvertimePeriod;
        private AttendanceRequest.Status requestedOvertimeStatus;
        private List<AttendanceRequestDTO.Response> requests;
        private List<ShiftSlot> slots;

        private Long attendanceId;

        private double actualHours;
        private double totalHours;
        private double regularDayHours;
        private double otDayHours;
        private double regularNightHours;
        private double otNightHours;

        // Leave info
        private Long leaveRequestId;
        private String leaveCode;
        private String leaveMode;
        private LeaveRequest.Status leaveStatus;
        private Boolean leaveApplied;
        private String leaveProcessedByName;
        private LocalDateTime leaveProcessedAt;
        private LocalDateTime leaveCreatedAt;
        private BigDecimal leaveAmount;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime leaveFromTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime leaveToTime;

        // Admin override fields
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime overrideCheckIn;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
        private LocalDateTime overrideCheckOut;
        private Integer overrideBreakMinutes;
        private Integer overrideOtDayMinutes;
        private Integer overrideOtNightMinutes;
        private String overrideNote;

        // Approve snapshot
        private boolean approved;
        /** V120: dòng "đánh dấu có mặt" (không ca, không giờ). */
        private boolean manualPresent;
        private LocalDateTime approvedAt;
        private String approvedByName;
        private String workFlags;

        // Tất cả leave trong ngày (để hiển thị nhiều badge)
        private List<LeaveInfo> leaves;

        @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
        public static class LeaveInfo {
            private Long leaveRequestId;
            private String leaveCode;
            private String leaveMode;
            private LeaveRequest.Status leaveStatus;
            private Boolean leaveApplied;
            private String leaveProcessedByName;
            private LocalDateTime leaveProcessedAt;
            private LocalDateTime leaveCreatedAt;
            private BigDecimal leaveAmount;
            @JsonFormat(pattern = "HH:mm")
            private LocalTime leaveFromTime;
            @JsonFormat(pattern = "HH:mm")
            private LocalTime leaveToTime;
        }
    }

    /** Một ghi chú lúc chấm (V37): mỗi dòng công có ghi chú vào và / hoặc ra cho ra một hoặc hai dòng. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class NoteRow {
        public enum Kind { CHECK_IN, CHECK_OUT }

        private Long attendanceId;
        private Long employeeId;
        private String employeeCode;
        private String employeeFullName;
        private String departmentName;
        private LocalDate date;
        private Kind kind;
        /** Giờ chấm thực tế của lượt vào / ra (có thể null nếu dòng công chỉ có giờ sửa tay). */
        private LocalDateTime time;
        private String note;
        /** V101: trạng thái xử lý (chỉ có nghĩa khi công ty bật xử lý ghi chú; khi tắt luôn false / null). */
        private boolean handled;
        private String handledByName;
        private LocalDateTime handledAt;
        private String handleNote;

        public static java.util.List<NoteRow> from(Attendance a) {
            var e = a.getEmployee();
            var dep = e != null ? e.getDepartment() : null;
            java.util.List<NoteRow> rows = new java.util.ArrayList<>(2);
            if (a.getCheckInNote() != null && !a.getCheckInNote().isBlank())
                rows.add(of(a, e, dep, Kind.CHECK_IN, a.getCheckIn(), a.getCheckInNote()));
            if (a.getCheckOutNote() != null && !a.getCheckOutNote().isBlank())
                rows.add(of(a, e, dep, Kind.CHECK_OUT, a.getCheckOut(), a.getCheckOutNote()));
            return rows;
        }

        /** Gắn trạng thái xử lý nếu dấu còn áp (ghi chú chưa đổi kể từ lúc xử lý). */
        public NoteRow withHandling(com.bosskin.entity.attendance.AttendanceNoteHandling h) {
            if (h != null && h.getNoteSnapshot() != null && h.getNoteSnapshot().equals(note)) {
                handled = true;
                handledByName = h.getHandledByName();
                handledAt = h.getHandledAt();
                handleNote = h.getHandleNote();
            }
            return this;
        }

        private static NoteRow of(Attendance a, com.bosskin.entity.employee.Employee e, com.bosskin.entity.company.Department dep,
                                  Kind kind, LocalDateTime time, String note) {
            return NoteRow.builder()
                .attendanceId(a.getId())
                .employeeId(e != null ? e.getId() : null)
                .employeeCode(e != null ? e.getEmployeeCode() : null)
                .employeeFullName(e != null ? e.getFullName() : null)
                .departmentName(dep != null ? dep.getName() : null)
                .date(a.getDate())
                .kind(kind)
                .time(time)
                .note(note)
                .build();
        }
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AllowedLocation {
        private double latitude;
        private double longitude;
        private int radiusMeters;
        private String source; // "employee", "department", "company", "workLocation"
        private String name;   // tên địa điểm (source = workLocation)
    }

    /** V35: địa điểm làm việc của ca đang xét ở màn Check-in; geofenced = vòng tròn này là vùng chấm công bắt buộc. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class WorkLocationInfo {
        private Long id;
        private String name;
        private String code;
        private String address;
        private String color;
        private Double latitude;
        private Double longitude;
        private int radiusMeters;
        private boolean geofenced;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SelfTodayResponse {
        private boolean enabled;
        private String message;
        private Long employeeId;
        private String employeeName;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate date; // ngày hiệu lực của ca (có thể là hôm qua nếu ca tràn đêm)
        private ShiftInfo shift;
        private List<ShiftInfo> shifts;
        private Response attendance;
        private boolean canCheckIn;
        private boolean canCheckOut;
        private List<AllowedLocation> allowedLocations; // null = free (no restriction)
        /** V35: địa điểm làm việc của ca đang xét (null = chưa gắn / công ty tắt chức năng). */
        private WorkLocationInfo workLocation;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ShiftInfo {
        private Long id;
        private String name;
        private String color;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime startTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime endTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkInFrom;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkInTo;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkOutFrom;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime checkOutTo;
        /** V35: địa điểm làm việc của ca (null = chưa gắn / công ty tắt chức năng). */
        private String workLocationName;
        private String workLocationCode;
        private String workLocationAddress;
        private Double workLocationLatitude;
        private Double workLocationLongitude;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class OverrideRequest {
        @JsonFormat(pattern = "HH:mm")
        private LocalTime overrideCheckIn;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime overrideCheckOut;
        private Integer overrideBreakMinutes;
        private Integer overrideOtDayMinutes;
        private Integer overrideOtNightMinutes;
        private String overrideNote;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ImportRow {
        private String date;                   // dd/MM/yyyy
        private String employeeCode;
        private String employeeName;           // read-only
        private String departmentName;         // read-only
        private String status;                 // PRESENT | ABSENT | LATE | HALF_DAY | LEAVE
        private String checkIn;                // HH:mm
        private String checkOut;               // HH:mm
        private String note;
        private String overrideCheckIn;        // HH:mm
        private String overrideCheckOut;       // HH:mm
        private String overrideBreakMinutes;
        private String overrideOtDayMinutes;
        private String overrideOtNightMinutes;
        private String snapActualHours;        // read-only
        private String snapDayOt;              // read-only
        private String snapNightOt;            // read-only
        private String approved;               // read-only
    }

    /** V101: ghi chú xử lý khi đánh dấu một ghi chú chấm công là đã xử lý. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class NoteHandleRequest {
        @jakarta.validation.constraints.Size(max = 500)
        private String note;
    }
}
