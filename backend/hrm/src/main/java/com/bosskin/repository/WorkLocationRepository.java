package com.bosskin.repository;

import com.bosskin.entity.WorkLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WorkLocationRepository extends JpaRepository<WorkLocation, Long> {

    List<WorkLocation> findByCompanyIdOrderByNameAsc(Long companyId);

    List<WorkLocation> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);

    Optional<WorkLocation> findByIdAndCompanyId(Long id, Long companyId);

    Optional<WorkLocation> findByCompanyIdAndCodeIgnoreCase(Long companyId, String code);

    boolean existsByCompanyIdAndCodeIgnoreCase(Long companyId, String code);

    boolean existsByCompanyIdAndCodeIgnoreCaseAndIdNot(Long companyId, String code, Long id);

    /** Số phân ca đang dùng địa điểm (chưa xoá) — địa điểm đã dùng không xoá được. */
    @Query("SELECT COUNT(a) FROM ShiftAssignment a WHERE a.workLocation.id = :locationId")
    long countAssignments(@Param("locationId") Long locationId);

    /** Số phân ca theo địa điểm của công ty, cho danh sách (một truy vấn, không N+1). */
    @Query("""
        SELECT a.workLocation.id, COUNT(a) FROM ShiftAssignment a
        WHERE a.workLocation.company.id = :companyId
        GROUP BY a.workLocation.id
        """)
    List<Object[]> countAssignmentsByLocation(@Param("companyId") Long companyId);
}
