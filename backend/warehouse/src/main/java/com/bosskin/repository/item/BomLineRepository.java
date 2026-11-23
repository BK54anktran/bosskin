package com.bosskin.repository.item;

import com.bosskin.entity.item.BomLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BomLineRepository extends JpaRepository<BomLine, Long> {
    List<BomLine> findByProductIdOrderByIdAsc(Long productId);
    boolean existsByProductId(Long productId);
    boolean existsByItemId(Long itemId);
}
