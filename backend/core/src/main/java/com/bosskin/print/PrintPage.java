package com.bosskin.print;

import com.bosskin.i18n.AppText;
import org.springframework.web.util.HtmlUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Khung in dùng chung (A4, HTML một tệp): module nào cũng dựng phiếu in bằng khung này thay vì tự viết HTML + CSS.
 * Web tải HTML bằng token rồi mở tab mới để In / Lưu PDF — không cần thư viện PDF (xem {@link PrintResponse}).
 *
 * <p><b>An toàn:</b> người gọi chỉ đưa vào CHUỖI THUẦN; mọi chuỗi đều qua {@link HtmlUtils#htmlEscape} ở đây, nên tên khách, ghi chú…
 * do người nhập không chèn được HTML / script. Khung không nhận HTML thô. Chữ tĩnh của khung (nút In) lấy từ messages-core theo {@code locale}.
 *
 * <p>Thứ tự gọi = thứ tự trên giấy: phần đầu ({@link #logo}, {@link #title}, {@link #subtitle}, {@link #meta}, {@link #stamp}) rồi
 * thân ({@link #section}, {@link #block}, {@link #table}, {@link #totals}, {@link #words}), cuối cùng {@link #footer}; {@link #render()} trả HTML.
 */
public final class PrintPage {

    /** Đoạn chữ trong một dòng: thường / đậm / nghiêng. */
    public record Span(String text, boolean bold, boolean italic) {
        public static Span of(String text) { return new Span(text, false, false); }
        public static Span b(String text) { return new Span(text, true, false); }
        public static Span i(String text) { return new Span(text, false, true); }
    }

    /** Một dòng gồm nhiều đoạn chữ; các dòng trong một khối được ngắt bằng xuống dòng. */
    public static List<Span> line(Object... parts) {
        List<Span> l = new ArrayList<>();
        for (Object p : parts) {
            if (p instanceof Span s) l.add(s);
            else if (p != null) l.add(Span.of(p.toString()));
        }
        return l;
    }

    /** Kiểu khối chữ: thường, "đã thanh toán" (xanh đậm), giữ xuống dòng của văn bản nhiều dòng. */
    public enum BlockStyle {
        NORMAL("kv"), PAID("kv paid"), PRE("kv pre");
        private final String css;
        BlockStyle(String css) { this.css = css; }
    }

    public enum Align { LEFT, CENTER, RIGHT }

    /** Độ rộng cột bảng: tự động, hẹp (STT), vừa (số lượng), rộng (tiền). */
    public enum Width {
        AUTO(""), NARROW("w1"), MEDIUM("w2"), WIDE("w3");
        private final String css;
        Width(String css) { this.css = css; }
    }

    /** Ô của bảng; {@code bold} in đậm. */
    public record Cell(String text, boolean bold) {
        public static Cell of(Object v) { return new Cell(v == null ? "" : v.toString(), false); }
        public static Cell b(Object v) { return new Cell(v == null ? "" : v.toString(), true); }
    }

    /** Bảng nội dung có viền (cột khai báo trước, rồi thêm từng dòng). */
    public static final class Table {
        private record Col(String header, Width width, Align align) {}

        private final List<Col> cols = new ArrayList<>();
        private final List<List<Cell>> rows = new ArrayList<>();

        public Table col(String header, Width width, Align align) {
            cols.add(new Col(header, width, align));
            return this;
        }

        /** Số ô phải bằng số cột. */
        public Table row(Cell... cells) {
            if (cells.length != cols.size()) throw new IllegalArgumentException("row size != column count");
            rows.add(List.of(cells));
            return this;
        }
    }

    /** Dòng của bảng tổng cộng; {@code grand} = dòng tổng cuối (in đậm, nền xám). */
    public record Total(String label, String value, boolean grand) {
        public static Total of(String label, String value) { return new Total(label, value, false); }
        public static Total grand(String label, String value) { return new Total(label, value, true); }
    }

    private final Locale locale;
    private final String windowTitle;
    private String logoDataUri = "";
    private String title = "";
    private String subtitle = "";
    private final List<List<Span>> meta = new ArrayList<>();
    private String stamp;
    private final StringBuilder body = new StringBuilder(2048);
    private String footer;

    private PrintPage(Locale locale, String windowTitle) {
        this.locale = locale;
        this.windowTitle = windowTitle == null ? "" : windowTitle;
    }

    /** {@code windowTitle} = tên tab / tên tệp PDF khi lưu. */
    public static PrintPage create(Locale locale, String windowTitle) {
        return new PrintPage(locale == null ? AppText.localeOf(null) : locale, windowTitle);
    }

    /** Logo dạng {@code data:} URI (xem {@link PrintAssets#logoDataUri()}); trống = không in logo. */
    public PrintPage logo(String dataUri) { this.logoDataUri = dataUri == null ? "" : dataUri; return this; }

    public PrintPage title(String title) { this.title = title == null ? "" : title; return this; }

    public PrintPage subtitle(String subtitle) { this.subtitle = subtitle == null ? "" : subtitle; return this; }

    /** Cột bên phải của phần đầu (số chứng từ, ngày lập…): mỗi dòng một lần gọi. */
    public PrintPage meta(List<Span> line) { meta.add(line); return this; }

    /** Con dấu chéo trên trang (ĐÃ HUỶ, BẢN NHÁP…). */
    public PrintPage stamp(String text) { this.stamp = text; return this; }

    /** Tiêu đề mục (dải màu). */
    public PrintPage section(String heading) {
        body.append("<h2>").append(e(heading)).append("</h2>");
        return this;
    }

    /** Khối chữ: mỗi {@link #line} một dòng. */
    @SafeVarargs
    public final PrintPage block(BlockStyle style, List<Span>... lines) {
        body.append("<div class=\"").append(style.css).append("\">");
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) body.append("<br>");
            appendSpans(body, lines[i]);
        }
        body.append("</div>");
        return this;
    }

    /** Bảng nội dung có viền. */
    public PrintPage table(Table t) {
        body.append("<table class=\"items\"><tr>");
        for (Table.Col c : t.cols) {
            body.append("<th");
            if (c.width != Width.AUTO) body.append(" class=\"").append(c.width.css).append('"');
            body.append('>').append(e(c.header)).append("</th>");
        }
        body.append("</tr>");
        for (List<Cell> row : t.rows) {
            body.append("<tr>");
            for (int i = 0; i < row.size(); i++) {
                Cell cell = row.get(i);
                String css = alignCss(t.cols.get(i).align);
                body.append(css.isEmpty() ? "<td>" : "<td class=\"" + css + "\">");
                body.append(cell.bold ? "<b>" + e(cell.text) + "</b>" : e(cell.text)).append("</td>");
            }
            body.append("</tr>");
        }
        body.append("</table>");
        return this;
    }

    /** Bảng tổng cộng căn phải (trước thuế, thuế, tổng…). */
    public PrintPage totals(List<Total> rows) {
        body.append("<table class=\"tot\">");
        for (Total t : rows) {
            body.append(t.grand ? "<tr class=\"grand\">" : "<tr>").append("<td>").append(e(t.label))
                .append("</td><td class=\"r\">").append(e(t.value)).append("</td></tr>");
        }
        body.append("</table>");
        return this;
    }

    /** Dòng "Bằng chữ: …". */
    public PrintPage words(String label, String text) {
        body.append("<div class=\"words\">").append(e(label)).append(": <b>").append(e(text)).append("</b></div>");
        return this;
    }

    /** Dòng chân trang cuối giấy (kèm đường kẻ). */
    public PrintPage footer(String text) { this.footer = text; return this; }

    public String render() {
        StringBuilder h = new StringBuilder(4096 + body.length());
        h.append("<!doctype html><html lang=\"").append(e(locale.getLanguage())).append("\"><head><meta charset=\"utf-8\">")
            .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>").append(e(windowTitle))
            .append("</title><style>").append(CSS).append("</style></head><body><div class=\"page\">");
        h.append("<button class=\"printbtn\" onclick=\"window.print()\">").append(e(AppText.msgIn(locale, "print.button"))).append("</button>");
        h.append("<div class=\"top\">");
        if (!logoDataUri.isEmpty()) h.append("<img class=\"logo\" src=\"").append(e(logoDataUri)).append("\" alt=\"\">");
        h.append("<div class=\"t\"><h1>").append(e(title)).append("</h1><p>").append(e(subtitle)).append("</p></div><div class=\"no\">");
        for (int i = 0; i < meta.size(); i++) {
            if (i > 0) h.append("<br>");
            appendSpans(h, meta.get(i));
        }
        h.append("</div></div>");
        if (stamp != null && !stamp.isBlank()) h.append("<div class=\"stamp\">").append(e(stamp)).append("</div>");
        h.append(body);
        if (footer != null && !footer.isBlank()) h.append("<div class=\"foot\"><span>").append(e(footer)).append("</span></div>");
        h.append("</div></body></html>");
        return h.toString();
    }

    private static void appendSpans(StringBuilder out, List<Span> spans) {
        for (Span s : spans) {
            String t = e(s.text);
            if (s.bold) t = "<b>" + t + "</b>";
            if (s.italic) t = "<i>" + t + "</i>";
            out.append(t);
        }
    }

    private static String alignCss(Align a) {
        return switch (a) { case CENTER -> "c"; case RIGHT -> "r"; case LEFT -> ""; };
    }

    private static String e(String s) { return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8"); }

    private static final String CSS = "@page{size:A4;margin:0}*{box-sizing:border-box;-webkit-print-color-adjust:exact;print-color-adjust:exact}body{margin:0;background:#e8ecf2;font:13px/1.5 'Be Vietnam Pro',Arial,Helvetica,sans-serif;color:#0f172a}"
        + ".page{width:210mm;min-height:297mm;margin:8mm auto;background:#fff;padding:14mm;position:relative;display:flex;flex-direction:column}"
        + ".printbtn{position:absolute;right:10mm;top:6mm;padding:6px 12px;border:1px solid #1e3a8a;background:#1e3a8a;color:#fff;border-radius:6px;cursor:pointer}"
        + ".top{display:flex;gap:12px;align-items:center;border-bottom:2px solid #0f172a;padding-bottom:8px;margin-top:6mm}.logo{width:54px;height:54px;object-fit:contain}"
        + ".t{flex:1}h1{margin:0;font-size:22px}.t p{margin:2px 0 0;color:#475569;font-size:12px}.no{text-align:right;line-height:1.7}"
        + "h2{margin:14px 0 6px;padding:5px 10px;background:#17306b;color:#fff;border-radius:6px;font-size:13px}.kv{padding:0 4px;line-height:1.7}.pre{white-space:pre-line}"
        + ".items{width:100%;border-collapse:collapse;margin-top:12px}.items th,.items td{border:1px solid #94a3b8;padding:6px 8px}.items th{background:#e8effd;font-size:12px}"
        + ".w1{width:11mm}.w2{width:20mm}.w3{width:34mm}.c{text-align:center}.r{text-align:right}"
        + ".tot{margin:10px 0 0 auto;width:96mm;border-collapse:collapse}.tot td{padding:5px 8px;border-bottom:1px solid #cbd5e1}.grand td{font-weight:700;background:#f1f5f9;font-size:14px}"
        + ".words{margin-top:10px;padding:0 4px}.paid{color:#047857;font-weight:600;margin-top:8px}.stamp{position:absolute;right:20mm;top:60mm;border:3px solid #b91c1c;color:#b91c1c;padding:6px 18px;font-size:22px;font-weight:700;transform:rotate(-12deg);opacity:.85}"
        + ".foot{margin-top:auto;padding-top:18mm}.foot span{display:block;color:#475569;font-size:12px;border-top:1px solid #cbd5e1;padding-top:6px}"
        + "@media print{body{background:#fff}.page{margin:0;width:auto;min-height:295mm;padding:14mm}.printbtn{display:none}}";
}
