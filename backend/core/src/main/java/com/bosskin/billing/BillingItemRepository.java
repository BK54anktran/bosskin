package com.bosskin.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BillingItemRepository extends JpaRepository<BillingItem, Long> {
    List<BillingItem> findAllByOrderBySortOrderAscIdAsc();
    Optional<BillingItem> findByCode(String code);
    boolean existsByCode(String code);
}
