package com.bosskin.service;

import com.bosskin.dto.TimeclockMapping;
import com.bosskin.dto.TimeclockPull;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Cấu hình máy chấm công ra / vào gói AI: che bí mật khi xuất, từ chối bí mật khi nhập, gộp từng phần, so sánh — hàm thuần. */
class TimeclockConfigIoTest {

    private static final ObjectMapper OM = new ObjectMapper();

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
        p.setBody("{\"user\":\"admin\",\"password\":\"hunter2\"}");
        p.setLoginUrl("https://10.0.0.5/login");
        p.setLoginBody("{\"user\":\"{username}\",\"password\":\"{password}\"}");
        p.setIntervalSeconds(120);
        ObjectNode out = TimeclockConfigIo.exportPull(p);
        String text = out.toString();
        assertThat(text).doesNotContain("s3cret-pass").doesNotContain("literal-key-123").doesNotContain("abc123").doesNotContain("hunter2");
        assertThat(out.has("password")).isFalse();
        assertThat(out.path("headers").path("X-Api-Key").asText()).isEqualTo(TimeclockConfigIo.MARK);
        assertThat(out.path("headers").path("X-Token-2").asText()).isEqualTo("Token {token}");
        assertThat(out.path("headers").path("Accept").asText()).isEqualTo("application/json");
        assertThat(out.path("headers").path("X-Tenant").asText()).isEqualTo("acme");
        assertThat(out.path("url").asText()).contains("apikey=" + TimeclockConfigIo.MARK).contains("from={from}").contains("page={page}");
        assertThat(out.path("body").asText()).isEqualTo(TimeclockConfigIo.MARK);
        assertThat(out.path("loginBody").asText()).as("chỉ dùng biến thì không phải bí mật").contains("{password}");
        assertThat(out.path("username").asText()).isEqualTo("admin");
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
        assertThatThrownBy(() -> TimeclockConfigIo.checkPullLiterals(obj("{\"headers\":{\"X-Api-Key\":\"abcdef\"}}")))
            .hasMessageContaining("import_secret_not_allowed|pull.headers.X-Api-Key");
        assertThatThrownBy(() -> TimeclockConfigIo.checkPullLiterals(obj("{\"url\":\"https://a.b/x?token=abc\"}")))
            .hasMessageContaining("import_secret_not_allowed|pull.url?token");
        assertThatThrownBy(() -> TimeclockConfigIo.checkPullLiterals(obj("{\"loginBody\":\"{\\\"password\\\":\\\"hunter2\\\"}\"}")))
            .hasMessageContaining("import_secret_not_allowed|pull.loginBody");
        TimeclockConfigIo.checkPullLiterals(obj("{\"headers\":{\"X-Api-Key\":\"{password}\",\"Accept\":\"application/json\",\"X-Auth\":\"" + TimeclockConfigIo.MARK + "\"},"
            + "\"url\":\"https://a.b/x?from={from}&apikey=" + TimeclockConfigIo.MARK + "\",\"loginBody\":\"{\\\"user\\\":\\\"{username}\\\",\\\"password\\\":\\\"{password}\\\"}\"}"));
    }

    @Test
    @DisplayName("Gộp từng phần: khoá không gửi giữ nguyên, null bỏ khoá, header gộp theo tên, mảng thay cả; không sửa bản gốc")
    void mergePartial() throws Exception {
        ObjectNode base = obj("{\"url\":\"https://a.b\",\"intervalSeconds\":300,\"headers\":{\"A\":\"1\",\"B\":\"2\"},\"tokenPath\":\"t\"}");
        ObjectNode patch = obj("{\"intervalSeconds\":60,\"headers\":{\"B\":\"22\",\"C\":\"3\",\"A\":null},\"tokenPath\":null}");
        ObjectNode out = TimeclockConfigIo.merge(base, patch);
        assertThat(out.path("url").asText()).isEqualTo("https://a.b");
        assertThat(out.path("intervalSeconds").asInt()).isEqualTo(60);
        assertThat(out.path("headers").toString()).isEqualTo("{\"B\":\"22\",\"C\":\"3\"}");
        assertThat(out.has("tokenPath")).isFalse();
        assertThat(base.path("headers").has("A")).as("không sửa đầu vào").isTrue();
        ObjectNode arr = TimeclockConfigIo.merge(obj("{\"filters\":[{\"field\":\"a\"}]}"), obj("{\"filters\":[{\"field\":\"b\"}]}"));
        assertThat(arr.path("filters")).hasSize(1);
        assertThat(arr.path("filters").get(0).path("field").asText()).isEqualTo("b");
    }

    @Test
    @DisplayName("Dấu che: khôi phục giá trị đang lưu (header, tham số URL, thân); không có giá trị cũ để giữ thì báo lỗi")
    void marksRestored() throws Exception {
        ObjectNode current = obj("{\"url\":\"https://a.b/x?apikey=OLD&from={from}\",\"headers\":{\"X-Api-Key\":\"OLDKEY\"},\"body\":\"{\\\"pwd\\\":\\\"OLD\\\"}\"}");
        ObjectNode merged = obj("{\"url\":\"https://a.b/x?apikey=" + TimeclockConfigIo.MARK + "&from={from}\",\"headers\":{\"X-Api-Key\":\"" + TimeclockConfigIo.MARK
            + "\"},\"body\":\"" + TimeclockConfigIo.MARK + "\"}");
        TimeclockConfigIo.resolveMarks(merged, current);
        assertThat(merged.path("url").asText()).isEqualTo("https://a.b/x?apikey=OLD&from={from}");
        assertThat(merged.path("headers").path("X-Api-Key").asText()).isEqualTo("OLDKEY");
        assertThat(merged.path("body").asText()).contains("OLD");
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
        assertThat(d.path("host").asText()).isEqualTo("10.0.0.9");
        assertThat(d.path("token").asText()).isEqualTo(TimeclockConfigIo.MARK);
    }
}
