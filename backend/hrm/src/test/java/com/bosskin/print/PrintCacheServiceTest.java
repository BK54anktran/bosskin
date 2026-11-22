package com.bosskin.print;

import com.bosskin.config.S3Properties;
import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.service.storage.DocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Bộ nhớ đệm PDF trên kho local: dựng một lần cho mỗi nội dung, nội dung đổi thì khoá đổi, dọn tệp cũ chỉ đụng thư mục print/. */
class PrintCacheServiceTest {

    @TempDir Path dir;
    DocumentStorageService storage;
    PrintCacheService cache;

    @BeforeEach
    void setUp() {
        storage = new DocumentStorageService(null, null, new S3Properties(), Clock.systemUTC(), "local", dir.toString(), 300, "secret");
        cache = new PrintCacheService(storage);
    }

    private static PrintPage page(String text) {
        return PrintPage.create(Locale.forLanguageTag("vi"), "T").title(text);
    }

    private Path onlyPdf() throws Exception {
        try (var w = Files.walk(dir.resolve("documents"))) { return w.filter(p -> p.toString().endsWith(".pdf")).findFirst().orElseThrow(); }
    }

    @Test
    void rendersOnceThenServesStoredFile() throws Exception {
        StorageLinkDTO a = cache.pdfLink(7, "payslip", page("Phiếu A"), "phieu-a");
        assertThat(a.getUrl()).startsWith(DocumentStorageService.LOCAL_PATH + "?t=");
        assertThat(a.getFileName()).isEqualTo("phieu-a.pdf");
        Path file = onlyPdf();
        assertThat(file.toString().replace('\\', '/')).contains("documents/7/print/payslip/");
        assertThat(Files.readAllBytes(file)).startsWith("%PDF-".getBytes());

        // đánh dấu tệp đã lưu: lần gọi sau cùng nội dung phải dùng lại, KHÔNG dựng / ghi đè
        Files.write(file, "MARKER".getBytes());
        cache.pdfLink(7, "payslip", page("Phiếu A"), "phieu-a");
        assertThat(Files.readAllBytes(file)).isEqualTo("MARKER".getBytes());
    }

    @Test
    void changedContentGetsNewKey() throws Exception {
        cache.pdfLink(7, "payslip", page("Phiếu A"), "x");
        cache.pdfLink(7, "payslip", page("Phiếu A (đã sửa)"), "x");
        try (var w = Files.walk(dir.resolve("documents"))) { assertThat(w.filter(p -> p.toString().endsWith(".pdf")).count()).isEqualTo(2); }
    }

    @Test
    void sameContentInOtherCompanyOrTypeIsSeparate() throws Exception {
        cache.pdfLink(7, "payslip", page("A"), "x");
        cache.pdfLink(8, "payslip", page("A"), "x");
        cache.pdfLink(7, "contract", page("A"), "x");
        try (var w = Files.walk(dir.resolve("documents"))) { assertThat(w.filter(p -> p.toString().endsWith(".pdf")).count()).isEqualTo(3); }
    }

    @Test
    void manyPagesOneFile() throws Exception {
        cache.pdfLink(7, "payslip", List.of(page("A"), page("B")), "ca-thang");
        assertThat(Files.readAllBytes(onlyPdf())).startsWith("%PDF-".getBytes());
    }

    @Test
    void rejectsBadScopeAndKeys() {
        assertThatThrownBy(() -> cache.pdfLink(7, "../etc", page("A"), "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cache.pdfLink(7, "Payslip", page("A"), "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cache.pdfLink(-1, "payslip", page("A"), "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.storeAt("other/1/x.pdf", new byte[] {1}, "application/pdf")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.storeAt("documents/1/../../x.pdf", new byte[] {1}, "application/pdf")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void purgeOnlyRemovesOldPrintCache() throws Exception {
        cache.pdfLink(7, "payslip", page("cũ"), "x");
        Path old = onlyPdf();
        Files.setLastModifiedTime(old, FileTime.from(Instant.now().minus(Duration.ofDays(40))));
        cache.pdfLink(7, "payslip", page("mới"), "x");
        // tài liệu nhân sự cũ (không nằm trong print/) tuyệt đối không bị đụng
        Path doc = dir.resolve("documents/7/abc.pdf");
        Files.createDirectories(doc.getParent());
        Files.write(doc, new byte[] {1});
        Files.setLastModifiedTime(doc, FileTime.from(Instant.now().minus(Duration.ofDays(400))));

        assertThat(storage.purgePrintCache(Duration.ofDays(30))).isEqualTo(1);
        assertThat(Files.exists(old)).isFalse();
        assertThat(Files.exists(doc)).isTrue();
        try (var w = Files.walk(dir.resolve("documents/7/print"))) { assertThat(w.filter(p -> p.toString().endsWith(".pdf")).count()).isEqualTo(1); }
    }

    @Test
    void fingerprintIsStableAndContentSensitive() {
        assertThat(page("A").fingerprint()).isEqualTo(page("A").fingerprint()).hasSize(64);
        assertThat(page("A").fingerprint()).isNotEqualTo(page("B").fingerprint());
    }

    @Test
    void companyDeleteRemovesCache() throws Exception {
        cache.pdfLink(7, "payslip", page("A"), "x");
        assertThat(storage.deleteCompanyFiles(7L)).isGreaterThanOrEqualTo(1);
        assertThat(Files.exists(dir.resolve("documents/7/print"))).isFalse();
    }
}
