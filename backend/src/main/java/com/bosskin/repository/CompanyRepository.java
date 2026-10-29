package com.bosskin.repository;

import com.bosskin.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {
    Optional<Company> findByCode(String code);
    boolean existsByCode(String code);
    boolean existsByIdAndActiveTrue(Long id);

    /** V57: công ty đang bật VÀ không phải dùng thử đã quá hạn (đăng nhập / token chỉ dùng được khi true). */
    @org.springframework.data.jpa.repository.Query("""
        SELECT COUNT(c) > 0 FROM Company c WHERE c.id = :id AND c.active = true
          AND (c.plan <> com.bosskin.entity.Company.Plan.TRIAL OR c.trialExpiresAt IS NULL OR c.trialExpiresAt >= :today)""")
    boolean existsUsable(@org.springframework.data.repository.query.Param("id") Long id,
                         @org.springframework.data.repository.query.Param("today") java.time.LocalDate today);

    /** Nhắc lịch dùng thử: công ty đang bật, đang ở gói dùng thử và hết hạn đúng một trong các ngày này. */
    @org.springframework.data.jpa.repository.Query("""
        SELECT c FROM Company c WHERE c.active = true AND c.plan = com.bosskin.entity.Company.Plan.TRIAL
          AND c.trialExpiresAt IN :dates""")
    java.util.List<Company> findTrialExpiringOn(@org.springframework.data.repository.query.Param("dates") java.util.Collection<java.time.LocalDate> dates);

    boolean existsBySignupEmailIgnoreCase(String signupEmail);
    java.util.Optional<Company> findBySignupEmailIgnoreCase(String signupEmail);

    /** V22: kiểm mã công ty mới không trùng / không là tiền tố của mã khác (mã NV không trùng giữa công ty). */
    @org.springframework.data.jpa.repository.Query("SELECT c.code FROM Company c")
    java.util.List<String> findAllCodes();

    boolean existsByDomainIgnoreCase(String domain);
    boolean existsByDomainIgnoreCaseAndIdNot(String domain, Long id);
}
