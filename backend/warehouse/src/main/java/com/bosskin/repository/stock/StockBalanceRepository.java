package com.bosskin.repository.stock;

import com.bosskin.entity.stock.StockBalance;
import com.bosskin.entity.stock.StockBalanceId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockBalanceRepository extends JpaRepository<StockBalance, StockBalanceId> {
}
