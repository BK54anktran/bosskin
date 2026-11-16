package com.bosskin.billing;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** Phiếu Đề nghị thanh toán dựng bằng khung in chung: bản HTML và bản PDF (thuần, không CSDL). */
class PaymentRequestPrinterTest {

    private static PaymentRequestPrinter printer() {
        PaymentRequestPrinter p = new PaymentRequestPrinter();
        ReflectionTestUtils.setField(p, "issuerName", "BossKin");
        ReflectionTestUtils.setField(p, "issuerTaxCode", "0123456789");
        ReflectionTestUtils.setField(p, "issuerAddress", "1 Đường A");
        ReflectionTestUtils.setField(p, "phone", "0865 854 002");
        ReflectionTestUtils.setField(p, "website", "bosskin.io.vn");
        ReflectionTestUtils.setField(p, "paymentInfo", "STK: 123");
        return p;
    }

    private static PaymentRequest request(PaymentRequest.Status status, String number) {
        PaymentRequest r = new PaymentRequest();
        r.setNumber(number);
        r.setCustomerName("Công ty <ABC>");
        r.setIssueDate(LocalDate.of(2026, 11, 16));
        r.setSubtotal(1_500_000); r.setTaxPercent(8); r.setTaxAmount(120_000); r.setTotal(1_620_000);
        r.setStatus(status);
        r.setLines(new ArrayList<>());
        PaymentRequestLine l = new PaymentRequestLine();
        l.setRequest(r); l.setLineNo(1); l.setName("Chấm công GPS"); l.setSeats(10); l.setUnitPrice(50_000); l.setMonths(3); l.setAmount(1_500_000);
        r.getLines().add(l);
        return r;
    }

    @Test
    void htmlHasContentAndEscapes() {
        String html = printer().render(request(PaymentRequest.Status.SENT, "DN-2026-0007"));
        assertThat(html).contains("DN-2026-0007", "1.620.000", "Một triệu sáu trăm hai mươi nghìn đồng", "Công ty &lt;ABC&gt;", "In / Lưu PDF");
        assertThat(html).doesNotContain("<ABC>");
    }

    @Test
    void draftHtmlMarksDraft() {
        assertThat(printer().render(request(PaymentRequest.Status.DRAFT, null))).contains("Bản nháp (chưa có số)");
    }

    @Test
    void pdfHasContentAndNoPrintButton() throws Exception {
        byte[] pdf = printer().renderPdf(request(PaymentRequest.Status.CANCELLED, "DN-2026-0007"));
        try (PDDocument d = PDDocument.load(pdf)) {
            assertThat(d.getNumberOfPages()).isEqualTo(1);
            String txt = new PDFTextStripper().getText(d);
            assertThat(txt).contains("ĐỀ NGHỊ THANH TOÁN", "DN-2026-0007", "Công ty <ABC>", "1.620.000", "ĐÃ HUỶ", "Chấm công GPS");
            assertThat(txt).doesNotContain("In / Lưu PDF");
        }
    }
}
