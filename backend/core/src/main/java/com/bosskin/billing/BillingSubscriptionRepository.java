package com.bosskin.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BillingSubscriptionRepository extends JpaRepository<BillingSubscription, Long> {
    Optional<BillingSubscription> findByCompanyId(Long companyId);

    /** Gói có kỳ kết thúc đúng một trong các ngày (dùng cho nhắc "gói sắp hết"). */
    @Query("SELECT s FROM BillingSubscription s WHERE s.periodTo IN :dates")
    List<BillingSubscription> findEndingOn(java.util.Collection<LocalDate> dates);
}
