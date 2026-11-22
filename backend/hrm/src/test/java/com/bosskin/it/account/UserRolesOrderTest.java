package com.bosskin.it.account;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Danh sách người dùng trả vai trò theo thứ tự tên cố định (trước đây thứ tự đổi giữa các lần gọi). */
class UserRolesOrderTest extends IntegrationTest {

    @RepeatedTest(3)
    @DisplayName("Vai trò của người dùng luôn sắp theo tên")
    void rolesSortedByName() {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/users/" + e.userId() + "/roles",
            Map.of("roleIds", List.of(c.roles.get("Quản lý chấm công"), c.roles.get("Nhân viên"), c.roles.get("Kế toán")))).expectOk();

        var res = api.get(c.adminToken, "/api/v1/users?size=100").expectOk();
        var items = res.body().has("content") ? res.body().get("content") : res.body();
        List<String> names = new ArrayList<>();
        for (var u : items) {
            if (u.path("id").asLong() == e.userId()) u.path("roles").forEach(r -> names.add(r.path("name").asString()));
        }
        assertThat(names).hasSize(3);
        assertThat(names).isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
    }
}
