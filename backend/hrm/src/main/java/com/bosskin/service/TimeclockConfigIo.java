package com.bosskin.service;

import com.bosskin.dto.TimeclockMapping;
import com.bosskin.dto.TimeclockPull;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cấu hình máy chấm công tuỳ chỉnh (cách đọc dữ liệu, cách gọi vào máy, cấu hình driver) ra / vào dạng JSON cho gói AI và Excel.
 *
 * <ul>
 *   <li><b>Xuất</b>: KHÔNG bao giờ có mật khẩu / token / mã bí mật. Giá trị header, tham số URL, thân yêu cầu có thể chứa khoá API viết thẳng nên
 *       bị thay bằng {@link #MARK}; giá trị chỉ dùng biến {@code {password}} / {@code {token}} thì giữ nguyên (không phải bí mật).</li>
 *   <li><b>Nhập</b>: từ chối khoá bí mật và giá trị bí mật viết thẳng; {@link #MARK} = giữ nguyên giá trị đang lưu; thiếu khoá = giữ nguyên
 *       (gộp từng phần, {@code null} = bỏ khoá); khoá lạ bị báo lỗi thay vì lặng lẽ rơi mất.</li>
 *   <li><b>So sánh</b> bằng cây JSON đã chuẩn hoá (không phụ thuộc thứ tự khoá) nên nhập lại nguyên file vừa xuất là "không đổi".</li>
 * </ul>
 * Hàm thuần, không đụng CSDL.
 */
public final class TimeclockConfigIo {

    /** Thay cho giá trị bí mật khi xuất; khi nhập lại nghĩa là "giữ giá trị đang lưu". */
    public static final String MARK = "********";

    private static final ObjectMapper OM = new ObjectMapper();

    /** Khoá được phép ở cấu hình cách đọc dữ liệu (phải khớp các trường của {@link TimeclockMapping}; có test đối chiếu). */
    public static final Set<String> MAPPING_KEYS = Set.of("format", "recordsPath", "codeField", "timeField", "dateField", "delimiter",
        "hasHeader", "textLayout", "timeFormat", "timeZone", "filters", "codeFallbackFields", "codeStripLeadingZeros", "codePrefix", "codeSuffix");

    /** Khoá được phép ở cấu hình gọi vào máy — KHÔNG có {@code password} (phải khớp {@link TimeclockPull} trừ mật khẩu; có test đối chiếu). */
    public static final Set<String> PULL_KEYS = Set.of("url", "method", "headers", "body", "authType", "username", "intervalSeconds",
        "windowMinutes", "queryParams", "placeholderFormat", "placeholderZone", "loginUrl", "loginMethod", "loginBody", "tokenPath", "tokenHeader",
        "pageSize", "maxPages", "lockedHeaders", "lockedParams", "timeoutSeconds", "maxRetries");

    /** Tên khoá JSON (so không phân biệt hoa thường) mang giá trị bí mật: không được đưa vào JSON nhập. */
    private static final Set<String> SECRET_KEYS = Set.of("password", "passwd", "pwd", "secret", "secrets", "ingesttoken", "ingesttokenhash",
        "pullsecret", "commkey", "token", "apikey", "api_key", "accesstoken", "access_token");

    private static final Pattern SENSITIVE_NAME = Pattern.compile("(?i)(authorization|auth|token|secret|passw|pwd|key|cookie|session|credential|bearer|signature)");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(from|to|fromEpoch|toEpoch|username|password|token|page|offset|pageSize)}");
    /** Cặp "khoá bí mật" + giá trị viết thẳng trong thân yêu cầu (JSON hoặc form): nhóm 1 = phần khoá và dấu ngăn, nhóm 2 = giá trị. */
    private static final Pattern BODY_SECRET = Pattern.compile(
        "((?i)[\"']?(?:passw\\w*|pwd|secret\\w*|token|api[_-]?key|authorization|credential\\w*)[\"']?\\s*[:=]\\s*[\"']?)([^\"'\\s,&}{][^\"',&}\\s]*)");

    private TimeclockConfigIo() {}

    // ── Nhận biết bí mật ───────────────────────────────────────────────

    /**
     * Giá trị có phải bí mật viết thẳng không: có chữ cố định và không chỉ là mẫu dùng biến ({@code {from}}, {@code {page}}… không bao giờ là bí mật;
     * {@code {password}} / {@code {token}} kèm vài chữ cố định như "Bearer " cũng không).
     */
    static boolean secretLiteral(String value) {
        if (value == null || value.isBlank()) return false;
        Matcher m = PLACEHOLDER.matcher(value);
        boolean usesVar = false;
        while (m.find()) {
            String name = m.group(1);
            if (name.equals("password") || name.equals("token")) usesVar = true;
        }
        String rest = PLACEHOLDER.matcher(value).replaceAll("").trim();
        if (rest.replaceAll("[^\\p{L}\\p{N}]", "").isEmpty()) return false; // chỉ còn dấu ngăn giữa các biến ("{from}-{to}")
        return !usesVar || rest.length() > 20;
    }

    /** Dùng cho địa chỉ ({@code ?k=v}) và thân yêu cầu — chỗ không có danh sách tên: vẫn đoán theo tên. Header / tham số tuỳ chỉnh dùng danh sách khoá, xem {@link #lockedSet}. */
    static boolean sensitiveName(String name) { return name != null && SENSITIVE_NAME.matcher(name).find(); }

    // ── Khoá (bảo vệ) header / tham số ─────────────────────────────────

    /** Header phổ biến, không mang thông tin xác thực: mặc định MỞ (không khoá). Tên khác = mặc định KHOÁ. */
    private static final Set<String> SAFE_HEADERS = normSet("Accept", "Accept-Language", "Accept-Encoding", "Content-Type", "User-Agent",
        "Cache-Control", "Pragma", "If-Modified-Since", "Origin", "Referer", "X-Requested-With");
    /** Tham số URL phổ biến về thời gian / phân trang / định dạng: mặc định MỞ. Tên khác = mặc định KHOÁ. */
    private static final Set<String> SAFE_PARAMS = normSet("from", "to", "start", "end", "begin", "startTime", "endTime", "startDate", "endDate",
        "fromDate", "toDate", "dateFrom", "dateTo", "beginTime", "page", "pageNo", "pageNum", "pageIndex", "pageSize", "size", "limit", "offset",
        "count", "sort", "order", "orderBy", "format", "lang", "language", "locale", "type");

    private static Set<String> normSet(String... names) {
        Set<String> s = new java.util.HashSet<>();
        for (String n : names) s.add(norm(n));
        return Set.copyOf(s);
    }

    private static String norm(String name) { return name.toLowerCase(Locale.ROOT).replaceAll("[-_.]", ""); }

    /** Tên mới thêm vào có mặc định bị khoá không (không nằm trong danh sách tên an toàn). */
    public static boolean defaultLocked(String name, boolean header) {
        return name == null || !(header ? SAFE_HEADERS : SAFE_PARAMS).contains(norm(name));
    }

    private static boolean containsCI(java.util.Collection<String> c, String name) {
        if (c == null) return false;
        for (String s : c) if (s.equalsIgnoreCase(name)) return true;
        return false;
    }

    /** Tên đang khoá trong {@code names}: theo danh sách đã lưu {@code stored}; chưa có danh sách (null) thì theo mặc định. */
    public static Set<String> lockedSet(java.util.Collection<String> names, List<String> stored, boolean header) {
        Set<String> out = new java.util.TreeSet<>();
        if (names == null) return out;
        for (String n : names) if (stored != null ? containsCI(stored, n) : defaultLocked(n, header)) out.add(n);
        return out;
    }

    /** Như {@link #lockedSet} dạng danh sách có thứ tự để lưu; rỗng nếu không có tên nào. */
    public static List<String> lockedList(java.util.Collection<String> names, List<String> stored, boolean header) {
        return new ArrayList<>(lockedSet(names, stored, header));
    }

    /**
     * Màn hình cũ không gửi danh sách khoá: tên đã có từ trước giữ trạng thái đã lưu, tên mới thêm theo mặc định.
     * {@code oldList} null (chưa từng lưu danh sách) thì mọi tên theo mặc định.
     */
    public static List<String> lockedCompat(java.util.Collection<String> names, java.util.Collection<String> oldNames, List<String> oldList, boolean header) {
        Set<String> out = new java.util.TreeSet<>();
        for (String n : names) {
            boolean known = oldNames != null && containsCI(oldNames, n);
            boolean locked = known && oldList != null ? containsCI(oldList, n) : defaultLocked(n, header);
            if (locked) out.add(n);
        }
        return new ArrayList<>(out);
    }

    /** Bản dùng cho màn hình: giá trị đang khoá bị thay bằng {@link #MARK}, kèm danh sách khoá hiệu lực. Không đổi đối tượng gốc. */
    public static TimeclockPull screenView(TimeclockPull p) {
        if (p == null) return null;
        TimeclockPull c = OM.convertValue(p, TimeclockPull.class);
        c.setHeaders(maskedMap(c.getHeaders(), p.getLockedHeaders(), true));
        c.setQueryParams(maskedMap(c.getQueryParams(), p.getLockedParams(), false));
        c.setLockedHeaders(c.getHeaders() == null || c.getHeaders().isEmpty() ? null : lockedList(c.getHeaders().keySet(), p.getLockedHeaders(), true));
        c.setLockedParams(c.getQueryParams() == null || c.getQueryParams().isEmpty() ? null : lockedList(c.getQueryParams().keySet(), p.getLockedParams(), false));
        return c;
    }

    private static Map<String, String> maskedMap(Map<String, String> m, List<String> stored, boolean header) {
        if (m == null) return null;
        Set<String> locked = lockedSet(m.keySet(), stored, header);
        Map<String, String> out = new TreeMap<>();
        for (var e : m.entrySet()) out.put(e.getKey(), locked.contains(e.getKey()) && secretLiteral(e.getValue()) ? MARK : e.getValue());
        return out;
    }

    /** Thân yêu cầu có chứa giá trị bí mật viết thẳng (kiểu {@code "password":"abc"} hay {@code token=abc}); biến {@code {password}} và dấu che thì không. */
    static boolean bodyHasSecret(String body) {
        if (body == null) return false;
        Matcher m = BODY_SECRET.matcher(body);
        while (m.find()) if (!MARK.equals(m.group(2))) return true;
        return false;
    }

    /** Che từng giá trị bí mật trong thân yêu cầu, GIỮ NGUYÊN cấu trúc (khoá, dấu ngoặc, các trường khác) để AI đọc và dựng lại được. */
    static String maskBody(String body) {
        Matcher m = BODY_SECRET.matcher(body);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + (MARK.equals(m.group(2)) ? m.group(2) : MARK)));
        m.appendTail(sb);
        return sb.toString();
    }

    /** Tên khoá (không dấu nháy / dấu ngăn) của một cặp trong {@link #BODY_SECRET}. */
    private static String bodyKey(String keyPart) {
        return keyPart.replaceAll("[\"'\\s:=]", "").toLowerCase(Locale.ROOT);
    }

    /** Thay mỗi {@link #MARK} trong thân bằng giá trị cùng khoá ở thân đang lưu; không có thì 400. */
    static String restoreBody(String body, String oldBody, String field) {
        Map<String, String> olds = new java.util.HashMap<>();
        if (oldBody != null) {
            Matcher o = BODY_SECRET.matcher(oldBody);
            while (o.find()) if (!MARK.equals(o.group(2))) olds.putIfAbsent(bodyKey(o.group(1)), o.group(2));
        }
        Matcher m = BODY_SECRET.matcher(body);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v = m.group(2);
            if (MARK.equals(v)) {
                v = olds.get(bodyKey(m.group(1)));
                if (v == null) throw marker(field + "." + bodyKey(m.group(1)));
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + v));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Địa chỉ có tham số bí mật viết thẳng (vd. {@code ?apikey=abc}); trả tên tham số đầu tiên, hoặc null. */
    static String urlSecretParam(String url) {
        if (url == null) return null;
        int q = url.indexOf('?');
        if (q < 0) return null;
        String query = url.substring(q + 1);
        int h = query.indexOf('#');
        if (h >= 0) query = query.substring(0, h);
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String k = part.substring(0, eq), v = part.substring(eq + 1);
            if (sensitiveName(k) && !MARK.equals(v) && secretLiteral(v)) return k;
        }
        return null;
    }

    // ── Xuất ───────────────────────────────────────────────────────────

    /** Cách đọc dữ liệu → JSON gọn (bỏ trường rỗng). Không có bí mật nào trong này. */
    public static ObjectNode exportMapping(TimeclockMapping m) {
        return m == null ? null : prune((ObjectNode) OM.valueToTree(m));
    }

    /** Cách gọi vào máy → JSON gọn, ĐÃ che bí mật; không bao giờ có mật khẩu. */
    public static ObjectNode exportPull(TimeclockPull p) {
        if (p == null) return null;
        ObjectNode n = OM.valueToTree(p);
        n.remove("password");
        Set<String> lockedH = lockedSet(p.getHeaders() == null ? null : p.getHeaders().keySet(), p.getLockedHeaders(), true);
        Set<String> lockedP = lockedSet(p.getQueryParams() == null ? null : p.getQueryParams().keySet(), p.getLockedParams(), false);
        redactPull(n, lockedH, lockedP);
        prune(n);
        // Danh sách khoá hiệu lực luôn có khi có header / tham số (kể cả rỗng = không khoá cái nào) để AI biết dòng nào được bảo vệ
        n.remove("lockedHeaders");
        n.remove("lockedParams");
        if (p.getHeaders() != null && !p.getHeaders().isEmpty()) n.set("lockedHeaders", toArray(lockedH));
        if (p.getQueryParams() != null && !p.getQueryParams().isEmpty()) n.set("lockedParams", toArray(lockedP));
        return n;
    }

    private static ArrayNode toArray(java.util.Collection<String> c) {
        ArrayNode a = OM.createArrayNode();
        c.forEach(a::add);
        return a;
    }

    /** Cấu hình driver (đã lưu không chứa bí mật; vẫn che khoá có tên bí mật phòng khi dữ liệu cũ lẫn vào). */
    public static ObjectNode exportDriver(JsonNode d) {
        if (d == null || !d.isObject()) return null;
        ObjectNode n = d.deepCopy();
        List<String> names = new ArrayList<>();
        n.fieldNames().forEachRemaining(names::add);
        for (String k : names) if (SECRET_KEYS.contains(k.toLowerCase(Locale.ROOT)) && n.get(k).isTextual()) n.put(k, MARK);
        // Ô văn bản tự do (lệnh gửi của SOCKET, tin đăng ký của WebSocket) và header: che giá trị đăng nhập viết thẳng, giữ nguyên cấu trúc
        for (String f : DRIVER_TEXT_FIELDS) {
            if (n.hasNonNull(f) && n.get(f).isTextual() && bodyHasSecret(n.get(f).asText())) n.put(f, maskBody(n.get(f).asText()));
        }
        JsonNode h = n.get("headers");
        if (h != null && h.isObject()) {
            List<String> hn = new ArrayList<>();
            h.fieldNames().forEachRemaining(hn::add);
            for (String k : hn) if (sensitiveName(k) && secretLiteral(h.get(k).asText(""))) ((ObjectNode) h).put(k, MARK);
        }
        return prune(n);
    }

    /** Ô văn bản của cấu hình driver có thể chứa thông tin đăng nhập viết thẳng. */
    private static final String[] DRIVER_TEXT_FIELDS = {"request", "subscribeMessage"};

    /** Từ chối giá trị đăng nhập viết thẳng trong cấu hình driver gửi lên (gói AI / Excel): dùng {@code {username}} / {@code {password}} và nhập bí mật ở màn hình. {@link #MARK} thì hợp lệ. */
    public static void checkDriverLiterals(ObjectNode patch) {
        for (String f : DRIVER_TEXT_FIELDS) {
            if (patch.hasNonNull(f) && bodyHasSecret(patch.get(f).asText())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_secret_not_allowed|driverConfig." + f);
            }
        }
        JsonNode h = patch.get("headers");
        if (h != null && h.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = h.fields();
            while (it.hasNext()) {
                var e = it.next();
                String v = e.getValue().isNull() ? "" : e.getValue().asText("");
                if (!MARK.equals(v) && sensitiveName(e.getKey()) && secretLiteral(v)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_secret_not_allowed|driverConfig.headers." + e.getKey());
                }
            }
        }
    }

    /** Thay {@link #MARK} trong cấu hình driver đã gộp bằng giá trị trong bản đang lưu {@code current} (không có để giữ → 400). */
    public static void resolveDriverMarks(ObjectNode merged, ObjectNode current) {
        for (String f : DRIVER_TEXT_FIELDS) {
            if (!merged.hasNonNull(f) || !merged.get(f).asText().contains(MARK)) continue;
            String old = current != null && current.hasNonNull(f) ? current.get(f).asText() : null;
            if (MARK.equals(merged.get(f).asText())) {
                if (old == null) throw marker("driverConfig." + f);
                merged.put(f, old);
            } else {
                merged.put(f, restoreBody(merged.get(f).asText(), old, "driverConfig." + f));
            }
        }
        JsonNode h = merged.get("headers");
        if (h != null && h.isObject()) {
            List<String> hn = new ArrayList<>();
            h.fieldNames().forEachRemaining(hn::add);
            for (String k : hn) {
                if (!MARK.equals(h.get(k).asText())) continue;
                JsonNode old = current == null ? null : current.path("headers").get(k);
                if (old == null || old.isNull()) throw marker("driverConfig.headers." + k);
                ((ObjectNode) h).set(k, old);
            }
        }
    }

    private static void redactPull(ObjectNode n, Set<String> lockedHeaders, Set<String> lockedParams) {
        JsonNode headers = n.get("headers");
        if (headers != null && headers.isObject()) {
            ObjectNode h = (ObjectNode) headers;
            List<String> names = new ArrayList<>();
            h.fieldNames().forEachRemaining(names::add);
            for (String k : names) {
                if (lockedHeaders.contains(k) && secretLiteral(h.get(k).asText(""))) h.put(k, MARK);
            }
        }
        JsonNode qp = n.get("queryParams");
        if (qp != null && qp.isObject()) {
            ObjectNode q = (ObjectNode) qp;
            List<String> names = new ArrayList<>();
            q.fieldNames().forEachRemaining(names::add);
            for (String k : names) if (lockedParams.contains(k) && secretLiteral(q.get(k).asText(""))) q.put(k, MARK);
        }
        for (String f : new String[]{"url", "loginUrl"}) {
            if (n.hasNonNull(f)) n.put(f, redactUrl(n.get(f).asText()));
        }
        for (String f : new String[]{"body", "loginBody"}) {
            if (n.hasNonNull(f) && bodyHasSecret(n.get(f).asText())) n.put(f, maskBody(n.get(f).asText()));
        }
    }

    static String redactUrl(String url) {
        int q = url.indexOf('?');
        if (q < 0) return url;
        String base = url.substring(0, q + 1);
        String rest = url.substring(q + 1);
        String frag = "";
        int h = rest.indexOf('#');
        if (h >= 0) { frag = rest.substring(h); rest = rest.substring(0, h); }
        List<String> parts = new ArrayList<>();
        for (String part : rest.split("&", -1)) {
            int eq = part.indexOf('=');
            if (eq > 0 && sensitiveName(part.substring(0, eq)) && secretLiteral(part.substring(eq + 1))) parts.add(part.substring(0, eq + 1) + MARK);
            else parts.add(part);
        }
        return base + String.join("&", parts) + frag;
    }

    /** Bỏ trường null / mảng rỗng / đối tượng rỗng (đệ quy). */
    public static ObjectNode prune(ObjectNode n) {
        Iterator<Map.Entry<String, JsonNode>> it = n.fields();
        while (it.hasNext()) {
            var e = it.next();
            JsonNode v = e.getValue();
            if (v.isNull() || ((v.isObject() || v.isArray()) && v.isEmpty())) { it.remove(); continue; }
            if (v.isObject()) {
                prune((ObjectNode) v);
                if (v.isEmpty()) it.remove();
            }
        }
        return n;
    }

    // ── Nhập ───────────────────────────────────────────────────────────

    /** Đọc ô JSON thành đối tượng; sai cú pháp / không phải đối tượng → 400. Chuỗi trống → null (= không gửi). */
    public static ObjectNode parseCell(String cell, String field) {
        if (cell == null || cell.isBlank()) return null;
        try {
            JsonNode n = OM.readTree(cell);
            if (n == null || !n.isObject()) throw invalid(field);
            return (ObjectNode) n;
        } catch (JsonProcessingException e) {
            throw invalid(field);
        }
    }

    /**
     * Kiểm khoá của phần cấu hình nhập vào: khoá bí mật bị từ chối (mật khẩu / token nhập tay ở màn hình, không đi qua AI hay file);
     * khoá lạ báo lỗi (nếu không sẽ bị bỏ lặng lẽ). {@code allowed} = null thì không kiểm khoá lạ (cấu hình driver do từng driver kiểm).
     */
    public static void checkKeys(ObjectNode patch, String field, Set<String> allowed) {
        Iterator<String> it = patch.fieldNames();
        while (it.hasNext()) {
            String k = it.next();
            if (SECRET_KEYS.contains(k.toLowerCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_secret_not_allowed|" + field + "." + k);
            }
            if (allowed != null && !allowed.contains(k)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_unknown_key|" + field + "|" + k);
            }
        }
    }

    /**
     * Kiểm giá trị bí mật VIẾT THẲNG trong phần cấu hình gọi vào máy gửi lên (header nhạy cảm, tham số URL, thân yêu cầu). Bí mật phải nhập
     * tay ở màn hình; header cần khoá API thì dùng {@code {password}} / {@code {token}}. {@link #MARK} thì hợp lệ (giữ giá trị cũ).
     */
    public static void checkPullLiterals(ObjectNode patch, ObjectNode cur) {
        for (String f : new String[]{"url", "loginUrl"}) {
            String p = patch.hasNonNull(f) ? urlSecretParam(patch.get(f).asText()) : null;
            if (p != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_secret_not_allowed|pull." + f + "?" + p);
        }
        for (String f : new String[]{"body", "loginBody"}) {
            if (patch.hasNonNull(f) && bodyHasSecret(patch.get(f).asText())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_secret_not_allowed|pull." + f);
            }
        }
    }

    private static List<String> names(JsonNode obj, String key) {
        List<String> out = new ArrayList<>();
        if (obj != null && obj.path(key).isObject()) obj.get(key).fieldNames().forEachRemaining(out::add);
        return out;
    }

    private static List<String> strings(JsonNode arr) {
        if (arr == null || !arr.isArray()) return null;
        List<String> out = new ArrayList<>();
        arr.forEach(x -> out.add(x.asText("")));
        return out;
    }

    /**
     * Tên đang khoá sau khi gộp {@code patch} (gói AI / Excel) vào {@code cur} (bản đang lưu, null nếu máy mới). Quy tắc:
     * dòng đã có giữ nguyên cả giá trị lẫn trạng thái khoá (nhập không đổi được); dòng mới thêm: nếu gói có
     * danh sách khoá thì theo danh sách đó (cách để tự mở một header công khai), không có thì theo mặc định (tên lạ = khoá).
     */
    static Set<String> importLocked(ObjectNode patch, ObjectNode cur, boolean header) {
        String mapKey = header ? "headers" : "queryParams";
        String listKey = header ? "lockedHeaders" : "lockedParams";
        List<String> curNames = names(cur, mapKey);
        Set<String> curLocked = lockedSet(curNames, cur == null ? null : strings(cur.get(listKey)), header);
        List<String> patchList = strings(patch.get(listKey));
        List<String> all = new ArrayList<>(curNames);
        JsonNode pm = patch.get(mapKey);
        if (pm != null && pm.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = pm.fields();
            while (it.hasNext()) {
                var e = it.next();
                if (e.getValue().isNull()) { all.removeIf(x -> x.equalsIgnoreCase(e.getKey())); continue; }
                if (!containsCI(all, e.getKey())) all.add(e.getKey());
            }
        }
        Set<String> out = new java.util.TreeSet<>();
        for (String n : all) {
            boolean existing = containsCI(curNames, n);
            boolean locked;
            if (existing) {
                locked = containsCI(curLocked, n); // dòng đã có: nhập không đổi được trạng thái khoá
            } else {
                locked = patchList != null ? containsCI(patchList, n) : defaultLocked(n, header);
            }
            if (locked) out.add(n);
        }
        return out;
    }

    /** Dòng đã có và đang khoá: nhập không ghi đè giá trị (giữ bản đang lưu). Dòng mới thêm vào nhập bình thường. Gọi sau {@link #merge}. */
    public static void keepProtected(ObjectNode merged, ObjectNode cur) {
        if (cur == null) return;
        for (boolean header : new boolean[]{true, false}) {
            String mapKey = header ? "headers" : "queryParams";
            String listKey = header ? "lockedHeaders" : "lockedParams";
            List<String> curNames = names(cur, mapKey);
            Set<String> locked = lockedSet(curNames, strings(cur.get(listKey)), header);
            if (!merged.path(mapKey).isObject()) continue;
            ObjectNode m = (ObjectNode) merged.get(mapKey);
            for (String n : locked) {
                JsonNode old = cur.path(mapKey).get(n);
                if (old != null && m.has(n)) m.set(n, old);
            }
        }
    }

    /** Ghi danh sách khoá hiệu lực vào bản đã gộp (header + tham số), để lưu đúng thứ người nhập chọn. Gọi sau {@link #merge}. */
    public static void settleLocks(ObjectNode merged, ObjectNode patch, ObjectNode cur) {
        for (boolean header : new boolean[]{true, false}) {
            String mapKey = header ? "headers" : "queryParams";
            String listKey = header ? "lockedHeaders" : "lockedParams";
            if (!merged.path(mapKey).isObject() || merged.get(mapKey).isEmpty()) { merged.remove(listKey); continue; }
            merged.set(listKey, toArray(importLocked(patch, cur, header)));
        }
    }

    /** Gộp từng phần: khoá thiếu = giữ; {@code null} = bỏ khoá; đối tượng lồng nhau gộp tiếp (header gộp theo tên); mảng thay cả. Không sửa đầu vào. */
    public static ObjectNode merge(ObjectNode base, ObjectNode patch) {
        ObjectNode out = base == null ? OM.createObjectNode() : base.deepCopy();
        Iterator<Map.Entry<String, JsonNode>> it = patch.fields();
        while (it.hasNext()) {
            var e = it.next();
            JsonNode v = e.getValue();
            if (v.isNull()) { out.remove(e.getKey()); continue; }
            JsonNode cur = out.get(e.getKey());
            if (v.isObject() && cur != null && cur.isObject()) out.set(e.getKey(), merge((ObjectNode) cur, (ObjectNode) v));
            else out.set(e.getKey(), v.deepCopy());
        }
        return out;
    }

    /**
     * Thay {@link #MARK} trong cấu hình gọi vào máy ĐÃ gộp bằng giá trị đang lưu ({@code current}). Không có giá trị cũ để giữ → 400.
     * Chỉ gọi sau {@link #checkPullLiterals} trên phần gửi lên.
     */
    public static void resolveMarks(ObjectNode merged, ObjectNode current) {
        JsonNode headers = merged.get("headers");
        if (headers != null && headers.isObject()) {
            ObjectNode h = (ObjectNode) headers;
            List<String> names = new ArrayList<>();
            h.fieldNames().forEachRemaining(names::add);
            for (String k : names) {
                if (!MARK.equals(h.get(k).asText())) continue;
                JsonNode old = current == null ? null : current.path("headers").get(k);
                if (old == null || old.isNull()) throw marker("pull.headers." + k);
                h.set(k, old);
            }
        }
        JsonNode qp = merged.get("queryParams");
        if (qp != null && qp.isObject()) {
            ObjectNode q = (ObjectNode) qp;
            List<String> names = new ArrayList<>();
            q.fieldNames().forEachRemaining(names::add);
            for (String k : names) {
                if (!MARK.equals(q.get(k).asText())) continue;
                JsonNode old = current == null ? null : current.path("queryParams").get(k);
                if (old == null || old.isNull()) throw marker("pull.queryParams." + k);
                q.set(k, old);
            }
        }
        for (String f : new String[]{"body", "loginBody"}) {
            if (!merged.hasNonNull(f) || !merged.get(f).asText().contains(MARK)) continue;
            String oldBody = current != null && current.hasNonNull(f) ? current.get(f).asText() : null;
            if (MARK.equals(merged.get(f).asText())) { // dấu che cả thân (dạng cũ): giữ nguyên thân đang lưu
                if (oldBody == null) throw marker("pull." + f);
                merged.put(f, oldBody);
            } else {
                merged.put(f, restoreBody(merged.get(f).asText(), oldBody, "pull." + f));
            }
        }
        for (String f : new String[]{"url", "loginUrl"}) {
            if (!merged.hasNonNull(f) || !merged.get(f).asText().contains(MARK)) continue;
            String oldUrl = current != null && current.hasNonNull(f) ? current.get(f).asText() : "";
            merged.put(f, restoreUrl(merged.get(f).asText(), oldUrl, "pull." + f));
        }
    }

    private static String restoreUrl(String url, String oldUrl, String field) {
        int q = url.indexOf('?');
        if (q < 0) return url;
        Map<String, String> oldParams = new TreeMap<>();
        int oq = oldUrl.indexOf('?');
        if (oq >= 0) {
            String r = oldUrl.substring(oq + 1);
            int h = r.indexOf('#');
            if (h >= 0) r = r.substring(0, h);
            for (String part : r.split("&")) {
                int eq = part.indexOf('=');
                if (eq > 0) oldParams.put(part.substring(0, eq), part.substring(eq + 1));
            }
        }
        String rest = url.substring(q + 1);
        String frag = "";
        int h = rest.indexOf('#');
        if (h >= 0) { frag = rest.substring(h); rest = rest.substring(0, h); }
        List<String> parts = new ArrayList<>();
        for (String part : rest.split("&", -1)) {
            int eq = part.indexOf('=');
            if (eq > 0 && MARK.equals(part.substring(eq + 1))) {
                String k = part.substring(0, eq);
                String old = oldParams.get(k);
                if (old == null) throw marker(field + "?" + k);
                parts.add(k + "=" + old);
            } else {
                parts.add(part);
            }
        }
        return url.substring(0, q + 1) + String.join("&", parts) + frag;
    }

    // ── So sánh ────────────────────────────────────────────────────────

    /** Các thay đổi giữa hai cấu hình (đã chuẩn hoá và đã che bí mật): danh sách {@code đường.dẫn:cũ→mới}; rỗng = không đổi. */
    public static List<String> diff(String prefix, JsonNode before, JsonNode after) {
        List<String> out = new ArrayList<>();
        diffInto(prefix, before == null ? OM.createObjectNode() : before, after == null ? OM.createObjectNode() : after, out);
        return out;
    }

    private static void diffInto(String path, JsonNode a, JsonNode b, List<String> out) {
        if (a.isObject() && b.isObject()) {
            Set<String> keys = new java.util.TreeSet<>();
            a.fieldNames().forEachRemaining(keys::add);
            b.fieldNames().forEachRemaining(keys::add);
            for (String k : keys) {
                JsonNode x = a.get(k), y = b.get(k);
                diffInto(path + "." + k, x == null ? OM.missingNode() : x, y == null ? OM.missingNode() : y, out);
            }
            return;
        }
        if (a.equals(b)) return;
        out.add(path + ":" + show(a) + "→" + show(b));
    }

    private static String show(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) return "";
        String s = n.isTextual() ? n.asText() : n.toString();
        s = s.replace(',', ';').replace('\n', ' ');
        return s.length() > 80 ? s.substring(0, 77) + "…" : s;
    }

    /** Cây JSON của danh sách (dùng cho so sánh). */
    public static ArrayNode array(List<String> items) {
        ArrayNode a = OM.createArrayNode();
        items.forEach(a::add);
        return a;
    }

    static ObjectMapper mapper() { return OM; }

    private static ResponseStatusException invalid(String field) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_config_invalid|" + field);
    }

    private static ResponseStatusException marker(String where) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_secret_marker|" + where);
    }
}
