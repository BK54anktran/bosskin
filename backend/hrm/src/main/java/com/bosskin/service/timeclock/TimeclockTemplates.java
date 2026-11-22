package com.bosskin.service.timeclock;

import com.bosskin.dto.timeclock.TimeclockDTO.TemplateField;
import com.bosskin.dto.timeclock.TimeclockDTO.TemplateResponse;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.dto.timeclock.TimeclockPull;
import com.bosskin.entity.timeclock.TimeclockDevice;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mẫu cấu hình máy chấm công theo hãng (V61): chọn mẫu, nhập vài trường (địa chỉ máy, tên đăng nhập, mật khẩu…), phần còn lại điền sẵn.
 * Trong mẫu, {@code ${tên}} là trường người dùng nhập; {@code {tên}} là biến lúc chạy (xem {@link TimeclockPull}).
 *
 * <p><b>Chưa mẫu nào được đối chiếu với máy thật</b> ({@code verified = false}): dựng theo tài liệu và diễn đàn công khai của hãng, có thể sai
 * theo đời máy / phiên bản phần mềm — người dùng nên bấm "Gọi thử" / "Thử cấu hình" rồi sửa. Muốn gì khác cứ chọn "Tuỳ chỉnh" và tự khai báo.
 */
public final class TimeclockTemplates {

    private static final Pattern FIELD = Pattern.compile("\\$\\{(\\w+)}");

    private TimeclockTemplates() {}

    /** Kết quả dựng từ mẫu. */
    public record Built(String vendor, String serial, TimeclockMapping mapping, TimeclockPull pull) {}

    public static List<TemplateResponse> all() {
        List<TemplateResponse> out = new ArrayList<>();
        for (Def d : defs()) out.add(d.response());
        return out;
    }

    /** Dựng cấu hình từ mẫu + giá trị người dùng nhập; thiếu trường bắt buộc → 400 {@code error.timeclock.template_field|<khoá>}. */
    public static Built build(String id, Map<String, String> values) {
        Def def = defs().stream().filter(d -> d.id.equals(id)).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.template_unknown"));
        Map<String, String> v = new LinkedHashMap<>();
        for (TemplateField f : def.fields) {
            String given = values == null ? null : values.get(f.getKey());
            if (given == null || given.isBlank()) given = f.getDefaultValue();
            if (given == null || given.isBlank()) {
                if (f.isRequired()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.template_field|" + f.getKey());
                given = "";
            }
            given = given.trim();
            if (f.getOptions() != null && !f.getOptions().contains(given)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.template_field|" + f.getKey());
            }
            if (f.getType().equals("TEXT") && !f.getKey().equals("serial") && given.matches(".*[\\s\"'<>\\\\].*")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.template_field|" + f.getKey());
            }
            v.put(f.getKey(), given);
        }
        TimeclockPull pull = def.pull == null ? null : fill(def.pull, v);
        if (pull != null && v.get("password") != null) pull.setPassword(v.get("password"));
        if (pull != null && v.get("username") != null && !v.get("username").isEmpty()) pull.setUsername(v.get("username"));
        return new Built(def.vendor, v.get("serial"), def.mapping, pull);
    }

    private static TimeclockPull fill(TimeclockPull t, Map<String, String> v) {
        TimeclockPull p = new TimeclockPull();
        p.setUrl(sub(t.getUrl(), v)); p.setMethod(t.getMethod()); p.setBody(sub(t.getBody(), v));
        if (t.getHeaders() != null) {
            Map<String, String> h = new LinkedHashMap<>();
            t.getHeaders().forEach((k, val) -> h.put(k, sub(val, v)));
            p.setHeaders(h);
        }
        p.setAuthType(t.getAuthType()); p.setIntervalSeconds(t.getIntervalSeconds()); p.setWindowMinutes(t.getWindowMinutes());
        p.setPlaceholderFormat(t.getPlaceholderFormat()); p.setPlaceholderZone(t.getPlaceholderZone());
        p.setLoginUrl(sub(t.getLoginUrl(), v)); p.setLoginMethod(t.getLoginMethod()); p.setLoginBody(sub(t.getLoginBody(), v));
        p.setTokenPath(t.getTokenPath()); p.setTokenHeader(t.getTokenHeader());
        p.setPageSize(t.getPageSize()); p.setMaxPages(t.getMaxPages());
        return p;
    }

    private static String sub(String s, Map<String, String> v) {
        if (s == null) return null;
        Matcher m = FIELD.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(v.getOrDefault(m.group(1), "")));
        m.appendTail(sb);
        return sb.toString();
    }

    // ── Danh mục ───────────────────────────────────────────────────────

    private record Def(String id, String mode, String vendor, List<TemplateField> fields, TimeclockMapping mapping, TimeclockPull pull) {
        TemplateResponse response() {
            return TemplateResponse.builder().id(id).mode(mode).vendor(vendor).verified(false).fields(fields)
                .mapping(mapping == null ? null : TimeclockMappingParser.normalize(mapping)).pull(pull == null ? null : fillForDisplay(pull)).build();
        }
    }

    /** Cấu hình hiển thị: giữ nguyên {@code ${trường}} để người dùng thấy chỗ nào được điền. */
    private static TimeclockPull fillForDisplay(TimeclockPull p) {
        return p;
    }

    private static TemplateField text(String key, boolean required) {
        return TemplateField.builder().key(key).type("TEXT").required(required).build();
    }

    private static TemplateField password() {
        return TemplateField.builder().key("password").type("PASSWORD").required(true).build();
    }

    private static TemplateField scheme(String def) {
        return TemplateField.builder().key("scheme").type("SELECT").required(true).defaultValue(def).options(List.of("http", "https")).build();
    }

    private static TimeclockMapping json(String records, String code, String time, String fmt) {
        TimeclockMapping m = new TimeclockMapping();
        m.setFormat(TimeclockMapping.JSON); m.setRecordsPath(records); m.setCodeField(code); m.setTimeField(time); m.setTimeFormat(fmt);
        return m;
    }

    private static List<Def> defs() {
        List<Def> d = new ArrayList<>();

        // Máy đẩy lên
        TimeclockMapping zk = new TimeclockMapping();
        zk.setFormat(TimeclockMapping.CSV); zk.setDelimiter("WS"); zk.setHasHeader(false); zk.setCodeField("1"); zk.setTimeField("3"); zk.setDateField("2");
        d.add(new Def("ZKTECO_ADMS", "PUSH", TimeclockDevice.VENDOR_ZK_ADMS, List.of(text("serial", true)), zk, null));
        TimeclockPresets.all().stream().filter(p -> List.of("JSON_FLAT", "CSV_HEADER", "QUERY_PARAMS").contains(p.getId()))
            .forEach(p -> d.add(new Def(p.getId(), "PUSH", TimeclockDevice.VENDOR_GENERIC, List.of(), p.getMapping(), null)));

        // Server gọi vào máy
        TimeclockPull hik = base("${scheme}://${host}/ISAPI/AccessControl/AcsEvent?format=json", "POST", TimeclockPull.DIGEST);
        hik.setBody("{\"AcsEventCond\":{\"searchID\":\"bosskin\",\"searchResultPosition\":{offset},\"maxResults\":{pageSize},\"major\":0,\"minor\":0,"
            + "\"startTime\":\"{from}\",\"endTime\":\"{to}\"}}");
        hik.setPlaceholderFormat("yyyy-MM-dd'T'HH:mm:ssxxx");
        hik.setPageSize(30); hik.setMaxPages(20);
        d.add(new Def("HIKVISION_ISAPI", "PULL", TimeclockDevice.VENDOR_HTTP_PULL, List.of(scheme("http"), text("host", true), text("username", true), password()),
            json("AcsEvent.InfoList", "employeeNoString", "time", "ISO"), hik));

        TimeclockPull zkb = base("${scheme}://${host}/iclock/api/transactions/?page={page}&page_size={pageSize}&start_time={from}&end_time={to}", "GET", TimeclockPull.NONE);
        zkb.setHeaders(Map.of("Authorization", "Token {token}"));
        zkb.setLoginUrl("${scheme}://${host}/api-token-auth/"); zkb.setLoginMethod("POST");
        zkb.setLoginBody("{\"username\":\"{username}\",\"password\":\"{password}\"}"); zkb.setTokenPath("token");
        zkb.setPlaceholderFormat("yyyy-MM-dd HH:mm:ss");
        zkb.setPageSize(100); zkb.setMaxPages(50);
        d.add(new Def("ZKBIO_TIME", "PULL", TimeclockDevice.VENDOR_HTTP_PULL, List.of(scheme("http"), text("host", true), text("username", true), password()),
            json("data", "emp_code", "punch_time", "yyyy-MM-dd HH:mm:ss"), zkb));

        // Biến thể đăng nhập JWT (BioTime 8.x, theo mã nguồn cộng đồng kodlyft/biotime — không phải tài liệu chính thức): POST /jwt-api-token-auth/ → header Authorization: JWT <token>
        TimeclockPull zkj = base("${scheme}://${host}/iclock/api/transactions/?page={page}&page_size={pageSize}&start_time={from}&end_time={to}", "GET", TimeclockPull.NONE);
        zkj.setHeaders(Map.of("Authorization", "JWT {token}"));
        zkj.setLoginUrl("${scheme}://${host}/jwt-api-token-auth/"); zkj.setLoginMethod("POST");
        zkj.setLoginBody("{\"username\":\"{username}\",\"password\":\"{password}\"}"); zkj.setTokenPath("token");
        zkj.setPlaceholderFormat("yyyy-MM-dd HH:mm:ss");
        zkj.setPageSize(100); zkj.setMaxPages(50);
        d.add(new Def("ZKBIO_TIME_JWT", "PULL", TimeclockDevice.VENDOR_HTTP_PULL, List.of(scheme("http"), text("host", true), text("username", true), password()),
            json("data", "emp_code", "punch_time", "yyyy-MM-dd HH:mm:ss"), zkj));

        TimeclockPull bio = base("${scheme}://${host}/api/events/search", "POST", TimeclockPull.NONE);
        bio.setHeaders(Map.of("bs-session-id", "{token}"));
        // Đối chiếu tài liệu Suprema (31/10/2026): POST /api/events/search, thân Query{limit, conditions, orders}; `datetime` là UTC-0 (giờ xảy ra sự kiện trên thiết bị),
        // `server_datetime` là giờ đồng bộ về server — chỉ đọc `datetime`. Tài liệu KHÔNG có `offset`; phân trang chính thức dùng `hint` (chưa hỗ trợ) nên ở đây phân trang theo
        // thời gian: sắp tăng dần, mỗi lần một trang `limit` dòng, trang đầy = bị cắt → lần sau đọc tiếp từ giờ cuối đã đọc.
        bio.setBody("{\"Query\":{\"limit\":{pageSize},\"conditions\":[{\"column\":\"datetime\",\"operator\":3,\"values\":[\"{from}\",\"{to}\"]}],"
            + "\"orders\":[{\"column\":\"datetime\",\"descending\":false}]}}");
        bio.setLoginUrl("${scheme}://${host}/api/login"); bio.setLoginMethod("POST");
        bio.setLoginBody("{\"User\":{\"login_id\":\"{username}\",\"password\":\"{password}\"}}"); bio.setTokenHeader("bs-session-id");
        bio.setPlaceholderFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"); bio.setPlaceholderZone("UTC");
        // Một trang `limit` dòng / lần gọi (tài liệu khuyến nghị ≤ 2000, bài phân trang cảnh báo tránh lấy quá lớn): trang đầy = bị cắt → lần sau đọc tiếp từ giờ cuối đã đọc
        bio.setPageSize(1000); bio.setMaxPages(1);
        d.add(new Def("SUPREMA_BIOSTAR2", "PULL", TimeclockDevice.VENDOR_HTTP_PULL, List.of(scheme("https"), text("host", true), text("username", true), password()),
            json("EventCollection.rows", "user_id.user_id", "datetime", "ISO"), bio));

        // Giao thức khác HTTP: danh sách trường để dựng form; cấu hình kết nối (driverConfig) do app dựng và gửi kèm khi tạo máy.
        d.add(new Def("ZKTECO_TCP", "PULL", TimeclockDevice.VENDOR_ZK_TCP,
            List.of(text("host", true), TemplateField.builder().key("port").type("TEXT").required(true).defaultValue("4370").build(), secret("commKey", false)), null, null));
        d.add(new Def("SOCKET_TEXT", "PULL", TimeclockDevice.VENDOR_SOCKET,
            List.of(text("host", true), TemplateField.builder().key("port").type("TEXT").required(true).build(),
                TemplateField.builder().key("protocol").type("SELECT").required(true).defaultValue("TCP").options(List.of("TCP", "UDP")).build(),
                TemplateField.builder().key("request").type("TEXT").required(true).build(), text("readUntil", false), text("username", false), secret("password", false)),
            json(null, "code", "time", "ISO"), null));
        d.add(new Def("WEBSOCKET_JSON", "PULL", TimeclockDevice.VENDOR_WEBSOCKET, List.of(text("url", true), secret("token", false)),
            json(null, "employeeNo", "time", "ISO"), null));
        d.add(new Def("MQTT_JSON", "PULL", TimeclockDevice.VENDOR_MQTT,
            List.of(text("brokerUrl", true), text("topic", true), text("username", false), secret("password", false)), json(null, "employeeNo", "time", "ISO"), null));
        return d;
    }

    private static TemplateField secret(String key, boolean required) {
        return TemplateField.builder().key(key).type("PASSWORD").required(required).build();
    }

    private static TimeclockPull base(String url, String method, String auth) {
        TimeclockPull p = new TimeclockPull();
        p.setUrl(url); p.setMethod(method); p.setAuthType(auth);
        p.setIntervalSeconds(TimeclockPullService.DEFAULT_INTERVAL); p.setWindowMinutes(TimeclockPullService.DEFAULT_WINDOW);
        return p;
    }
}
