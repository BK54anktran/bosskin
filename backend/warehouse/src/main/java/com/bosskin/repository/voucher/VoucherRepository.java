package com.bosskin.repository.voucher;

import com.bosskin.entity.voucher.Voucher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {
    Optional<Voucher> findByIdAndCompanyId(Long id, Long companyId);
}
