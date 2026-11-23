package com.bosskin.core;

import com.bosskin.entity.company.Company;
import com.bosskin.service.notify.NotifyMessage;

import java.util.Locale;

/**
 * Nội dung các nhắc về thời hạn của công ty (dùng thử sắp hết, đang sử dụng sắp đến hạn): lõi chỉ lập lịch, chiếm lượt, chọn người nhận
 * và gửi; tiêu đề, nội dung, email, tin báo đội BossKin và màn hình mở khi bấm thông báo do module cài bean này (nhân sự: {@code HrmCompanyNoticeContent}).
 */
public interface CompanyNoticeContent {

    /** Thông báo trong app: tiêu đề, nội dung và màn hình mở khi bấm ({@code route}: đường dẫn trong app, null = không có hành động). */
    record Push(String title, String body, String route) {}

    /** Email gửi người đăng ký. */
    record Mail(String subject, String body) {}

    /** Nhắc dùng thử còn {@code days} ngày; {@code warn} = mốc cảnh báo bị khoá. */
    Push trialPush(Locale locale, Company company, int days, boolean warn, String expiresOn, String contactPhone, String contactEmail);

    Mail trialMail(Locale locale, Company company, int days, boolean warn, String expiresOn, String contactPhone, String contactEmail, String appUrl);

    /** Tin báo đội BossKin (kênh thông báo quản trị) về công ty sắp hết dùng thử. */
    NotifyMessage trialTeamNotice(Company company, int days, boolean warn, String expiresOn, String adminUrl);

    /** Nhắc công ty đang sử dụng sắp đến hạn còn {@code days} ngày. */
    Push activePush(Locale locale, Company company, int days, String expiresOn, String contactPhone, String contactEmail);

    Mail activeMail(Locale locale, Company company, int days, String expiresOn, String contactPhone, String contactEmail, String appUrl);

    NotifyMessage activeTeamNotice(Company company, int days, String expiresOn, String adminUrl);
}
