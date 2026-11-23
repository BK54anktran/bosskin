package com.bosskin.repository.voucher;

import com.bosskin.entity.voucher.VoucherLine;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoucherLineRepository extends JpaRepository<VoucherLine, Long> {
}
