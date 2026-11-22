package com.bosskin.core;

import com.bosskin.entity.account.User;
import com.bosskin.service.company.CompanyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Các danh sách trước đây gắn cứng ở lõi nay do module nhân sự khai báo: giá trị phải đúng như cũ (không cần DB). */
class ModuleExtensionPointsTest {

    @Test
    @DisplayName("Quyền mặc định của vai trò Nhân viên, quyền chỉ-mình-tôi, quyền miễn Xem, loại thông báo đúng như trước")
    void sameValuesAsBefore() {
        assertThat(CompanyService.defaultEmployeePermissions()).containsExactlyInAnyOrder(
            "ATTENDANCE_VIEW", "ATTENDANCE_SELF", "LEAVE_VIEW", "LEAVE_REQUEST_CREATE", "SHIFT_REGISTRATION_SELF",
            "WORKFLOW_SUBMIT", "KPI_SELF", "PIECE_SELF", "FACE_SELF");
        assertThat(CompanyFeatures.defaultSelfOnlyViewPermissions()).containsExactlyInAnyOrder("ATTENDANCE_VIEW", "LEAVE_VIEW");
        assertThat(CompanyFeatures.noViewRequiredPermissions()).containsExactlyInAnyOrder("WORKFLOW_SUBMIT", "KPI_SELF", "PIECE_SELF", "FACE_SELF", "FACE_MANAGE", "ATTENDANCE_SELF", "SHIFT_REGISTRATION_SELF");
        assertThat(User.notifCategories()).containsExactly("REQUEST_RESULT", "PAYROLL", "SHIFT_CHANGED", "SHIFT_REGISTRATION",
            "TEAM_APPROVAL", "CONTRACT_EXPIRING", "DOCUMENT_EXPIRING", "PROFILE_EDIT", "WORKFLOW", "PIECE");
    }

    @Test
    @DisplayName("Công tắc thông báo theo loại: tắt / bật loại có trong danh mục; loại lạ bị bỏ qua")
    void notificationSwitch() {
        User u = new User();
        assertThat(u.wantsNotification("PAYROLL")).isTrue();
        u.setNotificationCategory("PAYROLL", false);
        assertThat(u.wantsNotification("PAYROLL")).isFalse();
        assertThat(u.wantsNotification("PIECE")).isTrue();
        u.setNotificationCategory("PAYROLL", true);
        assertThat(u.wantsNotification("PAYROLL")).isTrue();
        u.setNotificationCategory("NOT_A_CATEGORY", false);   // không có trong danh mục → bỏ qua
        assertThat(u.wantsNotification("NOT_A_CATEGORY")).isTrue();
    }
}
