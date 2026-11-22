package com.bosskin.repository.payroll;

import com.bosskin.entity.payroll.PiecePrice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PiecePriceRepository extends JpaRepository<PiecePrice, Long> {
    List<PiecePrice> findByProductIdInOrderByEffectiveFromAsc(Collection<Long> productIds);

    List<PiecePrice> findByProductIdOrderByEffectiveFromDesc(Long productId);

    Optional<PiecePrice> findByIdAndProductId(Long id, Long productId);

    boolean existsByProductIdAndEffectiveFrom(Long productId, LocalDate effectiveFrom);
}
