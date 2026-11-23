package com.bosskin.dto.employee;

import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.employee.ProfileEditRequest;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class ProfileDTO {

    /** Thông tin profile trả về cho client */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProfileResponse {
        private Long id;
        private String employeeCode;
        private String fullName;
        private String workEmail;
        private String personalEmail;
        private String phone;
        private String avatar;
        private Employee.Gender gender;
        private LocalDate dateOfBirth;
        private LocalDate joinDate;
        private String departmentName;
        private String positionName;
        private Employee.Status status;
        private boolean canEdit;        // true nếu user có quyền EMPLOYEE_UPDATE
    }

    /** Admin cập nhật trực tiếp */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AdminUpdateRequest {
        @Size(max = 100)
        private String fullName;

        private Employee.Gender gender;

        private LocalDate dateOfBirth;

        @Size(max = 15)
        private String phone;

        @Email @Size(max = 100)
        private String personalEmail;

        @Size(max = 255)
        private String avatar;
    }

    /** User gửi yêu cầu chỉnh sửa */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class EditRequestCreate {
        @Size(max = 100)
        private String fullName;

        private Employee.Gender gender;

        private LocalDate dateOfBirth;

        @Size(max = 15)
        private String phone;

        @Email @Size(max = 100)
        private String personalEmail;
    }

    /** Response cho danh sách yêu cầu (admin xem) */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EditRequestResponse {
        private Long id;
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private Long departmentId;
        private String departmentName;

        // Giá trị hiện tại
        private String currentFullName;
        private Employee.Gender currentGender;
        private LocalDate currentDateOfBirth;
        private String currentPhone;
        private String currentPersonalEmail;

        // Giá trị yêu cầu thay đổi (null = không yêu cầu đổi)
        private String requestedFullName;
        private Employee.Gender requestedGender;
        private LocalDate requestedDateOfBirth;
        private String requestedPhone;
        private String requestedPersonalEmail;

        private ProfileEditRequest.Status status;
        private String adminNote;
        private LocalDateTime createdAt;
        private LocalDateTime processedAt;
    }

    /** Admin phê duyệt hoặc từ chối */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ProcessRequest {
        private String adminNote;
    }

    /** Cập nhật avatar (tất cả user) */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AvatarUpdateRequest {
        @Size(max = 255)
        private String avatarUrl;
    }


    /** Số lượng yêu cầu pending (cho badge) */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PendingCount {
        private long count;
    }

    /** Cài đặt thông báo push (FCM) */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class NotificationSettingsRequest {
        private String fcmToken;
        private Integer shiftReminderMinutes;    // null = tắt nhắc ca
        private Integer checkInOutNotifMinutes;  // null = tắt thông báo check-in/out
        private Boolean lateAlert;               // quản lý: báo nhân viên đi trễ; null = giữ nguyên
        private Boolean earlyLeaveAlert;         // quản lý: báo nhân viên về sớm; null = giữ nguyên
        private Boolean checkInAlert;            // quản lý: báo mỗi lần nhân viên check-in; null = giữ nguyên
        private Boolean checkOutAlert;           // quản lý: báo mỗi lần nhân viên check-out; null = giữ nguyên
        private Boolean absentAlert;             // quản lý: báo nhân viên vắng (quá giờ vào ca mà chưa check-in); null = giữ nguyên
        private Integer absentMinutes;           // số phút chờ sau giờ vào ca (5–120); null = giữ nguyên
        private Boolean missedCheckoutAlert;     // quản lý: báo nhân viên quên check-out; null = giữ nguyên
        private Integer missedCheckoutMinutes;   // số phút chờ sau giờ ra ca (5–120); null = giữ nguyên
        private java.util.Map<String, Boolean> categories; // bật / tắt theo loại (User.notifCategories()); null hoặc thiếu mã = giữ nguyên
    }

    /** Gửi thông báo thử tới thiết bị đang gắn với tài khoản. Tiêu đề / nội dung do app gửi lên (đã dịch theo ngôn ngữ người dùng). */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class NotificationTestRequest {
        @Size(max = 100) private String title;
        @Size(max = 300) private String body;
    }

    /** Trả về trạng thái cài đặt thông báo hiện tại */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class NotificationSettingsResponse {
        private boolean enabled;                 // có ít nhất một thiết bị nhận thông báo
        private int deviceCount;
        private Boolean thisDeviceRegistered;    // thiết bị đang dùng (header X-Fcm-Token / token vừa gửi) đã đăng ký chưa; null = không hỏi
        private Integer shiftReminderMinutes;
        private Integer checkInOutNotifMinutes;
        private boolean lateAlert;
        private boolean earlyLeaveAlert;
        private boolean checkInAlert;
        private boolean checkOutAlert;
        private boolean absentAlert;
        private int absentMinutes;               // số phút chờ báo vắng (mặc định 15)
        private boolean missedCheckoutAlert;
        private int missedCheckoutMinutes;       // số phút chờ báo quên check-out (mặc định 15)
        private boolean manager;                 // có nhân viên quản lý trực tiếp → hiện mục báo đi trễ / về sớm
        private java.util.Map<String, Boolean> available; // mục nào hiện cho tài khoản này (đủ quyền + tính năng / cài đặt công ty đang bật)
        private java.util.Map<String, Boolean> categories; // mã loại → đang bật
    }
}
