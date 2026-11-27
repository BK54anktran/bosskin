package com.bosskin.repository.customtable;

import com.bosskin.entity.customtable.CustomTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomTableRepository extends JpaRepository<CustomTable, Long> {
    List<CustomTable> findByCompanyIdOrderByMenuOrderAscNameAsc(Long companyId);
    Optional<CustomTable> findByCompanyIdAndCode(Long companyId, String code);
    long countByCompanyId(Long companyId);
}
