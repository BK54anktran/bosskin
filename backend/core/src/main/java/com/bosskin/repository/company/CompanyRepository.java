package com.bosskin.repository.company;

import com.bosskin.entity.company.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {
    Optional<Company> findByCode(String code);

    /** Công ty dùng thử đã hết hạn trước {@code cutoff} và chưa bị xoá dữ liệu (RetentionService). */
    @org.springframework.data.jpa.repository.Query("SELECT c FROM Company c WHERE c.plan = com.bosskin.entity.company.Company.Plan.TRIAL AND c.trialExpiresAt < :cutoff AND c.purgedAt IS NULL ORDER BY c.trialExpiresAt")
    java.util.List<Company> findTrialExpiredBefore(@org.springframework.data.repository.query.Param("cutoff") java.time.LocalDate cutoff);

    /** Công ty bị vô hiệu hoá trước {@code cutoff} và chưa bị xoá dữ liệu. */
    @org.springframework.data.jpa.repository.Query("SELECT c FROM Company c WHERE c.active = false AND c.deactivatedAt < :cutoff AND c.purgedAt IS NULL ORDER BY c.deactivatedAt")
    java.util.List<Company> findDeactivatedBefore(@org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff);
    /** Khoá dòng công ty tới hết giao dịch (nối tiếp việc không được chạy chồng, vd. cộng phép tự động). Phải là câu truy vấn ĐẦU TIÊN của giao dịch. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT c.id FROM Company c WHERE c.id = :id")
    java.util.List<Long> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    boolean existsByCode(String code);
    boolean existsByIdAndActiveTrue(Long id);

    /** V57: công ty đang bật VÀ không phải dùng thử đã quá hạn (đăng nhập / token chỉ dùng được khi true). */
    @org.springframework.data.jpa.repository.Query("""
        SELECT COUNT(c) > 0 FROM Company c WHERE c.id = :id AND c.active = true
          AND (c.plan <> com.bosskin.entity.company.Company.Plan.TRIAL OR c.trialExpiresAt IS NULL OR c.trialExpiresAt >= :today)""")
    boolean existsUsable(@org.springframework.data.repository.query.Param("id") Long id,
                         @org.springframework.data.repository.query.Param("today") java.time.LocalDate today);

    /** Nhắc lịch dùng thử: công ty đang bật, đang ở gói dùng thử và hết hạn đúng một trong các ngày này. */
    @org.springframework.data.jpa.repository.Query("""
        SELECT c FROM Company c WHERE c.active = true AND c.plan = com.bosskin.entity.company.Company.Plan.TRIAL
          AND c.trialExpiresAt IN :dates""")
    java.util.List<Company> findTrialExpiringOn(@org.springframework.data.repository.query.Param("dates") java.util.Collection<java.time.LocalDate> dates);

    /** V79: công ty đang sử dụng có ngày sử dụng đến rơi vào một trong các ngày (nhắc sắp đến hạn). */
    @org.springframework.data.jpa.repository.Query("""
        SELECT c FROM Company c WHERE c.active = true AND c.purgedAt IS NULL AND c.plan = com.bosskin.entity.company.Company.Plan.ACTIVE
          AND c.activeUntil IN :dates""")
    java.util.List<Company> findActiveUntilOn(@org.springframework.data.repository.query.Param("dates") java.util.Collection<java.time.LocalDate> dates);

    boolean existsBySignupEmailIgnoreCase(String signupEmail);
    java.util.Optional<Company> findBySignupEmailIgnoreCase(String signupEmail);

    /** V22: kiểm mã công ty mới không trùng / không là tiền tố của mã khác (mã NV không trùng giữa công ty). */
    @org.springframework.data.jpa.repository.Query("SELECT c.code FROM Company c")
    java.util.List<String> findAllCodes();

    boolean existsByDomainIgnoreCase(String domain);
    boolean existsByDomainIgnoreCaseAndIdNot(String domain, Long id);
}
