package com.bosskin.repository.warehouse;

import com.bosskin.entity.warehouse.WarehouseType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WarehouseTypeRepository extends JpaRepository<WarehouseType, Long> {
    Optional<WarehouseType> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
}
