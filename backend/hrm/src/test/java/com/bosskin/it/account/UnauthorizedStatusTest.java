package com.bosskin.it.account;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Chưa đăng nhập / token hết hạn hoặc sai → 401 (app dựa vào đây để tự refresh phiên); thiếu quyền mới là 403. */
class UnauthorizedStatusTest extends IntegrationTest {

    @Test
    @DisplayName("Không có token hoặc token sai → 401; token hợp lệ nhưng thiếu quyền → vẫn 403")
    void unauthenticatedIs401() {
        var c = fixture.standardCompany();

        var none = api.get(null, "/api/v1/employees");
        assertThat(none.status()).as("không token").isEqualTo(401);
        assertThat(none.raw()).contains("error.auth.unauthorized");

        assertThat(api.get("khong-phai-jwt", "/api/v1/employees").status()).as("token rác").isEqualTo(401);
        assertThat(api.get(null, "/admin/company").status()).as("admin không token").isEqualTo(401);

        // nhân viên thường đã đăng nhập nhưng không có quyền xem nhật ký → 403, không bị nhầm thành hết phiên
        assertThat(api.get(c.tokenOf(c.emp(6)), "/api/v1/audit-logs").status()).isEqualTo(403);
    }
}
