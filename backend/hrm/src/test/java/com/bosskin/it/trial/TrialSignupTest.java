package com.bosskin.it.trial;

import com.bosskin.service.mail.MailService;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V57 — đăng ký dùng thử tự động: form → email xác nhận (một lần) → tự đặt mật khẩu → công ty dùng thử 30 ngày;
 * hết hạn thì khoá đăng nhập, system admin chuyển ACTIVE / gia hạn thì mở lại.
 */
@TestPropertySource(properties = {"app.trial.auto-signup=true", "app.trial.activate-url=https://test.local/kich-hoat.html"})
@Import(TrialSignupTest.MailStub.class)
class TrialSignupTest extends IntegrationTest {

    record Sent(String to, String subject, String body) {}

    @TestConfiguration
    static class MailStub {
        static final List<Sent> SENT = new CopyOnWriteArrayList<>();

        @Bean @Primary
        MailService mailService() {
            return new MailService() {
                @Override public boolean available() { return true; }
                @Override public void send(String to, String subject, String body) { SENT.add(new Sent(to, subject, body)); }
            };
        }
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private static final Pattern TOKEN = Pattern.compile("[?&]t=([A-Za-z0-9_-]+)");

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    private Map<String, Object> form(String email, String company) {
        return Map.of("fullName", "Nguyễn Văn Khách", "companyName", company, "phone", "09" + (10000000 + (int) (Math.random() * 89999999)),
            "email", email, "companySize", "20-100", "consent", true, "language", "vi");
    }

    private static String dom() { return "kh" + System.nanoTime() + ".test"; }

    private Map<String, String> act(String token, String domain) {
        return Map.of("token", token, "password", "MatKhau2026x", "domain", domain, "acceptTerms", "true");
    }

    private String lastTokenTo(String email) {
        for (int i = MailStub.SENT.size() - 1; i >= 0; i--) {
            Sent s = MailStub.SENT.get(i);
            if (s.to().equals(email)) {
                Matcher m = TOKEN.matcher(s.body());
                if (m.find()) return m.group(1);
            }
        }
        throw new AssertionError("không có email có liên kết gửi tới " + email);
    }

    @Test
    @DisplayName("Đăng ký → email xác nhận → kích hoạt: tạo công ty TRIAL 30 ngày, admin đăng nhập bằng mật khẩu tự đặt; bấm lại / đăng ký lại không tạo thêm")
    void signup_activate_login() {
        String email = "khach" + System.nanoTime() + "@gmail.test";
        assertThat(api.post(null, "/api/v1/public/trial-requests", form(email, "Nội Thất Sao Mai")).status()).isEqualTo(201);

        String token = lastTokenTo(email);
        var preview = api.get(null, "/api/v1/public/trial-signups/preview?token=" + token).expectOk();
        assertThat(preview.text("companyName")).isEqualTo("Nội Thất Sao Mai");
        assertThat(preview.body().get("completed").asBoolean()).isFalse();

        // mật khẩu yếu bị từ chối, token vẫn dùng được
        String domain = dom();
        assertThat(api.post(null, "/api/v1/public/trial-signups/activate", Map.of("token", token, "password", "abc", "domain", domain)).status()).isEqualTo(400);
        // thiếu / sai đuôi email
        assertThat(api.post(null, "/api/v1/public/trial-signups/activate", Map.of("token", token, "password", "MatKhau2026x", "domain", "")).status()).isEqualTo(400);
        assertThat(api.post(null, "/api/v1/public/trial-signups/activate", Map.of("token", token, "password", "MatKhau2026x", "domain", "khong hop le")).status()).isEqualTo(400);
        // kiểm tra đuôi: còn trống → true
        assertThat(api.get(null, "/api/v1/public/trial-signups/domain-check?token=" + token + "&domain=" + domain).expectOk().body().get("available").asBoolean()).isTrue();

        // V72: không tích đồng ý Điều khoản thì không kích hoạt được, token vẫn dùng được
        var noTerms = api.post(null, "/api/v1/public/trial-signups/activate", Map.of("token", token, "password", "MatKhau2026x", "domain", domain));
        assertThat(noTerms.status()).isEqualTo(400);
        assertThat(noTerms.raw()).contains("error.trial.terms_required");

        var done = api.post(null, "/api/v1/public/trial-signups/activate", act(token, domain)).expectOk();
        String termsVersion = jdbc.queryForObject("SELECT terms_version FROM trial_signups WHERE terms_accepted_at IS NOT NULL ORDER BY id DESC LIMIT 1", String.class);
        assertThat(termsVersion).isEqualTo("0.1");   // bằng chứng đồng ý điều khoản
        String loginEmail = done.text("loginEmail");
        assertThat(loginEmail).isEqualTo("admin@" + domain);   // tài khoản mặc định = admin@<đuôi khách chọn>
        assertThat(done.text("trialExpiresAt")).isEqualTo(LocalDate.now().plusDays(30).toString());

        Map<String, Object> row = jdbc.queryForMap("SELECT code, plan, trial_expires_at, signup_email FROM companies WHERE signup_email = ?", email);
        assertThat(row.get("plan")).isEqualTo("TRIAL");
        assertThat(row.get("code").toString()).startsWith("NOITHA");
        // admin đăng nhập ngay, không phải đổi mật khẩu
        var login = api.login(loginEmail, "MatKhau2026x").expectOk();
        assertThat(jdbc.queryForObject("SELECT must_change_password FROM users WHERE email = ?", Boolean.class, loginEmail)).isFalse();
        assertThat(login.text("accessToken")).isNotBlank();
        // email chào mừng
        assertThat(MailStub.SENT).anyMatch(s -> s.to().equals(email) && s.body().contains(loginEmail));

        // bấm lại → không tạo thêm công ty, vẫn trả thông tin đăng nhập
        var again = api.post(null, "/api/v1/public/trial-signups/activate", act(token, dom())).expectOk();
        assertThat(again.text("loginEmail")).isEqualTo(loginEmail);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM companies WHERE signup_email = ?", Long.class, email)).isEqualTo(1L);
        // mỗi email chỉ một lần: đăng ký lại cùng email → không tạo thêm, gửi email nhắc tài khoản
        int before = MailStub.SENT.size();
        assertThat(api.post(null, "/api/v1/public/trial-requests", form(email, "Công ty khác")).status()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM companies WHERE signup_email = ?", Long.class, email)).isEqualTo(1L);
        assertThat(MailStub.SENT.subList(before, MailStub.SENT.size())).anyMatch(s -> s.to().equals(email) && s.body().contains(loginEmail));

        // hết hạn → khoá đăng nhập; chuyển ACTIVE (system admin) → mở lại
        jdbc.update("UPDATE companies SET trial_expires_at = ? WHERE signup_email = ?", LocalDate.now().minusDays(1), email);
        var locked = api.login(loginEmail, "MatKhau2026x");
        assertThat(locked.status()).isEqualTo(403);
        assertThat(locked.raw()).contains("error.company.trial_expired");
        Long companyId = jdbc.queryForObject("SELECT id FROM companies WHERE signup_email = ?", Long.class, email);
        api.put(sys(), "/admin/companies/" + companyId, Map.of("plan", "ACTIVE")).expectOk();
        assertThat(jdbc.queryForObject("SELECT plan FROM companies WHERE id = ?", String.class, companyId)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT trial_expires_at FROM companies WHERE id = ?", java.sql.Date.class, companyId)).isNull();
        api.login(loginEmail, "MatKhau2026x").expectOk();
    }

    @Test
    @DisplayName("Gia hạn: system admin đổi ngày hết hạn của công ty dùng thử; token sai / hết hạn bị từ chối; mã công ty trùng tên thì thêm số")
    void extend_invalidToken_codeCollision() {
        String e1 = "a" + System.nanoTime() + "@gmail.test", e2 = "b" + System.nanoTime() + "@gmail.test";
        assertThat(api.post(null, "/api/v1/public/trial-requests", form(e1, "Cửa Hàng Hoa Lan")).status()).isEqualTo(201);
        assertThat(api.post(null, "/api/v1/public/trial-requests", form(e2, "Cửa Hàng Hoa Lan")).status()).isEqualTo(201);
        String domA = dom(), domB = dom();
        api.post(null, "/api/v1/public/trial-signups/activate", act(lastTokenTo(e1), domA)).expectOk();
        // đuôi đã có công ty khác dùng → báo ngay (kiểm tra + kích hoạt), token vẫn dùng được để chọn đuôi khác
        String t2 = lastTokenTo(e2);
        assertThat(api.get(null, "/api/v1/public/trial-signups/domain-check?token=" + t2 + "&domain=" + domA.toUpperCase()).expectOk().body().get("available").asBoolean()).isFalse();
        var dup = api.post(null, "/api/v1/public/trial-signups/activate", act(t2, domA));
        assertThat(dup.status()).isEqualTo(409);
        assertThat(dup.raw()).contains("error.company.domain_duplicate");
        String loginB = api.post(null, "/api/v1/public/trial-signups/activate", act(t2, domB)).expectOk().text("loginEmail");
        assertThat(loginB).isEqualTo("admin@" + domB);
        // hai công ty cùng tên → mã khác nhau
        assertThat(jdbc.queryForList("SELECT DISTINCT code FROM companies WHERE signup_email IN (?, ?)", String.class, e1, e2)).hasSize(2);
        // domain-check cần token hợp lệ
        assertThat(api.get(null, "/api/v1/public/trial-signups/domain-check?token=khong-co-token-nay-dau-nhe&domain=abc.com").status()).isEqualTo(400);

        Long id = jdbc.queryForObject("SELECT id FROM companies WHERE signup_email = ?", Long.class, e1);
        LocalDate ext = LocalDate.now().plusDays(60);
        api.put(sys(), "/admin/companies/" + id, Map.of("plan", "TRIAL", "trialExpiresAt", ext.toString())).expectOk();
        assertThat(jdbc.queryForObject("SELECT trial_expires_at FROM companies WHERE id = ?", java.sql.Date.class, id).toLocalDate()).isEqualTo(ext);

        assertThat(api.get(null, "/api/v1/public/trial-signups/preview?token=khong-co-token-nay-dau-nhe").status()).isEqualTo(400);
        String e3 = "c" + System.nanoTime() + "@gmail.test";
        assertThat(api.post(null, "/api/v1/public/trial-requests", form(e3, "Hết Hạn")).status()).isEqualTo(201);
        String t3 = lastTokenTo(e3);
        jdbc.update("UPDATE trial_signups SET expires_at = ? WHERE email = ?", java.time.LocalDateTime.now().minusHours(1), e3);
        var exp = api.post(null, "/api/v1/public/trial-signups/activate", act(t3, dom()));
        assertThat(exp.status()).isEqualTo(400);
        assertThat(exp.raw()).contains("error.trial.token_expired");
    }
}
