package com.bosskin.print;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.multipdf.PDFMergerUtility;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Tạo tệp PDF từ phiếu in của khung in chung — dùng chung cho mọi module (API trả {@link PrintResponse#pdf}).
 * Dùng openhtmltopdf (PDFBox, chạy trong JVM, không cần Chrome / phần mềm ngoài); font Be Vietnam Pro nhúng sẵn ở {@code /print/fonts}
 * nên chạy được ở container không có font hệ thống và hiển thị đủ dấu tiếng Việt.
 *
 * <p>An toàn: nội dung do {@link PrintPage} thoát ký tự; ngoài ra bộ dựng bị chặn mọi tài nguyên ngoài (chỉ nhận ảnh {@code data:}),
 * nên phiếu không thể khiến máy chủ gọi ra URL khác (SSRF) dù HTML có bị chèn thẻ.
 */
public final class PrintPdf {
    private PrintPdf() {}

    /** Đổi khi bộ dựng / font / CSS PDF đổi cách ra chữ (không đổi nội dung phiếu): làm mọi bản PDF đã lưu đệm hết hiệu lực. */
    public static final String VERSION = "1";

    private static final String FAMILY = "Be Vietnam Pro";

    /** Dựng PDF khổ A4 từ phiếu; ném {@link IllegalStateException} nếu bộ dựng lỗi. */
    public static byte[] render(PrintPage page) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024)) {
            PdfRendererBuilder b = new PdfRendererBuilder();
            b.useFastMode();
            b.useFont(() -> font("BeVietnamPro-Regular.ttf"), FAMILY, 400, FontStyle.NORMAL, true);
            b.useFont(() -> font("BeVietnamPro-Bold.ttf"), FAMILY, 700, FontStyle.NORMAL, true);
            b.useUriResolver((base, uri) -> uri != null && uri.startsWith("data:") ? uri : null);
            b.withHtmlContent(page.renderForPdf(), null);
            b.toStream(out);
            b.run();
            return out.toByteArray();
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("pdf_render_failed", ex);
        }
    }

    /** Nhiều phiếu trong MỘT tệp PDF (mỗi phiếu bắt đầu ở trang mới); danh sách rỗng → {@link IllegalArgumentException}. */
    public static byte[] renderAll(List<PrintPage> pages) {
        if (pages.isEmpty()) throw new IllegalArgumentException("no pages");
        if (pages.size() == 1) return render(pages.get(0));
        try (ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024 * pages.size())) {
            PDFMergerUtility merger = new PDFMergerUtility();
            merger.setDestinationStream(out);
            for (PrintPage p : pages) merger.addSource(new java.io.ByteArrayInputStream(render(p)));
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly());
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("pdf_merge_failed", ex);
        }
    }

    private static InputStream font(String name) {
        return PrintPdf.class.getResourceAsStream("/print/fonts/" + name);
    }
}
