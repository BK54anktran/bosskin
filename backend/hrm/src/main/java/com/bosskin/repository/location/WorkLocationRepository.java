package com.bosskin.repository.location;

import com.bosskin.entity.location.WorkLocation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WorkLocationRepository extends JpaRepository<WorkLocation, Long> {

    List<WorkLocation> findByCompanyIdOrderByNameAsc(Long companyId);

    List<WorkLocation> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);

    /** Danh mục địa điểm (không gồm địa điểm nhập trực tiếp tại ca). */
    List<WorkLocation> findByCompanyIdAndDirectEntryFalseOrderByNameAsc(Long companyId);

    List<WorkLocation> findByCompanyIdAndActiveTrueAndDirectEntryFalseOrderByNameAsc(Long companyId);

    Optional<WorkLocation> findByIdAndCompanyId(Long id, Long companyId);

    /** Khoá ghi dòng địa điểm (xoá): chờ các lần gán ca đang giữ khoá chia sẻ, và ngược lại — không còn ca trỏ tới địa điểm vừa xoá. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM WorkLocation l WHERE l.id = :id AND l.company.id = :companyId")
    Optional<WorkLocation> findByIdAndCompanyIdForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    /** Khoá chia sẻ dòng địa điểm (gán vào ca): chặn xoá chen ngang cho tới hết giao dịch gán. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT l FROM WorkLocation l WHERE l.id = :id AND l.company.id = :companyId")
    Optional<WorkLocation> findByIdAndCompanyIdForShare(@Param("id") Long id, @Param("companyId") Long companyId);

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
