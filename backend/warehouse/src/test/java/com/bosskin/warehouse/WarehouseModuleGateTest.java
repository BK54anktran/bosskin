package com.bosskin.warehouse;

import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tích hợp (cần Docker, chạy ở CI): module Kho chặn theo kiểu mặc định từ chối. Công ty mới chỉ bật Nhân sự nên API Kho trả 403;
 * system admin bật module thì qua cổng (API Kho trả 200); tắt lại thì lại 403. Chạy trên nền test dùng chung của nhân sự (test-jar).
 */
// Nền nhân sự (BosskinApplication); WarehouseApplication cùng classpath nên phải chỉ rõ lớp cấu hình, và cả hai cùng bị quét (cùng gói com.bosskin)
// nên cho phép ghi đè bean (jpaAuditingHandler khai báo hai lần) — chỉ trong test.
@SpringBootTest(classes = com.bosskin.BosskinApplication.class, properties = "spring.main.allow-bean-definition-overriding=true")
class WarehouseModuleGateTest extends IntegrationTest {

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    @Test
    @DisplayName("Chưa bật module Kho → 403 module_disabled; bật → qua cổng; tắt lại → 403")
    void gateFollowsModuleSwitch() {
        var c = fixture.newCompany();
        String sys = sys();

        var off = api.get(c.adminToken, "/api/v1/warehouse/items");
        assertThat(off.status()).isEqualTo(403);
        assertThat(off.raw()).contains("error.company.module_disabled");

        api.put(sys, "/admin/companies/" + c.id, Map.of("appModules", List.of("HRM", "WAREHOUSE"))).expectOk();
        var on = api.get(c.adminToken, "/api/v1/warehouse/items");
        assertThat(on.status()).isEqualTo(200);                    // qua cổng module (admin công ty có quyền Kho từ V107)
        assertThat(on.raw()).doesNotContain("module_disabled");

        api.put(sys, "/admin/companies/" + c.id, Map.of("appModules", List.of("HRM"))).expectOk();
        assertThat(api.get(c.adminToken, "/api/v1/warehouse/items").status()).isEqualTo(403);
        // API của nhân sự không bị ảnh hưởng
        assertThat(api.get(c.adminToken, "/api/v1/employees?size=1").status()).isEqualTo(200);
    }
}
