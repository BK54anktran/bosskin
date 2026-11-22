package com.bosskin.repository.kpi;

import com.bosskin.entity.kpi.KpiEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface KpiEntryRepository extends JpaRepository<KpiEntry, Long> {
    Optional<KpiEntry> findByIdAndCompanyId(Long id, Long companyId);

    /** Tất cả bản ghi của công ty trong khoảng ngày — dùng một lần cho cả lượt tính lương, gộp bằng Java. */
    List<KpiEntry> findByCompanyIdAndEntryDateBetween(Long companyId, LocalDate from, LocalDate to);

    @Query("""
        SELECT e FROM KpiEntry e WHERE e.companyId = :companyId AND e.setId = :setId
          AND e.entryDate BETWEEN :from AND :to AND (:employeeId IS NULL OR e.employeeId = :employeeId)
          AND (:unrestricted = true OR e.employeeId IN :employees)
        ORDER BY e.entryDate DESC, e.id DESC""")
    Page<KpiEntry> search(@Param("companyId") Long companyId, @Param("setId") Long setId, @Param("from") LocalDate from,
                          @Param("to") LocalDate to, @Param("employeeId") Long employeeId,
                          @Param("unrestricted") boolean unrestricted, @Param("employees") Collection<Long> employees,
                          Pageable pageable);

    List<KpiEntry> findByCompanyIdAndEmployeeIdAndEntryDateBetween(Long companyId, Long employeeId, LocalDate from, LocalDate to);

    boolean existsBySetId(Long setId);
}
