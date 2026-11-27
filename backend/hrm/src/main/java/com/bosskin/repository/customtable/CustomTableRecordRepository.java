package com.bosskin.repository.customtable;

import com.bosskin.entity.customtable.CustomTableRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomTableRecordRepository extends JpaRepository<CustomTableRecord, Long> {
    Optional<CustomTableRecord> findByIdAndTableIdAndCompanyId(Long id, Long tableId, Long companyId);
    long countByTableId(Long tableId);
}
