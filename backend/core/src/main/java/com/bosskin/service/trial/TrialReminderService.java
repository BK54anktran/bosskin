package com.bosskin.service.trial;
import com.bosskin.service.notification.PushService;


import com.bosskin.core.CompanyZone;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.notify.NotifyTopics;
import com.bosskin.service.mail.MailService;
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
 * Nhắc lịch dùng thử (29/10/2026): mỗi ngày 10:00 giờ VN, công ty đang dùng thử còn đúng {@link #MILESTONES} ngày thì nhắc số ngày còn lại;
 * mốc 3 và 1 ngày kèm cảnh báo "liên hệ quản trị BossKin, nếu không công ty sẽ bị khoá". Người nhận:
 * <ul>
 *   <li>email tới địa chỉ đã đăng ký dùng thử ({@code companies.signup_email}), nếu có SMTP;</li>
 *   <li>thông báo trong app (hộp thư + đẩy) tới tài khoản quản trị công ty (quyền {@code COMPANY_SETTING_MANAGE});</li>
 *   <li>báo cho đội BossKin qua kênh thông báo quản trị (chủ đề {@link NotifyTopics#TRIAL_EXPIRING}: Discord, webhook riêng) để theo dõi / chốt bán.</li>
 * </ul>
 * Mỗi (công ty, mốc, ngày hết hạn) nhắc đúng một lần: chiếm chỗ ở {@code trial_reminders} (INSERT IGNORE, V67) rồi mới gửi — an toàn khi
 * chạy nhiều instance; khởi động lại sau 10:00 thì chạy bù một lượt (không nhắc trùng). Gửi lỗi sau khi chiếm thì không gửi bù, chỉ ghi log.
 * Công ty gia hạn (đổi ngày hết hạn) thì nhắc lại theo ngày mới.
 */
@Service
@RequiredArgsConstructor
public class TrialReminderService {

    private static final Logger log = LoggerFactory.getLogger(TrialReminderService.class);

    /** Mốc nhắc (số ngày còn lại). Từ {@code WARN_FROM} trở xuống kèm cảnh báo bị khoá. */
    static final List<Integer> MILESTONES = List.of(20, 10, 3, 1);
    static final int WARN_FROM = 3;
    static final String TYPE = "TRIAL_REMINDER";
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

    /** 10:00 giờ VN hằng ngày (đổi được bằng {@code app.trial.reminder-cron} khi thử). */
    @Scheduled(cron = "${app.trial.reminder-cron:0 0 10 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void daily() {
        run(CompanyZone.today());
    }

    /** Khởi động sau 10:00 (vd triển khai buổi tối) mà hôm nay chưa chạy → chạy bù; mốc đã nhắc thì bỏ qua nhờ bảng chiếm chỗ. */
    @EventListener(ApplicationReadyEvent.class)
    void catchUpAfterStart() {
        try {
            if (catchUp && !CompanyZone.now().toLocalTime().isBefore(java.time.LocalTime.of(10, 0))) run(CompanyZone.today());
        } catch (RuntimeException e) {
            log.warn("Nhắc lịch dùng thử (chạy bù) lỗi: {}", e.getClass().getSimpleName());
        }
    }

    /** @return số công ty đã nhắc lượt này. */
    public int run(LocalDate today) {
        List<LocalDate> dates = MILESTONES.stream().map(today::plusDays).toList();
        int sent = 0;
        for (Company c : companies.findTrialExpiringOn(dates)) {
            try {
                int days = (int) ChronoUnit.DAYS.between(today, c.getTrialExpiresAt());
                if (!MILESTONES.contains(days)) continue;
                int claimed = jdbc.update("INSERT IGNORE INTO trial_reminders (company_id, milestone, expires_on, sent_at) VALUES (?, ?, ?, ?)",
                    c.getId(), days, java.sql.Date.valueOf(c.getTrialExpiresAt()), java.sql.Timestamp.valueOf(LocalDateTime.now()));
                if (claimed == 0) continue;           // đã nhắc mốc này (instance khác / lượt chạy trước)
                remind(c, days);
                sent++;
            } catch (RuntimeException e) {
                log.warn("Nhắc lịch dùng thử công ty {} lỗi: {}", c.getId(), e.getClass().getSimpleName());
            }
        }
        if (sent > 0) log.info("Nhắc lịch dùng thử: đã nhắc {} công ty", sent);
        return sent;
    }

    private void remind(Company c, int days) {
        boolean warn = days <= WARN_FROM;
        String when = c.getTrialExpiresAt().format(DATE_VI);
        // quyền của tài khoản được tải lười → đọc trong một giao dịch chỉ-đọc ngắn (phần gửi bên dưới chạy ngoài giao dịch)
        TransactionTemplate tx = new TransactionTemplate(txManager);
        tx.setReadOnly(true);
        List<User> admins = tx.execute(s -> users.findByCompanyId(c.getId()).stream()
            .filter(u -> u.isEnabled() && u.hasPermission("COMPANY_SETTING_MANAGE")).toList());
        if (admins == null) admins = List.of();
        String mode = warn ? "warn" : "info";

        // thông báo trong app (hộp thư + đẩy) cho quản trị công ty, theo ngôn ngữ của từng người
        for (User u : admins) {
            try {
                Locale l = AppText.localeOf(u.getLanguage());
                push.notifyUser(u, TYPE, AppText.msgIn(l, "push.trial." + mode + ".title", String.valueOf(days)),
                    AppText.msgIn(l, "push.trial." + mode + ".body", c.getName(), String.valueOf(days), when, contactPhone, contactEmail),
                    Map.of("daysLeft", String.valueOf(days)));
            } catch (RuntimeException e) {
                log.warn("Nhắc dùng thử: không báo được tài khoản {}: {}", u.getId(), e.getClass().getSimpleName());
            }
        }

        // email tới người đã đăng ký dùng thử
        String to = c.getSignupEmail();
        if (to != null && !to.isBlank() && mail.available()) {
            try {
                Locale l = admins.isEmpty() ? AppText.localeOf(null) : AppText.localeOf(admins.get(0).getLanguage());
                mail.send(to.trim(), AppText.msgIn(l, "mail.trial.remind." + mode + ".subject", c.getName(), String.valueOf(days)),
                    AppText.msgIn(l, "mail.trial.remind." + mode + ".body", c.getName(), String.valueOf(days), when, contactPhone, contactEmail, appUrl));
            } catch (RuntimeException e) {
                log.warn("Nhắc dùng thử: gửi email công ty {} lỗi: {}", c.getId(), e.getClass().getSimpleName());
            }
        }

        // báo cho đội BossKin (Discord) để theo dõi khách sắp hết dùng thử; lỗi không ảnh hưởng việc nhắc khách
        try {
            Locale vi = AppText.localeOf("vi");
            // Gọn: mọi thông tin dồn vào mô tả vài dòng (trường rời của Discord mỗi trường một dòng, trên điện thoại rất dài)
            StringBuilder t = new StringBuilder();
            t.append(bold(AppText.msgIn(vi, "notify.field.company"))).append(' ').append(c.getName());
            if (c.getCode() != null && !c.getCode().isBlank()) t.append(" · ").append(c.getCode());
            t.append('\n').append(bold(AppText.msgIn(vi, "notify.field.days_left"))).append(' ')
                .append(AppText.msgIn(vi, "notify.trial_expiring.days", String.valueOf(days)))
                .append(" · ").append(bold(AppText.msgIn(vi, "notify.field.expires"))).append(' ').append(when);
            java.util.List<String> contact = new java.util.ArrayList<>();
            if (c.getPhone() != null && !c.getPhone().isBlank()) contact.add(bold(AppText.msgIn(vi, "notify.field.phone")) + " " + c.getPhone());
            if (c.getSignupEmail() != null && !c.getSignupEmail().isBlank()) contact.add(bold(AppText.msgIn(vi, "notify.field.email")) + " " + c.getSignupEmail());
            if (!contact.isEmpty()) t.append('\n').append(String.join(" · ", contact));
            if (warn) t.append("\n\n").append(AppText.msgIn(vi, "notify.trial_expiring.warn"));
            NotifyMessage.Builder m = NotifyMessage.of(NotifyTopics.TRIAL_EXPIRING,
                    AppText.msgIn(vi, "notify.trial_expiring.title", String.valueOf(days), c.getName()))
                .severity(warn ? NotifyMessage.Severity.WARN : NotifyMessage.Severity.INFO)
                .text(t.toString())
                .url(adminUrl);
            notify.publish(m.build());
        } catch (RuntimeException e) {
            log.warn("Nhắc dùng thử: không báo được đội BossKin: {}", e.getClass().getSimpleName());
        }
    }

    private static String bold(String label) { return "**" + label + ":**"; }
}
