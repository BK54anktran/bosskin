package com.bosskin.mcp;

import com.bosskin.entity.sysadmin.McpApiKey;
import com.bosskin.service.RateLimiter;
import com.bosskin.service.sysadmin.McpKeyService;
import com.bosskin.util.AppJson;
import com.bosskin.util.ClientIp;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Máy chủ MCP (Streamable HTTP, JSON-RPC 2.0) cho system admin. Xác thực bằng khoá MCP ({@code Authorization: Bearer bkmcp_…}),
 * không dùng JWT đăng nhập. Đường dẫn {@code /mcp}.
 */
@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpController {

    private static final String PROTOCOL = "2025-03-26";
    private static final int MAX_REQUEST_BYTES = 1_000_000;

    private final McpKeyService keys;
    private final McpService service;
    private final RateLimiter rateLimiter;

    /** Khoá trong header {@code Authorization: Bearer bkmcp_…} (Claude Code, mcp.json). */
    @PostMapping(consumes = MediaType.ALL_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> handle(HttpServletRequest request) throws java.io.IOException {
        String auth = request.getHeader("Authorization");
        return process(request, auth != null && auth.startsWith("Bearer ") ? auth.substring(7).trim() : null);
    }

    /**
     * Cùng máy chủ nhưng khoá nằm trong địa chỉ ({@code /mcp/bkmcp_…}) cho trình khách không có chỗ nhập header
     * (ô "Thêm trình kết nối" của ứng dụng Claude chỉ có OAuth hoặc không xác thực). Khoá trong địa chỉ có thể lọt vào
     * nhật ký của máy chủ trung gian và lịch sử của trình khách: dùng một khoá riêng, quyền tối thiểu, có hạn dùng.
     */
    @PostMapping(value = "/{key}", consumes = MediaType.ALL_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> handleKeyInPath(@PathVariable("key") String key, HttpServletRequest request) throws java.io.IOException {
        return process(request, key);
    }

    private ResponseEntity<Object> process(HttpServletRequest request, String rawKey) throws java.io.IOException {
        String ip = ClientIp.of(request);
        if (!rateLimiter.tryAcquire("mcp:" + ip, 600, 60)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        McpApiKey key = rawKey == null ? null : keys.authenticate(rawKey);
        if (key == null) {
            // Khoá sai bị đếm riêng để chặn dò khoá.
            if (!rateLimiter.tryAcquire("mcpfail:" + ip, 30, 600)) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).header("WWW-Authenticate", "Bearer")
                .body(Map.of("error", "error.mcp.key_invalid"));
        }
        // Chỉ đọc nội dung SAU khi đã xác thực, và chặn kích thước (trước đây đọc cả body của người chưa có khoá).
        byte[] raw = request.getInputStream().readNBytes(MAX_REQUEST_BYTES + 1);
        if (raw.length > MAX_REQUEST_BYTES) return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        JsonNode rpc;
        try {
            rpc = AppJson.MAPPER.readTree(raw);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(error(null, -32700, "JSON không hợp lệ."));
        }
        if (rpc == null || !rpc.isObject() && !rpc.isArray()) {
            return ResponseEntity.badRequest().body(error(null, -32600, "Yêu cầu không hợp lệ."));
        }
        if (rpc.isArray()) {
            return ResponseEntity.badRequest().body(error(null, -32600, "Không hỗ trợ batch."));
        }
        JsonNode idNode = rpc.get("id");
        Object id = idNode == null || idNode.isNull() ? null : idNode.isNumber() ? idNode.numberValue() : idNode.asString();
        String method = rpc.path("method").asString("");
        if (idNode == null) { // thông báo (notifications/initialized…) — không có phản hồi
            return ResponseEntity.accepted().build();
        }
        keys.touch(key.getId());
        switch (method) {
            case "initialize": {
                String want = rpc.path("params").path("protocolVersion").asString(PROTOCOL);
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("protocolVersion", want.isBlank() ? PROTOCOL : want);
                r.put("capabilities", Map.of("tools", Map.of("listChanged", false)));
                r.put("serverInfo", Map.of("name", "bosskin-admin", "version", "1.0.0"));
                r.put("instructions", "MCP quản trị BossKin cho system admin. Gọi whoami và list_companies để biết phạm vi của khoá, "
                    + "list_endpoints để tìm API, rồi call_api (kèm company_id) để xem / thao tác dữ liệu của một công ty. "
                    + "Thao tác ghi đi hai bước: lần đầu server chỉ trả bản xem trước + confirm_token (chưa thực thi); chỉ gọi lại kèm confirm_token sau khi người dùng đồng ý rõ.");
                return result(id, r);
            }
            case "ping": return result(id, Map.of());
            case "tools/list": return result(id, Map.of("tools", service.tools()));
            case "tools/call": {
                String name = rpc.path("params").path("name").asString("");
                var r = service.call(key, name, rpc.path("params").get("arguments"));
                return result(id, Map.of("content", List.of(Map.of("type", "text", "text", r.text())), "isError", r.error()));
            }
            default: return ResponseEntity.ok(error(id, -32601, "Không hỗ trợ phương thức " + method));
        }
    }

    /** Streamable HTTP cho phép GET mở luồng SSE; bản này chỉ trả lời theo từng yêu cầu. */
    @GetMapping({"", "/{key}"})
    public ResponseEntity<Void> noStream() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).header("Allow", "POST").build();
    }

    private static ResponseEntity<Object> result(Object id, Object r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jsonrpc", "2.0"); m.put("id", id); m.put("result", r);
        return ResponseEntity.ok(m);
    }

    private static Map<String, Object> error(Object id, int code, String msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("jsonrpc", "2.0"); m.put("id", id); m.put("error", Map.of("code", code, "message", msg));
        return m;
    }
}
