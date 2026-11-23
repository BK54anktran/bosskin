package com.bosskin.hrm;

import com.bosskin.service.notification.PushService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Mỗi loại thông báo có màn hình riêng; lõi không cho ghi hộp thư mà bỏ qua việc đẩy. Không cần Docker. */
class NotificationRoutesTest {

    @Test
    @DisplayName("Đường dẫn mặc định theo loại thông báo; loại dùng chung chọn màn theo kind")
    void routePerType() {
        assertThat(NotificationRoutes.forType("PAYROLL", null)).isEqualTo("/payroll/self");
        assertThat(NotificationRoutes.forType("TEAM_APPROVAL", "LEAVE")).isEqualTo("/team-approvals");
        assertThat(NotificationRoutes.forType("CONTRACT_EXPIRING", null)).isEqualTo("/contracts");
        assertThat(NotificationRoutes.forType("CHECK_IN_REMINDER", null)).isEqualTo("/check-in-out");
        assertThat(NotificationRoutes.forType("REQUEST_RESULT", "LEAVE")).isEqualTo("/leaves");
        assertThat(NotificationRoutes.forType("REQUEST_RESULT", "ATTENDANCE")).isEqualTo("/attendance-requests");
        assertThat(NotificationRoutes.forType("REQUEST_RESULT", "SWAP")).isEqualTo("/shift-swaps");
        assertThat(NotificationRoutes.forType("REQUEST_RESULT", null)).isNull();
        assertThat(NotificationRoutes.forType("TEST", null)).isNull();
    }

    @Test
    @DisplayName("withRoute giữ dữ liệu cũ, thêm route, không ghi đè route đã có")
    void withRoute() {
        var m = NotificationRoutes.withRoute("REQUEST_RESULT", Map.of("kind", "LEAVE"));
        assertThat(m).containsEntry("kind", "LEAVE").containsEntry("route", "/leaves");
        assertThat(NotificationRoutes.withRoute("PAYROLL", Map.of("route", "/x")).get("route")).isEqualTo("/x");
        assertThat(NotificationRoutes.withRoute("TEST", null)).doesNotContainKey("route");
    }

    @Test
    @DisplayName("Chấm công của một nhân viên: có kind thì mở chi tiết lượt vào / ra")
    void attendanceRoute() {
        assertThat(NotificationRoutes.attendance(6, "2026-11-23", "in")).isEqualTo("/attendance?date=2026-11-23&employeeId=6&kind=in");
        assertThat(NotificationRoutes.attendance(6, "2026-11-23", null)).isEqualTo("/attendance?date=2026-11-23&employeeId=6");
    }

    @Test
    @DisplayName("PushService: ghi hộp thư (record) và lấy token (tokensOf) không công khai — thông báo nào vào hộp thư cũng được đẩy")
    void inboxAlwaysPushed() {
        assertThat(Arrays.stream(PushService.class.getDeclaredMethods())
            .filter(m -> m.getName().equals("record") || m.getName().equals("tokensOf"))
            .noneMatch(m -> Modifier.isPublic(m.getModifiers()))).isTrue();
        assertThat(Arrays.stream(PushService.class.getMethods()).anyMatch(m -> m.getName().equals("send"))).isTrue();
    }
}
