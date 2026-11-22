package com.bosskin.it.account;

import com.bosskin.core.Totp;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Rà soát bảo mật 18/10/2026: leo thang qua đặt lại mật khẩu / 2FA, dò mã 2FA, phạm vi phòng ban của lịch sử lương. */
class SecurityHardeningTest extends IntegrationTest {

    @Test
    @DisplayName("Đăng nhập lại đúng mật khẩu không xoá bộ đếm sai mã 2FA: tới lần sai thứ 5 bị khoá dù đổi challenge")
    void twoFactorFailuresSurviveRelogin() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        String token = c.tokenOf(e);
        String secret = api.post(token, "/api/v1/profile/2fa/setup", null).expectOk().text("secret");
        api.post(token, "/api/v1/profile/2fa/enable", Map.of("code", Totp.codeAt(secret, clock.instant()))).expectOk();

        int wrong = 0;
        for (int round = 0; round < 3 && wrong < 5; round++) {
            String ch = api.login(e.email(), Fixture.PASSWORD).expectOk().text("challengeToken");
            for (int i = 0; i < 2 && wrong < 5; i++, wrong++) {
                assertThat(api.post(null, "/api/v1/auth/2fa/verify", Map.of("challengeToken", ch, "code", "000000")).status())
                    .isEqualTo(401);
            }
        }
        assertThat(wrong).isEqualTo(5);
        // đã khoá: mã đúng cũng bị từ chối
        String ch = api.login(e.email(), Fixture.PASSWORD).status() == 429 ? null : "";
        assertThat(ch).as("đăng nhập cũng bị khoá").isNull();
    }

    @Test
    @DisplayName("USER_MANAGE không đặt lại mật khẩu / gỡ 2FA / khoá tài khoản của người nhiều quyền hơn mình")
    void userManageCannotTakeOverHigherPrivileged() {
        var c = fixture.standardCompany();
        c.createRole("Nhân sự tài khoản", List.of("USER_VIEW", "USER_MANAGE"));
        c.createRole("Quản trị phụ", List.of("USER_VIEW", "ROLE_MANAGE", "PAYROLL_VIEW"));
        var hr = c.emp(3);
        var boss = c.emp(4);
        var plain = c.emp(5);
        c.setRole(hr, "Nhân sự tài khoản");
        c.setRole(boss, "Quản trị phụ");
        String hrToken = c.tokenOf(hr);

        var reset = api.post(hrToken, "/api/v1/users/" + boss.userId() + "/reset-password", Map.of());
        assertThat(reset.status()).isEqualTo(403);
        assertThat(reset.raw()).contains("error.permission.grant_exceeds_own");
        assertThat(api.delete(hrToken, "/api/v1/users/" + boss.userId() + "/2fa").status()).isEqualTo(403);
        assertThat(api.patch(hrToken, "/api/v1/users/" + boss.userId() + "/enabled", Map.of("enabled", false)).status())
            .isEqualTo(403);

        // Nhân viên thường (chỉ có bộ quyền mặc định) vẫn đặt lại được
        assertThat(api.post(hrToken, "/api/v1/users/" + plain.userId() + "/reset-password", Map.of()).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Lịch sử lương: người xem lương giới hạn phòng ban không đọc / sửa lịch sử của phòng khác")
    void salaryHistoryHonoursDepartmentScope() {
        var c = fixture.standardCompany();
        long kt = c.departments.get("KT");
        c.createRole("Lương phòng KT", List.of("PAYROLL_VIEW", "PAYROLL_CREATE"));
        var viewer = c.emp(3);   // phòng KT
        var other = c.emp(6);    // phòng SX
        var mine = c.emp(2);     // phòng KT
        c.setRole(viewer, "Lương phòng KT");
        api.put(c.adminToken, "/api/v1/roles/" + c.roles.get("Lương phòng KT"), Map.of(
            "name", "Lương phòng KT", "description", "test", "roleViewAllCompany", true,
            "permissions", List.of("PAYROLL_VIEW", "PAYROLL_CREATE"),
            "deptScopes", Map.of("PAYROLL_VIEW", List.of(kt)))).expectOk();
        String token = c.tokenOf(viewer);

        assertThat(api.get(token, "/api/v1/salary-histories?employeeId=" + mine.id()).status()).isEqualTo(200);
        var denied = api.get(token, "/api/v1/salary-histories?employeeId=" + other.id());
        assertThat(denied.status()).isEqualTo(403);
        assertThat(denied.raw()).contains("error.permission.department_scope");
        assertThat(api.post(token, "/api/v1/salary-histories", Map.of(
            "employeeId", other.id(), "baseSalary", 1, "effectiveDate", "2026-11-01")).status()).isEqualTo(403);
    }
}
