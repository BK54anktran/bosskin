package com.bosskin.it.account;

import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** V43 · Quyền xem nhật ký (AUDIT_VIEW) là nhóm riêng: bỏ tick thì lưu xong vẫn tắt dù vai trò còn quyền nhóm "Công ty". */
class AuditPermissionTest extends IntegrationTest {

    private String permissionsOf(String token, long roleId) {
        JsonNode roles = api.get(token, "/api/v1/roles").expectOk().body();
        for (JsonNode r : roles) if (r.path("id").asLong() == roleId) return r.toString();
        throw new AssertionError("không thấy vai trò " + roleId);
    }

    @Test
    @DisplayName("Vai trò còn COMPANY_MANAGE nhưng bỏ AUDIT_VIEW: lưu xong không bị tự thêm lại")
    void auditViewCanBeTurnedOff() {
        var c = fixture.newCompany();
        long roleId = c.createRole("Quản lý", List.of("COMPANY_MANAGE", "USER_MANAGE"));
        assertThat(permissionsOf(c.adminToken, roleId)).contains("COMPANY_MANAGE").doesNotContain("AUDIT_VIEW");

        // bật rồi tắt lại — tắt phải có hiệu lực
        api.put(c.adminToken, "/api/v1/roles/" + roleId + "/permissions",
            Map.of("permissions", List.of("COMPANY_MANAGE", "USER_MANAGE", "AUDIT_VIEW"))).expectOk();
        assertThat(permissionsOf(c.adminToken, roleId)).contains("AUDIT_VIEW");
        api.put(c.adminToken, "/api/v1/roles/" + roleId + "/permissions",
            Map.of("permissions", List.of("COMPANY_MANAGE", "USER_MANAGE"))).expectOk();
        assertThat(permissionsOf(c.adminToken, roleId)).contains("COMPANY_MANAGE").doesNotContain("AUDIT_VIEW");
    }

    @Test
    @DisplayName("Màn Phân quyền liệt kê AUDIT_VIEW trong nhóm AUDIT riêng, không còn lẫn trong nhóm COMPANY")
    void auditViewHasOwnModule() {
        var c = fixture.newCompany();
        JsonNode all = api.get(c.adminToken, "/api/v1/roles/permissions").expectOk().body();
        String module = null;
        for (JsonNode p : all) if ("AUDIT_VIEW".equals(p.path("code").asString())) module = p.path("module").asString();
        assertThat(module).isEqualTo("AUDIT");
    }
}
