package com.bosskin.it.timeclock;

import com.bosskin.util.AppJson;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Máy chấm công tuỳ chỉnh (CUSTOM = GENERIC đẩy lên / HTTP_PULL gọi vào máy) qua gói AI, đủ vòng:
 * xuất gói → AI trả JSON → xem trước CREATE / UPDATE → lưu → đọc lại cấu hình; bí mật không ra / không vào; sửa từng phần không ghi đè cấu hình / bí mật cũ.
 */
class TimeclockAiPackTest extends IntegrationTest {

    private static final ObjectMapper OM = AppJson.MAPPER;
    private static final String MARK = "********";
    private static final String PW = "S3CRET-PASSWORD-xyz";
    private static final String KEY = "LITERAL-API-KEY-123";

    @Autowired JdbcTemplate jdbc;
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;

    private static final Map<String, Object> MAPPING = Map.of("format", "JSON", "recordsPath", "events", "codeField", "who", "timeField", "at", "timeFormat", "ISO");

    private record Seed(Fixture.TestCompany c, long pullId, long pushId, long admsId, String ingestToken, String admsSerial) {}

    /** Số serial duy nhất toàn hệ thống: mỗi lần chạy một giá trị riêng (các test dùng chung CSDL). */
    private static String sn(String prefix) { return prefix + Long.toString(System.nanoTime() % 100_000_000_000L); }

    /** Ba máy có sẵn: HTTP_PULL (mật khẩu + header chứa khoá API viết thẳng, bật), GENERIC (đẩy lên, bật), ZK_ADMS. */
    private Seed seed() {
        var c = fixture.standardCompany();
        Map<String, Object> pull = new LinkedHashMap<>();
        pull.put("url", "https://clock.example.test/api/events?from={from}&to={to}&apikey=URLKEY-999");
        pull.put("method", "GET");
        pull.put("authType", "BASIC");
        pull.put("username", "admin");
        pull.put("password", PW);
        pull.put("headers", Map.of("X-Api-Key", KEY, "Accept", "application/json"));
        pull.put("intervalSeconds", 120);
        long pullId = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "HTTP_PULL", "name", "Máy gọi vào", "mapping", MAPPING, "pull", pull)).expectOk().id();
        var push = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "GENERIC", "name", "Máy đẩy lên",
            "mapping", Map.of("format", "JSON", "recordsPath", "data", "codeField", "uid", "timeField", "t", "timeFormat", "ISO"))).expectOk();
        String serial = sn("SNA");
        long admsId = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", serial, "name", "Máy ADMS")).expectOk().id();
        return new Seed(c, pullId, push.id(), admsId, push.text("ingestToken"), serial);
    }

    private JsonNode build(Fixture.TestCompany c, String token) {
        return api.post(token, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("timeclock_device"), "need", "",
            "includeMoney", false, "includePersonal", false)).expectOk().body();
    }

    /** Các dòng máy chấm công hiện có trong gói (khối ```json chứa tên máy), như AI đọc được. */
    private List<JsonNode> exportedRows(String markdown) throws Exception {
        List<JsonNode> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?s)```json\\n(.*?)\\n```").matcher(markdown);
        while (m.find()) {
            String block = m.group(1);
            if (!block.startsWith("{") || !block.contains("\"tcDevice.id\"") || !block.contains("Máy gọi vào")) continue;
            for (JsonNode n : OM.readTree("[" + block + "]")) out.add(n);
        }
        return out;
    }

    private JsonNode row(List<JsonNode> rows, String name) {
        return rows.stream().filter(r -> name.equals(r.path("tcDevice.name").asString())).findFirst().orElseThrow();
    }

    private Map<String, Object> pack(Object... rows) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bosskinPack", "1");
        m.put("packFingerprint", "abc123");
        m.put("data", Map.of("timeclock_device", List.of(rows)));
        return m;
    }

    private JsonNode preview(String token, Map<String, Object> pack) throws Exception {
        return api.post(token, "/api/v1/ai-pack/preview", Map.of("json", OM.writeValueAsString(pack))).expectOk().body();
    }

    private com.bosskin.support.Api.Res apply(String token, Map<String, Object> pack) throws Exception {
        return api.post(token, "/api/v1/ai-pack/apply", Map.of("json", OM.writeValueAsString(pack)));
    }

    private JsonNode device(Fixture.TestCompany c, long id) {
        for (JsonNode d : api.get(c.adminToken, "/api/v1/timeclock/devices").expectOk().body()) if (d.path("id").asLong() == id) return d;
        throw new AssertionError("không thấy máy " + id);
    }

    private String one(String sql, Object... args) { return jdbc.queryForObject(sql, String.class, args); }

    // ─── Xuất ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Xuất: gói có đủ cấu hình (URL, method, header, xác thực, chu kỳ, mapping) + schema; KHÔNG có mật khẩu / token / khoá API viết thẳng / mã nhận dữ liệu")
    void exportHasFullConfigButNoSecrets() throws Exception {
        var s = seed();
        JsonNode b = build(s.c(), s.c().adminToken);
        String md = b.path("markdown").asString();
        assertThat(md).contains("timeclock_device").contains("JSON Schema").contains("tcDevice.pull").contains("tcDevice.mapping").contains("CUSTOM");
        assertThat(md).as("mô tả schema + ví dụ đẩy / gọi vào máy đi kèm").contains("PUSH").contains("PULL").contains("codeStripLeadingZeros");
        assertThat(md).doesNotContain(PW).doesNotContain(KEY).doesNotContain("URLKEY-999").doesNotContain(s.ingestToken());
        assertThat(md).as("giá trị bí mật viết thẳng bị che").contains(MARK);

        List<JsonNode> rows = exportedRows(md);
        assertThat(rows).hasSize(3);
        JsonNode pull = row(rows, "Máy gọi vào");
        assertThat(pull.path("tcDevice.id").asString()).isEqualTo(String.valueOf(s.pullId()));
        assertThat(pull.path("tcDevice.vendor").asString()).isEqualTo("HTTP_PULL");
        assertThat(pull.path("tcDevice.mode").asString()).isEqualTo("PULL");
        assertThat(pull.path("tcDevice.pull").isObject()).as("đối tượng JSON lồng nhau, không phải chuỗi").isTrue();
        JsonNode p = pull.path("tcDevice.pull");
        assertThat(p.path("method").asString()).isEqualTo("GET");
        assertThat(p.path("authType").asString()).isEqualTo("BASIC");
        assertThat(p.path("username").asString()).isEqualTo("admin");
        assertThat(p.path("intervalSeconds").asInt()).isEqualTo(120);
        assertThat(p.path("headers").path("X-Api-Key").asString()).isEqualTo(MARK);
        assertThat(p.path("headers").path("Accept").asString()).isEqualTo("application/json");
        assertThat(p.path("url").asString()).contains("from={from}").contains("apikey=" + MARK);
        assertThat(p.has("password")).isFalse();
        assertThat(pull.path("tcDevice.mapping").path("codeField").asString()).isEqualTo("who");
        assertThat(pull.path("tcDevice.secretStatus").asString()).isEqualTo("OK");
        JsonNode push = row(rows, "Máy đẩy lên");
        assertThat(push.path("tcDevice.mode").asString()).isEqualTo("PUSH");
        assertThat(push.path("tcDevice.mapping").path("timeField").asString()).isEqualTo("t");
        assertThat(row(rows, "Máy ADMS").path("tcDevice.mapping").isMissingNode()).as("ZK_ADMS không có cấu hình").isTrue();
    }

    @Test
    @DisplayName("Quyền: người chỉ XEM máy (TIMECLOCK_VIEW) xuất Excel được nhưng ô cấu hình trống, không lộ địa chỉ / header; không thấy phần máy chấm công ở gói AI và không tạo được gói")
    void viewOnlyGetsNoConfig() throws Exception {
        var s = seed();
        String roleName = "Xem máy " + System.nanoTime();
        s.c().createRole(roleName, List.of("TIMECLOCK_VIEW", "EXCEL_EXPORT", "EXCEL_IMPORT"));
        var viewer = s.c().emp(3);
        s.c().setRole(viewer, roleName);
        String token = s.c().tokenOf(viewer);

        var r = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + token).header("Accept-Language", "en")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(OM.writeValueAsString(Map.of("types", List.of("timeclock_device")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).as("người xem xuất được phần mô tả").isEqualTo(200);
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(r.getContentAsByteArray()))) {
            var sh = wb.getSheet("Time Clocks");
            assertThat(sh).isNotNull();
            var head = sh.getRow(0);
            java.util.Set<Integer> configCols = new java.util.HashSet<>();
            StringBuilder all = new StringBuilder();
            for (var cell : head) {
                String h = cell.getStringCellValue();
                all.append(h).append('\n');
                if (h.startsWith("Reading Rules") || h.startsWith("Call Settings") || h.startsWith("Driver Config")) configCols.add(cell.getColumnIndex());
            }
            assertThat(configCols).as("có đủ ba cột cấu hình trong file").hasSize(3);
            for (int rowNum = 1; rowNum <= sh.getLastRowNum(); rowNum++) {
                var row = sh.getRow(rowNum);
                if (row == null) continue;
                for (var cell : row) {
                    all.append(cell.toString()).append('\n');
                    if (configCols.contains(cell.getColumnIndex())) assertThat(cell.toString()).as("ô cấu hình của người chỉ xem").isEmpty();
                }
            }
            assertThat(all.toString()).contains("Máy gọi vào").doesNotContain("clock.example.test").doesNotContain("X-Api-Key").doesNotContain("recordsPath");
        }
        JsonNode sections = api.get(token, "/api/v1/ai-pack/sections").expectOk().body();
        assertThat(sections.toString()).doesNotContain("timeclock_device").doesNotContain("timeclock_schema");
        var build = api.post(token, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("timeclock_device"), "need", "",
            "includeMoney", false, "includePersonal", false));
        assertThat(build.status()).isEqualTo(403);
        // và người có quyền quản lý thì có cả hai phần
        assertThat(api.get(s.c().adminToken, "/api/v1/ai-pack/sections").expectOk().body().toString()).contains("timeclock_device").contains("timeclock_schema");
    }

    // ─── Khác công ty ─────────────────────────────────────────────────

    @Test
    @DisplayName("Mã máy của công ty KHÁC không dùng được: nhập với tcDevice.id của máy công ty A bằng tài khoản công ty B → không tìm thấy, máy của A không đổi")
    void otherCompanyIdIsRejected() throws Exception {
        var a = seed();
        var b = fixture.standardCompany();
        String before = one("SELECT CONCAT(name, '|', pull_json, '|', config_version) FROM timeclock_devices WHERE id = ?", a.pullId());
        Map<String, Object> pk = pack(Map.of("tcDevice.id", String.valueOf(a.pullId()), "tcDevice.name", "Chiếm máy", "tcDevice.pull", Map.of("intervalSeconds", 30)));
        assertThat(preview(b.adminToken, pk).path("diffs").toString()).contains("error.timeclock.device_not_found");
        assertThat(apply(b.adminToken, pk).status()).isEqualTo(400);
        assertThat(one("SELECT CONCAT(name, '|', pull_json, '|', config_version) FROM timeclock_devices WHERE id = ?", a.pullId())).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, b.id)).isZero();
    }

    // ─── Máy driver có sẵn (WebSocket): chỉ sửa cấu hình ──────────────

    @Test
    @DisplayName("driverConfig của máy WebSocket có sẵn: xuất không có token; nhập lại nguyên bản xuất = không đổi (phiên bản + bí mật còn nguyên); sửa một khoá đúng diff và giữ token; đổi địa chỉ mà cần token thì bị chặn")
    void driverConfigUpdate() throws Exception {
        var c = fixture.standardCompany();
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "WEBSOCKET", "name", "Máy WS", "active", false, "mapping", MAPPING,
            "driverConfig", Map.of("url", "wss://ws.example.test/events", "authType", "BEARER", "pingSeconds", 30),
            "secrets", Map.of("token", "WS-TOKEN-SECRET"))).expectOk().id();
        String secretsBefore = one("SELECT secrets_json FROM timeclock_devices WHERE id = ?", id);
        int versionBefore = jdbc.queryForObject("SELECT config_version FROM timeclock_devices WHERE id = ?", Integer.class, id);

        String md = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("timeclock_device"), "need", "",
            "includeMoney", false, "includePersonal", false)).expectOk().body().path("markdown").asString();
        assertThat(md).doesNotContain("WS-TOKEN-SECRET");
        Matcher m = Pattern.compile("(?s)```json\\n(.*?)\\n```").matcher(md);
        JsonNode exported = null;
        while (m.find()) {
            String block = m.group(1);
            if (block.startsWith("{") && block.contains("\"tcDevice.id\"") && block.contains("Máy WS")) exported = OM.readTree("[" + block + "]").get(0);
        }
        assertThat(exported).isNotNull();
        assertThat(exported.path("tcDevice.vendor").asString()).isEqualTo("WEBSOCKET");
        assertThat(exported.path("tcDevice.mode").asString()).isEqualTo("STREAM");
        assertThat(exported.path("tcDevice.driverConfig").path("url").asString()).isEqualTo("wss://ws.example.test/events");
        assertThat(exported.path("tcDevice.driverConfig").path("pingSeconds").asInt()).isEqualTo(30);
        assertThat(exported.path("tcDevice.secretStatus").asString()).isEqualTo("OK");

        Map<String, Object> same = pack(exported);
        assertThat(preview(c.adminToken, same).path("diffs").path("timeclock_device").toString()).isEqualTo("[]");
        apply(c.adminToken, same).expectOk();
        assertThat(jdbc.queryForObject("SELECT config_version FROM timeclock_devices WHERE id = ?", Integer.class, id)).isEqualTo(versionBefore);
        assertThat(one("SELECT secrets_json FROM timeclock_devices WHERE id = ?", id)).isEqualTo(secretsBefore);

        Map<String, Object> change = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", Map.of("pingSeconds", 45)));
        JsonNode diffs = preview(c.adminToken, change).path("diffs").path("timeclock_device");
        assertThat(diffs).hasSize(1);
        assertThat(diffs.get(0).path("summary").asString()).isEqualTo("driverConfig.pingSeconds:30→45");
        apply(c.adminToken, change).expectOk();
        JsonNode d = device(c, id);
        assertThat(d.path("driverConfig").path("pingSeconds").asInt()).isEqualTo(45);
        assertThat(d.path("driverConfig").path("url").asString()).isEqualTo("wss://ws.example.test/events");
        assertThat(d.path("secretsSet").toString()).contains("token");
        assertThat(one("SELECT secrets_json FROM timeclock_devices WHERE id = ?", id)).as("token đã lưu giữ nguyên").isEqualTo(secretsBefore);
        assertThat(jdbc.queryForObject("SELECT config_version FROM timeclock_devices WHERE id = ?", Integer.class, id)).isEqualTo(versionBefore + 1);

        // đổi địa chỉ khi máy đang TẮT: được, nhưng token cũ không đi theo → máy lại "chờ bí mật"
        Map<String, Object> move = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", Map.of("url", "wss://other.example.test/x")));
        assertThat(preview(c.adminToken, move).path("diffs").toString()).doesNotContain("\"error\":\"");
        apply(c.adminToken, move).expectOk();
        assertThat(device(c, id).path("driverConfig").path("url").asString()).isEqualTo("wss://other.example.test/x");
        assertThat(device(c, id).path("pendingSecret").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("SELECT secrets_json IS NULL FROM timeclock_devices WHERE id = ?", Integer.class, id)).as("token cũ không đi theo địa chỉ mới").isEqualTo(1);
        // và muốn bật cùng lúc thì bị chặn
        Map<String, Object> moveBack = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.active", "true", "tcDevice.driverConfig", Map.of("url", "wss://ws.example.test/events")));
        assertThat(preview(c.adminToken, moveBack).path("diffs").toString()).contains("error.timeclock.config_invalid|token");
        // khoá bí mật trong driverConfig bị từ chối
        Map<String, Object> leak = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", Map.of("token", "x")));
        assertThat(preview(c.adminToken, leak).path("diffs").toString()).contains("import_secret_not_allowed|driverConfig.token");
    }

    // ─── Nhập lại / sửa từng phần ──────────────────────────────────────

    @Test
    @DisplayName("Nhập lại nguyên gói vừa xuất = KHÔNG ĐỔI; cấu hình và bí mật đã lưu còn nguyên")
    void reimportOfExportIsNoChange() throws Exception {
        var s = seed();
        String secretBefore = one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId());
        String pullJsonBefore = one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId());
        int versionBefore = jdbc.queryForObject("SELECT config_version FROM timeclock_devices WHERE id = ?", Integer.class, s.pullId());
        List<JsonNode> rows = exportedRows(build(s.c(), s.c().adminToken).path("markdown").asString());
        Map<String, Object> pk = pack(rows.toArray());
        JsonNode pv = preview(s.c().adminToken, pk);
        assertThat(pv.path("diffs").path("timeclock_device").toString()).as("không có dòng thay đổi / lỗi nào").isEqualTo("[]");
        apply(s.c().adminToken, pk).expectOk();
        assertThat(one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId())).isEqualTo(secretBefore);
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId())).as("giá trị header / URL viết thẳng không bị dấu che ghi đè").isEqualTo(pullJsonBefore);
        assertThat(jdbc.queryForObject("SELECT config_version FROM timeclock_devices WHERE id = ?", Integer.class, s.pullId())).isEqualTo(versionBefore);
    }

    @Test
    @DisplayName("Sửa từng phần: chỉ gửi mã máy + chu kỳ → xem trước đúng UPDATE, lưu xong đọc lại thấy chu kỳ mới; URL, header (kể cả khoá viết thẳng), mật khẩu, mapping còn nguyên")
    void partialUpdateKeepsEverythingElse() throws Exception {
        var s = seed();
        String secretBefore = one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId());
        Map<String, Object> pk = pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.pull", Map.of("intervalSeconds", 60)));
        JsonNode pv = preview(s.c().adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(pv).hasSize(1);
        assertThat(pv.get(0).path("summary").asString()).isEqualTo("pull.intervalSeconds:120→60");
        assertThat(pv.get(0).path("error").isNull()).isTrue();
        assertThat(jdbc.queryForObject("SELECT config_version FROM timeclock_devices WHERE id = ?", Integer.class, s.pullId())).as("xem trước không ghi").isEqualTo(1);

        apply(s.c().adminToken, pk).expectOk();
        JsonNode d = device(s.c(), s.pullId());
        assertThat(d.path("pull").path("intervalSeconds").asInt()).isEqualTo(60);
        assertThat(d.path("pull").path("url").asString()).contains("apikey=URLKEY-999");
        assertThat(d.path("pull").path("headers").path("X-Api-Key").asString()).as("màn hình chỉ thấy dấu che").isEqualTo(MARK);
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId())).as("giá trị thật vẫn còn trong CSDL").contains(KEY);
        assertThat(d.path("pull").path("authType").asString()).isEqualTo("BASIC");
        assertThat(d.path("mapping").path("codeField").asString()).isEqualTo("who");
        assertThat(d.path("pullHasSecret").asBoolean()).isTrue();
        assertThat(one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId())).isEqualTo(secretBefore);
        assertThat(d.path("pull").has("password")).isFalse();
        assertThat(d.path("active").asBoolean()).isTrue();

        // gói cũ vẫn vào lại được: bản xuất mới phản ánh chu kỳ 60
        assertThat(preview(s.c().adminToken, pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.pull", Map.of("intervalSeconds", 60))))
            .path("diffs").path("timeclock_device").toString()).isEqualTo("[]");
    }

    @Test
    @DisplayName("SOCKET qua gói AI: tạo máy TCP / UDP hỏi – đáp bằng JSON (luôn tắt), khoá lạ / bí mật / cổng thư bị từ chối, xuất rồi nhập lại không đổi")
    void socketDevice() throws Exception {
        var s = seed();
        String name = "Socket " + System.nanoTime();
        Map<String, Object> cfg = new LinkedHashMap<>();
        cfg.put("host", "clock.example.test");
        cfg.put("port", 7000);
        cfg.put("protocol", "UDP");
        cfg.put("request", "EVENTS {from} {to}\\n");
        cfg.put("readUntil", "\\n");
        Map<String, Object> mapping = Map.of("format", "TEXT", "textLayout", "KEYVALUE", "delimiter", ";", "codeField", "pin", "timeField", "time", "timeFormat", "ISO");
        Map<String, Object> pk = pack(Map.of("tcDevice.vendor", "SOCKET", "tcDevice.name", name, "tcDevice.driverConfig", cfg, "tcDevice.mapping", mapping));
        JsonNode d = preview(s.c().adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(d.get(0).path("error").isNull()).as(d.toString()).isTrue();
        apply(s.c().adminToken, pk).expectOk();
        Long id = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE name = ?", Long.class, name);
        assertThat(one("SELECT vendor FROM timeclock_devices WHERE id = ?", id)).isEqualTo("SOCKET");
        assertThat(jdbc.queryForObject("SELECT active FROM timeclock_devices WHERE id = ?", Integer.class, id)).as("luôn tắt").isZero();
        assertThat(one("SELECT mapping_json FROM timeclock_devices WHERE id = ?", id)).contains("\"TEXT\"");

        // nhập lại nguyên cấu hình đã lưu = không đổi
        Map<String, Object> same = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", cfg, "tcDevice.mapping", mapping));
        assertThat(preview(s.c().adminToken, same).path("diffs").path("timeclock_device").toString()).isEqualTo("[]");

        for (var bad : List.<Map<String, Object>>of(Map.of("host", "h.example.test", "port", 25, "request", "X"), Map.of("host", "h.example.test", "port", 7000, "request", "X", "colour", "red"),
            Map.of("host", "h.example.test", "port", 7000, "request", "X", "password", "leak"))) {
            Map<String, Object> badPack = pack(Map.of("tcDevice.vendor", "SOCKET", "tcDevice.name", "Sai " + System.nanoTime(), "tcDevice.driverConfig", bad, "tcDevice.mapping", mapping));
            assertThat(apply(s.c().adminToken, badPack).status()).as(bad.toString()).isEqualTo(400);
        }
    }

    @Test
    @DisplayName("Mọi ví dụ JSON trong tài liệu cho AI (vi + en) đều qua xem trước không lỗi — tài liệu và schema không lệch nhau; gói thiếu phần Máy chấm công hướng dẫn tạo lại gói")
    void documentedExamplesPassPreview() throws Exception {
        var s = seed();
        int checked = 0;
        for (String file : List.of("aipack/timeclock_vi.md", "aipack/timeclock_en.md")) {
            String md;
            try (var in = getClass().getClassLoader().getResourceAsStream(file)) {
                md = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            var m = java.util.regex.Pattern.compile("```json\\n(.*?)\\n```", java.util.regex.Pattern.DOTALL).matcher(md);
            while (m.find()) {
                JsonNode node = OM.readTree(m.group(1));
                boolean example = node.isObject() && node.size() > 0;
                for (String k : node.propertyNames()) if (!k.startsWith("tcDevice.")) example = false;
                if (!example) continue; // khối JSON Schema
                Map<String, Object> row = OM.convertValue(node, new tools.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {});
                if (row.containsKey("tcDevice.id")) row.put("tcDevice.id", String.valueOf(s.pullId())); // ví dụ sửa một phần: dùng máy có thật
                if (row.containsKey("tcDevice.name")) row.put("tcDevice.name", row.get("tcDevice.name") + " " + System.nanoTime());
                JsonNode diffs = preview(s.c().adminToken, pack(row)).path("diffs").path("timeclock_device");
                assertThat(diffs).as(file + " " + m.group(1).substring(0, Math.min(80, m.group(1).length()))).isNotEmpty();
                assertThat(diffs.get(0).path("error").isNull()).as(file + " → " + diffs).isTrue();
                checked++;
            }
        }
        assertThat(checked).as("số ví dụ đã kiểm (PUSH, PULL, WebSocket, sửa một phần, HYBRID, SOCKET, XML, TEXT × 2 ngôn ngữ)").isGreaterThanOrEqualTo(16);

        String vi = api.post(s.c().adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("department"), "need", "x",
            "includeMoney", false, "includePersonal", false)).expectOk().body().path("markdown").asString();
        assertThat(vi).as("lời nhắc tiếng Việt chỉ cho AI cách xử lý khi gói thiếu phần cần dùng").contains("tạo lại gói");
        String en = api.call(org.springframework.http.HttpMethod.POST, s.c().adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("department"),
            "need", "x", "includeMoney", false, "includePersonal", false), Map.of("Accept-Language", "en")).expectOk().body().path("markdown").asString();
        assertThat(en).as("lời nhắc tiếng Anh").contains("regenerate the pack");
    }

    @Test
    @DisplayName("SOCKET: mật khẩu viết thẳng trong lệnh gửi (tạo ở màn hình) không lộ ở gói xuất; sửa một phần bằng gói AI giữ nguyên lệnh thật; gói AI không đưa được mật khẩu viết thẳng vào")
    void socketRequestCredentialsStayOut() throws Exception {
        var s = seed();
        String name = "SockPw " + System.nanoTime();
        long id = api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "SOCKET", "name", name, "acceptFrom", "2026-01-01", "active", false,
            "driverConfig", Map.of("host", "clock.example.test", "port", 7000, "request", "AUTH password=hunter2 {from}\\n"),
            "mapping", Map.of("format", "JSON", "codeField", "who", "timeField", "at"))).expectOk().id();
        String md = build(s.c(), s.c().adminToken).path("markdown").asString();
        assertThat(md).as("gói xuất không chứa mật khẩu viết thẳng").doesNotContain("hunter2");
        assertThat(md).contains("password=" + MARK);

        Map<String, Object> partial = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", Map.of("timeoutSeconds", 7)));
        assertThat(apply(s.c().adminToken, partial).status()).isEqualTo(200);
        String stored = one("SELECT driver_json FROM timeclock_devices WHERE id = ?", id);
        assertThat(stored).as("giá trị thật còn nguyên, không bị thay bằng dấu che").contains("password=hunter2").doesNotContain(MARK).contains("\"timeoutSeconds\":7");

        // gửi lại đúng bản xuất (có dấu che) = không đổi; gửi mật khẩu viết thẳng mới = bị từ chối
        Map<String, Object> echo = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", Map.of("request", "AUTH password=" + MARK + " {from}\\n")));
        assertThat(preview(s.c().adminToken, echo).path("diffs").path("timeclock_device").toString()).isEqualTo("[]");
        Map<String, Object> leak = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.driverConfig", Map.of("request", "AUTH password=newsecret {from}\\n")));
        assertThat(apply(s.c().adminToken, leak).status()).isEqualTo(400);
        assertThat(one("SELECT driver_json FROM timeclock_devices WHERE id = ?", id)).doesNotContain("newsecret");
    }

    @Test
    @DisplayName("HYBRID qua gói AI: máy gọi vào đã có mã đẩy xuất mode HYBRID; nhập lại nguyên dòng đó không đổi; mode HYBRID hợp lệ để tạo máy gọi vào")
    void hybridMode() throws Exception {
        var s = seed();
        api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.pullId() + "/regenerate-token", Map.of()).expectOk();
        assertThat(build(s.c(), s.c().adminToken).path("markdown").asString()).contains("\"tcDevice.mode\":\"HYBRID\"");
        Map<String, Object> same = pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.mode", "HYBRID"));
        assertThat(preview(s.c().adminToken, same).path("diffs").path("timeclock_device").toString()).isEqualTo("[]");
        Map<String, Object> create = pack(Map.of("tcDevice.vendor", "CUSTOM", "tcDevice.mode", "HYBRID", "tcDevice.name", "Hybrid " + System.nanoTime(),
            "tcDevice.mapping", Map.of("format", "JSON", "recordsPath", "events", "codeField", "who", "timeField", "at"),
            "tcDevice.pull", Map.of("url", "https://clock.example.test/events")));
        JsonNode diffs = preview(s.c().adminToken, create).path("diffs").path("timeclock_device");
        assertThat(diffs.get(0).path("error").isNull()).as(diffs.toString()).isTrue();
        assertThat(diffs.get(0).path("summary").asString()).contains("HTTP_PULL");
    }

    @Test
    @DisplayName("Khoá header: nhập không ghi đè / không mở khoá dòng đã có; dòng mới nhập bình thường rồi bị che ở lần xuất sau; bản xuất ghi rõ danh sách khoá")
    void protectedRowsKeptAndNewRowsAllowed() throws Exception {
        var s = seed();
        String id = String.valueOf(s.pullId());
        assertThat(build(s.c(), s.c().adminToken).path("markdown").asString()).as("bản xuất ghi rõ dòng nào được bảo vệ").contains("\"lockedHeaders\"");

        Map<String, Object> hack = pack(Map.of("tcDevice.id", id, "tcDevice.pull",
            Map.of("headers", Map.of("X-Api-Key", "HACKED", "X-Client-Id", "client-77"), "lockedHeaders", List.of())));
        assertThat(apply(s.c().adminToken, hack).status()).isEqualTo(200);
        String stored = one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId());
        assertThat(stored).as("giá trị đang khoá không bị ghi đè").contains(KEY).doesNotContain("HACKED");
        assertThat(stored).as("dòng mới được lưu bình thường").contains("client-77");
        assertThat(device(s.c(), s.pullId()).path("pull").path("lockedHeaders").toString()).as("khoá cũ giữ; dòng mới do gói tự khai không khoá").contains("X-Api-Key").doesNotContain("X-Client-Id");

        // dòng mới tên lạ, gói không nói gì về khoá: nhập được và mặc định khoá (che từ lần xuất sau)
        Map<String, Object> fresh = pack(Map.of("tcDevice.id", id, "tcDevice.pull", Map.of("headers", Map.of("X-Brand-New", "secret-9"))));
        assertThat(apply(s.c().adminToken, fresh).status()).isEqualTo(200);
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId())).contains("secret-9");
        assertThat(build(s.c(), s.c().adminToken).path("markdown").asString()).doesNotContain("secret-9").doesNotContain(KEY);
    }

    @Test
    @DisplayName("Sửa header: dấu che = giữ khoá cũ, thêm header dùng {password}, bỏ header bằng null, đổi tên máy theo mã không tạo máy trùng; mapping gộp từng khoá + bộ lọc mới")
    void headersMarksAndMappingMerge() throws Exception {
        var s = seed();
        Map<String, Object> pull = new LinkedHashMap<>();
        pull.put("headers", new LinkedHashMap<>(Map.of("X-Api-Key", MARK, "X-Tenant", "acme", "Accept", "")));
        pull.put("lockedHeaders", List.of("X-Api-Key")); // X-Tenant là tên lạ nên mặc định khoá: gói tự khai không khoá thì mới nhận giá trị viết thẳng
        Map<String, Object> mapping = new LinkedHashMap<>();
        mapping.put("timeFormat", "yyyy-MM-dd HH:mm:ss");
        mapping.put("filters", List.of(Map.of("field", "type", "op", "IN", "values", List.of("IN", "OUT"))));
        mapping.put("codeStripLeadingZeros", true);
        Map<String, Object> pk = pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.name", "Máy gọi vào (đổi tên)", "tcDevice.pull", pull, "tcDevice.mapping", mapping));
        JsonNode diffs = preview(s.c().adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(diffs).hasSize(1);
        String summary = diffs.get(0).path("summary").asString();
        assertThat(summary).contains("name:Máy gọi vào→Máy gọi vào (đổi tên)").contains("pull.headers.X-Tenant:→acme").contains("mapping.timeFormat:ISO→yyyy-MM-dd HH:mm:ss")
            .contains("mapping.filters").contains("mapping.codeStripLeadingZeros:→true").doesNotContain(KEY);
        apply(s.c().adminToken, pk).expectOk();
        JsonNode d = device(s.c(), s.pullId());
        assertThat(d.path("name").asString()).isEqualTo("Máy gọi vào (đổi tên)");
        assertThat(d.path("pull").path("headers").path("X-Api-Key").asString()).as("màn hình chỉ thấy dấu che").isEqualTo(MARK);
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId())).as("dấu che → giữ khoá cũ").contains(KEY);
        assertThat(d.path("pull").path("headers").path("X-Tenant").asString()).isEqualTo("acme");
        assertThat(d.path("mapping").path("codeField").asString()).as("khoá mapping không gửi giữ nguyên").isEqualTo("who");
        assertThat(d.path("mapping").path("timeFormat").asString()).isEqualTo("yyyy-MM-dd HH:mm:ss");
        assertThat(d.path("mapping").path("filters").get(0).path("values")).hasSize(2);
        assertThat(d.path("mapping").path("codeStripLeadingZeros").asBoolean()).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, s.c().id)).as("không tạo máy trùng").isEqualTo(3);

        // bỏ header bằng null
        Map<String, Object> drop = new LinkedHashMap<>();
        drop.put("headers", java.util.Collections.singletonMap("X-Tenant", null));
        apply(s.c().adminToken, pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.pull", drop))).expectOk();
        assertThat(device(s.c(), s.pullId()).path("pull").path("headers").has("X-Tenant")).isFalse();
    }

    @Test
    @DisplayName("Đổi địa chỉ gọi mà máy đang BẬT cần mật khẩu: mật khẩu cũ không đi theo địa chỉ mới → xem trước báo lỗi, nhập thật bị chặn, dữ liệu giữ nguyên")
    void urlChangeDropsSecretAndBlocksActiveDevice() throws Exception {
        var s = seed();
        String secretBefore = one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId());
        Map<String, Object> pk = pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.pull", Map.of("url", "https://other.example.test/api/events")));
        JsonNode diffs = preview(s.c().adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(diffs.toString()).contains("error.timeclock.secret_missing");
        assertThat(apply(s.c().adminToken, pk).status()).isEqualTo(400);
        assertThat(one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId())).isEqualTo(secretBefore);
        assertThat(device(s.c(), s.pullId()).path("pull").path("url").asString()).contains("clock.example.test");

        // cùng thay đổi nhưng đồng thời TẮT máy: được (người dùng nhập lại mật khẩu rồi bật)
        pk = pack(Map.of("tcDevice.id", String.valueOf(s.pullId()), "tcDevice.active", "false", "tcDevice.pull", Map.of("url", "https://other.example.test/api/events")));
        assertThat(preview(s.c().adminToken, pk).path("diffs").path("timeclock_device").toString()).doesNotContain("error.");
        apply(s.c().adminToken, pk).expectOk();
        JsonNode d = device(s.c(), s.pullId());
        assertThat(d.path("active").asBoolean()).isFalse();
        assertThat(d.path("pullHasSecret").asBoolean()).as("mật khẩu cũ bị bỏ").isFalse();
        assertThat(d.path("pendingSecret").asBoolean()).isTrue();
        var enable = api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.pullId(), Map.of("name", "Máy gọi vào", "active", true));
        assertThat(enable.status()).isEqualTo(409);
        assertThat(enable.raw()).contains("error.timeclock.secret_missing");
    }

    // ─── Thân yêu cầu, tham số URL, tương thích màn hình ──────────────

    @Test
    @DisplayName("Giữ cấu trúc khi che: thân yêu cầu chỉ che giá trị bí mật; tham số URL thêm / sửa / xoá từng cái; dấu che khôi phục đúng; màn hình cũ không xoá mất trường mới; xoá bằng null thật sự xoá")
    void bodyStructureQueryParamsAndLegacyScreen() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> pull = new LinkedHashMap<>();
        pull.put("url", "https://clock2.example.test/api/events");
        pull.put("method", "POST");
        pull.put("authType", "NONE");
        pull.put("body", "{\"user\":\"admin\",\"password\":\"BODYPW-77\",\"from\":\"{from}\"}");
        pull.put("queryParams", Map.of("limit", "500", "api_key", "QPSECRET-5"));
        pull.put("intervalSeconds", 300);
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "HTTP_PULL", "name", "Máy thân yêu cầu", "mapping", MAPPING, "pull", pull)).expectOk().id();
        String pullJsonBefore = one("SELECT pull_json FROM timeclock_devices WHERE id = ?", id);

        String md = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("timeclock_device"), "need", "",
            "includeMoney", false, "includePersonal", false)).expectOk().body().path("markdown").asString();
        assertThat(md).doesNotContain("BODYPW-77").doesNotContain("QPSECRET-5");
        JsonNode exported = null;
        Matcher m = Pattern.compile("(?s)```json\\n(.*?)\\n```").matcher(md);
        while (m.find()) {
            String block = m.group(1);
            if (block.startsWith("{") && block.contains("\"tcDevice.id\"") && block.contains("Máy thân yêu cầu")) exported = OM.readTree("[" + block + "]").get(0);
        }
        assertThat(exported).isNotNull();
        JsonNode p = exported.path("tcDevice.pull");
        assertThat(p.path("body").asString()).as("cấu trúc thân còn nguyên, chỉ giá trị bí mật bị che")
            .isEqualTo("{\"user\":\"admin\",\"password\":\"" + MARK + "\",\"from\":\"{from}\"}");
        assertThat(p.path("queryParams").path("limit").asString()).isEqualTo("500");
        assertThat(p.path("queryParams").path("api_key").asString()).isEqualTo(MARK);

        // nhập lại nguyên bản xuất = không đổi, dữ liệu lưu còn nguyên
        Map<String, Object> same = pack(exported);
        assertThat(preview(c.adminToken, same).path("diffs").path("timeclock_device").toString()).isEqualTo("[]");
        apply(c.adminToken, same).expectOk();
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", id)).isEqualTo(pullJsonBefore);

        // sửa từng phần: đổi user trong thân (dấu che giữ mật khẩu), đổi / thêm / bỏ tham số
        Map<String, Object> pull2 = new LinkedHashMap<>();
        pull2.put("body", "{\"user\":\"boss\",\"password\":\"" + MARK + "\",\"from\":\"{from}\"}");
        Map<String, Object> qp = new LinkedHashMap<>();
        qp.put("limit", "1000");
        qp.put("type", "hr");
        pull2.put("queryParams", qp);
        Map<String, Object> change = pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.pull", pull2,
            "tcDevice.mapping", Map.of("filters", List.of(Map.of("field", "type", "op", "EQ", "value", "IN")), "codePrefix", "NV")));
        String summary = preview(c.adminToken, change).path("diffs").path("timeclock_device").get(0).path("summary").asString();
        assertThat(summary).contains("pull.queryParams.limit:500→1000").contains("pull.queryParams.type:→hr").contains("pull.body:")
            .doesNotContain("BODYPW-77").doesNotContain("QPSECRET-5");
        apply(c.adminToken, change).expectOk();
        JsonNode d = device(c, id);
        assertThat(d.path("pull").path("body").asString()).isEqualTo("{\"user\":\"boss\",\"password\":\"BODYPW-77\",\"from\":\"{from}\"}");
        assertThat(d.path("pull").path("queryParams").path("limit").asString()).isEqualTo("1000");
        assertThat(d.path("pull").path("queryParams").path("type").asString()).isEqualTo("hr");
        assertThat(d.path("pull").path("queryParams").path("api_key").asString()).as("màn hình chỉ thấy dấu che").isEqualTo(MARK);
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", id)).as("khoá giữ nguyên theo dấu che").contains("QPSECRET-5");
        assertThat(d.path("mapping").path("filters")).hasSize(1);

        // màn hình cũ (không biết tham số URL / bộ lọc) lưu lại → các trường mới KHÔNG bị xoá
        Map<String, Object> legacyPull = new LinkedHashMap<>();
        legacyPull.put("url", "https://clock2.example.test/api/events");
        legacyPull.put("method", "POST");
        legacyPull.put("authType", "NONE");
        legacyPull.put("body", "{\"user\":\"boss\",\"password\":\"BODYPW-77\",\"from\":\"{from}\"}");
        legacyPull.put("intervalSeconds", 200);
        api.put(c.adminToken, "/api/v1/timeclock/devices/" + id, Map.of("name", "Máy thân yêu cầu", "mapping", MAPPING, "pull", legacyPull)).expectOk();
        d = device(c, id);
        assertThat(d.path("pull").path("intervalSeconds").asInt()).isEqualTo(200);
        assertThat(d.path("pull").path("queryParams").path("limit").asString()).as("màn hình cũ không xoá tham số URL").isEqualTo("1000");
        assertThat(d.path("mapping").path("filters")).as("màn hình cũ không xoá bộ lọc").hasSize(1);
        assertThat(d.path("mapping").path("codePrefix").asString()).isEqualTo("NV");

        // xoá bằng null thì xoá thật: từng tham số, rồi toàn bộ tham số + bộ lọc + tiền tố
        Map<String, Object> q1 = new LinkedHashMap<>();
        q1.put("type", null);
        apply(c.adminToken, pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.pull", Map.of("queryParams", q1)))).expectOk();
        assertThat(device(c, id).path("pull").path("queryParams").has("type")).isFalse();
        assertThat(device(c, id).path("pull").path("queryParams").has("limit")).isTrue();
        Map<String, Object> qAll = new LinkedHashMap<>();
        qAll.put("limit", null);
        qAll.put("api_key", null);
        Map<String, Object> mClear = new LinkedHashMap<>();
        mClear.put("filters", null);
        mClear.put("codePrefix", null);
        apply(c.adminToken, pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.pull", Map.of("queryParams", qAll), "tcDevice.mapping", mClear))).expectOk();
        d = device(c, id);
        assertThat(d.path("pull").path("queryParams").isMissingNode() || d.path("pull").path("queryParams").isNull() || d.path("pull").path("queryParams").isEmpty()).isTrue();
        assertThat(d.path("mapping").path("filters").isMissingNode() || d.path("mapping").path("filters").isNull() || d.path("mapping").path("filters").isEmpty()).isTrue();
        assertThat(d.path("mapping").path("codePrefix").isMissingNode() || d.path("mapping").path("codePrefix").isNull()).isTrue();
        assertThat(d.path("mapping").path("codeField").asString()).as("phần còn lại giữ nguyên").isEqualTo("who");

        // thân có bí mật viết thẳng vẫn bị từ chối (header / tham số mới thì nhập bình thường)
        for (Map<String, Object> bad : List.<Map<String, Object>>of(Map.of("body", "{\"password\":\"hunter2\"}"))) {
            assertThat(preview(c.adminToken, pack(Map.of("tcDevice.id", String.valueOf(id), "tcDevice.pull", bad))).path("diffs").toString())
                .contains("import_secret_not_allowed");
        }
    }

    // ─── Máy đẩy lên đọc header; máy driver tạo bằng JSON ─────────────

    @Test
    @DisplayName("Máy đẩy lên (CUSTOM PUSH): cách đọc lấy mã nhân viên và bộ lọc từ HEADER của yêu cầu, mã nhận dữ liệu gửi bằng header X-Timeclock-Token (không nằm trong địa chỉ)")
    void pushDeviceReadsRequestHeaders() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("tcDevice.vendor", "CUSTOM");
        row.put("tcDevice.mode", "PUSH");
        row.put("tcDevice.name", "Máy đẩy header");
        row.put("tcDevice.mapping", Map.of("format", "JSON", "recordsPath", "events", "codeField", "header:X-Badge", "timeField", "at", "timeFormat", "ISO",
            "filters", List.of(Map.of("field", "header:X-Event", "op", "EQ", "value", "punch"))));
        Map<String, Object> pk = pack(row);
        assertThat(preview(c.adminToken, pk).path("diffs").path("timeclock_device").toString()).doesNotContain("\"error\":\"");
        apply(c.adminToken, pk).expectOk();
        long id = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE company_id = ? AND name = 'Máy đẩy header'", Long.class, c.id);
        String token = api.post(c.adminToken, "/api/v1/timeclock/devices/" + id + "/regenerate-token", Map.of()).expectOk().text("ingestToken");
        api.put(c.adminToken, "/api/v1/timeclock/devices/" + id, Map.of("name", "Máy đẩy header", "active", true, "acceptFrom", "2026-01-01")).expectOk();

        String body = "{\"events\":[{\"at\":\"2026-11-02T07:58:03+07:00\"}]}";
        var ok = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/public/timeclock/push")
                .header("X-Timeclock-Token", token).header("X-Badge", "7777").header("X-Event", "punch")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertThat(ok.getStatus()).isEqualTo(200);
        JsonNode res = OM.readTree(ok.getContentAsString());
        assertThat(res.path("received").asInt()).isEqualTo(1);
        assertThat(res.path("unmapped").asInt()).as("mã 7777 lấy từ header, chưa gán cho nhân viên nào").isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ? AND code = '7777'", Integer.class, id)).isEqualTo(1);

        var filtered = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/public/timeclock/push")
                .header("X-Timeclock-Token", token).header("X-Badge", "8888").header("X-Event", "door")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertThat(filtered.getStatus()).isEqualTo(200);
        assertThat(OM.readTree(filtered.getContentAsString()).path("received").asInt()).as("bị bộ lọc header loại, không tính lỗi").isZero();
        var bad = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/public/timeclock/push")
                .header("X-Badge", "7777").header("X-Event", "punch").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertThat(bad.getStatus()).as("thiếu mã nhận dữ liệu").isEqualTo(401);

        // Ô thử cấu hình nhận header giả định
        Map<String, Object> test = new LinkedHashMap<>();
        test.put("mapping", Map.of("format", "JSON", "recordsPath", "events", "codeField", "header:X-Badge", "timeField", "at", "timeFormat", "ISO"));
        test.put("sample", body);
        test.put("headers", Map.of("X-Badge", "123"));
        assertThat(api.post(c.adminToken, "/api/v1/timeclock/mapping/test", test).expectOk().body().path("rows").get(0).path("code").asString()).isEqualTo("123");
    }

    @Test
    @DisplayName("Tạo máy ZK_TCP / WebSocket / MQTT bằng JSON: luôn tắt, không lưu bí mật, WebSocket cần token thì 'chờ bí mật' và bật bị chặn tới khi nhập tay; ZK_TCP không cần bí mật; khoá lạ / bí mật bị từ chối")
    void createDriverDevices() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> ws = new LinkedHashMap<>();
        ws.put("tcDevice.vendor", "WEBSOCKET");
        ws.put("tcDevice.name", "WS (AI)");
        ws.put("tcDevice.mapping", MAPPING);
        ws.put("tcDevice.driverConfig", Map.of("url", "wss://ws.example.test/events", "authType", "BEARER", "pingSeconds", 30));
        Map<String, Object> mqtt = new LinkedHashMap<>();
        mqtt.put("tcDevice.vendor", "MQTT");
        mqtt.put("tcDevice.name", "MQTT (AI)");
        mqtt.put("tcDevice.mapping", MAPPING);
        mqtt.put("tcDevice.driverConfig", Map.of("brokerUrl", "ssl://mqtt.example.test", "topic", "clock/events", "username", "bosskin", "qos", 1));
        Map<String, Object> zk = new LinkedHashMap<>();
        zk.put("tcDevice.vendor", "ZK_TCP");
        zk.put("tcDevice.name", "ZK (AI)");
        zk.put("tcDevice.driverConfig", Map.of("host", "192.168.1.60", "port", 4370, "intervalSeconds", 300));
        Map<String, Object> pk = pack(ws, mqtt, zk);

        JsonNode diffs = preview(c.adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(diffs).hasSize(3);
        assertThat(diffs.toString()).doesNotContain("\"error\":\"");
        assertThat(diffs.get(0).path("summary").asString()).startsWith("preview.create:WEBSOCKET|WS (AI)").contains("wss://ws.example.test/events");
        assertThat(diffs.get(2).path("summary").asString()).contains("192.168.1.60");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, c.id)).as("xem trước không ghi").isZero();

        apply(c.adminToken, pk).expectOk();
        long wsId = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE company_id = ? AND name = 'WS (AI)'", Long.class, c.id);
        long mqttId = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE company_id = ? AND name = 'MQTT (AI)'", Long.class, c.id);
        long zkId = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE company_id = ? AND name = 'ZK (AI)'", Long.class, c.id);
        for (long id : new long[]{wsId, mqttId, zkId}) {
            assertThat(device(c, id).path("active").asBoolean()).isFalse();
            assertThat(jdbc.queryForObject("SELECT secrets_json IS NULL FROM timeclock_devices WHERE id = ?", Integer.class, id)).as("không có bí mật nào được lưu").isEqualTo(1);
        }
        JsonNode dWs = device(c, wsId);
        assertThat(dWs.path("driverConfig").path("url").asString()).isEqualTo("wss://ws.example.test/events");
        assertThat(dWs.path("mapping").path("codeField").asString()).isEqualTo("who");
        assertThat(dWs.path("pendingSecret").asBoolean()).as("BEARER mà chưa có token").isTrue();
        assertThat(device(c, mqttId).path("pendingSecret").asBoolean()).as("MQTT có username nhưng mật khẩu tuỳ chọn").isFalse();
        assertThat(device(c, zkId).path("pendingSecret").asBoolean()).isFalse();

        // xuất lại → nhập lại nguyên bản = không đổi; trạng thái bí mật hiện ra
        String md = api.post(c.adminToken, "/api/v1/ai-pack/build", Map.of("mode", "ADJUST", "scope", List.of("timeclock_device"), "need", "",
            "includeMoney", false, "includePersonal", false)).expectOk().body().path("markdown").asString();
        List<JsonNode> exported = new ArrayList<>();
        Matcher m = Pattern.compile("(?s)```json\\n(.*?)\\n```").matcher(md);
        while (m.find()) {
            String block = m.group(1);
            if (block.startsWith("{") && block.contains("\"tcDevice.id\"") && block.contains("WS (AI)")) for (JsonNode n : OM.readTree("[" + block + "]")) exported.add(n);
        }
        assertThat(exported).hasSize(3);
        JsonNode wsRow = exported.stream().filter(r -> "WS (AI)".equals(r.path("tcDevice.name").asString())).findFirst().orElseThrow();
        assertThat(wsRow.path("tcDevice.secretStatus").asString()).isEqualTo("PENDING_SECRET");
        assertThat(preview(c.adminToken, pack(exported.toArray())).path("diffs").path("timeclock_device").toString()).isEqualTo("[]");

        // bật WebSocket khi chưa có token: bị chặn (app và gói AI); nhập token tay rồi bật được
        var block = api.put(c.adminToken, "/api/v1/timeclock/devices/" + wsId, Map.of("name", "WS (AI)", "active", true));
        assertThat(block.status()).isEqualTo(409);
        assertThat(block.raw()).contains("error.timeclock.secret_missing");
        Map<String, Object> enableViaAi = pack(Map.of("tcDevice.id", String.valueOf(wsId), "tcDevice.active", "true"));
        assertThat(preview(c.adminToken, enableViaAi).path("diffs").toString()).contains("error.timeclock.secret_missing");
        api.put(c.adminToken, "/api/v1/timeclock/devices/" + wsId, Map.of("name", "WS (AI)", "active", false, "driverConfig",
            Map.of("url", "wss://ws.example.test/events", "authType", "BEARER", "pingSeconds", 30), "secrets", Map.of("token", "WS-TOKEN-1"))).expectOk();
        assertThat(device(c, wsId).path("pendingSecret").asBoolean()).isFalse();

        // sai: khoá lạ, bí mật, thiếu cấu hình, thiếu mapping, ZK_TCP kèm mapping, host lạ
        record Case(Map<String, Object> row, String expect) {}
        for (Case k : List.of(
            new Case(Map.of("tcDevice.vendor", "WEBSOCKET", "tcDevice.name", "X", "tcDevice.mapping", MAPPING, "tcDevice.driverConfig", Map.of("url", "wss://a.example.test/x", "pingSecs", 5)),
                "import_unknown_key|driverConfig|pingSecs"),
            new Case(Map.of("tcDevice.vendor", "MQTT", "tcDevice.name", "X", "tcDevice.mapping", MAPPING, "tcDevice.driverConfig", Map.of("brokerUrl", "ssl://a.example.test", "topic", "t", "password", "p")),
                "import_secret_not_allowed|driverConfig.password"),
            new Case(Map.of("tcDevice.vendor", "WEBSOCKET", "tcDevice.name", "X", "tcDevice.mapping", MAPPING), "error.timeclock.config_invalid|missing"),
            new Case(Map.of("tcDevice.vendor", "WEBSOCKET", "tcDevice.name", "X", "tcDevice.driverConfig", Map.of("url", "wss://a.example.test/x")), "error.timeclock.mapping_invalid|missing"),
            new Case(Map.of("tcDevice.vendor", "ZK_TCP", "tcDevice.name", "X", "tcDevice.mapping", MAPPING, "tcDevice.driverConfig", Map.of("host", "10.0.0.1")),
                "import_config_not_for_vendor|mapping|ZK_TCP"),
            new Case(Map.of("tcDevice.vendor", "ZK_TCP", "tcDevice.name", "X", "tcDevice.driverConfig", Map.of("host", "evil host/x")), "error.timeclock.config_invalid|host"),
            new Case(Map.of("tcDevice.vendor", "MQTT", "tcDevice.name", "X", "tcDevice.mapping", MAPPING, "tcDevice.driverConfig", Map.of("brokerUrl", "http://a.example.test", "topic", "t")),
                "error.timeclock.config_invalid|brokerUrl"))) {
            assertThat(preview(c.adminToken, pack(k.row())).path("diffs").toString()).as(k.row().toString()).contains(k.expect());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, c.id)).isEqualTo(3);
    }

    // ─── Tạo mới ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Tạo mới CUSTOM PUSH + PULL từ JSON: xem trước CREATE có mô tả, máy luôn TẮT, không có mã nhận dữ liệu / mật khẩu; đọc lại cấu hình; hoàn tất trong app mới bật được")
    void createCustomDevices() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> push = new LinkedHashMap<>();
        push.put("tcDevice.vendor", "CUSTOM");
        push.put("tcDevice.mode", "PUSH");
        push.put("tcDevice.name", "Máy kho (AI)");
        push.put("tcDevice.active", "true"); // bị bỏ qua: máy mới luôn tắt
        push.put("tcDevice.mapping", Map.of("format", "JSON", "recordsPath", "data.records", "codeField", "userId", "timeField", "checkTime",
            "timeFormat", "yyyy-MM-dd HH:mm:ss", "filters", List.of(Map.of("field", "eventType", "op", "EQ", "value", "IN")), "codeFallbackFields", List.of("badge"),
            "codePrefix", "NV"));
        Map<String, Object> pull = new LinkedHashMap<>();
        pull.put("tcDevice.vendor", "CUSTOM");
        pull.put("tcDevice.mode", "PULL");
        pull.put("tcDevice.name", "Máy văn phòng (AI)");
        pull.put("tcDevice.mapping", Map.of("format", "JSON", "recordsPath", "records", "codeField", "employeeNo", "timeField", "time", "timeFormat", "ISO"));
        pull.put("tcDevice.pull", Map.of("url", "https://192.168.1.50/api/events?from={from}&to={to}", "method", "GET", "authType", "BEARER",
            "headers", Map.of("Accept", "application/json", "X-Api-Key", "{password}"), "intervalSeconds", 90));
        Map<String, Object> pk = pack(push, pull);

        JsonNode diffs = preview(c.adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(diffs).hasSize(2);
        assertThat(diffs.get(0).path("summary").asString()).startsWith("preview.create:GENERIC|Máy kho (AI)").contains("JSON userId/checkTime");
        assertThat(diffs.get(1).path("summary").asString()).startsWith("preview.create:HTTP_PULL|Máy văn phòng (AI)").contains("GET https://192.168.1.50/api/events?from={from}");
        assertThat(diffs.toString()).doesNotContain("\"error\":\"");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, c.id)).as("xem trước không ghi").isZero();

        apply(c.adminToken, pk).expectOk();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, c.id)).isEqualTo(2);
        long pushId = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE company_id = ? AND name = 'Máy kho (AI)'", Long.class, c.id);
        long pullId = jdbc.queryForObject("SELECT id FROM timeclock_devices WHERE company_id = ? AND name = 'Máy văn phòng (AI)'", Long.class, c.id);

        JsonNode dPush = device(c, pushId);
        assertThat(dPush.path("vendor").asString()).isEqualTo("GENERIC");
        assertThat(dPush.path("active").asBoolean()).isFalse();
        assertThat(dPush.path("hasToken").asBoolean()).as("mã nhận dữ liệu không đi qua AI").isFalse();
        assertThat(dPush.path("pendingSecret").asBoolean()).isTrue();
        assertThat(dPush.path("mapping").path("recordsPath").asString()).isEqualTo("data.records");
        assertThat(dPush.path("mapping").path("filters").get(0).path("op").asString()).isEqualTo("EQ");
        assertThat(dPush.path("mapping").path("codeFallbackFields").get(0).asString()).isEqualTo("badge");
        assertThat(dPush.path("mapping").path("codePrefix").asString()).isEqualTo("NV");
        JsonNode dPull = device(c, pullId);
        assertThat(dPull.path("vendor").asString()).isEqualTo("HTTP_PULL");
        assertThat(dPull.path("active").asBoolean()).isFalse();
        assertThat(dPull.path("pull").path("intervalSeconds").asInt()).isEqualTo(90);
        assertThat(dPull.path("pull").path("headers").path("X-Api-Key").asString()).isEqualTo("{password}");
        assertThat(dPull.path("pullHasSecret").asBoolean()).isFalse();
        assertThat(dPull.path("pendingSecret").asBoolean()).isTrue();
        assertThat(one("SELECT ingest_token_hash IS NULL FROM timeclock_devices WHERE id = ?", pushId)).isEqualTo("1");

        // Chưa đủ bí mật thì không bật được
        for (long id : new long[]{pushId, pullId}) {
            var r = api.put(c.adminToken, "/api/v1/timeclock/devices/" + id, Map.of("name", device(c, id).path("name").asString(), "active", true));
            assertThat(r.status()).isEqualTo(409);
            assertThat(r.raw()).contains("error.timeclock.secret_missing");
        }
        // Hoàn tất trong app: nhập mật khẩu (máy gọi vào) / tạo lại mã (máy đẩy lên) rồi bật
        api.put(c.adminToken, "/api/v1/timeclock/devices/" + pullId, Map.of("name", "Máy văn phòng (AI)", "active", true,
            "pull", Map.of("url", "https://192.168.1.50/api/events?from={from}&to={to}", "method", "GET", "authType", "BEARER", "password", "tok-123",
                "headers", Map.of("Accept", "application/json", "X-Api-Key", "{password}"), "intervalSeconds", 90))).expectOk();
        assertThat(device(c, pullId).path("pendingSecret").asBoolean()).isFalse();
        assertThat(device(c, pullId).path("active").asBoolean()).isTrue();
        assertThat(api.post(c.adminToken, "/api/v1/timeclock/devices/" + pushId + "/regenerate-token", Map.of()).expectOk().text("ingestToken")).isNotBlank();
        api.put(c.adminToken, "/api/v1/timeclock/devices/" + pushId, Map.of("name", "Máy kho (AI)", "active", true)).expectOk();
        assertThat(device(c, pushId).path("active").asBoolean()).isTrue();

        // Nhập lại cùng JSON: khớp theo tên → không tạo thêm máy
        apply(c.adminToken, pk).expectOk();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, c.id)).isEqualTo(2);
    }

    @Test
    @DisplayName("Mô tả CUSTOM thiếu / sai bị từ chối đúng lý do: thiếu mapping, thiếu pull, QUERY cho máy gọi vào, kiểu kết nối sai, loại không tạo được, ZK_ADMS kèm cấu hình, trùng serial")
    void createValidation() throws Exception {
        var c = fixture.standardCompany();
        String taken = sn("SNT");
        api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", taken, "name", "Có sẵn")).expectOk();
        Map<String, Object> okMap = Map.of("format", "JSON", "codeField", "a", "timeField", "b");
        record Case(Map<String, Object> row, String expect) {}
        List<Case> cases = List.of(
            new Case(Map.of("tcDevice.vendor", "CUSTOM", "tcDevice.mode", "PUSH", "tcDevice.name", "X"), "error.timeclock.mapping_invalid|missing"),
            new Case(Map.of("tcDevice.vendor", "CUSTOM", "tcDevice.mode", "PULL", "tcDevice.name", "X", "tcDevice.mapping", okMap), "error.timeclock.pull_invalid|missing"),
            new Case(Map.of("tcDevice.vendor", "HTTP_PULL", "tcDevice.name", "X", "tcDevice.mapping", Map.of("format", "QUERY", "codeField", "a", "timeField", "b"),
                "tcDevice.pull", Map.of("url", "https://a.example.test/x")), "error.timeclock.mapping_invalid|pull_format"),
            new Case(Map.of("tcDevice.vendor", "CUSTOM", "tcDevice.mode", "SIDEWAYS", "tcDevice.name", "X", "tcDevice.mapping", okMap), "error.timeclock.import_mode_invalid|SIDEWAYS"),
            new Case(Map.of("tcDevice.vendor", "GENERIC", "tcDevice.mode", "PULL", "tcDevice.name", "X", "tcDevice.mapping", okMap), "error.timeclock.import_mode_invalid|PULL"),
            new Case(Map.of("tcDevice.vendor", "FOOBAR", "tcDevice.name", "X"), "error.timeclock.import_vendor_unsupported|FOOBAR"),
            new Case(Map.of("tcDevice.vendor", "MQTT", "tcDevice.name", "X"), "error.timeclock.config_invalid|missing"),
            new Case(Map.of("tcDevice.vendor", "ZK_ADMS", "tcDevice.serialNo", sn("SNZ"), "tcDevice.name", "X", "tcDevice.mapping", okMap), "error.timeclock.import_config_not_for_vendor|mapping|ZK_ADMS"),
            new Case(Map.of("tcDevice.vendor", "GENERIC", "tcDevice.name", "X", "tcDevice.mapping", okMap, "tcDevice.pull", Map.of("url", "https://a.example.test/x")), "error.timeclock.import_config_not_for_vendor|pull|GENERIC"),
            new Case(Map.of("tcDevice.serialNo", taken, "tcDevice.vendor", "ZK_ADMS", "tcDevice.name", "Khác tên", "tcDevice.acceptFrom", "2026-11-01"), ""),
            new Case(Map.of("tcDevice.id", "999999", "tcDevice.name", "Máy ma"), "error.timeclock.device_not_found"),
            new Case(Map.of("tcDevice.vendor", "HTTP_PULL", "tcDevice.name", "X", "tcDevice.mapping", okMap, "tcDevice.pull", Map.of("url", "http://{token}/x")), "error.timeclock.pull_invalid|url"),
            new Case(Map.of("tcDevice.vendor", "HTTP_PULL", "tcDevice.name", "X", "tcDevice.mapping", okMap, "tcDevice.pull",
                Map.of("url", "https://a.example.test/x", "headers", Map.of("X-Token", MARK))), "error.timeclock.import_secret_marker|pull.headers.X-Token"));
        for (Case k : cases) {
            String out = preview(c.adminToken, pack(k.row())).path("diffs").toString();
            if (k.expect().isEmpty()) assertThat(out).as(k.row().toString()).doesNotContain("\"error\":\"");
            else assertThat(out).as(k.row().toString()).contains(k.expect());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_devices WHERE company_id = ?", Integer.class, c.id)).isEqualTo(1);
    }

    // ─── Bảo mật ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Bảo mật: JSON chứa mật khẩu / token / secrets / khoá API viết thẳng (cả header, URL, thân yêu cầu) hoặc khoá lạ bị từ chối; nhập thật không ghi gì")
    void secretsAreRejected() throws Exception {
        var s = seed();
        String secretBefore = one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId());
        String id = String.valueOf(s.pullId());
        record Case(Map<String, Object> pull, String expect) {}
        List<Case> cases = List.of(
            new Case(Map.of("password", "new-pass"), "import_secret_not_allowed|pull.password"),
            new Case(Map.of("token", "abc"), "import_secret_not_allowed|pull.token"),
            new Case(Map.of("secrets", Map.of("token", "abc")), "import_secret_not_allowed|pull.secrets"),
            new Case(Map.of("url", "https://clock.example.test/api?token=abc123"), "import_secret_not_allowed|pull.url?token"),
            new Case(Map.of("loginBody", "{\"user\":\"a\",\"password\":\"hunter2\"}"), "import_secret_not_allowed|pull.loginBody"),
            new Case(Map.of("body", "api_key=abc123&x=1"), "import_secret_not_allowed|pull.body"),
            new Case(Map.of("intervalSecs", 60), "import_unknown_key|pull|intervalSecs"));
        for (Case k : cases) {
            Map<String, Object> pk = pack(Map.of("tcDevice.id", id, "tcDevice.pull", k.pull()));
            assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).as(k.pull().toString()).contains(k.expect());
            assertThat(apply(s.c().adminToken, pk).status()).as(k.pull().toString()).isEqualTo(400);
        }
        Map<String, Object> pk = pack(Map.of("tcDevice.id", id, "tcDevice.mapping", Map.of("pasword", "x")));
        assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).contains("import_unknown_key|mapping|pasword");
        pk = pack(Map.of("tcDevice.id", String.valueOf(s.pushId()), "tcDevice.mapping", Map.of("token", "x")));
        assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).contains("import_secret_not_allowed|mapping.token");
        pk = pack(Map.of("tcDevice.id", id, "tcDevice.driverConfig", Map.of("host", "10.0.0.1")));
        assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).contains("import_config_not_for_vendor|driverConfig|HTTP_PULL");
        pk = pack(Map.of("tcDevice.id", String.valueOf(s.admsId()), "tcDevice.pull", Map.of("url", "https://a.example.test/")));
        assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).contains("import_config_not_for_vendor|pull|ZK_ADMS");
        pk = pack(Map.of("tcDevice.id", id, "tcDevice.pull", "không phải JSON"));
        assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).contains("import_config_invalid|pull");
        pk = pack(Map.of("tcDevice.id", id, "tcDevice.vendor", "GENERIC"));
        assertThat(preview(s.c().adminToken, pk).path("diffs").toString()).contains("import_vendor_change|HTTP_PULL|GENERIC");

        assertThat(one("SELECT pull_secret FROM timeclock_devices WHERE id = ?", s.pullId())).isEqualTo(secretBefore);
        assertThat(device(s.c(), s.pullId()).path("pull").path("headers").path("X-Api-Key").asString()).isEqualTo(MARK);
        assertThat(one("SELECT pull_json FROM timeclock_devices WHERE id = ?", s.pullId())).contains(KEY);
        // Gói xuất ra sau tất cả các lần thử vẫn không lộ bí mật
        assertThat(build(s.c(), s.c().adminToken).path("markdown").asString()).doesNotContain(PW).doesNotContain(KEY).doesNotContain("URLKEY-999");
        // Nhật ký nhập không chứa nội dung cấu hình
        assertThat(jdbc.queryForList("SELECT detail FROM audit_logs WHERE company_id = ?", String.class, s.c().id).toString()).doesNotContain(PW).doesNotContain(KEY);
    }

    // ─── Tương thích ───────────────────────────────────────────────────

    @Test
    @DisplayName("Tương thích: gói cũ (chỉ hãng / serial / tên / ngày) vẫn tạo máy ZK_ADMS luôn TẮT; sửa tên / bật không đụng cấu hình khác của máy đang chạy")
    void legacyRowsStillWork() throws Exception {
        var s = seed();
        long pushBefore = Long.parseLong(one("SELECT config_version FROM timeclock_devices WHERE id = ?", s.pushId()));
        String newSerial = sn("SNB");
        Map<String, Object> legacy = Map.of("tcDevice.vendor", "ZK_ADMS", "tcDevice.serialNo", newSerial, "tcDevice.name", "Máy kho cũ", "tcDevice.acceptFrom", "2026-11-01", "tcDevice.active", "true");
        Map<String, Object> rename = Map.of("tcDevice.serialNo", s.admsSerial(), "tcDevice.name", "Máy ADMS đổi tên");
        Map<String, Object> pk = pack(legacy, rename);
        JsonNode diffs = preview(s.c().adminToken, pk).path("diffs").path("timeclock_device");
        assertThat(diffs).hasSize(2);
        assertThat(diffs.toString()).doesNotContain("\"error\":\"");
        apply(s.c().adminToken, pk).expectOk();
        assertThat(one("SELECT active FROM timeclock_devices WHERE serial_no = ?", newSerial)).isEqualTo("0");
        assertThat(one("SELECT name FROM timeclock_devices WHERE id = ?", s.admsId())).isEqualTo("Máy ADMS đổi tên");
        assertThat(Long.parseLong(one("SELECT config_version FROM timeclock_devices WHERE id = ?", s.pushId()))).isEqualTo(pushBefore);
        assertThat(device(s.c(), s.pushId()).path("hasToken").asBoolean()).as("máy đẩy lên đang chạy vẫn giữ mã").isTrue();
        assertThat(device(s.c(), s.pullId()).path("pullHasSecret").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("Excel chung cũng mang cấu hình: xuất → nhập lại không đổi, và ô JSON nhận chuỗi lẫn đối tượng")
    void excelColumnsRoundTrip() throws Exception {
        var s = seed();
        var r = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/excel/export")
                .header("Authorization", "Bearer " + s.c().adminToken).header("Accept-Language", "en")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(OM.writeValueAsString(Map.of("types", List.of("timeclock_device")))))
            .andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        byte[] file = r.getContentAsByteArray();
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(file))) {
            var sh = wb.getSheet("Time Clocks");
            StringBuilder all = new StringBuilder();
            sh.forEach(row -> row.forEach(cell -> all.append(cell.toString()).append('\n')));
            assertThat(all.toString()).contains("\"intervalSeconds\":120").doesNotContain(PW).doesNotContain(KEY).doesNotContain("URLKEY-999");
        }
        var pv = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/excel/preview-import")
                .file(new org.springframework.mock.web.MockMultipartFile("file", "d.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", file))
                .header("Authorization", "Bearer " + s.c().adminToken))
            .andReturn().getResponse();
        assertThat(pv.getStatus()).isEqualTo(200);
        assertThat(OM.readTree(pv.getContentAsString()).toString()).as("nhập lại nguyên file = không đổi, không lỗi").doesNotContain("\"ERROR\"").doesNotContain("\"error\":\"");
    }
}
