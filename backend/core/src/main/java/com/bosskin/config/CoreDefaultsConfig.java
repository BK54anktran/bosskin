package com.bosskin.config;

import com.bosskin.core.AccountDirectory;
import com.bosskin.entity.company.Company;
import com.bosskin.core.CompanyNoticeContent;
import com.bosskin.core.DepartmentExtension;
import com.bosskin.core.DepartmentMembers;
import com.bosskin.dto.company.DepartmentDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.notify.NotifyMessage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bản cài đặt MẶC ĐỊNH (rỗng) của các điểm mở rộng mà lõi cần để khởi động. Module nhân sự cài bản thật (bean cùng kiểu thì bản này tự lùi);
 * backend không có nhân sự (vd. backend Kho, docs/thiet-ke/warehouse.md mục 6c) dùng bản rỗng: tài khoản không gắn "người", phòng ban không có thành viên.
 */
@Configuration
public class CoreDefaultsConfig {

    @Bean
    @ConditionalOnMissingBean(AccountDirectory.class)
    public AccountDirectory defaultAccountDirectory() {
        return new AccountDirectory() {
            @Override public Person personOf(User user) { return null; }
            @Override public Map<Long, Person> personsOf(Collection<User> users) { return Map.of(); }
            @Override public Person findPerson(Long personId, Long companyId) { return null; }
            @Override public Long departmentIdOfUser(Long userId) { return null; }
            @Override public Map<Long, String> displayNamesOf(Collection<Long> userIds) { return Map.of(); }
        };
    }

    @Bean
    @ConditionalOnMissingBean(DepartmentMembers.class)
    public DepartmentMembers defaultDepartmentMembers() {
        return new DepartmentMembers() {
            @Override public Map<Long, Long> countByDepartment(Long companyId) { return Map.of(); }
            @Override public long countIn(Long departmentId) { return 0; }
            @Override public Map<Long, Long> countByPosition(Long companyId) { return Map.of(); }
            @Override public long countInPosition(Long positionId, Long companyId) { return 0; }
            @Override public long countInCompany(Long companyId) { return 0; }
            @Override public String nameOf(Long personId) { return null; }
            @Override public boolean existsPerson(Long personId, Long companyId) { return false; }
        };
    }

    @Bean
    @ConditionalOnMissingBean(DepartmentExtension.class)
    public DepartmentExtension defaultDepartmentExtension() {
        return new DepartmentExtension() {
            @Override public Map<Long, Map<String, Object>> extrasOfCompany(Long companyId) { return Map.of(); }
            @Override public void validateRequest(Map<String, Object> request, boolean create) { }
            @Override public void applyRequest(Long departmentId, Map<String, Object> request, boolean create) { }
            @Override public ImportPreview previewImport(Long departmentId, Map<String, String> row, boolean delete) {
                return new ImportPreview(Map.of(), List.<DepartmentDTO.FieldChange>of());
            }
            @Override public void applyImport(Long departmentId, Map<String, String> row) { }
        };
    }

    /** Nội dung nhắc hạn chung (không nhắc tên sản phẩm cụ thể); nhân sự ghi đè bằng nội dung riêng. */
    @Bean
    @ConditionalOnMissingBean(CompanyNoticeContent.class)
    public CompanyNoticeContent defaultCompanyNoticeContent() {
        return new CompanyNoticeContent() {
            private boolean vi(Locale l) { return l == null || !"en".equalsIgnoreCase(l.getLanguage()); }
            private String contact(Locale l, String phone, String email) {
                return (vi(l) ? "Liên hệ: " : "Contact: ") + phone + " · " + email;
            }
            @Override public Push trialPush(Locale l, Company c, int days, boolean warn, String on, String phone, String email) {
                return new Push(vi(l) ? "Dùng thử sắp hết" : "Trial ending soon",
                        (vi(l) ? "Còn " + days + " ngày (hết hạn " + on + "). " : days + " day(s) left (expires " + on + "). ") + contact(l, phone, email), null);
            }
            @Override public Mail trialMail(Locale l, Company c, int days, boolean warn, String on, String phone, String email, String appUrl) {
                Push p = trialPush(l, c, days, warn, on, phone, email);
                return new Mail(p.title(), p.body() + "\n" + appUrl);
            }
            @Override public NotifyMessage trialTeamNotice(Company c, int days, boolean warn, String on, String adminUrl) {
                return new NotifyMessage("trial-expiring", "Trial ending: " + c.getName(), c.getName() + ": " + days + " day(s) left (" + on + ")", Map.of(), NotifyMessage.Severity.WARN, adminUrl);
            }
            @Override public Push activePush(Locale l, Company c, int days, String on, String phone, String email) {
                return new Push(vi(l) ? "Sắp đến hạn sử dụng" : "Subscription due soon",
                        (vi(l) ? "Còn " + days + " ngày (đến hạn " + on + "). " : days + " day(s) left (due " + on + "). ") + contact(l, phone, email), null);
            }
            @Override public Mail activeMail(Locale l, Company c, int days, String on, String phone, String email, String appUrl) {
                Push p = activePush(l, c, days, on, phone, email);
                return new Mail(p.title(), p.body() + "\n" + appUrl);
            }
            @Override public NotifyMessage activeTeamNotice(Company c, int days, String on, String adminUrl) {
                return new NotifyMessage("billing-due", "Due soon: " + c.getName(), c.getName() + ": " + days + " day(s) left (" + on + ")", Map.of(), NotifyMessage.Severity.WARN, adminUrl);
            }
        };
    }
}
