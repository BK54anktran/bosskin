package com.bosskin.repository.warehouse;

import com.bosskin.entity.warehouse.UserWarehouse;
import com.bosskin.entity.warehouse.UserWarehouseId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserWarehouseRepository extends JpaRepository<UserWarehouse, UserWarehouseId> {
    List<UserWarehouse> findByUserId(Long userId);
    List<UserWarehouse> findByWarehouseId(Long warehouseId);

    /** Xoá cứng danh sách người được gán kho (thay cả danh sách); chạy ngay, trước các lệnh chèn mới. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UserWarehouse u WHERE u.warehouseId = :warehouseId")
    int deleteByWarehouseId(@Param("warehouseId") Long warehouseId);
}
