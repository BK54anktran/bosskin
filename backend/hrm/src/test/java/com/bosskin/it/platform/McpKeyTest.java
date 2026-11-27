package com.bosskin.it.platform;

import com.bosskin.security.JwtUtil;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Khoá MCP của system admin: chọn công ty + quyền khi tạo, chỉ thao tác trong phạm vi đó, thu hồi có hiệu lực ngay. */
class McpKeyTest extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JwtUtil jwtUtil;
    @Autowired com.bosskin.repository.attendance.AttendanceRepository attendanceRepository;

    private String sys() {
        return api.post(null, "/admin/auth/login",
            Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123")).expectOk().text("accessToken");
    }

    private JsonNode rpc(String key, String method, Object params) throws Exception {
        var req = post("/mcp").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", method,
                "params", params == null ? Map.of() : params)));
        if (key != null) req.header("Authorization", "Bearer " + key);
        var res = mvc.perform(req).andReturn().getResponse();
        String body = res.getContentAsString();
        return json.readTree(body.isEmpty() ? "{\"status\":" + res.getStatus() + "}" : body.replaceFirst("^\\{", "{\"status\":" + res.getStatus() + ","));
    }

    @Test
    @DisplayName("Tạo khoá chọn quyền + công ty; khoá thô chỉ hiện một lần; MCP chỉ cho thấy công ty đã chọn")
    void createKey_andMcpProtocol() throws Exception {
        var a = fixture.newCompany();
        var b = fixture.newCompany();
        String sys = sys();

        assertThat(api.post(sys, "/admin/mcp-keys", Map.of("name", "x", "companyIds", List.of(a.id), "permissions", List.of())).status())
            .as("phải chọn quyền").isEqualTo(400);
        assertThat(api.post(sys, "/admin/mcp-keys", Map.of("name", "x", "companyIds", List.of(), "permissions", List.of("EMPLOYEE_VIEW"))).status())
            .as("phải chọn công ty").isEqualTo(400);
        assertThat(api.post(sys, "/admin/mcp-keys", Map.of("name", "x", "companyIds", List.of(a.id), "permissions", List.of("KHONG_CO"))).status())
            .isEqualTo(400);
        assertThat(api.post(a.adminToken, "/admin/mcp-keys", Map.of()).status()).as("người dùng công ty").isIn(401, 403);

        var created = api.post(sys, "/admin/mcp-keys", Map.of("name", "Claude A", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk();
        String key = created.text("key");
        assertThat(key).startsWith("bkmcp_");
        var listed = api.get(sys, "/admin/mcp-keys").expectOk();
        assertThat(listed.raw()).doesNotContain(key);
        assertThat(listed.raw()).contains("Claude A").contains(key.substring(0, 12));

        assertThat(rpc(null, "initialize", null).path("status").asInt()).isEqualTo(401);
        assertThat(rpc("bkmcp_sai", "tools/list", null).path("status").asInt()).isEqualTo(401);

        assertThat(rpc(key, "initialize", Map.of("protocolVersion", "2025-03-26")).path("result").path("serverInfo").path("name").asString())
            .isEqualTo("bosskin-admin");
        assertThat(rpc(key, "tools/list", null).path("result").path("tools")).hasSize(4);

        String companies = rpc(key, "tools/call", Map.of("name", "list_companies", "arguments", Map.of()))
            .path("result").path("content").get(0).path("text").asString();
        assertThat(companies).contains("\"id\" : " + a.id).doesNotContain("\"id\" : " + b.id);

        var other = rpc(key, "tools/call", Map.of("name", "call_api",
            "arguments", Map.of("company_id", b.id, "method", "GET", "path", "/api/v1/employees"))).path("result");
        assertThat(other.path("isError").asBoolean()).isTrue();
        var badPath = rpc(key, "tools/call", Map.of("name", "call_api",
            "arguments", Map.of("company_id", a.id, "method", "GET", "path", "/api/v1/auth/login"))).path("result");
        assertThat(badPath.path("isError").asBoolean()).isTrue();
        var eps = rpc(key, "tools/call", Map.of("name", "list_endpoints", "arguments", Map.of("query", "employees")))
            .path("result").path("content").get(0).path("text").asString();
        assertThat(eps).contains("/api/v1/employees").doesNotContain("/api/v1/auth/");
    }

    @Test
    @DisplayName("Token của khoá chỉ có đúng quyền đã chọn (không toàn quyền như impersonate), đúng công ty, và thu hồi khoá có hiệu lực ngay")
    void scopedToken_limitedToPickedPermissionsAndCompanies_revocable() throws Exception {
        var a = fixture.standardCompany();
        var b = fixture.standardCompany();
        String sys = sys();
        var created = api.post(sys, "/admin/mcp-keys", Map.of("name", "Chỉ xem NV", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk();
        long keyId = created.id();
        String owner = created.text("ownerEmail");
        String tok = jwtUtil.generateMcpToken(owner, a.id, Set.of("EMPLOYEE_VIEW"), keyId);

        assertThat(api.get(tok, "/api/v1/employees").status()).as("quyền đã chọn").isEqualTo(200);
        assertThat(api.post(tok, "/api/v1/departments", Map.of("name", "Phòng lậu", "code", "LAU")).status())
            .as("quyền không chọn").isEqualTo(403);
        assertThat(api.get(tok, "/api/v1/roles").status()).as("quyền không chọn").isEqualTo(403);
        // Impersonate thường vẫn toàn quyền (không bị ảnh hưởng)
        String full = api.post(sys, "/admin/companies/" + a.id + "/impersonate", null).expectOk().text("accessToken");
        assertThat(api.get(full, "/api/v1/roles").status()).isEqualTo(200);

        // Token công ty không nằm trong khoá bị từ chối
        String wrong = jwtUtil.generateMcpToken(owner, b.id, Set.of("EMPLOYEE_VIEW"), keyId);
        assertThat(api.get(wrong, "/api/v1/employees").status()).isIn(401, 403);

        // Tắt khoá → token đang sống cũng hết hiệu lực
        api.patch(sys, "/admin/mcp-keys/" + keyId + "/enabled", Map.of("enabled", false)).expectOk();
        assertThat(api.get(tok, "/api/v1/employees").status()).isIn(401, 403);
        api.patch(sys, "/admin/mcp-keys/" + keyId + "/enabled", Map.of("enabled", true)).expectOk();
        assertThat(api.get(tok, "/api/v1/employees").status()).isEqualTo(200);
        assertThat(api.delete(sys, "/admin/mcp-keys/" + keyId).status()).isEqualTo(204);
        assertThat(api.get(tok, "/api/v1/employees").status()).isIn(401, 403);
    }

    @Test
    @DisplayName("Sửa khoá (PUT): đổi tên / quyền / công ty có hiệu lực ngay với token đang sống; chỉ system admin; kiểm dữ liệu như khi tạo")
    void updateKey_takesEffectImmediately() throws Exception {
        var a = fixture.standardCompany();
        var b = fixture.standardCompany();
        String sys = sys();
        var created = api.post(sys, "/admin/mcp-keys", Map.of("name", "Khoá cũ", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW", "DEPARTMENT_VIEW"))).expectOk();
        long keyId = created.id();
        String key = created.text("key");
        String owner = created.text("ownerEmail");
        // Token mang cả hai quyền, nhưng quyền thật đọc từ DB mỗi request
        String tok = jwtUtil.generateMcpToken(owner, a.id, Set.of("EMPLOYEE_VIEW", "DEPARTMENT_VIEW"), keyId);
        assertThat(api.get(tok, "/api/v1/departments").status()).isEqualTo(200);

        assertThat(api.put(a.adminToken, "/admin/mcp-keys/" + keyId, Map.of("name", "x")).status()).isIn(401, 403);
        assertThat(api.put(sys, "/admin/mcp-keys/" + keyId, Map.of("name", "", "companyIds", List.of(a.id), "permissions", List.of("EMPLOYEE_VIEW"))).status()).isEqualTo(400);
        assertThat(api.put(sys, "/admin/mcp-keys/" + keyId, Map.of("name", "x", "companyIds", List.of(a.id), "permissions", List.of("KHONG_CO"))).status()).isEqualTo(400);
        assertThat(api.put(sys, "/admin/mcp-keys/999999999", Map.of("name", "x", "companyIds", List.of(a.id), "permissions", List.of("EMPLOYEE_VIEW"))).status()).isEqualTo(404);

        // Hạ quyền: bỏ DEPARTMENT_VIEW → token cũ mất quyền ngay, khoá thô không đổi
        var upd = api.put(sys, "/admin/mcp-keys/" + keyId, Map.of("name", "Khoá mới", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk();
        assertThat(upd.text("name")).isEqualTo("Khoá mới");
        assertThat(upd.raw()).doesNotContain(key);
        assertThat(api.get(tok, "/api/v1/departments").status()).isEqualTo(403);
        assertThat(api.get(tok, "/api/v1/employees").status()).isEqualTo(200);
        assertThat(rpc(key, "tools/list", null).path("result").path("tools")).hasSize(4);

        // Đổi công ty: a → b, token của a mất hiệu lực
        api.put(sys, "/admin/mcp-keys/" + keyId, Map.of("name", "Khoá mới", "companyIds", List.of(b.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk();
        assertThat(api.get(tok, "/api/v1/employees").status()).isIn(401, 403);
    }

    @Test
    @DisplayName("Thao tác ghi qua MCP đi hai bước: lần đầu chỉ xem trước (chưa thực thi), kèm confirm_token mới thực thi; mã dùng một lần và gắn đúng nội dung")
    void write_requiresPreviewThenConfirm() throws Exception {
        var a = fixture.standardCompany();
        String sys = sys();
        var created = api.post(sys, "/admin/mcp-keys", Map.of("name", "Ghi PB", "companyIds", List.of(a.id),
            "permissions", List.of("DEPARTMENT_VIEW", "DEPARTMENT_MANAGE"))).expectOk();
        String key = created.text("key");
        Map<String, Object> args = Map.of("company_id", a.id, "method", "POST", "path", "/api/v1/departments",
            "body", Map.of("name", "Phòng Xác Nhận", "code", "XNHAN"));

        // Bước 1: chỉ xem trước, chưa tạo gì
        JsonNode pre = callApiText(key, args);
        assertThat(pre.path("executed").asBoolean(true)).isFalse();
        assertThat(pre.path("willCall").path("path").asString()).isEqualTo("/api/v1/departments");
        String token = pre.path("confirm_token").asString();
        assertThat(token).isNotBlank();

        // Mã gắn với đúng nội dung: đổi body thì bị từ chối, vẫn chưa tạo
        Map<String, Object> changed = new java.util.HashMap<>(args);
        changed.put("body", Map.of("name", "Phòng Khác", "code", "XNHAN"));
        changed.put("confirm_token", token);
        var tampered = rpcCallApi(key, changed);
        assertThat(tampered.path("isError").asBoolean()).isTrue();
        assertThat(tampered.path("content").get(0).path("text").asString()).contains("không khớp");

        // Mã sai / thiếu định dạng
        Map<String, Object> bad = new java.util.HashMap<>(args);
        bad.put("confirm_token", "123.abc");
        assertThat(rpcCallApi(key, bad).path("isError").asBoolean()).isTrue();
        bad.put("confirm_token", "khong-co-dau-cham");
        assertThat(rpcCallApi(key, bad).path("isError").asBoolean()).isTrue();

        // Bước 2: đúng mã → qua cổng xác nhận (test MockMvc không có máy chủ HTTP thật nên không kiểm kết quả của API đích)
        Map<String, Object> go = new java.util.HashMap<>(args);
        go.put("confirm_token", token);
        String done = rpcCallApi(key, go).path("content").get(0).path("text").asString();
        assertThat(done).doesNotContain("confirm_token");

        // Dùng lại mã → bị chặn ở cổng xác nhận (không thực thi lần hai)
        var reuse = rpcCallApi(key, go);
        assertThat(reuse.path("isError").asBoolean()).isTrue();
        assertThat(reuse.path("content").get(0).path("text").asString()).contains("đã được dùng");

        // GET không cần xác nhận
        var get = rpcCallApi(key, Map.of("company_id", a.id, "method", "GET", "path", "/api/v1/departments"));
        assertThat(get.path("content").get(0).path("text").asString()).doesNotContain("confirm_token").doesNotContain("needsConfirmation");
    }

    private JsonNode rpcCallApi(String key, Map<String, Object> args) throws Exception {
        return rpc(key, "tools/call", Map.of("name", "call_api", "arguments", args)).path("result");
    }

    private JsonNode callApiText(String key, Map<String, Object> args) throws Exception {
        return json.readTree(rpcCallApi(key, args).path("content").get(0).path("text").asString());
    }

    @Test
    @DisplayName("Khoá trong địa chỉ /mcp/{khoá} (cho trình khách không có ô header): khoá đúng vào được, khoá sai 401, GET 405, header vẫn dùng được")
    void keyInPath_worksLikeHeader() throws Exception {
        var a = fixture.newCompany();
        var created = api.post(sys(), "/admin/mcp-keys", Map.of("name", "Trong URL", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk();
        String key = created.text("key");
        String body = json.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", "initialize",
            "params", Map.of("protocolVersion", "2025-03-26")));

        var ok = mvc.perform(post("/mcp/" + key).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertThat(ok.getStatus()).isEqualTo(200);
        assertThat(json.readTree(ok.getContentAsString()).path("result").path("serverInfo").path("name").asString()).isEqualTo("bosskin-admin");
        assertThat(ok.getHeader("Referrer-Policy")).isEqualTo("no-referrer");

        var bad = mvc.perform(post("/mcp/bkmcp_sai").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertThat(bad.getStatus()).isEqualTo(401);
        assertThat(bad.getContentAsString()).doesNotContain(key);

        var get = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/mcp/" + key)).andReturn().getResponse();
        assertThat(get.getStatus()).isEqualTo(405);

        // Khoá tắt thì đường địa chỉ cũng bị từ chối; header cũ vẫn chạy
        assertThat(rpc(key, "initialize", Map.of("protocolVersion", "2025-03-26")).path("result").path("serverInfo").path("name").asString())
            .isEqualTo("bosskin-admin");
        api.patch(sys(), "/admin/mcp-keys/" + created.id() + "/enabled", Map.of("enabled", false)).expectOk();
        assertThat(mvc.perform(post("/mcp/" + key).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus())
            .isEqualTo(401);
    }

    @Test
    @DisplayName("Chuỗi lời gọi của trình kết nối (Accept json+sse): khoá trong địa chỉ → initialize 200, initialized 202, tools/list 4 công cụ; không khoá → 401 kèm WWW-Authenticate")
    void connectorProbeSequence_keyInPath() throws Exception {
        var a = fixture.newCompany();
        String key = api.post(sys(), "/admin/mcp-keys", Map.of("name", "Probe", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk().text("key");
        String accept = "application/json, text/event-stream";
        java.util.function.BiFunction<String, Map<String, Object>, org.springframework.mock.web.MockHttpServletResponse> call = (path, msg) -> {
            try {
                return mvc.perform(post(path).contentType("application/json; charset=utf-8").header("Accept", accept)
                    .content(json.writeValueAsString(msg))).andReturn().getResponse();
            } catch (Exception e) { throw new RuntimeException(e); }
        };
        var init = call.apply("/mcp/" + key, Map.of("jsonrpc", "2.0", "id", 0, "method", "initialize",
            "params", Map.of("protocolVersion", "2025-06-18", "capabilities", Map.of(), "clientInfo", Map.of("name", "claude", "version", "1"))));
        assertThat(init.getStatus()).isEqualTo(200);
        assertThat(init.getContentType()).startsWith("application/json");
        assertThat(json.readTree(init.getContentAsString()).path("result").path("protocolVersion").asString()).isEqualTo("2025-06-18");
        var note = call.apply("/mcp/" + key, Map.of("jsonrpc", "2.0", "method", "notifications/initialized"));
        assertThat(note.getStatus()).isEqualTo(202);
        var list = call.apply("/mcp/" + key, Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list"));
        assertThat(list.getStatus()).isEqualTo(200);
        assertThat(json.readTree(list.getContentAsString()).path("result").path("tools")).hasSize(4);

        var noKey = call.apply("/mcp", Map.of("jsonrpc", "2.0", "id", 0, "method", "initialize"));
        assertThat(noKey.getStatus()).isEqualTo(401);
        assertThat(noKey.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
    }

    @Test
    @DisplayName("CORS: /mcp nhận Origin lạ (claude.ai) cho cả khoá trong địa chỉ lẫn khoá sai / preflight; các đường /api/v1 vẫn chặn Origin lạ")
    void cors_mcpAcceptsAnyOrigin_apiStaysStrict() throws Exception {
        var a = fixture.newCompany();
        String key = api.post(sys(), "/admin/mcp-keys", Map.of("name", "CORS", "companyIds", List.of(a.id),
            "permissions", List.of("EMPLOYEE_VIEW"))).expectOk().text("key");
        String body = json.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 0, "method", "initialize",
            "params", Map.of("protocolVersion", "2025-06-18")));
        String origin = "https://claude.ai";

        var okRes = mvc.perform(post("/mcp/" + key).header("Origin", origin).contentType(MediaType.APPLICATION_JSON).content(body))
            .andReturn().getResponse();
        assertThat(okRes.getStatus()).isEqualTo(200);
        assertThat(okRes.getHeader("Access-Control-Allow-Origin")).isEqualTo(origin);

        // không khoá, có Origin: phải là 401 (không phải 403 "Invalid CORS request")
        assertThat(mvc.perform(post("/mcp").header("Origin", origin).contentType(MediaType.APPLICATION_JSON).content(body))
            .andReturn().getResponse().getStatus()).isEqualTo(401);

        // preflight của trình duyệt
        var pre = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/mcp")
            .header("Origin", origin).header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "authorization,content-type,mcp-protocol-version")).andReturn().getResponse();
        assertThat(pre.getStatus()).isEqualTo(200);
        assertThat(pre.getHeader("Access-Control-Allow-Origin")).isEqualTo(origin);
        assertThat(pre.getHeader("Access-Control-Allow-Credentials")).isNull();

        // phần còn lại của API vẫn chỉ cho origin trong whitelist
        assertThat(mvc.perform(post("/api/v1/auth/login").header("Origin", origin).contentType(MediaType.APPLICATION_JSON)
            .content("{}")).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("Khoá MCP duyệt công được: người dùng ảo không có bản ghi nên cột người duyệt để trống (không lỗi lưu), việc duyệt vẫn có hiệu lực")
    void mcpKeyCanApproveAttendance() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        java.time.LocalDate day = java.time.LocalDate.of(2026, 11, 2);
        c.assign(e, "HC", day);
        String empToken = c.tokenOf(e);
        clock.set(day.atTime(8, 0));
        assertThat(api.post(empToken, "/api/v1/attendances/self/check-in", Map.of()).status()).isEqualTo(201);
        clock.set(day.atTime(17, 0));
        assertThat(api.post(empToken, "/api/v1/attendances/self/check-out", Map.of()).status()).isEqualTo(200);
        clock.set(day.plusDays(1).atTime(9, 0));

        var created = api.post(sys(), "/admin/mcp-keys", Map.of("name", "Duyệt công", "companyIds", List.of(c.id),
            "permissions", List.of("ATTENDANCE_VIEW", "ATTENDANCE_APPROVE"))).expectOk();
        String tok = jwtUtil.generateMcpToken(created.text("ownerEmail"), c.id, Set.of("ATTENDANCE_VIEW", "ATTENDANCE_APPROVE"), created.id());

        var res = api.post(tok, "/api/v1/attendances/approve-bulk", Map.of("from", day.toString(), "to", day.toString())).expectOk();
        assertThat(res.raw()).contains("\"failed\":0").contains("\"approved\":1");
        var att = attendanceRepository.findByEmployeeIdAndDate(e.id(), day).get(0);
        assertThat(att.isApproved()).isTrue();
        assertThat(att.getApprovedBy()).isNull();
    }

    @Test
    @DisplayName("System admin đăng nhập thay (toàn quyền) cũng duyệt được công: cột người duyệt để trống, không lỗi lưu")
    void sysAdminImpersonationCanApproveAttendance() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        java.time.LocalDate day = java.time.LocalDate.of(2026, 11, 2);
        c.assign(e, "HC", day);
        String empToken = c.tokenOf(e);
        clock.set(day.atTime(8, 0));
        assertThat(api.post(empToken, "/api/v1/attendances/self/check-in", Map.of()).status()).isEqualTo(201);
        clock.set(day.atTime(17, 0));
        assertThat(api.post(empToken, "/api/v1/attendances/self/check-out", Map.of()).status()).isEqualTo(200);
        clock.set(day.plusDays(1).atTime(9, 0));

        String full = api.post(sys(), "/admin/companies/" + c.id + "/impersonate", null).expectOk().text("accessToken");
        var res = api.post(full, "/api/v1/attendances/approve-bulk", Map.of("from", day.toString(), "to", day.toString())).expectOk();
        assertThat(res.raw()).contains("\"failed\":0").contains("\"approved\":1");
        var att = attendanceRepository.findByEmployeeIdAndDate(e.id(), day).get(0);
        assertThat(att.isApproved()).isTrue();
        assertThat(att.getApprovedBy()).isNull();
    }

    @Test
    @DisplayName("System admin đăng nhập thay xoá được bản ghi công: cột người xoá để trống, không lỗi lưu")
    void sysAdminImpersonationCanDeleteAttendance() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        java.time.LocalDate day = java.time.LocalDate.of(2026, 11, 2);
        c.assign(e, "HC", day);
        clock.set(day.atTime(8, 0));
        assertThat(api.post(c.tokenOf(e), "/api/v1/attendances/self/check-in", Map.of()).status()).isEqualTo(201);
        clock.set(day.plusDays(1).atTime(9, 0));
        long id = attendanceRepository.findByEmployeeIdAndDate(e.id(), day).get(0).getId();

        String full = api.post(sys(), "/admin/companies/" + c.id + "/impersonate", null).expectOk().text("accessToken");
        assertThat(api.delete(full, "/api/v1/attendances/" + id).status()).isIn(200, 204);
        var att = attendanceRepository.findById(id).orElseThrow();
        assertThat(att.isDeleted()).isTrue();
        assertThat(att.getDeletedBy()).isNull();
    }
}
