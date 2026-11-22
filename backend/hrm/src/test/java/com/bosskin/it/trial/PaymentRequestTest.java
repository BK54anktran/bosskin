package com.bosskin.it.trial;

import com.bosskin.billing.BillingReminderService;
import com.bosskin.service.company.CompanyPurgeService;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** V78 — đề nghị thanh toán + gói + bảng giá cho system admin: tính tiền, vòng đời, đánh số, thu tiền → công ty, in phiếu, giữ khi xoá dữ liệu công ty, nhắc thu tiền. */
class PaymentRequestTest extends IntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyPurgeService purge;
    @Autowired BillingReminderService reminders;

    private static final String B = "/admin/billing";

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123")).expectOk().text("accessToken");
    }

    /** Bảng giá dùng chung mọi test: mã duy nhất theo lượt chạy để không đụng nhau. */
    private record Prices(String gps, String note, String pay) {}

    private Prices prices(String t) {
        String sfx = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        String gps = "GPS" + sfx, note = "NOTE" + sfx, pay = "PAY" + sfx;
        api.post(t, B + "/items", Map.of("code", gps, "name", "Chấm công GPS", "unitPrice", 5000)).expectOk();
        api.post(t, B + "/items", Map.of("code", note, "name", "Quản lý ghi chú chấm công", "unitPrice", 5000)).expectOk();
        api.post(t, B + "/items", Map.of("code", pay, "name", "Tính lương", "unitPrice", 13000)).expectOk();
        return new Prices(gps, note, pay);
    }

    private void plan(String t, long companyId, Prices p, int seats, String from, String to) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("seats", seats);
        body.put("itemCodes", List.of(p.gps, p.note, p.pay));
        if (from != null) body.put("periodFrom", from);
        if (to != null) body.put("periodTo", to);
        api.put(t, B + "/subscriptions/" + companyId, body).expectOk();
    }

    private Map<String, Object> req(String customer, Long companyId, int seats, long price, int months, int tax) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("customerName", customer);
        if (companyId != null) m.put("companyRefId", companyId);
        m.put("taxPercent", tax);
        m.put("lines", List.of(Map.of("name", "Dịch vụ thử", "seats", seats, "unitPrice", price, "months", months)));
        return m;
    }

    @Test
    @DisplayName("Chỉ system admin dùng được; bảng giá: mã không hợp lệ 400, trùng 409, sửa giá không đổi phiếu đã lập")
    void permissionsAndPriceList() {
        var c = fixture.newCompany();
        assertThat(api.get(c.adminToken, B + "/items").status()).isIn(401, 403);
        assertThat(api.get(null, B + "/items").status()).isIn(401, 403);

        String t = sys();
        assertThat(api.post(t, B + "/items", Map.of("code", "bad code", "name", "x", "unitPrice", 1)).status()).isEqualTo(400);
        String code = "ZZ" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        long id = api.post(t, B + "/items", Map.of("code", code, "name", "Mục thử", "unitPrice", 1000)).expectOk().id();
        assertThat(api.post(t, B + "/items", Map.of("code", code, "name", "Trùng", "unitPrice", 1)).status()).isEqualTo(409);
        assertThat(api.post(t, B + "/items", Map.of("code", code + "X", "name", "Giá âm", "unitPrice", -5)).status()).isEqualTo(400);

        // phiếu lập từ gói chép giá lúc lập: đổi giá sau đó không làm phiếu cũ đổi
        api.put(t, B + "/subscriptions/" + c.id, Map.of("seats", 2, "itemCodes", List.of(code))).expectOk();
        long rid = api.post(t, B + "/requests/from-subscription/" + c.id, Map.of("months", 1)).expectOk().id();
        api.put(t, B + "/items/" + id, Map.of("name", "Mục thử", "unitPrice", 9999)).expectOk();
        var r = api.get(t, B + "/requests/" + rid).expectOk();
        assertThat(r.body().at("/lines/0/unitPrice").asLong()).isEqualTo(1000);
        assertThat(r.body().get("subtotal").asLong()).isEqualTo(2000);
    }

    @Test
    @DisplayName("Ví dụ của chủ dự án: 10 người × (GPS 5k + ghi chú 5k + tính lương 13k) × 1 tháng = 230.000 + VAT 10% 23.000 = 253.000; số thành chữ; kỳ 21/11 → 21/12")
    void ownerExample() {
        String t = sys();
        var c = fixture.newCompany();
        Prices p = prices(t);
        plan(t, c.id, p, 10, null, null);
        var res = api.post(t, B + "/requests/from-subscription/" + c.id,
            Map.of("months", 1, "periodFrom", "2026-11-21", "issueDate", "2026-11-13")).expectOk();
        assertThat(res.text("status")).isEqualTo("DRAFT");
        assertThat(res.body().get("number").isNull()).isTrue();
        assertThat(res.body().get("subtotal").asLong()).isEqualTo(230_000);
        assertThat(res.body().get("taxPercent").asInt()).isEqualTo(10);
        assertThat(res.body().get("taxAmount").asLong()).isEqualTo(23_000);
        assertThat(res.body().get("total").asLong()).isEqualTo(253_000);
        assertThat(res.text("totalInWords")).isEqualTo("Hai trăm năm mươi ba nghìn đồng");
        assertThat(res.text("periodFrom")).isEqualTo("2026-11-21");
        assertThat(res.text("periodTo")).isEqualTo("2026-12-21");
        assertThat(res.text("dueDate")).isEqualTo("2026-11-20");           // lập + 7 ngày
        assertThat(res.body().get("lines")).hasSize(3);
        assertThat(res.body().at("/lines/2/amount").asLong()).isEqualTo(130_000);
        assertThat(res.text("companyName")).isNotBlank();
    }

    @Test
    @DisplayName("Gói: số người / mục không hợp lệ bị từ chối; chưa khai gói thì không lập phiếu từ gói")
    void subscriptionValidation() {
        String t = sys();
        var c = fixture.newCompany();
        Prices p = prices(t);
        assertThat(api.put(t, B + "/subscriptions/" + c.id, Map.of("seats", 0, "itemCodes", List.of(p.gps))).status()).isEqualTo(400);
        assertThat(api.put(t, B + "/subscriptions/" + c.id, Map.of("seats", 3, "itemCodes", List.of())).status()).isEqualTo(400);
        assertThat(api.put(t, B + "/subscriptions/" + c.id, Map.of("seats", 3, "itemCodes", List.of("KHONGCO"))).status()).isEqualTo(400);
        assertThat(api.put(t, B + "/subscriptions/" + c.id,
            Map.of("seats", 3, "itemCodes", List.of(p.gps), "periodFrom", "2026-12-01", "periodTo", "2026-11-01")).status()).isEqualTo(400);
        assertThat(api.post(t, B + "/requests/from-subscription/" + c.id, Map.of()).status()).isEqualTo(404);
        assertThat(api.put(t, B + "/subscriptions/999999999", Map.of("seats", 1, "itemCodes", List.of(p.gps))).status()).isEqualTo(404);

        plan(t, c.id, p, 4, "2026-11-01", "2026-12-01");
        var s = api.get(t, B + "/subscriptions/" + c.id).expectOk();
        assertThat(s.body().get("configured").asBoolean()).isTrue();
        assertThat(s.body().get("monthlyAmount").asLong()).isEqualTo(4 * (5000 + 5000 + 13000));
        // chưa khai kỳ → ngày bắt đầu = ngày kết thúc của kỳ trước
        var next = api.post(t, B + "/requests/from-subscription/" + c.id, Map.of("months", 2)).expectOk();
        assertThat(next.text("periodFrom")).isEqualTo("2026-12-01");
        assertThat(next.text("periodTo")).isEqualTo("2027-02-01");
    }

    @Test
    @DisplayName("Vòng đời: nháp sửa / xoá được, gửi mới có số, gửi rồi không sửa; thu sai tiền 409, thu đủ → ĐÃ THU; huỷ giữ số; xong rồi không đổi nữa")
    void lifecycle() {
        String t = sys();
        long id = api.post(t, B + "/requests", req("Khách A", null, 10, 23_000, 1, 10)).expectOk().id();
        // gửi phiếu rỗng → 400
        long empty = api.post(t, B + "/requests", Map.of("customerName", "Rỗng", "lines", List.of())).expectOk().id();
        assertThat(api.post(t, B + "/requests/" + empty + "/send", Map.of()).status()).isEqualTo(400);

        var upd = api.put(t, B + "/requests/" + id, req("Khách A (sửa)", null, 10, 23_000, 2, 8)).expectOk();
        assertThat(upd.body().get("subtotal").asLong()).isEqualTo(460_000);
        assertThat(upd.body().get("taxAmount").asLong()).isEqualTo(36_800);
        assertThat(upd.body().get("total").asLong()).isEqualTo(496_800);

        var sent = api.post(t, B + "/requests/" + id + "/send", Map.of()).expectOk();
        assertThat(sent.text("status")).isEqualTo("SENT");
        assertThat(sent.text("number")).matches("DN-\\d{4}-\\d{4}");
        String number = sent.text("number");
        // đã gửi: không sửa, không xoá, không gửi lại
        assertThat(api.put(t, B + "/requests/" + id, req("X", null, 1, 1, 1, 0)).status()).isEqualTo(409);
        assertThat(api.delete(t, B + "/requests/" + id).status()).isEqualTo(409);
        assertThat(api.post(t, B + "/requests/" + id + "/send", Map.of()).status()).isEqualTo(409);
        // ghi chú + số hoá đơn điện tử vẫn sửa được
        var noted = api.patch(t, B + "/requests/" + id + "/note", Map.of("note", "Đã gọi khách", "einvoiceNo", "C26TAA-123")).expectOk();
        assertThat(noted.text("einvoiceNo")).isEqualTo("C26TAA-123");

        // thu: sai số tiền / ngày tương lai bị từ chối
        assertThat(api.post(t, B + "/requests/" + id + "/pay", Map.of("paidAmount", 1)).status()).isEqualTo(409);
        assertThat(api.post(t, B + "/requests/" + id + "/pay", Map.of("paidAt", LocalDate.now().plusDays(3).toString())).status()).isEqualTo(400);
        assertThat(api.post(t, B + "/requests/" + id + "/pay", Map.of("paidAt", LocalDate.now().minusDays(2).toString())).status()).isEqualTo(400);   // trước ngày lập phiếu
        var paid = api.post(t, B + "/requests/" + id + "/pay", Map.of("paymentMethod", "Chuyển khoản", "paymentNote", "VCB")).expectOk();
        assertThat(paid.text("status")).isEqualTo("PAID");
        assertThat(paid.body().get("paidAmount").asLong()).isEqualTo(496_800);
        assertThat(api.post(t, B + "/requests/" + id + "/pay", Map.of()).status()).isEqualTo(409);
        assertThat(api.post(t, B + "/requests/" + id + "/cancel", Map.of()).status()).isEqualTo(409);

        // huỷ phiếu đã gửi: giữ số, không thu được nữa
        long other = api.post(t, B + "/requests", req("Khách B", null, 1, 1000, 1, 0)).expectOk().id();
        String otherNo = api.post(t, B + "/requests/" + other + "/send", Map.of()).expectOk().text("number");
        assertThat(otherNo).isNotEqualTo(number);
        var cancelled = api.post(t, B + "/requests/" + other + "/cancel", Map.of("reason", "Khách đổi ý")).expectOk();
        assertThat(cancelled.text("status")).isEqualTo("CANCELLED");
        assertThat(cancelled.text("number")).isEqualTo(otherNo);
        assertThat(cancelled.text("note")).contains("Khách đổi ý");
        assertThat(api.post(t, B + "/requests/" + other + "/pay", Map.of()).status()).isEqualTo(409);

        // nháp xoá được (ẩn) → 404 khi xem
        long draft = api.post(t, B + "/requests", req("Nháp", null, 1, 1000, 1, 0)).expectOk().id();
        assertThat(api.delete(t, B + "/requests/" + draft).status()).isEqualTo(204);
        assertThat(api.get(t, B + "/requests/" + draft).status()).isEqualTo(404);
        // phiếu thu chưa gửi → không ghi nhận thu được
        long d2 = api.post(t, B + "/requests", req("Nháp 2", null, 1, 1000, 1, 0)).expectOk().id();
        assertThat(api.post(t, B + "/requests/" + d2 + "/pay", Map.of()).status()).isEqualTo(409);
    }

    @Test
    @DisplayName("Đầu vào xấu: thuế lạ, dòng âm, quá 30 dòng, hạn thanh toán trước ngày lập, thiếu tên khách, công ty không có")
    void validation() {
        String t = sys();
        assertThat(api.post(t, B + "/requests", req("A", null, 1, 1000, 1, 7)).status()).isEqualTo(400);
        assertThat(api.post(t, B + "/requests", req("A", null, 0, 1000, 1, 0)).status()).isEqualTo(400);
        assertThat(api.post(t, B + "/requests", req("A", null, 1, -1, 1, 0)).status()).isEqualTo(400);
        assertThat(api.post(t, B + "/requests", req("", null, 1, 1000, 1, 0)).status()).isEqualTo(400);
        assertThat(api.post(t, B + "/requests", req("A", 999999999L, 1, 1000, 1, 0)).status()).isEqualTo(404);
        Map<String, Object> late = req("A", null, 1, 1000, 1, 0);
        late.put("issueDate", "2026-11-10");
        late.put("dueDate", "2026-11-01");
        assertThat(api.post(t, B + "/requests", late).status()).isEqualTo(400);
        Map<String, Object> many = req("A", null, 1, 1000, 1, 0);
        // tổng quá lớn không đọc thành chữ được → 400 chứ không phải 500
        Map<String, Object> huge = req("A", null, 100_000, 100_000_000L, 120, 10);
        huge.put("lines", Collections.nCopies(30, Map.of("name", "d", "seats", 100_000, "unitPrice", 100_000_000L, "months", 120)));
        assertThat(api.post(t, B + "/requests", huge).status()).isEqualTo(400);
        many.put("lines", Collections.nCopies(31, Map.of("name", "d", "seats", 1, "unitPrice", 1, "months", 1)));
        assertThat(api.post(t, B + "/requests", many).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("Nhiều phiếu gửi CÙNG LÚC: mỗi phiếu một số riêng, liên tục, không trùng")
    void numberingUnderConcurrency() throws Exception {
        String t = sys();
        int n = 8;
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) ids.add(api.post(t, B + "/requests", req("Song song " + i, null, 1, 1000, 1, 0)).expectOk().id());
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            List<Future<String>> futures = new ArrayList<>();
            CountDownLatch go = new CountDownLatch(1);
            for (long id : ids) {
                futures.add(pool.submit(() -> {
                    go.await();
                    var r = api.post(t, B + "/requests/" + id + "/send", Map.of());
                    return r.ok() ? r.text("number") : "ERR " + r.status();
                }));
            }
            go.countDown();
            List<String> numbers = new ArrayList<>();
            for (var f : futures) numbers.add(f.get(60, TimeUnit.SECONDS));
            assertThat(numbers).allMatch(s -> s.startsWith("DN-"));
            assertThat(new HashSet<>(numbers)).hasSize(n);
            List<Integer> seq = numbers.stream().map(s -> Integer.parseInt(s.substring(s.lastIndexOf('-') + 1))).sorted().toList();
            for (int i = 1; i < seq.size(); i++) assertThat(seq.get(i)).isEqualTo(seq.get(i - 1) + 1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Thu đủ phiếu của công ty đang dùng thử → công ty chuyển sang đang sử dụng (có nhật ký), kỳ của gói được kéo dài; công ty khách ngoài không ảnh hưởng")
    void payingActivatesTrialCompanyAndExtendsPlan() {
        String t = sys();
        var c = fixture.newCompany();
        jdbc.update("UPDATE companies SET plan = 'TRIAL', trial_expires_at = ? WHERE id = ?", java.sql.Date.valueOf(LocalDate.now().plusDays(3)), c.id);
        Prices p = prices(t);
        plan(t, c.id, p, 10, "2026-11-21", "2026-11-21");
        long id = api.post(t, B + "/requests/from-subscription/" + c.id, Map.of("months", 1)).expectOk().id();
        api.post(t, B + "/requests/" + id + "/send", Map.of()).expectOk();
        api.post(t, B + "/requests/" + id + "/pay", Map.of()).expectOk();

        assertThat(jdbc.queryForObject("SELECT plan FROM companies WHERE id = ?", String.class, c.id)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT trial_expires_at FROM companies WHERE id = ?", java.sql.Date.class, c.id)).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_logs WHERE company_id = ? AND action = 'COMPANY_PLAN'", Long.class, c.id)).isEqualTo(1L);
        var s = api.get(t, B + "/subscriptions/" + c.id).expectOk();
        assertThat(s.text("periodTo")).isEqualTo("2026-12-21");          // kéo dài đúng kỳ của phiếu
        assertThat(jdbc.queryForObject("SELECT active_until FROM companies WHERE id = ?", java.sql.Date.class, c.id).toString()).isEqualTo("2026-12-21");
    }

    @Test
    @DisplayName("Công ty đang sử dụng: ngày sử dụng đến sửa tay được (và xoá được); thu phiếu có kỳ muộn hơn thì kéo dài, kỳ sớm hơn không lùi ngày đã có; dùng thử không giữ ngày này")
    void activeUntilFollowsPayments() {
        String t = sys();
        var c = fixture.newCompany();
        api.put(t, "/admin/companies/" + c.id, Map.of("plan", "ACTIVE", "activeUntil", "2027-01-31", "activeUntilSet", true)).expectOk();
        assertThat(jdbc.queryForObject("SELECT active_until FROM companies WHERE id = ?", java.sql.Date.class, c.id).toString()).isEqualTo("2027-01-31");
        assertThat(api.get(t, "/admin/companies/" + c.id).expectOk().text("activeUntil")).isEqualTo("2027-01-31");

        Prices p = prices(t);
        plan(t, c.id, p, 3, "2026-11-01", "2026-12-01");                 // phiếu kỳ 01/11 – 01/12 (sớm hơn 31/01/2027)
        long early = api.post(t, B + "/requests/from-subscription/" + c.id, Map.of("months", 1)).expectOk().id();
        api.post(t, B + "/requests/" + early + "/send", Map.of()).expectOk();
        api.post(t, B + "/requests/" + early + "/pay", Map.of()).expectOk();
        assertThat(jdbc.queryForObject("SELECT active_until FROM companies WHERE id = ?", java.sql.Date.class, c.id).toString()).isEqualTo("2027-01-31");

        plan(t, c.id, p, 3, "2027-02-01", "2027-02-01");                 // phiếu kỳ 01/02 – 01/03 (muộn hơn)
        long late = api.post(t, B + "/requests/from-subscription/" + c.id, Map.of("months", 1)).expectOk().id();
        api.post(t, B + "/requests/" + late + "/send", Map.of()).expectOk();
        api.post(t, B + "/requests/" + late + "/pay", Map.of()).expectOk();
        assertThat(jdbc.queryForObject("SELECT active_until FROM companies WHERE id = ?", java.sql.Date.class, c.id).toString()).isEqualTo("2027-03-01");

        api.put(t, "/admin/companies/" + c.id, Map.of("plan", "ACTIVE", "activeUntilSet", true)).expectOk();   // gửi null = xoá ngày
        assertThat(jdbc.queryForObject("SELECT active_until FROM companies WHERE id = ?", java.sql.Date.class, c.id)).isNull();

        api.put(t, "/admin/companies/" + c.id, Map.of("plan", "TRIAL")).expectOk();                           // chuyển dùng thử → bỏ ngày sử dụng đến
        assertThat(jdbc.queryForObject("SELECT active_until FROM companies WHERE id = ?", java.sql.Date.class, c.id)).isNull();
    }

    @Test
    @DisplayName("Công ty bị xoá dữ liệu theo thời hạn lưu: phiếu (chứng từ kế toán) còn nguyên, gói đi theo công ty")
    void purgeKeepsPaymentRequests() {
        String t = sys();
        var c = fixture.newCompany();
        Prices p = prices(t);
        plan(t, c.id, p, 5, "2026-11-01", "2026-12-01");
        long id = api.post(t, B + "/requests/from-subscription/" + c.id, Map.of("months", 1)).expectOk().id();
        api.post(t, B + "/requests/" + id + "/send", Map.of()).expectOk();
        api.post(t, B + "/requests/" + id + "/pay", Map.of()).expectOk();
        long lines = jdbc.queryForObject("SELECT COUNT(*) FROM payment_request_lines WHERE request_id = ?", Long.class, id);
        assertThat(lines).isEqualTo(3);

        purge.purge(c.id);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_requests WHERE id = ?", Long.class, id)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_request_lines WHERE request_id = ?", Long.class, id)).isEqualTo(lines);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM billing_subscriptions WHERE company_id = ?", Long.class, c.id)).isZero();
        // phiếu vẫn mang tên khách đã chép; công ty đã xoá thì không còn "tên công ty hiện tại"
        var r = api.get(t, B + "/requests/" + id).expectOk();
        assertThat(r.text("customerName")).isNotBlank();
        assertThat(r.body().get("companyName").isNull()).isTrue();
    }

    @Test
    @DisplayName("Trang in: tên khách có mã HTML bị thoát (không chạy được script), có số tiền + bằng chữ")
    void printEscapesCustomerData() {
        String t = sys();
        long id = api.post(t, B + "/requests", req("<script>alert(1)</script> & \"Anh\"", null, 10, 23_000, 1, 10)).expectOk().id();
        api.post(t, B + "/requests/" + id + "/send", Map.of()).expectOk();
        String html = new String(api.download(t, B + "/requests/" + id + "/print", "vi"), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).doesNotContain("<script>alert(1)");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(html).contains("253.000").contains("Hai trăm năm mươi ba nghìn đồng").contains("ĐỀ NGHỊ THANH TOÁN");
    }

    @Test
    @DisplayName("PDF tải về: đúng nội dung (số tiền, bằng chữ, tên khách giữ nguyên như chữ), không có nút In")
    void pdfDownload() throws Exception {
        String t = sys();
        long id = api.post(t, B + "/requests", req("<b>Anh</b> & \"Chị\"", null, 10, 23_000, 1, 10)).expectOk().id();
        api.post(t, B + "/requests/" + id + "/send", Map.of()).expectOk();
        byte[] pdf = api.download(t, B + "/requests/" + id + "/pdf", "vi");
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (var d = org.apache.pdfbox.pdmodel.PDDocument.load(pdf)) {
            String txt = new org.apache.pdfbox.text.PDFTextStripper().getText(d);
            assertThat(txt).contains("ĐỀ NGHỊ THANH TOÁN", "253.000", "Hai trăm năm mươi ba nghìn đồng", "<b>Anh</b> & \"Chị\"");
            assertThat(txt).doesNotContain("In / Lưu PDF");
        }
        assertThat(api.get(t, B + "/requests/999999999/pdf").status()).isEqualTo(404);
        var link = api.get(t, B + "/requests/" + id + "/pdf-link").expectOk();
        assertThat(link.text("fileName")).endsWith(".pdf");
        try (var d = org.apache.pdfbox.pdmodel.PDDocument.load(api.download(null, link.text("url"), "vi"))) {
            assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(d)).contains("253.000");
        }
        assertThat(api.get(null, B + "/requests/" + id + "/pdf-link").status()).isIn(401, 403);
        assertThat(api.get(null, B + "/requests/" + id + "/pdf").status()).isIn(401, 403);
    }

    @Test
    @DisplayName("Nhắc thu tiền: mỗi (phiếu, mốc) chỉ một lượt dù chạy nhiều lần / nhiều luồng cùng lúc; mốc khác thì nhắc tiếp")
    void remindersAreIdempotent() throws Exception {
        String t = sys();
        LocalDate today = LocalDate.now();
        Map<String, Object> m = req("Nhắc thu", null, 1, 5000, 1, 0);
        m.put("issueDate", today.toString());
        m.put("dueDate", today.plusDays(3).toString());
        long id = api.post(t, B + "/requests", m).expectOk().id();
        api.post(t, B + "/requests/" + id + "/send", Map.of()).expectOk();

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Integer>> fs = new ArrayList<>();
            for (int i = 0; i < 4; i++) fs.add(pool.submit(() -> reminders.run(today)));
            for (var f : fs) f.get(60, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertThat(claims(id)).isEqualTo(1L);                        // mốc "còn 3 ngày"
        reminders.run(today);
        assertThat(claims(id)).isEqualTo(1L);
        reminders.run(today.plusDays(3));                            // đúng hạn: mốc mới
        assertThat(claims(id)).isEqualTo(2L);
        reminders.run(today.plusDays(4));                            // quá hạn 1 ngày
        reminders.run(today.plusDays(10));                           // quá hạn 7 ngày
        assertThat(claims(id)).isEqualTo(4L);
        reminders.run(today.plusDays(6));                            // ngày không có mốc → không nhắc
        assertThat(claims(id)).isEqualTo(4L);

        // phiếu đã thu thì hết nhắc
        api.post(t, B + "/requests/" + id + "/pay", Map.of()).expectOk();
        reminders.run(today.plusDays(17));                           // quá hạn 14 ngày nhưng đã thu
        assertThat(claims(id)).isEqualTo(4L);
    }

    private long claims(long requestId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM job_run_claims WHERE job_key = 'billing-due' AND run_key LIKE ?", Long.class, requestId + ":%");
    }

    @Test
    @DisplayName("Danh sách + tổng hợp: lọc theo trạng thái / công ty / từ khoá, đếm quá hạn")
    void listAndSummary() {
        String t = sys();
        var c = fixture.newCompany();
        String mark = "Tim" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> a = req(mark + " một", c.id, 1, 1000, 1, 0);
        a.put("issueDate", LocalDate.now().minusDays(20).toString());
        a.put("dueDate", LocalDate.now().minusDays(5).toString());
        long a1 = api.post(t, B + "/requests", a).expectOk().id();
        api.post(t, B + "/requests/" + a1 + "/send", Map.of()).expectOk();
        api.post(t, B + "/requests", req(mark + " hai", c.id, 1, 2000, 1, 0)).expectOk();

        var all = api.get(t, B + "/requests?q=" + java.net.URLEncoder.encode(mark.toLowerCase(), java.nio.charset.StandardCharsets.UTF_8)).expectOk();
        assertThat(all.body().get("content")).hasSize(2);
        var sent = api.get(t, B + "/requests?status=SENT&companyId=" + c.id).expectOk();
        assertThat(sent.body().get("content")).hasSize(1);
        assertThat(sent.body().at("/content/0/overdue").asBoolean()).isTrue();
        assertThat(sent.body().at("/content/0/daysToDue").asInt()).isEqualTo(-5);
        var sum = api.get(t, B + "/summary").expectOk();
        assertThat(sum.body().get("overdueCount").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(sum.body().get("outstandingTotal").asLong()).isGreaterThanOrEqualTo(1000);
    }

    @Test
    @DisplayName("Sắp xếp danh sách phiếu theo cột (tổng tiền, khách), cả hai chiều; khoá lạ bỏ qua, về thứ tự mặc định")
    void sortByColumn() {
        String t = sys();
        var c = fixture.newCompany();
        String mark = "Srt" + UUID.randomUUID().toString().substring(0, 8);
        api.post(t, B + "/requests", req(mark + " B", c.id, 1, 5000, 1, 0)).expectOk();
        api.post(t, B + "/requests", req(mark + " A", c.id, 1, 9000, 1, 0)).expectOk();
        api.post(t, B + "/requests", req(mark + " C", c.id, 1, 1000, 1, 0)).expectOk();
        String url = B + "/requests?companyId=" + c.id + "&q=" + mark.toLowerCase();

        var up = api.get(t, url + "&sort=total&dir=asc").expectOk();
        assertThat(up.body().at("/content/0/total").asLong()).isEqualTo(1000);
        assertThat(up.body().at("/content/2/total").asLong()).isEqualTo(9000);
        var down = api.get(t, url + "&sort=total&dir=desc").expectOk();
        assertThat(down.body().at("/content/0/total").asLong()).isEqualTo(9000);
        var byName = api.get(t, url + "&sort=customer&dir=asc").expectOk();
        assertThat(byName.body().at("/content/0/customerName").asString()).endsWith(" A");
        assertThat(byName.body().at("/content/2/customerName").asString()).endsWith(" C");
        var bad = api.get(t, url + "&sort=password&dir=asc").expectOk();           // khoá không có trong danh sách: mặc định mới nhất trước
        assertThat(bad.body().at("/content/0/customerName").asString()).endsWith(" C");
    }
}
