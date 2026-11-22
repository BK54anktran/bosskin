package com.bosskin.service.notification;

import com.bosskin.core.CompanyZone;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.mail.MailService;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.notify.NotifyTopics;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Nhắc công ty "Đang sử dụng" sắp đến hạn (V79, 13/11/2026): mỗi ngày 10:00 giờ VN, công ty có {@code active_until} còn đúng
 * {@link #MILESTONES} ngày thì nhắc. Người nhận như nhắc dùng thử: thông báo trong app tới tài khoản quản trị công ty
 * (quyền {@code COMPANY_SETTING_MANAGE}), email (địa chỉ đăng ký dùng thử, không có thì email công ty) nếu có SMTP, và báo đội
 * BossKin qua kênh {@link NotifyTopics#BILLING_DUE} để lập phiếu gia hạn. Chỉ nhắc — hết hạn công ty KHÔNG bị khoá.
 * Mỗi (công ty, mốc, ngày hạn) nhắc một lần: chiếm chỗ ở {@code trial_reminders} với milestone = {@link #CLAIM_BASE} + số ngày
 * (tách khỏi mốc nhắc dùng thử) bằng INSERT IGNORE rồi mới gửi — an toàn nhiều instance; gia hạn (đổi ngày) thì nhắc lại theo ngày mới.
 */
@Service
@RequiredArgsConstructor
public class ActiveReminderService {

    private static final Logger log = LoggerFactory.getLogger(ActiveReminderService.class);

    /** Mốc nhắc (số ngày còn lại). */
    static final List<Integer> MILESTONES = List.of(3);
    static final int CLAIM_BASE = 1000;
    static final String TYPE = "ACTIVE_REMINDER";
    private static final DateTimeFormatter DATE_VI = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CompanyRepository companies;
    private final UserRepository users;
    private final MailService mail;
    private final PushService push;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager txManager;
    private final NotifyService notify;

    @Value("${app.trial.contact-phone:0865 854 002}")
    private String contactPhone;
    @Value("${app.trial.contact-email:bosskinhrm@gmail.com}")
    private String contactEmail;
    @Value("${app.trial.app-url:https://app.bosskin.io.vn/login}")
    private String appUrl;
    @Value("${app.notify.admin-url:https://app.bosskin.io.vn/admin}")
    private String adminUrl;
    @Value("${app.trial.reminder-catchup:true}")
    private boolean catchUp;

    @Scheduled(cron = "${app.active.reminder-cron:0 5 10 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void daily() {
        run(CompanyZone.today());
    }

    /** Khởi động sau 10:00 mà hôm nay chưa chạy → chạy bù; mốc đã nhắc thì bỏ qua nhờ bảng chiếm chỗ. */
    @EventListener(ApplicationReadyEvent.class)
    void catchUpAfterStart() {
        try {
            if (catchUp && !CompanyZone.now().toLocalTime().isBefore(java.time.LocalTime.of(10, 0))) run(CompanyZone.today());
        } catch (RuntimeException e) {
            log.warn("Nhắc đến hạn sử dụng (chạy bù) lỗi: {}", e.getClass().getSimpleName());
        }
    }

    /** @return số công ty đã nhắc lượt này. */
    public int run(LocalDate today) {
        List<LocalDate> dates = MILESTONES.stream().map(today::plusDays).toList();
        int sent = 0;
        for (Company c : companies.findActiveUntilOn(dates)) {
            try {
                int days = (int) ChronoUnit.DAYS.between(today, c.getActiveUntil());
                if (!MILESTONES.contains(days)) continue;
                int claimed = jdbc.update("INSERT IGNORE INTO trial_reminders (company_id, milestone, expires_on, sent_at) VALUES (?, ?, ?, ?)",
                    c.getId(), CLAIM_BASE + days, java.sql.Date.valueOf(c.getActiveUntil()), java.sql.Timestamp.valueOf(LocalDateTime.now()));
                if (claimed == 0) continue;
                remind(c, days);
                sent++;
            } catch (RuntimeException e) {
                log.warn("Nhắc đến hạn sử dụng công ty {} lỗi: {}", c.getId(), e.getClass().getSimpleName());
            }
        }
        if (sent > 0) log.info("Nhắc đến hạn sử dụng: đã nhắc {} công ty", sent);
        return sent;
    }

    private void remind(Company c, int days) {
        String when = c.getActiveUntil().format(DATE_VI);
        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.setReadOnly(true);
        List<User> admins = tx.execute(s -> users.findByCompanyId(c.getId()).stream()
            .filter(u -> u.isEnabled() && u.hasPermission("COMPANY_SETTING_MANAGE")).toList());
        if (admins == null) admins = List.of();
        String d = String.valueOf(days);

        for (User u : admins) {
            try {
                Locale l = AppText.localeOf(u.getLanguage());
                push.notifyUser(u, TYPE, AppText.msgIn(l, "push.active.title", d),
                    AppText.msgIn(l, "push.active.body", c.getName(), d, when, contactPhone, contactEmail),
                    Map.of("daysLeft", d));
            } catch (RuntimeException e) {
                log.warn("Nhắc đến hạn sử dụng: không báo được tài khoản {}: {}", u.getId(), e.getClass().getSimpleName());
            }
        }

        String to = c.getSignupEmail() != null && !c.getSignupEmail().isBlank() ? c.getSignupEmail() : c.getEmail();
        if (to != null && !to.isBlank() && mail.available()) {
            try {
                Locale l = admins.isEmpty() ? AppText.localeOf(null) : AppText.localeOf(admins.get(0).getLanguage());
                mail.send(to.trim(), AppText.msgIn(l, "mail.active.remind.subject", c.getName(), d),
                    AppText.msgIn(l, "mail.active.remind.body", c.getName(), d, when, contactPhone, contactEmail, appUrl));
            } catch (RuntimeException e) {
                log.warn("Nhắc đến hạn sử dụng: gửi email công ty {} lỗi: {}", c.getId(), e.getClass().getSimpleName());
            }
        }

        try {
            Locale vi = AppText.localeOf("vi");
            notify.publish(NotifyMessage.of(NotifyTopics.BILLING_DUE, AppText.msgIn(vi, "notify.active_expiring.title", d, c.getName()))
                .severity(NotifyMessage.Severity.WARN)
                .text(AppText.msgIn(vi, "notify.active_expiring.text", c.getName(), when))
                .url(adminUrl).build());
        } catch (RuntimeException e) {
            log.warn("Nhắc đến hạn sử dụng: không báo được đội BossKin: {}", e.getClass().getSimpleName());
        }
    }
}
