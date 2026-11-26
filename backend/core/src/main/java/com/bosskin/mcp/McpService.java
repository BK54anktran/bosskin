package com.bosskin.mcp;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.sysadmin.McpApiKey;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.security.JwtUtil;
import com.bosskin.service.sysadmin.McpKeyService;
import com.bosskin.util.AppJson;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Công cụ MCP của khoá system admin. Mọi thao tác nghiệp vụ đi qua chính REST API {@code /api/v1/**} (vòng lặp nội bộ)
 * bằng token ngắn hạn chỉ mang quyền + công ty của khoá, nên quyền, tính năng công ty, nhật ký… áp y như người dùng thật.
 */
@Service
public class McpService {

    static final int MAX_BODY_CHARS = 60_000;
    private static final Set<String> METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE");

    private final McpKeyService keys;
    private final CompanyRepository companies;
    private final JwtUtil jwtUtil;
    private final AuditService audit;
    private final Environment env;
    private final RequestMappingHandlerMapping mappings;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public McpService(McpKeyService keys, CompanyRepository companies, JwtUtil jwtUtil, AuditService audit, Environment env,
                      @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
        this.keys = keys; this.companies = companies; this.jwtUtil = jwtUtil; this.audit = audit; this.env = env; this.mappings = mappings;
    }

    /** Danh sách công cụ (tools/list). */
    public List<Map<String, Object>> tools() {
        return List.of(
            tool("whoami", "Cho biết khoá MCP này: tên, hạn dùng, các quyền và công ty được phép thao tác.",
                Map.of(), List.of()),
            tool("list_companies", "Liệt kê các công ty (cửa hàng) mà khoá được phép thao tác: id, tên, mã, trạng thái, module bật.",
                Map.of(), List.of()),
            tool("list_endpoints", "Liệt kê các API /api/v1 của hệ thống (phương thức, đường dẫn, quyền cần có). Dùng trước call_api để biết gọi gì.",
                Map.of("query", str("Lọc theo chữ có trong đường dẫn, ví dụ 'roles' hoặc 'departments'. Bỏ trống = tất cả.")),
                List.of()),
            tool("call_api", "Gọi một API /api/v1 trong ngữ cảnh MỘT công ty với đúng quyền của khoá. Quyền thiếu thì API trả 403. "
                    + "Thao tác ghi (POST/PUT/PATCH/DELETE) có hiệu lực thật và được ghi nhật ký.",
                Map.of("company_id", Map.of("type", "integer", "description", "Id công ty (lấy từ list_companies)."),
                    "method", Map.of("type", "string", "enum", List.of("GET", "POST", "PUT", "PATCH", "DELETE")),
                    "path", str("Đường dẫn bắt đầu bằng /api/v1/, ví dụ /api/v1/departments."),
                    "query", Map.of("type", "object", "description", "Tham số query (tuỳ chọn)."),
                    "body", Map.of("description", "Nội dung JSON gửi kèm cho POST/PUT/PATCH (tuỳ chọn).")),
                List.of("company_id", "method", "path")));
    }

    /** Thực thi một công cụ; trả về kết quả dạng văn bản (JSON). */
    public Result call(McpApiKey key, String name, JsonNode args) {
        try {
            return switch (name) {
                case "whoami" -> ok(whoami(key));
                case "list_companies" -> ok(listCompanies(key));
                case "list_endpoints" -> ok(listEndpoints(args == null ? null : args.path("query").asString(null)));
                case "call_api" -> callApi(key, args == null ? AppJson.MAPPER.createObjectNode() : args);
                default -> fail("Không có công cụ '" + name + "'.");
            };
        } catch (IllegalArgumentException e) {
            return fail(e.getMessage());
        }
    }

    public record Result(String text, boolean error) {}
    private static Result ok(Object o) { return new Result(AppJson.MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(o), false); }
    private static Result fail(String m) { return new Result(m, true); }

    private Object whoami(McpApiKey k) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", k.getName()); m.put("expiresAt", k.getExpiresAt());
        m.put("permissions", new TreeSet<>(k.getPermissions()));
        m.put("companyIds", new TreeSet<>(k.getCompanyIds()));
        return m;
    }

    private Object listCompanies(McpApiKey k) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Company c : keys.companiesOf(k)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId()); m.put("name", c.getName()); m.put("code", c.getCode()); m.put("active", c.isActive());
            m.put("modules", new TreeSet<>(c.enabledModuleSet()));
            out.add(m);
        }
        return out;
    }

    private Object listEndpoints(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> e : mappings.getHandlerMethods().entrySet()) {
            var paths = e.getKey().getPathPatternsCondition();
            if (paths == null) continue;
            PreAuthorize pre = e.getValue().getMethodAnnotation(PreAuthorize.class);
            if (pre == null) pre = e.getValue().getBeanType().getAnnotation(PreAuthorize.class);
            for (var p : paths.getPatterns()) {
                String path = p.getPatternString();
                if (!allowedPath(path.replace("{", "x").replace("}", "")) || (!q.isEmpty() && !path.toLowerCase(Locale.ROOT).contains(q))) continue;
                for (var mth : e.getKey().getMethodsCondition().getMethods()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("method", mth.name()); m.put("path", path);
                    if (pre != null) m.put("preAuthorize", pre.value());
                    out.add(m);
                }
            }
        }
        out.sort(Comparator.comparing((Map<String, Object> m) -> (String) m.get("path")).thenComparing(m -> (String) m.get("method")));
        if (out.size() > 400) {
            return Map.of("truncated", true, "note", "Quá nhiều kết quả, thu hẹp bằng query.", "endpoints", out.subList(0, 400));
        }
        return out;
    }

    /** Chỉ /api/v1/**, không đăng nhập / công khai, không '..' để thoát khỏi tiền tố. */
    static boolean allowedPath(String path) {
        return path != null && path.startsWith("/api/v1/") && !path.contains("..") && !path.contains("//")
            && !path.contains("?") && !path.contains("#") && !path.contains("\\")
            && !path.startsWith("/api/v1/auth/") && !path.startsWith("/api/v1/public/");
    }

    private Result callApi(McpApiKey key, JsonNode a) {
        long companyId = a.path("company_id").asLong(0);
        String method = a.path("method").asString("").toUpperCase(Locale.ROOT);
        String path = a.path("path").asString("");
        if (!METHODS.contains(method)) throw new IllegalArgumentException("method phải là GET, POST, PUT, PATCH hoặc DELETE.");
        if (!allowedPath(path)) throw new IllegalArgumentException("path phải bắt đầu bằng /api/v1/ (không gồm auth / public).");
        if (!key.getCompanyIds().contains(companyId)) throw new IllegalArgumentException("Khoá này không được phép thao tác trên công ty " + companyId + ".");
        Company company = companies.findById(companyId).orElse(null);
        if (company == null || !company.isActive()) throw new IllegalArgumentException("Công ty " + companyId + " không tồn tại hoặc đã bị khoá.");

        StringBuilder url = new StringBuilder("http://127.0.0.1:").append(port()).append(path);
        JsonNode q = a.path("query");
        if (q.isObject()) {
            char sep = '?';
            for (var en : q.properties()) {
                url.append(sep).append(enc(en.getKey())).append('=').append(enc(en.getValue().isString() ? en.getValue().asString() : en.getValue().toString()));
                sep = '&';
            }
        }
        String token = jwtUtil.generateMcpToken(key.getOwnerEmail(), companyId, key.getPermissions(), key.getId());
        HttpRequest.BodyPublisher bodyPub = HttpRequest.BodyPublishers.noBody();
        JsonNode body = a.get("body");
        if (body != null && !body.isNull() && !"GET".equals(method)) {
            bodyPub = HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8);
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(url.toString())).timeout(Duration.ofSeconds(60))
            .header("Authorization", "Bearer " + token).header("Content-Type", "application/json")
            .header("Accept", "application/json").header("Accept-Language", "vi")
            .method(method, bodyPub).build();
        HttpResponse<byte[]> res;
        try {
            res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return fail("Bị gián đoạn khi gọi API.");
        } catch (Exception e) {
            return fail("Không gọi được API nội bộ: " + e.getClass().getSimpleName());
        }
        // Ghi cả lượt đọc (GET): khoá đọc được dữ liệu nhạy cảm (lương, CCCD, tài khoản ngân hàng) nên phải truy vết được.
        audit.log("MCP_CALL").company(companyId).entity("MCP_KEY", key.getId())
            .summary(key.getName() + " · " + method + " " + path + " → " + res.statusCode()).save();
        String ctype = res.headers().firstValue("Content-Type").orElse("");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", res.statusCode());
        if (ctype.contains("json") || ctype.startsWith("text/") || res.body().length == 0) {
            String txt = new String(res.body(), StandardCharsets.UTF_8);
            if (txt.length() > MAX_BODY_CHARS) {
                out.put("truncated", true);
                txt = txt.substring(0, MAX_BODY_CHARS);
                out.put("note", "Kết quả quá dài, đã cắt. Dùng tham số lọc / phân trang (page, size) để lấy từng phần.");
                out.put("body", txt);
            } else if (ctype.contains("json") && !txt.isBlank()) {
                try { out.put("body", AppJson.MAPPER.readTree(txt)); } catch (Exception e) { out.put("body", txt); }
            } else {
                out.put("body", txt);
            }
        } else {
            out.put("note", "Phản hồi là tệp nhị phân (" + ctype + ", " + res.body().length + " byte) nên không hiển thị.");
        }
        Result r = ok(out);
        return new Result(r.text(), res.statusCode() >= 400);
    }

    private String port() {
        String p = env.getProperty("local.server.port");
        return p != null ? p : env.getProperty("server.port", "8080");
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static Map<String, Object> str(String desc) { return Map.of("type", "string", "description", desc); }

    private static Map<String, Object> tool(String name, String desc, Map<String, Object> props, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object"); schema.put("properties", props);
        if (!required.isEmpty()) schema.put("required", required);
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("name", name); t.put("description", desc); t.put("inputSchema", schema);
        return t;
    }
}
