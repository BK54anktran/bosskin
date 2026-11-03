package com.bosskin.service;

import com.bosskin.dto.TimeclockMapping;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.StringReader;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc dữ liệu máy chấm công loại chung theo {@link TimeclockMapping} (V60). Hàm thuần, không đụng CSDL: dùng cho cả máy đẩy
 * qua HTTP, nhập file và ô "thử cấu hình". Không dùng biểu thức chính quy do người dùng nhập (cổng nhận dữ liệu công khai,
 * tránh ReDoS) — dòng văn bản đọc bằng ký tự ngăn cách, JSON đọc bằng đường dẫn chấm.
 */
public final class TimeclockMappingParser {

    public static final int MAX_BODY_BYTES = 1_048_576;
    public static final int MAX_ROWS_PUSH = 2000;
    public static final int MAX_ROWS_FILE = 20_000;

    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9._-]{1,32}$");
    private static final Pattern DIGITS = Pattern.compile("^\\d{1,4}$");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int MAX_PATH_LEN = 100;
    private static final int MAX_PATTERN_LEN = 60;

    private TimeclockMappingParser() {}

    /** Một bản ghi đã đọc. {@code error} = mã lỗi {@code error.timeclock.*} khi không đọc được (code / at có thể null). */
    public record Row(int line, String code, LocalDateTime at, String raw, String error) {
        public boolean valid() { return error == null; }
    }

    /**
     * Số liệu về MỌI bản ghi đọc được trong một lần phân tích, tính TRƯỚC bộ lọc: {@code read} = số bản ghi, {@code lastAt} = giờ lớn nhất đọc được
     * (kể cả bản ghi bị bộ lọc loại hoặc thiếu mã). Phân trang cần số liệu này — nếu chỉ đếm bản ghi còn lại sau lọc thì một trang đầy toàn bản ghi bị loại
     * trông như trang cuối và các bản ghi phía sau bị bỏ sót.
     */
    public static final class Stats {
        public int read;
        public LocalDateTime lastAt;
    }

    private static void note(Stats stats, TimeclockMapping m, java.util.function.Function<String, String> get, ZoneId company) {
        if (stats == null) return;
        String t = get.apply(m.getTimeField());
        String d = m.getDateField() == null ? null : get.apply(m.getDateField());
        if (t == null || t.isBlank() || (m.getDateField() != null && (d == null || d.isBlank()))) return;
        try {
            LocalDateTime at = parseTime(m, d == null ? t.trim() : d.trim() + " " + t.trim(), company);
            if (at.getYear() >= 2000 && at.getYear() <= 2100 && (stats.lastAt == null || at.isAfter(stats.lastAt))) stats.lastAt = at;
        } catch (RuntimeException ignored) {
            // giờ không đọc được: không góp vào giờ cuối
        }
    }

    // ── Kiểm tra cấu hình ──────────────────────────────────────────────

    /** Chuẩn hoá (điền mặc định) và kiểm tra; sai thì 400 {@code error.timeclock.mapping_invalid|<lý do>}. */
    public static TimeclockMapping normalize(TimeclockMapping in) {
        if (in == null) throw bad("missing");
        TimeclockMapping m = new TimeclockMapping();
        String format = up(in.getFormat());
        if (!List.of(TimeclockMapping.JSON, TimeclockMapping.CSV, TimeclockMapping.QUERY, TimeclockMapping.XML, TimeclockMapping.TEXT).contains(format)) throw bad("format");
        m.setFormat(format);
        m.setRecordsPath(path(in.getRecordsPath(), "recordsPath", false));
        m.setCodeField(path(in.getCodeField(), "codeField", true));
        m.setTimeField(path(in.getTimeField(), "timeField", true));
        m.setDateField(path(in.getDateField(), "dateField", false));
        normalizeExtras(in, m);
        if (TimeclockMapping.TEXT.equals(format)) normalizeText(in, m);
        if (TimeclockMapping.CSV.equals(format)) {
            String d = in.getDelimiter();
            if (d == null || d.isEmpty()) d = ",";
            if (!d.equalsIgnoreCase("WS") && !d.equals("\\t") && d.length() != 1) throw bad("delimiter");
            m.setDelimiter(d.equalsIgnoreCase("WS") ? "WS" : d.equals("\\t") ? "\t" : d);
            m.setHasHeader(in.getHasHeader() == null || in.getHasHeader());
            if (!m.getHasHeader()) {
                java.util.List<String> fields = new ArrayList<>(java.util.Arrays.asList(m.getCodeField(), m.getTimeField(), m.getDateField()));
                if (m.getCodeFallbackFields() != null) fields.addAll(m.getCodeFallbackFields());
                if (m.getFilters() != null) m.getFilters().forEach(f -> fields.add(f.getField()));
                for (String f : fields) {
                    if (f != null && !isHeaderField(f) && !DIGITS.matcher(f).matches()) throw bad("column_index");
                }
            }
        }
        String tf = in.getTimeFormat() == null || in.getTimeFormat().isBlank() ? "ISO" : in.getTimeFormat().trim();
        if (!tf.equalsIgnoreCase("ISO") && !tf.equalsIgnoreCase("EPOCH_S") && !tf.equalsIgnoreCase("EPOCH_MS")) {
            if (tf.length() > MAX_PATTERN_LEN) throw bad("timeFormat");
            try { formatter(tf); } catch (IllegalArgumentException e) { throw bad("timeFormat"); }
        } else {
            tf = tf.toUpperCase(Locale.ROOT);
        }
        m.setTimeFormat(tf);
        String tz = in.getTimeZone() == null || in.getTimeZone().isBlank() ? "COMPANY" : in.getTimeZone().trim();
        if (!tz.equalsIgnoreCase("COMPANY")) {
            try { ZoneId.of(tz); } catch (DateTimeException e) { throw bad("timeZone"); }
        } else {
            tz = "COMPANY";
        }
        m.setTimeZone(tz);
        return m;
    }

    private static final Pattern RANGE = Pattern.compile("^(\\d{1,4})-(\\d{1,4})$");
    private static final int MAX_LINE_CHARS = 4000;

    /** TEXT: kiểu cột cố định ({@code a-b}) hoặc cặp {@code khoá=giá trị}; KHÔNG dùng biểu thức chính quy do người dùng nhập. */
    private static void normalizeText(TimeclockMapping in, TimeclockMapping m) {
        String layout = in.getTextLayout() == null || in.getTextLayout().isBlank() ? TimeclockMapping.KEYVALUE : up(in.getTextLayout());
        if (!layout.equals(TimeclockMapping.FIXED) && !layout.equals(TimeclockMapping.KEYVALUE)) throw bad("textLayout");
        m.setTextLayout(layout);
        if (layout.equals(TimeclockMapping.FIXED)) {
            java.util.List<String> fields = new ArrayList<>(java.util.Arrays.asList(m.getCodeField(), m.getTimeField(), m.getDateField()));
            if (m.getCodeFallbackFields() != null) fields.addAll(m.getCodeFallbackFields());
            if (m.getFilters() != null) m.getFilters().forEach(f -> fields.add(f.getField()));
            for (String f : fields) {
                if (f == null || isHeaderField(f)) continue;
                Matcher r = RANGE.matcher(f.trim());
                if (!r.matches() || Integer.parseInt(r.group(1)) < 1 || Integer.parseInt(r.group(1)) > Integer.parseInt(r.group(2))) throw bad("char_range");
            }
        } else {
            String d = in.getDelimiter();
            if (d == null || d.isEmpty()) d = "WS";
            if (!d.equalsIgnoreCase("WS") && !d.equals("\\t") && d.length() != 1) throw bad("delimiter");
            m.setDelimiter(d.equalsIgnoreCase("WS") ? "WS" : d.equals("\\t") ? "\t" : d);
        }
    }

    private static final int MAX_FILTERS = 5;
    private static final int MAX_FILTER_VALUES = 20;
    private static final int MAX_FILTER_VALUE_LEN = 100;
    private static final int MAX_FALLBACKS = 3;
    private static final Pattern AFFIX = Pattern.compile("^[A-Za-z0-9._-]{0,8}$");
    static final java.util.Set<String> FILTER_OPS = java.util.Set.of("EQ", "NE", "IN", "NOT_IN", "EXISTS", "NOT_EXISTS");

    /** Chuẩn hoá phần mở rộng (bộ lọc, trường mã dự phòng, chuẩn hoá mã); các trường này PHẢI được chép ở đây, không thì bị rơi khi lưu. */
    private static void normalizeExtras(TimeclockMapping in, TimeclockMapping m) {
        if (in.getFilters() != null && !in.getFilters().isEmpty()) {
            if (in.getFilters().size() > MAX_FILTERS) throw bad("filters");
            List<TimeclockMapping.Filter> out = new ArrayList<>();
            for (TimeclockMapping.Filter f : in.getFilters()) {
                if (f == null) throw bad("filters");
                TimeclockMapping.Filter n = new TimeclockMapping.Filter();
                n.setField(path(f.getField(), "filters.field", true));
                String op = up(f.getOp());
                if (!FILTER_OPS.contains(op)) throw bad("filters.op");
                n.setOp(op);
                switch (op) {
                    case "EQ", "NE" -> {
                        String v = f.getValue() == null ? "" : f.getValue().trim();
                        if (v.isEmpty() || v.length() > MAX_FILTER_VALUE_LEN) throw bad("filters.value");
                        n.setValue(v);
                    }
                    case "IN", "NOT_IN" -> {
                        if (f.getValues() == null || f.getValues().isEmpty() || f.getValues().size() > MAX_FILTER_VALUES) throw bad("filters.values");
                        List<String> vs = new ArrayList<>();
                        for (String v : f.getValues()) {
                            String t = v == null ? "" : v.trim();
                            if (t.isEmpty() || t.length() > MAX_FILTER_VALUE_LEN) throw bad("filters.values");
                            vs.add(t);
                        }
                        n.setValues(vs);
                    }
                    default -> { /* EXISTS / NOT_EXISTS: không cần giá trị */ }
                }
                out.add(n);
            }
            m.setFilters(out);
        }
        if (in.getCodeFallbackFields() != null && !in.getCodeFallbackFields().isEmpty()) {
            if (in.getCodeFallbackFields().size() > MAX_FALLBACKS) throw bad("codeFallbackFields");
            List<String> out = new ArrayList<>();
            for (String f : in.getCodeFallbackFields()) out.add(path(f, "codeFallbackFields", true));
            m.setCodeFallbackFields(out);
        }
        if (Boolean.TRUE.equals(in.getCodeStripLeadingZeros())) m.setCodeStripLeadingZeros(true);
        String prefix = in.getCodePrefix() == null ? "" : in.getCodePrefix().trim();
        String suffix = in.getCodeSuffix() == null ? "" : in.getCodeSuffix().trim();
        if (!AFFIX.matcher(prefix).matches()) throw bad("codePrefix");
        if (!AFFIX.matcher(suffix).matches()) throw bad("codeSuffix");
        m.setCodePrefix(prefix.isEmpty() ? null : prefix);
        m.setCodeSuffix(suffix.isEmpty() ? null : suffix);
    }

    /** Bản ghi có thoả mọi bộ lọc không ({@code get}: tên trường → giá trị chữ, null = không có). */
    private static boolean passes(TimeclockMapping m, java.util.function.Function<String, String> get) {
        if (m.getFilters() == null) return true;
        for (TimeclockMapping.Filter f : m.getFilters()) {
            String v = get.apply(f.getField());
            String t = v == null ? null : v.trim();
            boolean has = t != null && !t.isEmpty();
            boolean ok = switch (f.getOp()) {
                case "EXISTS" -> has;
                case "NOT_EXISTS" -> !has;
                case "EQ" -> has && t.equalsIgnoreCase(f.getValue());
                case "NE" -> !has || !t.equalsIgnoreCase(f.getValue());
                case "IN" -> has && f.getValues().stream().anyMatch(x -> x.equalsIgnoreCase(t));
                case "NOT_IN" -> !has || f.getValues().stream().noneMatch(x -> x.equalsIgnoreCase(t));
                default -> true;
            };
            if (!ok) return false;
        }
        return true;
    }

    /** Mã nhân viên: trường chính, không có thì lần lượt các trường dự phòng. */
    private static String codeOf(TimeclockMapping m, java.util.function.Function<String, String> get) {
        String c = get.apply(m.getCodeField());
        if (c != null && !c.isBlank()) return c;
        if (m.getCodeFallbackFields() != null) {
            for (String f : m.getCodeFallbackFields()) {
                String v = get.apply(f);
                if (v != null && !v.isBlank()) return v;
            }
        }
        return c;
    }

    /** Đưa mã trên máy về mã chấm công của nhân viên: bỏ số 0 đầu, thêm tiền tố / hậu tố. */
    static String transformCode(TimeclockMapping m, String code) {
        String c = code;
        if (Boolean.TRUE.equals(m.getCodeStripLeadingZeros()) && c.length() > 1) {
            int i = 0;
            while (i < c.length() - 1 && c.charAt(i) == '0') i++;
            c = c.substring(i);
        }
        if (m.getCodePrefix() != null) c = m.getCodePrefix() + c;
        if (m.getCodeSuffix() != null) c = c + m.getCodeSuffix();
        return c;
    }

    private static String path(String v, String name, boolean required) {
        String t = v == null ? "" : v.trim();
        if (t.isEmpty()) {
            if (required) throw bad(name);
            return null;
        }
        if (t.length() > MAX_PATH_LEN) throw bad(name);
        if (isHeaderField(t) && !HEADER_FIELD.matcher(t).matches()) throw bad(name);
        return t;
    }

    private static String up(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|" + why);
    }

    // ── Đọc dữ liệu ────────────────────────────────────────────────────

    /**
     * Đọc thân yêu cầu / nội dung file. {@code params} chỉ dùng cho định dạng QUERY (tham số URL + form).
     * {@code m} phải đã qua {@link #normalize}. Dữ liệu hỏng toàn bộ (JSON sai cú pháp) → 400 {@code error.timeclock.body_invalid}.
     */
    public static List<Row> parse(TimeclockMapping m, String body, Map<String, String> params, ZoneId company, int maxRows) {
        return parse(m, body, params, null, company, maxRows);
    }

    /**
     * Như trên, kèm {@code headers} của yêu cầu HTTP (máy đẩy lên): trường dạng {@code header:Tên} (mã, giờ, ngày, bộ lọc…) đọc giá trị từ header đó
     * (tên không phân biệt hoa thường). Không có header (file, gọi vào máy, WebSocket, MQTT) thì trường như vậy coi là không có giá trị.
     */
    public static List<Row> parse(TimeclockMapping m, String body, Map<String, String> params, Map<String, String> headers, ZoneId company, int maxRows) {
        return parse(m, body, params, headers, company, maxRows, null);
    }

    /** Như trên, kèm {@link Stats} (số bản ghi và giờ cuối đọc được trước bộ lọc) cho phân trang. */
    public static List<Row> parse(TimeclockMapping m, String body, Map<String, String> params, Map<String, String> headers, ZoneId company, int maxRows, Stats stats) {
        return switch (m.getFormat()) {
            case TimeclockMapping.JSON -> parseJson(m, body, headers, company, maxRows, stats);
            case TimeclockMapping.XML -> parseTree(m, xmlToTree(body), headers, company, maxRows, stats);
            case TimeclockMapping.TEXT -> parseText(m, body, headers, company, maxRows, stats);
            case TimeclockMapping.QUERY -> {
                Row r = record(m, 1, params == null ? Map.of() : params, headers, company);
                yield r == null ? List.<Row>of() : List.of(r);
            }
            default -> parseRows(m, splitLines(body, m), headers, company, maxRows, stats);
        };
    }

    static final String HEADER_PREFIX = "header:";
    private static final Pattern HEADER_FIELD = Pattern.compile("^header:[A-Za-z0-9-]{1,40}$");

    private static boolean isHeaderField(String f) { return f != null && f.regionMatches(true, 0, HEADER_PREFIX, 0, HEADER_PREFIX.length()); }

    /** Giá trị header (tên không phân biệt hoa thường); null nếu không có. */
    private static String headerValue(Map<String, String> headers, String field) {
        if (headers == null) return null;
        String name = field.substring(HEADER_PREFIX.length());
        for (var e : headers.entrySet()) if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) return e.getValue();
        return null;
    }

    /** Dòng đã tách ô (file Excel, hoặc văn bản đã tách). Dòng đầu là tiêu đề khi {@code hasHeader}. */
    public static List<Row> parseRows(TimeclockMapping m, List<List<String>> table, ZoneId company, int maxRows) {
        return parseRows(m, table, null, company, maxRows, null);
    }

    static List<Row> parseRows(TimeclockMapping m, List<List<String>> table, Map<String, String> headers, ZoneId company, int maxRows, Stats stats) {
        List<Row> out = new ArrayList<>();
        if (table.isEmpty()) return out;
        boolean header = Boolean.TRUE.equals(m.getHasHeader());
        List<String> head = header ? table.get(0) : null;
        if (header) {
            // Cột phải có ở dòng tiêu đề (trường dạng header:Tên lấy từ header của yêu cầu nên không cần cột)
            if (missingCol(head, m.getCodeField()) || missingCol(head, m.getTimeField()) || (m.getDateField() != null && missingCol(head, m.getDateField()))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.column_not_found");
            }
        }
        for (int i = header ? 1 : 0; i < table.size() && out.size() < maxRows; i++) {
            List<String> cells = table.get(i);
            String raw = String.join(m.getDelimiter() == null || m.getDelimiter().equals("WS") ? " " : m.getDelimiter(), cells);
            if (cells.stream().allMatch(c -> c == null || c.isBlank())) continue;
            java.util.function.Function<String, String> get = f -> {
                if (f == null) return null;
                if (isHeaderField(f)) return headerValue(headers, f);
                int ci = header ? col(head, f) : (DIGITS.matcher(f.trim()).matches() ? Integer.parseInt(f.trim()) - 1 : -1);
                return cell(cells, ci);
            };
            if (stats != null) stats.read++;
            note(stats, m, get, company);
            if (!passes(m, get)) continue;
            out.add(build(i + 1, codeOf(m, get), get.apply(m.getTimeField()), m.getDateField() == null ? null : get.apply(m.getDateField()), raw, m, company));
        }
        return out;
    }

    private static boolean missingCol(List<String> head, String spec) {
        return spec != null && !isHeaderField(spec) && col(head, spec) < 0;
    }

    private static List<Row> parseJson(TimeclockMapping m, String body, Map<String, String> headers, ZoneId company, int maxRows, Stats stats) {
        JsonNode root;
        try {
            root = JSON.readTree(body == null ? "" : body);
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.body_invalid");
        }
        return parseTree(m, root, headers, company, maxRows, stats);
    }

    /** Đọc cây dữ liệu (JSON, hoặc XML đã đổi sang cây) theo {@code recordsPath} và các đường dẫn chấm. */
    private static List<Row> parseTree(TimeclockMapping m, JsonNode root, Map<String, String> headers, ZoneId company, int maxRows, Stats stats) {
        if (root == null || root.isMissingNode() || root.isNull()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.body_invalid");
        JsonNode records = m.getRecordsPath() == null ? root : walk(root, m.getRecordsPath());
        List<Row> out = new ArrayList<>();
        if (records == null || records.isMissingNode() || records.isNull()) {
            out.add(new Row(1, null, null, "", "error.timeclock.records_not_found"));
            return out;
        }
        if (records.isArray()) {
            int i = 0;
            for (JsonNode n : records) {
                if (out.size() >= maxRows) break;
                Row r = jsonRecord(m, ++i, n, headers, company, stats);
                if (r != null) out.add(r); // null = bị bộ lọc loại, không tính là lỗi
            }
        } else {
            Row r = jsonRecord(m, 1, records, headers, company, stats);
            if (r != null) out.add(r);
        }
        return out;
    }

    // ── XML ────────────────────────────────────────────────────────────

    private static final int XML_MAX_DEPTH = 32;
    private static final int XML_MAX_ELEMENTS = 200_000;

    private static XMLInputFactory xmlFactory() {
        XMLInputFactory f = XMLInputFactory.newFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);                 // bỏ DOCTYPE: không có thực thể tự khai báo (billion laughs)
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false); // không đọc file / URL ngoài (XXE)
        f.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);
        try { f.setProperty("http://javax.xml.XMLConstants/property/accessExternalDTD", ""); } catch (IllegalArgumentException ignored) { /* bản cài đặt khác */ }
        try { f.setProperty("http://javax.xml.XMLConstants/property/accessExternalSchema", ""); } catch (IllegalArgumentException ignored) { /* bản cài đặt khác */ }
        return f;
    }

    /**
     * XML → cây giống JSON để dùng chung đường dẫn chấm: phần tử → đối tượng (thuộc tính ở khoá {@code @tên}, chữ ở {@code #text} khi còn con / thuộc tính),
     * phần tử chỉ có chữ → giá trị chữ, phần tử lặp → mảng; khoá gốc là tên phần tử gốc. Sai cú pháp, có DOCTYPE / thực thể, quá sâu hoặc quá nhiều phần tử → 400 {@code body_invalid}.
     */
    static JsonNode xmlToTree(String xml) {
        if (xml == null || xml.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.body_invalid");
        if (xml.startsWith("﻿")) xml = xml.substring(1);
        XMLStreamReader r = null;
        try {
            r = xmlFactory().createXMLStreamReader(new StringReader(xml));
            java.util.ArrayDeque<ObjectNode> stack = new java.util.ArrayDeque<>();
            java.util.ArrayDeque<StringBuilder> texts = new java.util.ArrayDeque<>();
            java.util.ArrayDeque<String> names = new java.util.ArrayDeque<>();
            ObjectNode result = JSON.createObjectNode();
            int elements = 0;
            while (r.hasNext()) {
                int ev = r.next();
                switch (ev) {
                    case XMLStreamConstants.DTD, XMLStreamConstants.ENTITY_REFERENCE -> throw new XMLStreamException("dtd");
                    case XMLStreamConstants.START_ELEMENT -> {
                        if (++elements > XML_MAX_ELEMENTS || stack.size() >= XML_MAX_DEPTH) throw new XMLStreamException("limit");
                        ObjectNode o = JSON.createObjectNode();
                        for (int i = 0; i < r.getAttributeCount(); i++) o.put("@" + r.getAttributeLocalName(i), r.getAttributeValue(i));
                        stack.push(o);
                        texts.push(new StringBuilder());
                        names.push(r.getLocalName());
                    }
                    case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA, XMLStreamConstants.SPACE -> {
                        if (!texts.isEmpty() && texts.peek().length() < MAX_BODY_BYTES) texts.peek().append(r.getText());
                    }
                    case XMLStreamConstants.END_ELEMENT -> {
                        ObjectNode o = stack.pop();
                        String text = texts.pop().toString().trim();
                        String name = names.pop();
                        JsonNode value;
                        if (o.isEmpty()) value = TextNode.valueOf(text);
                        else { if (!text.isEmpty()) o.put("#text", text); value = o; }
                        ObjectNode parent = stack.isEmpty() ? result : stack.peek();
                        JsonNode existing = parent.get(name);
                        if (existing == null) parent.set(name, value);
                        else if (existing.isArray()) ((com.fasterxml.jackson.databind.node.ArrayNode) existing).add(value);
                        else parent.set(name, JSON.createArrayNode().add(existing).add(value));
                    }
                    default -> { /* chú thích, lệnh xử lý: bỏ qua */ }
                }
            }
            return result;
        } catch (XMLStreamException | RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.body_invalid");
        } finally {
            if (r != null) try { r.close(); } catch (XMLStreamException ignored) { /* đóng im lặng */ }
        }
    }

    // ── TEXT (cột cố định / khoá=giá trị) ──────────────────────────────

    private static List<Row> parseText(TimeclockMapping m, String body, Map<String, String> headers, ZoneId company, int maxRows, Stats stats) {
        List<Row> out = new ArrayList<>();
        if (body == null) return out;
        if (body.startsWith("﻿")) body = body.substring(1);
        boolean fixed = TimeclockMapping.FIXED.equals(m.getTextLayout());
        int n = 0;
        for (String line : body.split("\\r?\\n")) {
            n++;
            if (out.size() >= maxRows) break;
            if (line.isBlank()) continue;
            String raw = line.length() > MAX_LINE_CHARS ? line.substring(0, MAX_LINE_CHARS) : line;
            java.util.function.Function<String, String> get;
            if (fixed) {
                get = f -> {
                    if (f == null) return null;
                    if (isHeaderField(f)) return headerValue(headers, f);
                    Matcher rg = RANGE.matcher(f.trim());
                    if (!rg.matches()) return null;
                    int a = Integer.parseInt(rg.group(1)) - 1, b = Math.min(Integer.parseInt(rg.group(2)), raw.length());
                    return a >= raw.length() ? null : raw.substring(a, b).trim();
                };
            } else {
                Map<String, String> kv = keyValues(raw, m.getDelimiter());
                get = f -> f == null ? null : isHeaderField(f) ? headerValue(headers, f) : get(kv, f.trim());
            }
            if (stats != null) stats.read++;
            note(stats, m, get, company);
            if (!passes(m, get)) continue;
            out.add(build(n, codeOf(m, get), get.apply(m.getTimeField()), m.getDateField() == null ? null : get.apply(m.getDateField()),
                raw.substring(0, Math.min(raw.length(), 255)), m, company));
        }
        return out;
    }

    /** Dòng gồm các cặp {@code khoá=giá trị} ngăn bởi {@code delimiter} ({@code WS} = khoảng trắng / tab); cặp không có dấu {@code =} bị bỏ. Khoá không phân biệt hoa thường khi tra. */
    private static Map<String, String> keyValues(String line, String delimiter) {
        Map<String, String> kv = new java.util.LinkedHashMap<>();
        String[] parts = delimiter == null || delimiter.equals("WS") ? line.trim().split("\\s+") : line.split(Pattern.quote(delimiter), -1);
        for (String part : parts) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            kv.putIfAbsent(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
        }
        return kv;
    }

    private static Row jsonRecord(TimeclockMapping m, int line, JsonNode n, Map<String, String> headers, ZoneId company, Stats stats) {
        if (stats != null) stats.read++;
        String raw = n.toString();
        raw = raw.substring(0, Math.min(raw.length(), 255));
        if (!n.isObject()) return new Row(line, null, null, raw, "error.timeclock.row_missing_field");
        java.util.function.Function<String, String> get = f -> f == null ? null : isHeaderField(f) ? headerValue(headers, f) : text(walk(n, f));
        note(stats, m, get, company);
        if (!passes(m, get)) return null;
        return build(line, codeOf(m, get), get.apply(m.getTimeField()), m.getDateField() == null ? null : get.apply(m.getDateField()), raw, m, company);
    }

    private static Row record(TimeclockMapping m, int line, Map<String, String> params, Map<String, String> headers, ZoneId company) {
        String r = params.toString();
        java.util.function.Function<String, String> g = f -> f == null ? null : isHeaderField(f) ? headerValue(headers, f) : get(params, f);
        if (!passes(m, g)) return null;
        return build(line, codeOf(m, g), g.apply(m.getTimeField()), m.getDateField() == null ? null : g.apply(m.getDateField()),
            r.substring(0, Math.min(r.length(), 255)), m, company);
    }

    private static String get(Map<String, String> params, String key) {
        for (var e : params.entrySet()) if (e.getKey().equalsIgnoreCase(key)) return e.getValue();
        return null;
    }

    /** Giá trị chữ ở đường dẫn chấm của một JSON (vd. token trong phản hồi đăng nhập); null khi không có / JSON hỏng. */
    public static String jsonText(String body, String dotted) {
        try {
            return text(walk(JSON.readTree(body == null ? "" : body), dotted));
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /** Đường dẫn chấm; đoạn là số thì lấy phần tử mảng. */
    private static JsonNode walk(JsonNode node, String dotted) {
        JsonNode cur = node;
        for (String seg : dotted.split("\\.")) {
            if (cur == null) return null;
            cur = cur.isArray() && seg.matches("\\d{1,6}") ? cur.get(Integer.parseInt(seg)) : cur.get(seg);
        }
        return cur;
    }

    private static String text(JsonNode n) {
        if (n == null || n.isNull() || n.isMissingNode() || n.isContainerNode()) return null;
        return n.asText();
    }

    // ── Dòng văn bản ───────────────────────────────────────────────────

    private static List<List<String>> splitLines(String body, TimeclockMapping m) {
        List<List<String>> out = new ArrayList<>();
        if (body == null) return out;
        if (body.startsWith("﻿")) body = body.substring(1);
        for (String line : body.split("\\r?\\n")) {
            if (line.isBlank()) continue;
            out.add(splitLine(line, m.getDelimiter()));
        }
        return out;
    }

    static List<String> splitLine(String line, String delimiter) {
        List<String> cells = new ArrayList<>();
        if ("WS".equals(delimiter)) {
            for (String c : line.trim().split("\\s+")) cells.add(c);
            return cells;
        }
        char d = delimiter.charAt(0);
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; } else quoted = false;
                } else cur.append(c);
            } else if (c == '"' && cur.length() == 0) {
                quoted = true;
            } else if (c == d) {
                cells.add(cur.toString());
                cur.setLength(0);
            } else cur.append(c);
        }
        cells.add(cur.toString());
        return cells;
    }

    /** Vị trí cột (từ 0) theo tên ở dòng tiêu đề; không thấy tên thì thử coi là số thứ tự cột (từ 1). -1 = không có. */
    private static int col(List<String> head, String spec) {
        String want = spec.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < head.size(); i++) {
            String h = head.get(i) == null ? "" : head.get(i).trim().toLowerCase(Locale.ROOT);
            if (h.startsWith("﻿")) h = h.substring(1);
            if (h.equals(want)) return i;
        }
        if (DIGITS.matcher(want).matches()) {
            int n = Integer.parseInt(want) - 1;
            if (n >= 0 && n < head.size()) return n;
        }
        return -1;
    }

    private static String cell(List<String> cells, int i) {
        return i >= 0 && i < cells.size() ? cells.get(i) : null;
    }

    // ── Từng bản ghi ───────────────────────────────────────────────────

    private static Row build(int line, String code, String time, String date, String raw, TimeclockMapping m, ZoneId company) {
        String c = code == null ? "" : code.trim();
        if (!c.isEmpty()) c = transformCode(m, c);
        String t = time == null ? "" : time.trim();
        if (c.isEmpty() || t.isEmpty() || (m.getDateField() != null && (date == null || date.isBlank()))) {
            // Thiếu mã (vd. sự kiện cửa / thiết bị không gắn người) nhưng có giờ đọc được: vẫn mang giờ để mốc đồng bộ nhích theo (không kẹt ở trang toàn dòng không dùng được)
            LocalDateTime when = null;
            if (!t.isEmpty() && (m.getDateField() == null || (date != null && !date.isBlank()))) {
                try {
                    LocalDateTime at = parseTime(m, date == null ? t : date.trim() + " " + t, company);
                    if (at.getYear() >= 2000 && at.getYear() <= 2100) when = at;
                } catch (RuntimeException ignored) {
                    // giờ không đọc được: để null
                }
            }
            return new Row(line, c.isEmpty() ? null : c, when, raw, "error.timeclock.row_missing_field");
        }
        if (!CODE.matcher(c).matches()) return new Row(line, c, null, raw, "error.timeclock.row_invalid_code");
        try {
            LocalDateTime at = parseTime(m, date == null ? t : date.trim() + " " + t, company);
            if (at.getYear() < 2000 || at.getYear() > 2100) return new Row(line, c, null, raw, "error.timeclock.row_invalid_time");
            return new Row(line, c, at, raw, null);
        } catch (RuntimeException e) {
            return new Row(line, c, null, raw, "error.timeclock.row_invalid_time");
        }
    }

    /** Mẫu giờ đọc nghiêm ngặt: 31/02 là sai chứ không tự lùi về 28/02 ("y" đổi thành "u" vì chế độ STRICT cần năm đầy đủ). */
    private static DateTimeFormatter formatter(String pattern) {
        return DateTimeFormatter.ofPattern(pattern.replace('y', 'u'), Locale.ROOT).withResolverStyle(java.time.format.ResolverStyle.STRICT);
    }

    /** Đổi chuỗi giờ của máy sang giờ địa phương của công ty. Ném {@link RuntimeException} khi sai định dạng. */
    static LocalDateTime parseTime(TimeclockMapping m, String text, ZoneId company) {
        String fmt = m.getTimeFormat();
        if (fmt.equals("EPOCH_S") || fmt.equals("EPOCH_MS")) {
            String digits = text.trim();
            int dot = digits.indexOf('.');
            if (dot >= 0) digits = digits.substring(0, dot);
            if (!digits.matches("\\d{1,13}")) throw new DateTimeException("epoch");
            long v = Long.parseLong(digits);
            Instant i = fmt.equals("EPOCH_S") ? Instant.ofEpochSecond(v) : Instant.ofEpochMilli(v);
            return LocalDateTime.ofInstant(i, company);
        }
        ZoneId source = m.getTimeZone().equals("COMPANY") ? company : ZoneId.of(m.getTimeZone());
        String s = text.trim();
        if (fmt.equals("ISO")) {
            if (s.indexOf('T') < 0 && s.indexOf(' ') > 0) s = s.replaceFirst(" +", "T");
            try {
                return OffsetDateTime.parse(s).atZoneSameInstant(company).toLocalDateTime();
            } catch (DateTimeException e) {
                return LocalDateTime.parse(s).atZone(source).withZoneSameInstant(company).toLocalDateTime();
            }
        }
        var parsed = formatter(fmt).parseBest(s, OffsetDateTime::from, ZonedDateTime::from, LocalDateTime::from);
        if (parsed instanceof LocalDateTime ldt) return ldt.atZone(source).withZoneSameInstant(company).toLocalDateTime();
        ZonedDateTime z = parsed instanceof OffsetDateTime o ? o.toZonedDateTime() : (ZonedDateTime) parsed;
        return z.withZoneSameInstant(company).toLocalDateTime();
    }
}
