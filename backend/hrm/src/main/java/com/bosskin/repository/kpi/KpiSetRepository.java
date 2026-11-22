package com.bosskin.repository.kpi;

import com.bosskin.entity.kpi.KpiSet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface KpiSetRepository extends JpaRepository<KpiSet, Long> {
    List<KpiSet> findByCompanyIdOrderByNameAsc(Long companyId);
    List<KpiSet> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<KpiSet> findByIdAndCompanyId(Long id, Long companyId);
    boolean existsByCompanyIdAndCode(Long companyId, String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM KpiSet s WHERE s.id = :id AND s.companyId = :companyId")
    Optional<KpiSet> findForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);
}
