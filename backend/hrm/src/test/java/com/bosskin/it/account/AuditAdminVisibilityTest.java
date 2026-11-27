package com.bosskin.it.account;

import com.bosskin.audit.AuditLog;
import com.bosskin.audit.AuditLogRepository;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Nhật ký: việc do system admin làm (đăng nhập thay, khoá MCP) ẩn với người dùng công ty, hiện khi xem qua system admin. */
class AuditAdminVisibilityTest extends IntegrationTest {

    @Autowired AuditLogRepository auditLogRepository;

    private void row(long companyId, AuditLog.ActorType type, String action) {
        auditLogRepository.save(AuditLog.builder().companyId(companyId).actorType(type).actorEmail("x@test.local")
            .action(action).summary("t").createdAt(java.time.LocalDateTime.now()).build());
    }

    private List<String> actorTypes(String token) {
        List<String> out = new ArrayList<>();
        for (JsonNode n : api.get(token, "/api/v1/audit-logs?size=200").expectOk().body().path("content")) {
            out.add(n.path("actorType").asString());
        }
        return out;
    }

    @Test
    @DisplayName("Người dùng công ty không thấy dòng nhật ký của system admin (IMPERSONATE / SYSTEM_ADMIN / MCP_CALL); system admin đăng nhập thay và trang /admin vẫn thấy")
    void companyViewHidesAdminActivity() {
        var c = fixture.newCompany();
        String sys = api.post(null, "/admin/auth/login",
            Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123")).expectOk().text("accessToken");
        String imp = api.post(sys, "/admin/companies/" + c.id + "/impersonate", null).expectOk().text("accessToken");

        // một việc do người dùng công ty, các việc do system admin (đăng nhập thay / khoá MCP)
        row(c.id, AuditLog.ActorType.USER, "ROLE_CREATE");
        row(c.id, AuditLog.ActorType.IMPERSONATE, "ATTENDANCE_BULK_APPROVE");
        row(c.id, AuditLog.ActorType.SYSTEM_ADMIN, "IMPERSONATE_START");
        row(c.id, AuditLog.ActorType.IMPERSONATE, "MCP_CALL");

        var forCompany = actorTypes(c.adminToken);
        assertThat(forCompany).contains("USER").doesNotContain("IMPERSONATE", "SYSTEM_ADMIN");

        var viaSysAdmin = actorTypes(imp);
        assertThat(viaSysAdmin).contains("USER", "IMPERSONATE");

        var adminPage = api.get(sys, "/admin/audit-logs?companyId=" + c.id + "&size=200").expectOk().body().path("content");
        List<String> types = new ArrayList<>();
        adminPage.forEach(n -> types.add(n.path("actorType").asString()));
        assertThat(types).contains("USER", "IMPERSONATE");
        assertThat(api.get(sys, "/admin/audit-logs?companyId=" + c.id + "&action=MCP_CALL&size=50").expectOk().raw())
            .contains("MCP_CALL");
        assertThat(api.get(c.adminToken, "/api/v1/audit-logs?action=MCP_CALL").expectOk().raw()).doesNotContain("MCP_CALL");
        assertThat(api.get(c.adminToken, "/api/v1/audit-logs?action=IMPERSONATE_START").expectOk().raw())
            .doesNotContain("IMPERSONATE_START");
    }
}
