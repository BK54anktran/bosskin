package com.bosskin.print;

import com.bosskin.print.PrintPage.Align;
import com.bosskin.print.PrintPage.BlockStyle;
import com.bosskin.print.PrintPage.Cell;
import com.bosskin.print.PrintPage.Table;
import com.bosskin.print.PrintPage.Total;
import com.bosskin.print.PrintPage.Width;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import static com.bosskin.print.PrintPage.line;
import static org.assertj.core.api.Assertions.assertThat;

/** PDF dựng ở máy chủ: thuần (không CSDL, không Chrome). */
class PrintPdfTest {

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument d = PDDocument.load(pdf)) { return new PDFTextStripper().getText(d); }
    }

    private static int pages(byte[] pdf) throws Exception {
        try (PDDocument d = PDDocument.load(pdf)) { return d.getNumberOfPages(); }
    }

    private static PrintPage sample(String evil) {
        Table t = new Table().col("STT", Width.NARROW, Align.CENTER).col("Nội dung", Width.AUTO, Align.LEFT).col("Thành tiền", Width.WIDE, Align.RIGHT)
            .row(Cell.of(1), Cell.of(evil), Cell.b("1.500.000"));
        return PrintPage.create(Locale.forLanguageTag("vi"), "Phiếu thử").logo(PrintAssets.logoDataUri()).title("ĐỀ NGHỊ THANH TOÁN")
            .subtitle("Dịch vụ BossKin").meta(line("Số: DN-2026-0001")).stamp("ĐÃ HUỶ").section("Khách hàng")
            .block(BlockStyle.NORMAL, line(evil)).table(t).totals(List.of(Total.grand("TỔNG", "1.500.000")))
            .words("Bằng chữ", "Một triệu năm trăm nghìn đồng").footer("Thắc mắc: 0865 854 002");
    }

    @Test
    void producesValidPdfWithVietnameseText() throws Exception {
        byte[] pdf = PrintPdf.render(sample("Cấu hình ươ ề ỵ"));
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pages(pdf)).isEqualTo(1);
        String txt = text(pdf);
        assertThat(txt).contains("ĐỀ NGHỊ THANH TOÁN", "Cấu hình ươ ề ỵ", "Một triệu năm trăm nghìn đồng", "ĐÃ HUỶ", "Thắc mắc: 0865 854 002", "1.500.000");
        assertThat(txt).doesNotContain("In / Lưu PDF");   // PDF không có nút In
    }

    @Test
    void injectedMarkupStaysText() throws Exception {
        String evil = "<img src=\"http://127.0.0.1:9/x.png\"/><b>đậm</b>&amp;";
        String txt = text(PrintPdf.render(sample(evil)));
        assertThat(txt).contains("<img src=\"http://127.0.0.1:9/x.png\"/><b>đậm</b>&amp;");
    }

    @Test
    void longTableSpansPages() throws Exception {
        Table t = new Table().col("STT", Width.NARROW, Align.CENTER).col("Nội dung", Width.AUTO, Align.LEFT);
        for (int i = 1; i <= 120; i++) t.row(Cell.of(i), Cell.of("Dòng số " + i));
        byte[] pdf = PrintPdf.render(PrintPage.create(Locale.forLanguageTag("vi"), "Dài").title("Dài").table(t));
        assertThat(pages(pdf)).isGreaterThan(1);
        assertThat(text(pdf)).contains("Dòng số 1", "Dòng số 120");
    }

    @Test
    void pdfResponseSanitizesFilename() {
        var r = PrintResponse.pdf(new byte[] {1}, "DN-2026-0007");
        assertThat(r.getHeaders().getContentType().toString()).isEqualTo("application/pdf");
        assertThat(r.getHeaders().getFirst("Content-Disposition")).isEqualTo("attachment; filename=\"DN-2026-0007.pdf\"");
        assertThat(r.getHeaders().getCacheControl()).contains("no-store");
        var evil = PrintResponse.pdf(new byte[] {1}, "a\r\nX-Evil: 1\"; b/../c");
        assertThat(evil.getHeaders().getFirst("Content-Disposition")).doesNotContain("\r").doesNotContain("\n").matches("attachment; filename=\"[A-Za-z0-9._-]+\\.pdf\"");
        assertThat(PrintResponse.pdf(new byte[] {1}, "").getHeaders().getFirst("Content-Disposition")).contains("document.pdf");
    }
}
