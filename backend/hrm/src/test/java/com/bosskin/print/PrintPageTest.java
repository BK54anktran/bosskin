package com.bosskin.print;

import com.bosskin.print.PrintPage.Align;
import com.bosskin.print.PrintPage.BlockStyle;
import com.bosskin.print.PrintPage.Cell;
import com.bosskin.print.PrintPage.Span;
import com.bosskin.print.PrintPage.Table;
import com.bosskin.print.PrintPage.Total;
import com.bosskin.print.PrintPage.Width;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static com.bosskin.print.PrintPage.line;
import static org.assertj.core.api.Assertions.assertThat;

/** Khung in dùng chung: thuần (không CSDL). Trọng tâm là KHÔNG chèn được HTML qua dữ liệu người nhập. */
class PrintPageTest {

    private static final String EVIL = "<script>alert(1)</script>\"'&";

    private static PrintPage page() { return PrintPage.create(Locale.forLanguageTag("vi"), "Phiếu"); }

    @Test
    void everyDynamicStringIsEscaped() {
        Table t = new Table().col(EVIL, Width.AUTO, Align.LEFT).row(Cell.of(EVIL));
        String html = page().title(EVIL).subtitle(EVIL).meta(line(EVIL, Span.b(EVIL), Span.i(EVIL))).stamp(EVIL)
            .section(EVIL).block(BlockStyle.NORMAL, line(EVIL)).table(t)
            .totals(List.of(Total.of(EVIL, EVIL), Total.grand(EVIL, EVIL))).words(EVIL, EVIL).footer(EVIL).render();
        assertThat(html).doesNotContain("<script>").doesNotContain("alert(1)</script>");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
    }

    @Test
    void windowTitleAndLogoAreEscaped() {
        String html = PrintPage.create(Locale.forLanguageTag("vi"), "</title><script>x</script>").logo("x\"><script>y</script>").render();
        assertThat(html).doesNotContain("<script>");
    }

    @Test
    void rendersStructureInOrder() {
        Table t = new Table().col("STT", Width.NARROW, Align.CENTER).col("Tên", Width.AUTO, Align.LEFT).col("Tiền", Width.WIDE, Align.RIGHT)
            .row(Cell.of(1), Cell.of("A"), Cell.b("1.000"));
        String html = page().title("Tiêu đề").subtitle("Phụ đề").meta(line("Số: ", Span.b("DN-1"))).section("Mục")
            .block(BlockStyle.PAID, line("a"), line("b")).table(t).totals(List.of(Total.grand("Tổng", "1.000")))
            .words("Bằng chữ", "Một nghìn đồng").footer("Chân").render();
        assertThat(html).contains("<h1>Tiêu đề</h1>", "<p>Phụ đề</p>", "Số: <b>DN-1</b>", "<h2>Mục</h2>", "<div class=\"kv paid\">a<br/>b</div>",
            "<th class=\"w1\">STT</th>", "<th>Tên</th>", "<th class=\"w3\">Tiền</th>", "<td class=\"c\">1</td>", "<td>A</td>",
            "<td class=\"r\"><b>1.000</b></td>", "<tr class=\"grand\">", "Bằng chữ: <b>Một nghìn đồng</b>", "<div class=\"foot\"><span>Chân</span></div>");
        assertThat(html.indexOf("<h1>")).isLessThan(html.indexOf("<h2>"));
        assertThat(html.indexOf("<h2>")).isLessThan(html.indexOf("class=\"items\""));
        assertThat(html.indexOf("class=\"items\"")).isLessThan(html.indexOf("class=\"tot\""));
        assertThat(html.indexOf("class=\"tot\"")).isLessThan(html.indexOf("class=\"foot\""));
    }

    @Test
    void optionalPartsAreOmitted() {
        String html = page().title("T").render();
        assertThat(html).doesNotContain("class=\"logo\"", "class=\"stamp\"", "class=\"foot\"");
    }

    @Test
    void printButtonFollowsLocale() {
        assertThat(page().render()).contains(">In / Lưu PDF</button>").contains("lang=\"vi\"");
        assertThat(PrintPage.create(Locale.forLanguageTag("en"), "Doc").render()).contains(">Print / Save PDF</button>").contains("lang=\"en\"");
    }

    @Test
    void rowMustMatchColumnCount() {
        Table t = new Table().col("A", Width.AUTO, Align.LEFT);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> t.row(Cell.of(1), Cell.of(2))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void formatAndLogo() {
        assertThat(PrintFormat.integer(Locale.forLanguageTag("vi"), 1234567)).isEqualTo("1.234.567");
        assertThat(PrintFormat.integer(Locale.forLanguageTag("en"), 1234567)).isEqualTo("1,234,567");
        assertThat(PrintFormat.date(LocalDate.of(2026, 11, 6))).isEqualTo("06/11/2026");
        assertThat(PrintFormat.date(null)).isEmpty();
        assertThat(PrintAssets.logoDataUri()).startsWith("data:image/png;base64,");
    }

    @Test
    void responseIsNoStoreHtml() {
        var r = PrintResponse.html("<p>é</p>");
        assertThat(r.getHeaders().getContentType().toString()).isEqualTo("text/html;charset=UTF-8");
        assertThat(r.getHeaders().getCacheControl()).contains("no-store");
        assertThat(r.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(new String(r.getBody(), java.nio.charset.StandardCharsets.UTF_8)).isEqualTo("<p>é</p>");
    }
}
