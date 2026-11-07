package com.bosskin.service.notify;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Một thông báo gửi cho quản trị viên (không gửi cho người dùng cuối), độc lập với kênh: mỗi {@link NotifyChannel} tự dựng
 * dạng hiển thị (thư văn bản, thẻ Discord…). Nội dung có thể chứa chữ do người ngoài nhập (form công khai) nên đã được làm sạch ở đây:
 * tiêu đề một dòng (chặn chèn tiêu đề thư), bỏ ký tự điều khiển, cắt độ dài.
 *
 * @param topic    mã chủ đề, dùng chọn kênh ({@code app.notify.routes.<chủ-đề>}), vd {@link NotifyTopics#TRIAL_REQUEST}
 * @param title    một dòng ngắn
 * @param text     đoạn mô tả (tuỳ chọn)
 * @param fields   cặp nhãn → giá trị, giữ thứ tự
 * @param severity mức độ (đổi màu thẻ / tiền tố)
 * @param url      liên kết mở màn xử lý (tuỳ chọn)
 */
public record NotifyMessage(String topic, String title, String text, Map<String, String> fields, Severity severity, String url) {

    public enum Severity { INFO, WARN, ERROR }

    private static final int MAX_TITLE = 200, MAX_TEXT = 1500, MAX_FIELD = 900, MAX_FIELDS = 20;

    public NotifyMessage {
        topic = topic == null ? "" : topic;
        title = oneLine(title, MAX_TITLE);
        text = text == null ? null : clean(text, MAX_TEXT);
        severity = severity == null ? Severity.INFO : severity;
        Map<String, String> f = new LinkedHashMap<>();
        if (fields != null) {
            for (Map.Entry<String, String> e : fields.entrySet()) {
                if (f.size() >= MAX_FIELDS) break;
                String v = e.getValue() == null ? "" : clean(e.getValue(), MAX_FIELD);
                if (v.isBlank() || e.getKey() == null) continue;
                f.put(oneLine(e.getKey(), 60), v);
            }
        }
        fields = java.util.Collections.unmodifiableMap(f);
    }

    public static Builder of(String topic, String title) { return new Builder(topic, title); }

    public static final class Builder {
        private final String topic, title;
        private String text, url;
        private Severity severity = Severity.INFO;
        private final Map<String, String> fields = new LinkedHashMap<>();
        private Builder(String topic, String title) { this.topic = topic; this.title = title; }
        public Builder text(String t) { this.text = t; return this; }
        public Builder url(String u) { this.url = u; return this; }
        public Builder severity(Severity s) { this.severity = s; return this; }
        public Builder field(String label, String value) { fields.put(label, value); return this; }
        public NotifyMessage build() { return new NotifyMessage(topic, title, text, fields, severity, url); }
    }

    /** Chuỗi một dòng: xuống dòng / tab → khoảng trắng, bỏ ký tự điều khiển, cắt độ dài. */
    static String oneLine(String s, int max) {
        if (s == null) return "";
        return cut(s.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\p{Cntrl}", "").trim(), max);
    }

    /** Giữ xuống dòng, bỏ các ký tự điều khiển khác, cắt độ dài. */
    static String clean(String s, int max) {
        return cut(s.replace("\r\n", "\n").replace('\r', '\n').replaceAll("[\\p{Cntrl}&&[^\\n]]", "").trim(), max);
    }

    private static String cut(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "…"; }
}
