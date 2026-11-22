package com.bosskin.service.timeclock;

import com.bosskin.util.AppJson;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.dto.timeclock.TimeclockPull;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import com.bosskin.service.timeclock.TimeclockConfigIo;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.connector.ConnectorRuntime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cấu hình máy chấm công ra / vào gói AI: che bí mật khi xuất, từ chối bí mật khi nhập, gộp từng phần, so sánh — hàm thuần. */
class TimeclockConfigIoTest {

    private static final ObjectMapper OM = AppJson.MAPPER;

    private static ObjectNode obj(String json) throws Exception { return (ObjectNode) OM.readTree(json); }

    private static Set<String> fieldsOf(Class<?> c) {
        Set<String> out = new TreeSet<>();
        for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) out.add(f.getName());
        return out;
    }

    @Test
    @DisplayName("Danh sách khoá cho phép khớp đúng các trường của DTO (thêm trường mà quên cập nhật schema / bộ kiểm khoá sẽ đỏ ở đây)")
    void keySetsMatchDtos() {
        assertThat(new TreeSet<>(TimeclockConfigIo.MAPPING_KEYS)).isEqualTo(fieldsOf(TimeclockMapping.class));
        Set<String> pull = fieldsOf(TimeclockPull.class);
        pull.remove("password");
        assertThat(new TreeSet<>(TimeclockConfigIo.PULL_KEYS)).isEqualTo(pull);
    }

    @Test
    @DisplayName("Xuất: không bao giờ có mật khẩu; header / tham số URL / thân chứa bí mật viết thẳng bị che, biến {password} {token} và header thường giữ nguyên")
    void exportRedacts() {
        TimeclockPull p = new TimeclockPull();
        p.setUrl("https://10.0.0.5/api/events?from={from}&apikey=abc123&page={page}");
        p.setMethod("POST");
        p.setAuthType("BASIC");
        p.setUsername("admin");
        p.setPassword("s3cret-pass");
        p.setHeaders(Map.of("X-Api-Key", "literal-key-123", "X-Token-2", "Token {token}", "Accept", "application/json", "X-Tenant", "acme"));
        p.setQueryParams(Map.of("limit", "500", "api_key", "QP-SECRET-1", "sess", "{token}"));
        p.setBody("{\"user\":\"admin\",\"password\":\"hunter2\"}");
        p.setLoginUrl("https://10.0.0.5/login");
        p.setLoginBody("{\"user\":\"{username}\",\"password\":\"{password}\"}");
        p.setIntervalSeconds(120);
        ObjectNode out = TimeclockConfigIo.exportPull(p);
        String text = out.toString();
        assertThat(text).doesNotContain("s3cret-pass").doesNotContain("literal-key-123").doesNotContain("abc123").doesNotContain("hunter2");
        assertThat(out.has("password")).isFalse();
        assertThat(out.path("headers").path("X-Api-Key").asString()).isEqualTo(TimeclockConfigIo.MARK);
        assertThat(out.path("headers").path("X-Token-2").asString()).isEqualTo("Token {token}");
        assertThat(out.path("headers").path("Accept").asString()).isEqualTo("application/json");
        assertThat(out.path("headers").path("X-Tenant").asString()).as("tên không nằm trong danh sách an toàn = mặc định khoá, dù tên nghe vô hại").isEqualTo(TimeclockConfigIo.MARK);
        assertThat(out.path("lockedHeaders").toString()).isEqualTo("[\"X-Api-Key\",\"X-Tenant\",\"X-Token-2\"]");
        assertThat(out.path("lockedParams").toString()).isEqualTo("[\"api_key\",\"sess\"]");
        assertThat(out.path("url").asString()).contains("apikey=" + TimeclockConfigIo.MARK).contains("from={from}").contains("page={page}");
        assertThat(out.path("body").asString()).as("che từng giá trị, giữ cấu trúc thân yêu cầu")
            .isEqualTo("{\"user\":\"admin\",\"password\":\"" + TimeclockConfigIo.MARK + "\"}");
        assertThat(out.path("loginBody").asString()).as("chỉ dùng biến thì không phải bí mật").contains("{password}");
        assertThat(out.path("queryParams").path("limit").asString()).isEqualTo("500");
        assertThat(out.path("queryParams").path("api_key").asString()).isEqualTo(TimeclockConfigIo.MARK);
        assertThat(out.path("queryParams").path("sess").asString()).isEqualTo("{token}");
        assertThat(text).doesNotContain("QP-SECRET-1");
        assertThat(out.path("username").asString()).isEqualTo("admin");
        assertThat(out.path("intervalSeconds").asInt()).isEqualTo(120);
    }

    @Test
    @DisplayName("Nhập: khoá bí mật bị từ chối ở mọi vị trí gốc, khoá lạ báo lỗi, tokenPath / tokenHeader (không phải bí mật) vẫn nhận")
    void importKeyChecks() throws Exception {
        for (String k : new String[]{"password", "token", "secret", "secrets", "ingestToken", "apiKey", "commKey", "pullSecret"}) {
            ObjectNode n = obj("{\"url\":\"https://a.b/x\",\"" + k + "\":\"v\"}");
            assertThatThrownBy(() -> TimeclockConfigIo.checkKeys(n, "pull", TimeclockConfigIo.PULL_KEYS))
                .as(k).isInstanceOf(ResponseStatusException.class).hasMessageContaining("import_secret_not_allowed|pull." + k);
        }
        assertThatThrownBy(() -> TimeclockConfigIo.checkKeys(obj("{\"urll\":\"x\"}"), "pull", TimeclockConfigIo.PULL_KEYS))
            .hasMessageContaining("import_unknown_key|pull|urll");
        TimeclockConfigIo.checkKeys(obj("{\"url\":\"https://a.b\",\"tokenPath\":\"data.token\",\"tokenHeader\":\"X-Session\"}"), "pull", TimeclockConfigIo.PULL_KEYS);
        assertThatThrownBy(() -> TimeclockConfigIo.parseCell("[1,2]", "mapping")).hasMessageContaining("import_config_invalid|mapping");
        assertThatThrownBy(() -> TimeclockConfigIo.parseCell("{oops", "pull")).hasMessageContaining("import_config_invalid|pull");
        assertThat(TimeclockConfigIo.parseCell("  ", "pull")).isNull();
    }

    @Test
    @DisplayName("Nhập: giá trị bí mật viết thẳng bị từ chối; dùng {password} / {token} hoặc dấu che thì được")
    void importLiterals() throws Exception {
        TimeclockConfigIo.checkPullLiterals(obj("{\"headers\":{\"X-Api-Key\":\"abcdef\"}}"), null); // dòng mới nhập bình thường
        assertThatThrownBy(() -> TimeclockConfigIo.checkPullLiterals(obj("{\"url\":\"https://a.b/x?token=abc\"}"), null))
            .hasMessageContaining("import_secret_not_allowed|pull.url?token");
        assertThatThrownBy(() -> TimeclockConfigIo.checkPullLiterals(obj("{\"loginBody\":\"{\\\"password\\\":\\\"hunter2\\\"}\"}"), null))
            .hasMessageContaining("import_secret_not_allowed|pull.loginBody");
        TimeclockConfigIo.checkPullLiterals(obj("{\"headers\":{\"X-Api-Key\":\"{password}\",\"Accept\":\"application/json\",\"X-Auth\":\"" + TimeclockConfigIo.MARK + "\"},"
            + "\"url\":\"https://a.b/x?from={from}&apikey=" + TimeclockConfigIo.MARK + "\",\"loginBody\":\"{\\\"user\\\":\\\"{username}\\\",\\\"password\\\":\\\"{password}\\\"}\"}"), null);
    }

    @Test
    @DisplayName("Gộp từng phần: khoá không gửi giữ nguyên, null bỏ khoá, header gộp theo tên, mảng thay cả; không sửa bản gốc")
    void mergePartial() throws Exception {
        ObjectNode base = obj("{\"url\":\"https://a.b\",\"intervalSeconds\":300,\"headers\":{\"A\":\"1\",\"B\":\"2\"},\"tokenPath\":\"t\"}");
        ObjectNode patch = obj("{\"intervalSeconds\":60,\"headers\":{\"B\":\"22\",\"C\":\"3\",\"A\":null},\"tokenPath\":null}");
        ObjectNode out = TimeclockConfigIo.merge(base, patch);
        assertThat(out.path("url").asString()).isEqualTo("https://a.b");
        assertThat(out.path("intervalSeconds").asInt()).isEqualTo(60);
        assertThat(out.path("headers").toString()).isEqualTo("{\"B\":\"22\",\"C\":\"3\"}");
        assertThat(out.has("tokenPath")).isFalse();
        assertThat(base.path("headers").has("A")).as("không sửa đầu vào").isTrue();
        ObjectNode arr = TimeclockConfigIo.merge(obj("{\"filters\":[{\"field\":\"a\"}]}"), obj("{\"filters\":[{\"field\":\"b\"}]}"));
        assertThat(arr.path("filters")).hasSize(1);
        assertThat(arr.path("filters").get(0).path("field").asString()).isEqualTo("b");
    }

    @Test
    @DisplayName("Dấu che: khôi phục giá trị đang lưu (header, tham số URL, thân); không có giá trị cũ để giữ thì báo lỗi")
    void marksRestored() throws Exception {
        ObjectNode current = obj("{\"url\":\"https://a.b/x?apikey=OLD&from={from}\",\"headers\":{\"X-Api-Key\":\"OLDKEY\"},\"body\":\"{\\\"pwd\\\":\\\"OLD\\\"}\"}");
        ObjectNode merged = obj("{\"url\":\"https://a.b/x?apikey=" + TimeclockConfigIo.MARK + "&from={from}\",\"headers\":{\"X-Api-Key\":\"" + TimeclockConfigIo.MARK
            + "\"},\"body\":\"" + TimeclockConfigIo.MARK + "\"}");
        TimeclockConfigIo.resolveMarks(merged, current);
        assertThat(merged.path("url").asString()).isEqualTo("https://a.b/x?apikey=OLD&from={from}");
        assertThat(merged.path("headers").path("X-Api-Key").asString()).isEqualTo("OLDKEY");
        assertThat(merged.path("body").asString()).contains("OLD");
        // thân có cấu trúc: mỗi dấu che được thay bằng giá trị cùng khoá ở thân đang lưu, các trường khác lấy từ JSON mới
        ObjectNode curBody = obj("{\"body\":\"{\\\"user\\\":\\\"old\\\",\\\"password\\\":\\\"OLDPW\\\"}\"}");
        ObjectNode newBody = obj("{\"body\":\"{\\\"user\\\":\\\"new\\\",\\\"password\\\":\\\"" + TimeclockConfigIo.MARK + "\\\"}\"}");
        TimeclockConfigIo.resolveMarks(newBody, curBody);
        assertThat(newBody.path("body").asString()).isEqualTo("{\"user\":\"new\",\"password\":\"OLDPW\"}");
        assertThatThrownBy(() -> TimeclockConfigIo.resolveMarks(obj("{\"body\":\"a=1&token=" + TimeclockConfigIo.MARK + "\"}"), obj("{\"body\":\"a=1\"}")))
            .hasMessageContaining("import_secret_marker|pull.body.token");
        TimeclockConfigIo.checkPullLiterals(obj("{\"body\":\"{\\\"password\\\":\\\"" + TimeclockConfigIo.MARK + "\\\",\\\"x\\\":1}\"}"), null);
        // tham số URL tuỳ chỉnh: dấu che được khôi phục, giá trị bí mật viết thẳng bị từ chối
        ObjectNode curQ = obj("{\"queryParams\":{\"api_key\":\"OLDK\",\"limit\":\"5\"}}");
        ObjectNode mergedQ = obj("{\"queryParams\":{\"api_key\":\"" + TimeclockConfigIo.MARK + "\",\"limit\":\"9\"}}");
        TimeclockConfigIo.resolveMarks(mergedQ, curQ);
        assertThat(mergedQ.path("queryParams").path("api_key").asString()).isEqualTo("OLDK");
        assertThat(mergedQ.path("queryParams").path("limit").asString()).isEqualTo("9");
        ObjectNode fresh = obj("{\"headers\":{\"X-New\":\"" + TimeclockConfigIo.MARK + "\"}}");
        assertThatThrownBy(() -> TimeclockConfigIo.resolveMarks(fresh, current)).hasMessageContaining("import_secret_marker|pull.headers.X-New");
        assertThatThrownBy(() -> TimeclockConfigIo.resolveMarks(obj("{\"url\":\"https://a.b?k=" + TimeclockConfigIo.MARK + "\"}"), null))
            .hasMessageContaining("import_secret_marker");
    }

    @Test
    @DisplayName("So sánh: không phụ thuộc thứ tự khoá; xuất → nhập lại cùng nội dung = không có thay đổi; thay đổi liệt kê theo đường dẫn")
    void diffs() throws Exception {
        TimeclockPull p = new TimeclockPull();
        p.setUrl("https://a.b/x?apikey=zzz");
        p.setHeaders(Map.of("X-Api-Key", "k1", "Accept", "a/b"));
        TimeclockPull n = TimeclockPullService.normalize(p);
        JsonNode exported = TimeclockConfigIo.exportPull(n);
        ObjectNode current = TimeclockConfigIo.prune(OM.valueToTree(n));
        ObjectNode merged = TimeclockConfigIo.merge(current, (ObjectNode) OM.readTree(exported.toString()));
        TimeclockConfigIo.resolveMarks(merged, current);
        TimeclockPull again = TimeclockPullService.normalize(OM.treeToValue(merged, TimeclockPull.class));
        assertThat(TimeclockConfigIo.diff("pull", exported, TimeclockConfigIo.exportPull(again))).as("nhập lại nguyên bản xuất").isEmpty();

        JsonNode before = obj("{\"intervalSeconds\":300,\"headers\":{\"A\":\"1\"}}");
        JsonNode after = obj("{\"headers\":{\"A\":\"2\"},\"intervalSeconds\":60}");
        assertThat(TimeclockConfigIo.diff("pull", before, after)).containsExactly("pull.headers.A:1→2", "pull.intervalSeconds:300→60");
        assertThat(TimeclockConfigIo.diff("x", null, obj("{\"a\":\"1,2\"}"))).as("dấu phẩy được thay để không vỡ định dạng tóm tắt").containsExactly("x.a:→1;2");
    }

    @Test
    @DisplayName("Cấu hình driver: khoá có tên bí mật lẫn vào dữ liệu cũ cũng bị che khi xuất")
    void driverExport() throws Exception {
        ObjectNode d = TimeclockConfigIo.exportDriver(obj("{\"host\":\"10.0.0.9\",\"port\":4370,\"token\":\"leak\"}"));
        assertThat(d.path("host").asString()).isEqualTo("10.0.0.9");
        assertThat(d.path("token").asString()).isEqualTo(TimeclockConfigIo.MARK);
    }

    @Test
    @DisplayName("Tham số URL tuỳ chỉnh: thêm / sửa / xoá từng tham số bằng gộp (null = xoá); kiểm tra tên, số lượng, độ dài")
    void queryParamsMergeAndValidation() throws Exception {
        ObjectNode base = obj("{\"url\":\"https://a.b/x\",\"queryParams\":{\"limit\":\"5\",\"type\":\"hr\"}}");
        ObjectNode out = TimeclockConfigIo.merge(base, obj("{\"queryParams\":{\"limit\":\"9\",\"page\":\"{page}\",\"type\":null}}"));
        assertThat(out.path("queryParams").toString()).isEqualTo("{\"limit\":\"9\",\"page\":\"{page}\"}");
        assertThat(TimeclockConfigIo.diff("pull", TimeclockConfigIo.exportPull(TimeclockPullService.normalize(OM.treeToValue(base, TimeclockPull.class))),
            TimeclockConfigIo.exportPull(TimeclockPullService.normalize(OM.treeToValue(out, TimeclockPull.class)))))
            .containsExactly("pull.queryParams.limit:5→9", "pull.queryParams.page:→{page}", "pull.queryParams.type:hr→");

        TimeclockPull p = new TimeclockPull();
        p.setUrl("https://a.b/x");
        p.setQueryParams(Map.of("bad name!", "v"));
        assertThatThrownBy(() -> TimeclockPullService.normalize(p)).hasMessageContaining("pull_invalid|queryParams");
        p.setQueryParams(Map.of("ok", "x\ny"));
        assertThatThrownBy(() -> TimeclockPullService.normalize(p)).hasMessageContaining("pull_invalid|queryParams");
        Map<String, String> many = new java.util.HashMap<>();
        for (int i = 0; i < 11; i++) many.put("p" + i, "v");
        p.setQueryParams(many);
        assertThatThrownBy(() -> TimeclockPullService.normalize(p)).hasMessageContaining("pull_invalid|queryParams");
        p.setQueryParams(Map.of("limit", "500"));
        assertThat(TimeclockPullService.normalize(p).getQueryParams()).containsEntry("limit", "500");
    }

    @Test
    @DisplayName("Khoá: tên không có trong danh sách an toàn mặc định khoá; header/tham số phổ biến mặc định mở; chỉ dùng biến thì không bao giờ là bí mật")
    void lockDefaults() {
        for (String n : new String[]{"Accept", "content-type", "User-Agent", "X-Requested-With"}) assertThat(TimeclockConfigIo.defaultLocked(n, true)).as(n).isFalse();
        for (String n : new String[]{"X-Client-Id", "X-Api-Key", "X-Tenant", "Authorization", "Foo"}) assertThat(TimeclockConfigIo.defaultLocked(n, true)).as(n).isTrue();
        for (String n : new String[]{"from", "start_time", "pageSize", "page-no", "limit", "Offset"}) assertThat(TimeclockConfigIo.defaultLocked(n, false)).as(n).isFalse();
        for (String n : new String[]{"key", "sign", "deviceId", "x"}) assertThat(TimeclockConfigIo.defaultLocked(n, false)).as(n).isTrue();
        assertThat(TimeclockConfigIo.secretLiteral("{from}")).isFalse();
        assertThat(TimeclockConfigIo.secretLiteral("{from}-{to}")).isFalse();
        assertThat(TimeclockConfigIo.secretLiteral("Bearer {token}")).isFalse();
        assertThat(TimeclockConfigIo.secretLiteral("abc{from}")).isTrue();
        assertThat(TimeclockConfigIo.secretLiteral("literal")).isTrue();
    }

    @Test
    @DisplayName("Xuất theo danh sách khoá đã lưu: mở một dòng thì hiện giá trị, khoá thêm dòng tên vô hại thì che; danh sách khoá hiệu lực luôn có trong bản xuất")
    void exportFollowsStoredLocks() {
        TimeclockPull p = new TimeclockPull();
        p.setUrl("https://a.b/x");
        p.setHeaders(Map.of("X-Tenant", "acme", "Accept", "a/b"));
        p.setLockedHeaders(java.util.List.of("Accept")); // người dùng mở X-Tenant (không khoá) và khoá Accept
        ObjectNode out = TimeclockConfigIo.exportPull(p);
        assertThat(out.path("headers").path("X-Tenant").asString()).isEqualTo("acme");
        assertThat(out.path("headers").path("Accept").asString()).isEqualTo(TimeclockConfigIo.MARK);
        assertThat(out.path("lockedHeaders").toString()).isEqualTo("[\"Accept\"]");
        p.setLockedHeaders(java.util.List.of());
        assertThat(TimeclockConfigIo.exportPull(p).path("lockedHeaders").isArray()).as("rỗng = không khoá dòng nào, vẫn ghi rõ").isTrue();
    }

    @Test
    @DisplayName("Màn hình: giá trị đang khoá không trả ra (hiện dấu che), dòng mở hiện nguyên; gửi lại dấu che = giữ giá trị đã lưu; mở khoá trên màn hình được")
    void screenNeverReturnsLockedValues() {
        TimeclockPull stored = TimeclockPullService.normalize(pullWith(Map.of("X-Api-Key", "REAL-KEY", "Accept", "a/b"), null));
        TimeclockPull view = TimeclockConfigIo.screenView(stored);
        assertThat(view.getHeaders().get("X-Api-Key")).isEqualTo(TimeclockConfigIo.MARK);
        assertThat(view.getHeaders().get("Accept")).isEqualTo("a/b");
        assertThat(view.getLockedHeaders()).containsExactly("X-Api-Key");
        assertThat(stored.getHeaders().get("X-Api-Key")).as("không sửa bản đã lưu").isEqualTo("REAL-KEY");

        // màn hình gửi lại đúng bản nhận được: giữ giá trị thật
        TimeclockPull back = pullWith(new java.util.HashMap<>(view.getHeaders()), null);
        back.setLockedHeaders(view.getLockedHeaders());
        TimeclockPullService.restoreScreenMarks(back, stored);
        assertThat(back.getHeaders().get("X-Api-Key")).isEqualTo("REAL-KEY");
        // gửi dấu che cho dòng chưa từng có giá trị → lỗi
        TimeclockPull bad = pullWith(Map.of("X-New", TimeclockConfigIo.MARK), null);
        assertThatThrownBy(() -> TimeclockPullService.restoreScreenMarks(bad, stored)).hasMessageContaining("pull_invalid|headers");
        // đổi giá trị thì lưu giá trị mới; bỏ khoá (danh sách rỗng) thì lần xem sau hiện giá trị
        TimeclockPull edit = pullWith(Map.of("X-Api-Key", "NEW-KEY", "Accept", "a/b"), java.util.List.of("X-Api-Key"));
        TimeclockPullService.restoreScreenMarks(edit, stored);
        assertThat(TimeclockPullService.normalize(edit).getHeaders().get("X-Api-Key")).isEqualTo("NEW-KEY");
        TimeclockPull open = pullWith(Map.of("X-Api-Key", TimeclockConfigIo.MARK), java.util.List.of());
        TimeclockPullService.restoreScreenMarks(open, stored);
        TimeclockPull reopened = TimeclockPullService.normalize(open);
        assertThat(TimeclockConfigIo.screenView(reopened).getHeaders().get("X-Api-Key")).isEqualTo("REAL-KEY");
    }

    @Test
    @DisplayName("Màn hình cũ không gửi danh sách khoá: dòng đã có giữ trạng thái đã lưu (kể cả đã mở), dòng mới theo mặc định")
    void legacyScreenKeepsLocks() {
        TimeclockPull stored = TimeclockPullService.normalize(pullWith(Map.of("X-Tenant", "acme", "X-Api-Key", "K"), java.util.List.of("X-Api-Key")));
        TimeclockPull in = pullWith(Map.of("X-Tenant", "acme2", "X-Api-Key", TimeclockConfigIo.MARK, "X-Brand-New", "v"), null);
        TimeclockPullService.restoreScreenMarks(in, stored);
        TimeclockPull now = TimeclockPullService.normalize(in);
        assertThat(now.getHeaders().get("X-Api-Key")).isEqualTo("K");
        assertThat(now.getLockedHeaders()).as("X-Tenant đã mở vẫn mở, dòng mới X-Brand-New mặc định khoá").containsExactly("X-Api-Key", "X-Brand-New");
    }

    @Test
    @DisplayName("Nhập: dòng đã có và đang khoá giữ nguyên giá trị + khoá (không báo lỗi); dòng mới thêm nhập bình thường, tên lạ mặc định khoá")
    void importKeepsExistingProtectedAndAllowsNew() throws Exception {
        ObjectNode cur = obj("{\"headers\":{\"X-Api-Key\":\"K\",\"Accept\":\"a/b\"},\"lockedHeaders\":[\"X-Api-Key\"]}");
        ObjectNode patch = obj("{\"headers\":{\"X-Api-Key\":\"HACK\",\"Accept\":\"b/c\",\"X-Client-Id\":\"abc\"},\"lockedHeaders\":[]}");
        TimeclockConfigIo.checkPullLiterals(patch, cur); // giá trị viết thẳng ở header / tham số không còn bị từ chối
        ObjectNode merged = TimeclockConfigIo.merge(cur, patch);
        TimeclockConfigIo.keepProtected(merged, cur);
        TimeclockConfigIo.settleLocks(merged, patch, cur);
        assertThat(merged.path("headers").path("X-Api-Key").asString()).as("giá trị đang khoá không bị ghi đè").isEqualTo("K");
        assertThat(merged.path("headers").path("Accept").asString()).as("dòng không khoá sửa bình thường").isEqualTo("b/c");
        assertThat(merged.path("headers").path("X-Client-Id").asString()).as("dòng mới nhập bình thường").isEqualTo("abc");
        assertThat(merged.path("lockedHeaders").toString()).as("khoá cũ giữ, gói không mở được; gói tự khai danh sách rỗng nên dòng mới không khoá")
            .isEqualTo("[\"X-Api-Key\"]");
        // không có danh sách trong gói: dòng mới tên lạ mặc định khoá
        ObjectNode p2 = obj("{\"headers\":{\"X-New\":\"v\",\"Content-Type\":\"application/json\"}}");
        ObjectNode m2 = TimeclockConfigIo.merge(cur, p2);
        TimeclockConfigIo.settleLocks(m2, p2, cur);
        assertThat(m2.path("lockedHeaders").toString()).isEqualTo("[\"X-Api-Key\",\"X-New\"]");
    }

    private static TimeclockPull pullWith(Map<String, String> headers, java.util.List<String> locked) {
        TimeclockPull p = new TimeclockPull();
        p.setUrl("https://a.b/x");
        p.setHeaders(headers);
        p.setLockedHeaders(locked);
        return p;
    }

    @Test
    @DisplayName("Lùi dần: chờ 30 s, 60 s, 120 s… nhưng không quá một chu kỳ gọi; chỉ lỗi tạm thời (kết nối, quá hạn, 429, 5xx) mới đáng thử lại")
    void retryPolicy() {
        int[] want = {30, 60, 120, 240, 480};
        for (int i = 0; i < want.length; i++) assertThat(com.bosskin.service.connector.ConnectorRuntime.retryDelaySeconds(i + 1, 3600)).isEqualTo(want[i]);
        assertThat(com.bosskin.service.connector.ConnectorRuntime.retryDelaySeconds(10, 300)).as("không quá chu kỳ").isEqualTo(300);
        assertThat(com.bosskin.service.connector.ConnectorRuntime.retryDelaySeconds(1, 10)).as("chu kỳ ngắn hơn 30 s vẫn chờ tối thiểu 30 s").isEqualTo(30);
        assertThat(com.bosskin.service.connector.ConnectorRuntime.retryDelaySeconds(1000, 86400)).as("không tràn số").isPositive();
        for (String c : new String[]{"connect", "timeout", "http_429", "http_500", "http_503"}) assertThat(TimeclockPullService.transientCode(c)).as(c).isTrue();
        for (String c : new String[]{"http_401", "http_403", "http_404", "body_invalid", "login_http_401", "too_large", null}) assertThat(TimeclockPullService.transientCode(c)).as(String.valueOf(c)).isFalse();
    }

    @Test
    @DisplayName("Driver: thông tin đăng nhập viết thẳng trong lệnh / tin đăng ký / header bị che khi xuất, bị từ chối khi nhập, dấu che khôi phục từ giá trị đã lưu; biến {password} giữ nguyên")
    void driverFreeTextCredentials() throws Exception {
        ObjectNode raw = obj("{\"host\":\"h\",\"request\":\"LOGIN {username} {password}\\nAUTH password=hunter2\\n\",\"subscribeMessage\":\"{\\\"token\\\":\\\"abc123\\\",\\\"op\\\":\\\"sub\\\"}\","
            + "\"headers\":{\"X-Api-Key\":\"LITERAL-KEY\",\"Accept\":\"a/b\",\"X-Id\":\"{token}\"}}");
        ObjectNode out = TimeclockConfigIo.exportDriver(raw);
        assertThat(out.toString()).doesNotContain("hunter2").doesNotContain("abc123").doesNotContain("LITERAL-KEY");
        assertThat(out.path("request").asString()).contains("{password}").contains("password=" + TimeclockConfigIo.MARK);
        assertThat(out.path("subscribeMessage").asString()).contains("\"op\":\"sub\"").contains(TimeclockConfigIo.MARK);
        assertThat(out.path("headers").path("Accept").asString()).isEqualTo("a/b");
        assertThat(out.path("headers").path("X-Id").asString()).isEqualTo("{token}");
        assertThat(out.path("headers").path("X-Api-Key").asString()).isEqualTo(TimeclockConfigIo.MARK);

        // nhập: giá trị viết thẳng bị từ chối, dấu che và biến thì được
        assertThatThrownBy(() -> TimeclockConfigIo.checkDriverLiterals(obj("{\"request\":\"AUTH password=hunter2\"}"))).hasMessageContaining("import_secret_not_allowed|driverConfig.request");
        assertThatThrownBy(() -> TimeclockConfigIo.checkDriverLiterals(obj("{\"headers\":{\"Authorization\":\"Bearer abcdefghijklmnopqrstuvwxyz1234\"}}"))).hasMessageContaining("driverConfig.headers.Authorization");
        TimeclockConfigIo.checkDriverLiterals(obj("{\"request\":\"AUTH password={password}\",\"headers\":{\"X-Api-Key\":\"" + TimeclockConfigIo.MARK + "\",\"Accept\":\"a/b\"}}"));

        // gộp lên bản đã xuất rồi khôi phục dấu che từ bản đang lưu: giá trị thật không mất
        ObjectNode merged = TimeclockConfigIo.merge(out, obj("{\"host\":\"h2\"}"));
        TimeclockConfigIo.resolveDriverMarks(merged, raw);
        assertThat(merged.path("request").asString()).contains("password=hunter2");
        assertThat(merged.path("subscribeMessage").asString()).contains("abc123");
        assertThat(merged.path("headers").path("X-Api-Key").asString()).isEqualTo("LITERAL-KEY");
        assertThat(merged.path("host").asString()).isEqualTo("h2");
        assertThatThrownBy(() -> TimeclockConfigIo.resolveDriverMarks(obj("{\"headers\":{\"X-New\":\"" + TimeclockConfigIo.MARK + "\"}}"), raw)).hasMessageContaining("import_secret_marker");
    }

    @Test
    @DisplayName("Dựng địa chỉ gọi: tham số tuỳ chỉnh nối sau địa chỉ (có hoặc chưa có dấu ?), mã hoá URL, thay biến, giữ phần #")
    void uriWithQueryParams() {
        Map<String, String> vars = Map.of("from", "2026-11-01T00:00:00", "page", "2");
        assertThat(TimeclockPullService.toUri("https://a.b/x", vars, new java.util.TreeMap<>(Map.of("limit", "500", "d id", "A&1", "p", "{page}"))).toString())
            .isEqualTo("https://a.b/x?d+id=A%261&limit=500&p=2");
        assertThat(TimeclockPullService.toUri("https://a.b/x?from={from}", vars, Map.of("limit", "5")).toString())
            .isEqualTo("https://a.b/x?from=2026-11-01T00%3A00%3A00&limit=5");
        assertThat(TimeclockPullService.toUri("https://a.b/x#top", vars, Map.of("k", "v")).toString()).isEqualTo("https://a.b/x?k=v#top");
        assertThat(TimeclockPullService.toUri("https://a.b/x?a=1", vars, null).toString()).isEqualTo("https://a.b/x?a=1");
    }
}
