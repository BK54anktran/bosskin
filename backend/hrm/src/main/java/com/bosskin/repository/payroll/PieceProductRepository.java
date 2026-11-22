package com.bosskin.repository.payroll;

import com.bosskin.entity.payroll.PieceProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PieceProductRepository extends JpaRepository<PieceProduct, Long> {
    List<PieceProduct> findByCompanyIdOrderByNameAsc(Long companyId);

    Optional<PieceProduct> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndCodeIgnoreCase(Long companyId, String code);
}
