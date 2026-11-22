package com.bosskin.service.trial;
import com.bosskin.service.company.CompanyService;


import com.bosskin.audit.AuditService;
import com.bosskin.dto.company.CompanyResponse;
import com.bosskin.dto.company.CreateCompanyRequest;
import com.bosskin.dto.trial.TrialRequestDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.trial.TrialSignup;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.trial.TrialSignupRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.mail.MailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Đăng ký dùng thử tự động (V57): form trang giới thiệu → email có liên kết xác nhận (một lần, 24 giờ) → khách bấm liên kết, tự đặt mật khẩu
 * và chọn đuôi email công ty → tạo công ty dùng thử {@link CompanyService#TRIAL_DAYS} ngày (admin toàn quyền, không giới hạn nhân viên) → email báo tài khoản.
 * Chỉ chạy khi bật {@code app.trial.auto-signup} và đã cấu hình SMTP; không thì yêu cầu chỉ được lưu để xử lý tay như trước.
 * Đuôi email do khách chọn (áp cho mọi tài khoản của công ty), trùng công ty khác thì báo ngay để đổi; tài khoản mặc định là {@code admin@<đuôi>}.
 * Mỗi email chỉ được tạo một công ty dùng thử ({@code companies.signup_email} unique).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrialSignupService {

    private static final SecureRandom RANDOM = new SecureRandom();
    /** Tuần tự hoá bước chọn mã + tạo công ty (luật tiền tố mã công ty chỉ kiểm trong code, không có ràng buộc DB). */
    private static final Object CREATE_LOCK = new Object();
    private static final int TOKEN_HOURS = 24;

    private final TrialSignupRepository signups;
    private final CompanyRepository companies;
    private final UserRepository users;
    private final CompanyService companyService;
    private final MailService mail;
    private final PlatformTransactionManager txManager;
    private final Clock clock;
    private final AuditService audit;

    @Value("${app.trial.auto-signup:false}")
    private boolean autoSignup;
    /** Phiên bản Điều khoản dịch vụ đang đăng; ghi cùng thời điểm khách đồng ý lúc kích hoạt (V72). Đổi khi đăng bản mới. */
    @Value("${app.trial-request.terms-version:0.1}")
    private String termsVersion;

    @Value("${app.trial.activate-url:https://bosskin.io.vn/kich-hoat.html}")
    private String activateUrl;
    @Value("${app.trial.app-url:https://app.bosskin.io.vn/login}")
    private String appUrl;
    @Value("${app.trial.max-per-day:100}")
    private int maxPerDay;
    @Value("${app.trial.contact-phone:0865 854 002}")
    private String contactPhone;

    public record Preview(String companyName, boolean completed, String loginEmail, LocalDate trialExpiresAt) {}

    public boolean enabled() {
        return autoSignup && mail.available();
    }

    /** Gọi sau khi đã lưu yêu cầu dùng thử. Không bao giờ ném lỗi (form vẫn báo đã nhận). Luôn im lặng với người ngoài (không lộ email đã đăng ký). */
    public void start(TrialRequestDTO.SubmitRequest r, String ip) {
        try {
            if (!enabled() || r.getEmail() == null || r.getEmail().isBlank()) return;
            String email = r.getEmail().trim().toLowerCase(Locale.ROOT);
            var locale = AppText.localeOf(r.getLanguage());
            String lang = "en".equalsIgnoreCase(r.getLanguage()) ? "en" : "vi";

            var existing = companies.findBySignupEmailIgnoreCase(email);
            if (existing.isPresent()) {
                mail.send(email, AppText.msgIn(locale, "mail.trial.exists.subject"),
                    AppText.msgIn(locale, "mail.trial.exists.body", adminEmailOf(existing.get()), appUrl));
                return;
            }
            LocalDateTime now = LocalDateTime.now(clock);
            if (signups.existsByEmailIgnoreCaseAndStatusAndExpiresAtAfter(email, TrialSignup.Status.PENDING, now)) return;
            if (signups.countByCreatedAtAfter(now.minusHours(24)) >= maxPerDay) {
                log.warn("Đăng ký dùng thử tự động: vượt trần {} / 24 giờ, bỏ qua {}", maxPerDay, email);
                return;
            }
            String token = newToken();
            signups.save(TrialSignup.builder().email(email).fullName(trim(r.getFullName(), 100, "-"))
                .companyName(trim(r.getCompanyName(), 150, "-")).phone(trim(r.getPhone(), 30, null)).language(lang)
                .tokenHash(sha256(token)).expiresAt(now.plusHours(TOKEN_HOURS)).ip(ip).build());
            String link = activateUrl + (activateUrl.contains("?") ? "&" : "?") + "t=" + token + "&lang=" + lang;
            mail.send(email, AppText.msgIn(locale, "mail.trial.verify.subject"),
                AppText.msgIn(locale, "mail.trial.verify.body", trim(r.getFullName(), 100, "-"), trim(r.getCompanyName(), 150, "-"),
                    link, CompanyService.TRIAL_DAYS, TOKEN_HOURS));
        } catch (RuntimeException e) {
            log.warn("Đăng ký dùng thử tự động lỗi: {}", e.getMessage());
        }
    }

    /**
     * Thư cảm ơn gửi khách ngay khi nhận yêu cầu dùng thử ("đã nhận, sẽ liên hệ qua số điện thoại"). Thay thư trước đây do edge function Supabase gửi.
     * Chỉ gửi khi khách có điền email và đăng ký tự động đang TẮT: khi bật, khách đã nhận thư xác nhận kích hoạt ({@link #start}) nên không gửi thêm.
     * Không bao giờ ném lỗi (form vẫn báo đã nhận).
     */
    public void thank(TrialRequestDTO.SubmitRequest r) {
        try {
            if (enabled() || !mail.available() || r.getEmail() == null || r.getEmail().isBlank()) return;
            var locale = AppText.localeOf(r.getLanguage());
            mail.send(r.getEmail().trim(), AppText.msgIn(locale, "mail.trial.thanks.subject"),
                AppText.msgIn(locale, "mail.trial.thanks.body", trim(r.getFullName(), 100, "-"), trim(r.getCompanyName(), 150, "-"),
                    trim(r.getPhone(), 30, "-"), contactPhone));
        } catch (RuntimeException e) {
            log.warn("Thư cảm ơn dùng thử lỗi: {}", e.getClass().getSimpleName());
        }
    }

    public Preview preview(String token) {
        TrialSignup s = find(token);
        if (s.getStatus() == TrialSignup.Status.COMPLETED) return completedPreview(s);
        if (s.getExpiresAt().isBefore(LocalDateTime.now(clock))) throw bad("error.trial.token_expired");
        return new Preview(s.getCompanyName(), false, null, null);
    }

    /** Xác nhận + đặt mật khẩu + tạo công ty. Bấm lại khi đã kích hoạt → trả lại thông tin đăng nhập (không đổi gì). */
    /** Đuôi email còn dùng được không (chỉ người có liên kết xác nhận còn hiệu lực mới hỏi được). Đuôi sai định dạng → 400 error.company.domain_invalid. */
    public boolean domainAvailable(String token, String domain) {
        TrialSignup s = find(token);
        if (s.getStatus() != TrialSignup.Status.PENDING || s.getExpiresAt().isBefore(LocalDateTime.now(clock))) throw bad("error.trial.token_expired");
        String d = requireDomain(domain);
        return !companies.existsByDomainIgnoreCase(d);
    }

    public Preview activate(String token, String password, String domain, boolean acceptTerms) {
        TrialSignup pre = find(token);
        if (pre.getStatus() == TrialSignup.Status.COMPLETED) return completedPreview(pre);
        if (pre.getExpiresAt().isBefore(LocalDateTime.now(clock))) throw bad("error.trial.token_expired");
        if (!acceptTerms) throw bad("error.trial.terms_required");   // V72: bắt buộc đồng ý Điều khoản dịch vụ (tách khỏi đồng ý xử lý dữ liệu)
        String dom = requireDomain(domain);
        com.bosskin.core.PasswordPolicy.require(password);
        if (companies.existsBySignupEmailIgnoreCase(pre.getEmail())) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.trial.email_used");
        if (companies.existsByDomainIgnoreCase(dom)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.domain_duplicate|" + dom);
        String hash = sha256(token);
        TransactionTemplate tx = new TransactionTemplate(txManager);
        synchronized (CREATE_LOCK) {
            for (String code : candidates(pre.getCompanyName())) {
                try {
                    Created done = tx.execute(st -> createCompany(hash, password, code, dom));
                    if (done != null) {
                        if (done.fresh()) sendWelcome(pre, done.preview());
                        return done.preview();
                    }
                } catch (ResponseStatusException e) {
                    String reason = e.getReason() == null ? "" : e.getReason();
                    boolean taken = e.getStatusCode() == HttpStatus.CONFLICT && reason.contains("company.code_");
                    if (!taken) throw e;
                } catch (DataIntegrityViolationException e) {
                    // trùng đuôi / email do hai yêu cầu cùng lúc → báo đúng lý do; còn lại coi là mã công ty vừa bị giữ, thử mã khác
                    if (companies.existsBySignupEmailIgnoreCase(pre.getEmail())) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.trial.email_used");
                    if (companies.existsByDomainIgnoreCase(dom)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.company.domain_duplicate|" + dom);
                    log.info("Mã công ty {} đã bị giữ, thử mã khác", code);
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "error.trial.code_unavailable");
    }

    private record Created(Preview preview, boolean fresh) {}

    private Created createCompany(String hash, String password, String code, String domain) {
        TrialSignup s = signups.findByTokenHashForUpdate(hash).orElseThrow(() -> bad("error.trial.token_invalid"));
        if (s.getStatus() == TrialSignup.Status.COMPLETED) return new Created(completedPreview(s), false);   // đã có người kích hoạt trước
        CreateCompanyRequest req = new CreateCompanyRequest();
        req.setName(s.getCompanyName());
        req.setCode(code);
        req.setDomain(domain);
        req.setPhone(s.getPhone());
        req.setCompanyEmail(s.getEmail());
        req.setAdminEmail("admin@" + domain);
        req.setAdminPassword(password);
        req.setAdminFullName(s.getFullName());
        req.setLanguage(s.getLanguage());
        req.setPlan(Company.Plan.TRIAL);
        req.setSampleData(true); // dùng thử: có sẵn dữ liệu mẫu, người dùng không phải nhìn màn hình trống
        LocalDate expires = com.bosskin.core.CompanyZone.today().plusDays(CompanyService.TRIAL_DAYS);
        req.setTrialExpiresAt(expires);
        req.setSignupEmail(s.getEmail());
        req.setAdminPasswordChosen(true);
        CompanyResponse created = companyService.create(req);
        s.setStatus(TrialSignup.Status.COMPLETED);
        s.setCompanyId(created.getId());
        s.setCompletedAt(LocalDateTime.now(clock));
        s.setTermsAcceptedAt(LocalDateTime.now(clock));
        s.setTermsVersion(termsVersion == null ? null : termsVersion.trim());
        signups.save(s);
        audit.log("TRIAL_SIGNUP_ACTIVATE").company(created.getId()).entity("COMPANY", created.getId())
            .summary(code + " · " + s.getEmail() + " · hết hạn " + expires + " · điều khoản " + s.getTermsVersion()).save();
        return new Created(new Preview(s.getCompanyName(), true, req.getAdminEmail(), expires), true);
    }

    private void sendWelcome(TrialSignup s, Preview p) {
        try {
            var locale = AppText.localeOf(s.getLanguage());
            mail.send(s.getEmail(), AppText.msgIn(locale, "mail.trial.welcome.subject"),
                AppText.msgIn(locale, "mail.trial.welcome.body", s.getFullName(), s.getCompanyName(), p.loginEmail(), appUrl,
                    p.trialExpiresAt().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")), CompanyService.TRIAL_DAYS, contactPhone));
        } catch (RuntimeException e) {
            log.warn("Không gửi được email chào mừng dùng thử cho {}: {}", s.getEmail(), e.getMessage());
        }
    }

    private Preview completedPreview(TrialSignup s) {
        Company c = s.getCompanyId() == null ? null : companies.findById(s.getCompanyId()).orElse(null);
        return new Preview(s.getCompanyName(), true, c == null ? null : adminEmailOf(c), c == null ? null : c.getTrialExpiresAt());
    }

    private String adminEmailOf(Company c) {
        return users.findFirstByCompanyId(c.getId()).map(u -> u.getEmail()).orElse("admin@" + c.getDomain());
    }

    private static String requireDomain(String domain) {
        String d = com.bosskin.core.CompanyIdentity.normalizeDomain(domain);
        if (d == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.company.domain_required");
        return d;
    }

    private TrialSignup find(String token) {
        if (token == null || token.length() < 20 || token.length() > 100) throw bad("error.trial.token_invalid");
        return signups.findByTokenHash(sha256(token)).orElseThrow(() -> bad("error.trial.token_invalid"));
    }

    /** Mã công ty gợi ý từ tên: bỏ dấu, chữ + số, bắt đầu bằng chữ, tối đa 6 ký tự; trùng thì thêm số, cuối cùng là mã ngẫu nhiên. */
    static List<String> candidates(String companyName) {
        String ascii = Normalizer.normalize(companyName == null ? "" : companyName, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D');
        String base = ascii.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "").replaceFirst("^[0-9]+", "");
        if (base.length() > 6) base = base.substring(0, 6);
        if (base.length() < 2) base = "TR" + base;
        List<String> out = new ArrayList<>();
        out.add(base);
        String stem = base.length() > 5 ? base.substring(0, 5) : base;
        for (int i = 2; i <= 9; i++) out.add(stem + i);
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        for (int i = 0; i < 6; i++) {
            StringBuilder sb = new StringBuilder("TR");
            for (int j = 0; j < 4; j++) sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
            out.add(sb.toString());
        }
        return out;
    }

    private static String newToken() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String trim(String s, int max, String fallback) {
        if (s == null || s.isBlank()) return fallback;
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static ResponseStatusException bad(String key) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, key);
    }
}
