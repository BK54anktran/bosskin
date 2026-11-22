package com.bosskin.billing;

import com.bosskin.entity.company.Company;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.service.JobClaimService;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.notify.NotifyTopics;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Nhắc thu tiền cho ĐỘI BossKin (Discord / email theo định tuyến chủ đề {@link NotifyTopics#BILLING_DUE}; không gửi cho khách):
 * <ul>
 *   <li>đề nghị thanh toán đã gửi, chưa thu: còn 3 ngày / đúng hạn / quá hạn 1, 7, 14 ngày;</li>
 *   <li>gói của công ty còn 7 ngày / hết kỳ hôm nay → nhắc lập phiếu kỳ tiếp theo (không tự tạo phiếu).</li>
 * </ul>
 * Chạy mỗi giờ từ 10h đến 20h giờ VN: mỗi (việc, mốc, hạn) chỉ nhắc MỘT lần nhờ {@link JobClaimService} (an toàn nhiều bản API), còn chạy nhiều lần
 * trong ngày là để lần khởi động / sự cố lúc 10h không làm mất mốc. Gửi lỗi sau khi chiếm thì không gửi bù (chỉ ghi log).
 */
@Service
@RequiredArgsConstructor
public class BillingReminderService {

    private static final Logger log = LoggerFactory.getLogger(BillingReminderService.class);

    static final String JOB_DUE = "billing-due";
    static final String JOB_PLAN = "billing-plan-end";
    /** Số ngày tới hạn (âm = quá hạn) có nhắc. */
    static final List<Integer> DUE_MILESTONES = List.of(3, 0, -1, -7, -14);
    static final List<Integer> PLAN_MILESTONES = List.of(7, 0);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PaymentRequestRepository requests;
    private final BillingSubscriptionRepository subscriptions;
    private final CompanyRepository companies;
    private final JobClaimService claims;
    private final NotifyService notify;
    private final Clock clock;

    @Value("${app.notify.admin-url:https://app.bosskin.io.vn/admin}")
    private String adminUrl;

    @Scheduled(cron = "${app.billing.reminder-cron:0 5 10-20 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void hourly() {
        run(LocalDate.now(clock));
    }

    /** @return số thông báo đã gửi (chỉ đọc các trường đơn giản; chiếm lượt chạy trong giao dịch riêng của JobClaimService). */
    public int run(LocalDate today) {
        int sent = 0;
        Locale vi = AppText.localeOf(null);
        NumberFormat money = NumberFormat.getIntegerInstance(vi);

        for (PaymentRequest r : requests.findDueUntil(PaymentRequest.Status.SENT, today.plusDays(3))) {
            try {
                int days = (int) ChronoUnit.DAYS.between(today, r.getDueDate());
                if (!DUE_MILESTONES.contains(days)) continue;
                if (!claims.tryClaim(JOB_DUE, r.getId() + ":" + days + ":" + r.getDueDate())) continue;
                String when = days > 0 ? AppText.msgIn(vi, "notify.billing_due.soon", String.valueOf(days))
                    : days == 0 ? AppText.msgIn(vi, "notify.billing_due.today")
                    : AppText.msgIn(vi, "notify.billing_due.overdue", String.valueOf(-days));
                notify.publish(NotifyMessage.of(NotifyTopics.BILLING_DUE, AppText.msgIn(vi, "notify.billing_due.title", when, r.getCustomerName()))
                    .severity(days < 0 ? NotifyMessage.Severity.WARN : NotifyMessage.Severity.INFO)
                    .text(AppText.msgIn(vi, "notify.billing_due.text", String.valueOf(r.getNumber()), r.getCustomerName(),
                        money.format(r.getTotal()), DATE.format(r.getDueDate())))
                    .url(adminUrl).build());
                sent++;
            } catch (RuntimeException e) {
                log.warn("Nhắc thu tiền phiếu {} lỗi: {}", r.getId(), e.getClass().getSimpleName());
            }
        }

        List<BillingSubscription> ending = subscriptions.findEndingOn(PLAN_MILESTONES.stream().map(today::plusDays).toList());
        Map<Long, Company> byId = ending.isEmpty() ? Map.of()
            : companies.findAllById(ending.stream().map(BillingSubscription::getCompanyId).toList()).stream()
                .collect(Collectors.toMap(Company::getId, Function.identity()));
        for (BillingSubscription s : ending) {
            try {
                Company c = byId.get(s.getCompanyId());
                if (c == null || c.getPurgedAt() != null || !c.isActive()) continue;
                int days = (int) ChronoUnit.DAYS.between(today, s.getPeriodTo());
                if (!PLAN_MILESTONES.contains(days)) continue;
                if (!claims.tryClaim(JOB_PLAN, s.getId() + ":" + days + ":" + s.getPeriodTo())) continue;
                String when = days == 0 ? AppText.msgIn(vi, "notify.billing_plan_end.today")
                    : AppText.msgIn(vi, "notify.billing_plan_end.soon", String.valueOf(days));
                notify.publish(NotifyMessage.of(NotifyTopics.BILLING_DUE, AppText.msgIn(vi, "notify.billing_plan_end.title", c.getName() + " · " + when))
                    .text(AppText.msgIn(vi, "notify.billing_plan_end.text", c.getName(), String.valueOf(s.getSeats()), DATE.format(s.getPeriodTo())))
                    .url(adminUrl).build());
                sent++;
            } catch (RuntimeException e) {
                log.warn("Nhắc gói sắp hết kỳ {} lỗi: {}", s.getId(), e.getClass().getSimpleName());
            }
        }
        if (sent > 0) log.info("Nhắc thu tiền: đã gửi {} thông báo", sent);
        return sent;
    }
}
