package com.bosskin.repository.warehouse;

import com.bosskin.entity.warehouse.WarehouseType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WarehouseTypeRepository extends JpaRepository<WarehouseType, Long> {
    Optional<WarehouseType> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
    Optional<WarehouseType> findByCompanyIdAndCode(Long companyId, String code);
    List<WarehouseType> findByCompanyIdOrderByCodeAsc(Long companyId);
    List<WarehouseType> findByCompanyIdAndActiveOrderByCodeAsc(Long companyId, boolean active);
}
