package com.bosskin.hrm;

import com.bosskin.core.CompanyNoticeContent;
import com.bosskin.entity.company.Company;
import com.bosskin.i18n.AppText;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyTopics;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Nội dung nhắc dùng thử / đang sử dụng sắp đến hạn (chữ ở {@code push.trial.*}, {@code push.active.*}, {@code mail.*}, {@code notify.*} trong messages của nhân sự). */
@Component
public class HrmCompanyNoticeContent implements CompanyNoticeContent {

    /** Bấm thông báo → màn Cài đặt công ty (nơi quản trị xem gói / liên hệ). */
    private static final String ROUTE = "/company-settings";

    @Override
    public Push trialPush(Locale l, Company c, int days, boolean warn, String when, String phone, String email) {
        String mode = warn ? "warn" : "info";
        return new Push(AppText.msgIn(l, "push.trial." + mode + ".title", String.valueOf(days)),
            AppText.msgIn(l, "push.trial." + mode + ".body", c.getName(), String.valueOf(days), when, phone, email), ROUTE);
    }

    @Override
    public Mail trialMail(Locale l, Company c, int days, boolean warn, String when, String phone, String email, String appUrl) {
        String mode = warn ? "warn" : "info";
        return new Mail(AppText.msgIn(l, "mail.trial.remind." + mode + ".subject", c.getName(), String.valueOf(days)),
            AppText.msgIn(l, "mail.trial.remind." + mode + ".body", c.getName(), String.valueOf(days), when, phone, email, appUrl));
    }

    @Override
    public NotifyMessage trialTeamNotice(Company c, int days, boolean warn, String when, String adminUrl) {
        Locale vi = AppText.localeOf("vi");
        // Gọn: mọi thông tin dồn vào mô tả vài dòng (trường rời của Discord mỗi trường một dòng, trên điện thoại rất dài)
        StringBuilder t = new StringBuilder();
        t.append(bold(AppText.msgIn(vi, "notify.field.company"))).append(' ').append(c.getName());
        if (c.getCode() != null && !c.getCode().isBlank()) t.append(" · ").append(c.getCode());
        t.append('\n').append(bold(AppText.msgIn(vi, "notify.field.days_left"))).append(' ')
            .append(AppText.msgIn(vi, "notify.trial_expiring.days", String.valueOf(days)))
            .append(" · ").append(bold(AppText.msgIn(vi, "notify.field.expires"))).append(' ').append(when);
        List<String> contact = new ArrayList<>();
        if (c.getPhone() != null && !c.getPhone().isBlank()) contact.add(bold(AppText.msgIn(vi, "notify.field.phone")) + " " + c.getPhone());
        if (c.getSignupEmail() != null && !c.getSignupEmail().isBlank()) contact.add(bold(AppText.msgIn(vi, "notify.field.email")) + " " + c.getSignupEmail());
        if (!contact.isEmpty()) t.append('\n').append(String.join(" · ", contact));
        if (warn) t.append("\n\n").append(AppText.msgIn(vi, "notify.trial_expiring.warn"));
        return NotifyMessage.of(NotifyTopics.TRIAL_EXPIRING, AppText.msgIn(vi, "notify.trial_expiring.title", String.valueOf(days), c.getName()))
            .severity(warn ? NotifyMessage.Severity.WARN : NotifyMessage.Severity.INFO)
            .text(t.toString())
            .url(adminUrl)
            .build();
    }

    @Override
    public Push activePush(Locale l, Company c, int days, String when, String phone, String email) {
        String d = String.valueOf(days);
        return new Push(AppText.msgIn(l, "push.active.title", d), AppText.msgIn(l, "push.active.body", c.getName(), d, when, phone, email), ROUTE);
    }

    @Override
    public Mail activeMail(Locale l, Company c, int days, String when, String phone, String email, String appUrl) {
        String d = String.valueOf(days);
        return new Mail(AppText.msgIn(l, "mail.active.remind.subject", c.getName(), d),
            AppText.msgIn(l, "mail.active.remind.body", c.getName(), d, when, phone, email, appUrl));
    }

    @Override
    public NotifyMessage activeTeamNotice(Company c, int days, String when, String adminUrl) {
        Locale vi = AppText.localeOf("vi");
        String d = String.valueOf(days);
        return NotifyMessage.of(NotifyTopics.BILLING_DUE, AppText.msgIn(vi, "notify.active_expiring.title", d, c.getName()))
            .severity(NotifyMessage.Severity.WARN)
            .text(AppText.msgIn(vi, "notify.active_expiring.text", c.getName(), when))
            .url(adminUrl).build();
    }

    private static String bold(String label) { return "**" + label + ":**"; }
}
