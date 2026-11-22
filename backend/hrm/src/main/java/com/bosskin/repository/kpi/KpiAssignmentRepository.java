package com.bosskin.repository.kpi;

import com.bosskin.entity.kpi.KpiAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface KpiAssignmentRepository extends JpaRepository<KpiAssignment, Long> {
    List<KpiAssignment> findBySetIdOrderByEmployeeIdAscFromDateAsc(Long setId);
    List<KpiAssignment> findBySetIdAndEmployeeId(Long setId, Long employeeId);
    Optional<KpiAssignment> findByIdAndCompanyId(Long id, Long companyId);
    List<KpiAssignment> findByCompanyIdAndEmployeeId(Long companyId, Long employeeId);

    /** Phân công của công ty giao với khoảng [from, to] (to_date NULL = chưa kết thúc). */
    @Query("""
        SELECT a FROM KpiAssignment a WHERE a.companyId = :companyId AND a.fromDate <= :to
          AND (a.toDate IS NULL OR a.toDate >= :from)""")
    List<KpiAssignment> findOverlapping(@Param("companyId") Long companyId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    boolean existsBySetId(Long setId);
}
