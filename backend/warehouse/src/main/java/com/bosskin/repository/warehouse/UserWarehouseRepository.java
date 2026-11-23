package com.bosskin.repository.warehouse;

import com.bosskin.entity.warehouse.UserWarehouse;
import com.bosskin.entity.warehouse.UserWarehouseId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserWarehouseRepository extends JpaRepository<UserWarehouse, UserWarehouseId> {
    List<UserWarehouse> findByUserId(Long userId);
    List<UserWarehouse> findByWarehouseId(Long warehouseId);
    void deleteByWarehouseId(Long warehouseId);
}
