package com.bosskin.repository.stock;

import com.bosskin.entity.stock.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
}
