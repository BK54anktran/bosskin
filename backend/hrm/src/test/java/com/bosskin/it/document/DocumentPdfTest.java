package com.bosskin.it.document;

import com.bosskin.support.IntegrationTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PDF hợp đồng và bảng công cá nhân: quyền + phạm vi (khung in chung, nội dung do test thuần kiểm). */
class DocumentPdfTest extends IntegrationTest {

    private static String text(byte[] pdf) throws Exception {
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PDDocument d = PDDocument.load(pdf)) { return new PDFTextStripper().getText(d); }
    }

    @Test
    @DisplayName("Hợp đồng PDF: người có CONTRACT_VIEW tải được, nhân viên thường 403, công ty khác 404")
    void contractPdf() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", e.id());
        body.put("contractNo", "HD-PDF-1");
        body.put("contractType", "FIXED_TERM");
        body.put("status", "ACTIVE");
        body.put("signDate", "2026-01-01");
        body.put("startDate", "2026-01-01");
        body.put("endDate", "2027-01-01");
        body.put("baseSalary", 12_000_000);
        body.put("allowances", List.of(Map.of("code", "AN", "name", "Ăn trưa", "amount", 730_000, "insurable", false, "taxable", false)));
        long id = api.post(c.adminToken, "/api/v1/contracts", body).expectOk().id();

        String txt = text(api.download(c.adminToken, "/api/v1/contracts/" + id + "/pdf", "vi"));
        assertThat(txt).contains("TÓM TẮT HỢP ĐỒNG LAO ĐỘNG", "HD-PDF-1", "Ăn trưa");
        assertThat(api.get(c.tokenOf(e), "/api/v1/contracts/" + id + "/pdf").status()).isEqualTo(403);
        var link = api.get(c.adminToken, "/api/v1/contracts/" + id + "/pdf-link").expectOk();
        assertThat(text(api.download(null, link.text("url"), "vi"))).contains("HD-PDF-1");
        assertThat(api.get(c.tokenOf(e), "/api/v1/contracts/" + id + "/pdf-link").status()).isEqualTo(403);
        assertThat(api.get(fixture.newCompany().adminToken, "/api/v1/contracts/" + id + "/pdf").status()).isIn(403, 404);
    }

    @Test
    @DisplayName("Bảng công PDF: quản lý tải của nhân viên, nhân viên tải của mình, nhân viên không tải được của người khác; khoảng ngày sai 400")
    void timesheetPdf() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        var other = c.emp(7);
        String from = LocalDate.of(2026, 11, 1).toString(), to = LocalDate.of(2026, 11, 30).toString();

        String hr = text(api.download(c.adminToken, "/api/v1/attendances/timesheet-pdf?employeeId=" + e.id() + "&from=" + from + "&to=" + to, "vi"));
        assertThat(hr).contains("BẢNG CÔNG CÁ NHÂN", e.code());
        String self = text(api.download(c.tokenOf(e), "/api/v1/attendances/self/timesheet-pdf?from=" + from + "&to=" + to, "vi"));
        assertThat(self).contains("BẢNG CÔNG CÁ NHÂN", e.code());

        assertThat(api.get(c.tokenOf(e), "/api/v1/attendances/timesheet-pdf?employeeId=" + other.id() + "&from=" + from + "&to=" + to).status()).isEqualTo(403);
        var link = api.get(c.tokenOf(e), "/api/v1/attendances/self/timesheet-pdf-link?from=" + from + "&to=" + to).expectOk();
        assertThat(text(api.download(null, link.text("url"), "vi"))).contains("BẢNG CÔNG CÁ NHÂN");
        assertThat(api.get(c.tokenOf(e), "/api/v1/attendances/timesheet-pdf-link?employeeId=" + other.id() + "&from=" + from + "&to=" + to).status()).isEqualTo(403);
        assertThatThrownBy(() -> api.download(c.adminToken, "/api/v1/attendances/timesheet-pdf?employeeId=" + e.id() + "&from=2026-01-01&to=2026-12-31", "vi"))
            .hasMessageContaining("→ 400");
    }
}
