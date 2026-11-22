package com.bosskin.it.account;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V58 — bảng login_events: đăng nhập sai / khoá / chặn / mở khoá / đặt lại và đổi mật khẩu đều có dấu vết, tra được qua API. */
class LoginEventTest extends IntegrationTest {

    private List<String> types(String token, String email) {
        var content = api.get(token, "/api/v1/login-events?email=" + email + "&size=100").expectOk().body().path("content");
        List<String> out = new ArrayList<>();
        content.forEach(n -> out.add(n.path("eventType").asString()));
        return out;
    }

    @Test
    @DisplayName("Sai mật khẩu → khoá → bị chặn → quản trị đặt lại → đăng nhập lại: mọi bước có dòng nhật ký")
    void lockResetAndLoginTrail() {
        var c = fixture.standardCompany();
        var e = c.emp(7);

        for (int i = 0; i < 5; i++) assertThat(api.login(e.email(), "Sai-mat-khau-" + i).status()).isEqualTo(401);
        assertThat(api.login(e.email(), Fixture.PASSWORD).status()).isEqualTo(429);

        String pw = api.post(c.adminToken, "/api/v1/users/by-employee/" + e.id() + "/reset-password", Map.of())
            .expectOk().body().path("password").asString();
        assertThat(api.login(e.email(), pw).status()).isEqualTo(200);

        List<String> t = types(c.adminToken, e.email());
        assertThat(t).filteredOn("LOGIN_FAILED"::equals).hasSize(5);
        assertThat(t).contains("ACCOUNT_LOCKED", "LOGIN_BLOCKED", "LOCK_CLEARED", "PASSWORD_RESET", "LOGIN_SUCCESS");

        // lọc theo loại + người đặt lại được ghi lại
        var reset = api.get(c.adminToken, "/api/v1/login-events?type=PASSWORD_RESET&email=" + e.email()).expectOk().body().path("content").get(0);
        assertThat(reset.path("actorEmail").asString()).isNotBlank();
        assertThat(reset.path("companyId").asLong()).isPositive();
    }

    @Test
    @DisplayName("Tự đổi mật khẩu ghi PASSWORD_CHANGED; công ty khác không thấy; nhân viên không có AUDIT_VIEW bị chặn")
    void changeAndIsolation() {
        var c = fixture.standardCompany();
        var other = fixture.standardCompany();
        var e = c.emp(8);
        String token = c.tokenOf(e);

        assertThat(api.patch(token, "/api/v1/profile/password", Map.of(
            "currentPassword", Fixture.PASSWORD, "newPassword", "NewPass123", "confirmPassword", "NewPass123")).ok()).isTrue();

        assertThat(types(c.adminToken, e.email())).contains("PASSWORD_CHANGED", "LOGIN_SUCCESS");
        assertThat(types(other.adminToken, e.email())).isEmpty();
        assertThat(api.get(token, "/api/v1/login-events").status()).isEqualTo(403);
    }
}
