package com.bosskin.it;

import com.bosskin.security.JwtUtil;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V80: ghi nhớ đăng nhập lâu — công ty bật, tài khoản chọn 30 ngày / 90 ngày / vĩnh viễn. */
class RememberLoginTest extends IntegrationTest {

    @Autowired JwtUtil jwtUtil;

    private long refreshDays(String refreshToken) {
        var exp = jwtUtil.extractAllClaimsIgnoreExpiry(refreshToken).getExpiration().getTime();
        return Math.round((exp - System.currentTimeMillis()) / 86_400_000.0);
    }

    @Test
    @DisplayName("Công ty chưa bật: tài khoản không chọn được, refresh token 7 ngày")
    void disabledByDefault() {
        var c = fixture.standardCompany();
        String token = c.tokenOf(c.emp(6));
        assertThat(api.get(token, "/api/v1/profile/remember-login").expectOk().body().path("available").asBoolean()).isFalse();
        var res = api.put(token, "/api/v1/profile/remember-login", Map.of("days", 30, "password", Fixture.PASSWORD));
        assertThat(res.status()).isEqualTo(403);
        assertThat(refreshDays(api.login(c.emp(6).email(), Fixture.PASSWORD).expectOk().text("refreshToken"))).isEqualTo(7);
    }

    @Test
    @DisplayName("Công ty bật: chọn 30 / 90 / vĩnh viễn, đăng nhập và làm mới đều theo lựa chọn, tắt thì về 7 ngày")
    void choosesDays() {
        var c = fixture.standardCompany();
        api.put(c.adminToken, "/api/v1/company/login-policy", Map.of("rememberLoginEnabled", true)).expectOk();
        var e = c.emp(6);
        String token = c.tokenOf(e);

        assertThat(api.put(token, "/api/v1/profile/remember-login", Map.of("days", 45, "password", Fixture.PASSWORD)).status()).isEqualTo(400);
        assertThat(api.put(token, "/api/v1/profile/remember-login", Map.of("days", 30, "password", "sai-mat-khau-1")).status()).isEqualTo(400);

        api.put(token, "/api/v1/profile/remember-login", Map.of("days", 30, "password", Fixture.PASSWORD)).expectOk();
        String r30 = api.login(e.email(), Fixture.PASSWORD).expectOk().text("refreshToken");
        assertThat(refreshDays(r30)).isEqualTo(30);

        // làm mới giữ nguyên mức đã chọn (tính trượt)
        var again = api.post(null, "/api/v1/auth/refresh", Map.of("refreshToken", r30)).expectOk();
        assertThat(refreshDays(again.text("refreshToken"))).isEqualTo(30);

        api.put(token, "/api/v1/profile/remember-login", Map.of("days", 90, "password", Fixture.PASSWORD)).expectOk();
        assertThat(refreshDays(api.login(e.email(), Fixture.PASSWORD).expectOk().text("refreshToken"))).isEqualTo(90);

        api.put(token, "/api/v1/profile/remember-login", Map.of("days", 36500, "password", Fixture.PASSWORD)).expectOk();
        assertThat(refreshDays(api.login(e.email(), Fixture.PASSWORD).expectOk().text("refreshToken"))).isEqualTo(36500);

        api.put(token, "/api/v1/profile/remember-login", Map.of("days", 0, "password", Fixture.PASSWORD)).expectOk();
        assertThat(refreshDays(api.login(e.email(), Fixture.PASSWORD).expectOk().text("refreshToken"))).isEqualTo(7);
    }

    @Test
    @DisplayName("Công ty tắt lại: lựa chọn cũ không còn tác dụng; chỉ người có COMPANY_SETTING_MANAGE đổi được chính sách")
    void companySwitch() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        String token = c.tokenOf(e);
        assertThat(api.put(token, "/api/v1/company/login-policy", Map.of("rememberLoginEnabled", true)).status()).isEqualTo(403);

        api.put(c.adminToken, "/api/v1/company/login-policy", Map.of("rememberLoginEnabled", true)).expectOk();
        api.put(token, "/api/v1/profile/remember-login", Map.of("days", 90, "password", Fixture.PASSWORD)).expectOk();
        api.put(c.adminToken, "/api/v1/company/login-policy", Map.of("rememberLoginEnabled", false)).expectOk();

        assertThat(refreshDays(api.login(e.email(), Fixture.PASSWORD).expectOk().text("refreshToken"))).isEqualTo(7);
    }

    @Test
    @DisplayName("Đổi mật khẩu thu hồi mọi phiên, kể cả phiên ghi nhớ dài hạn")
    void passwordChangeRevokesLongSessions() {
        var c = fixture.standardCompany();
        api.put(c.adminToken, "/api/v1/company/login-policy", Map.of("rememberLoginEnabled", true)).expectOk();
        var e = c.emp(6);
        String token = c.tokenOf(e);
        api.put(token, "/api/v1/profile/remember-login", Map.of("days", 36500, "password", Fixture.PASSWORD)).expectOk();
        String refresh = api.login(e.email(), Fixture.PASSWORD).expectOk().text("refreshToken");

        api.patch(token, "/api/v1/profile/password", Map.of("currentPassword", Fixture.PASSWORD,
            "newPassword", "MatKhauMoi2026", "confirmPassword", "MatKhauMoi2026")).expectOk();

        assertThat(api.post(null, "/api/v1/auth/refresh", Map.of("refreshToken", refresh)).ok()).isFalse();
    }
}
