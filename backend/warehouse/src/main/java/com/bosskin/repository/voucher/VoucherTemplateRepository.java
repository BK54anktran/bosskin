package com.bosskin.repository.voucher;

import com.bosskin.entity.voucher.VoucherTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VoucherTemplateRepository extends JpaRepository<VoucherTemplate, Long> {
    Optional<VoucherTemplate> findByIdAndCompanyId(Long id, Long companyId);
    List<VoucherTemplate> findByCompanyIdOrderBySortOrderAscNameAsc(Long companyId);
    Optional<VoucherTemplate> findByCompanyIdAndCode(Long companyId, String code);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
