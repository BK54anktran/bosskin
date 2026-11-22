package com.bosskin.repository.payroll;

import com.bosskin.entity.payroll.PieceEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PieceEntryRepository extends JpaRepository<PieceEntry, Long> {
    Optional<PieceEntry> findByIdAndCompanyId(Long id, Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM PieceEntry e WHERE e.id = :id AND e.companyId = :companyId")
    Optional<PieceEntry> findByIdAndCompanyIdForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    /** Bản ghi đã duyệt của một nhân viên trong khoảng ngày — nguồn cho biến công thức lương. */
    List<PieceEntry> findByEmployeeIdAndStatusAndWorkDateBetweenOrderByWorkDateAsc(
        Long employeeId, PieceEntry.Status status, LocalDate from, LocalDate to);

    @Query("""
        SELECT e FROM PieceEntry e WHERE e.companyId = :companyId AND e.workDate BETWEEN :from AND :to
          AND (:employeeId IS NULL OR e.employeeId = :employeeId)
          AND (:productId IS NULL OR e.productId = :productId)
          AND (:status IS NULL OR e.status = :status)
          AND (:unrestricted = true OR e.employeeId IN :employees)
        ORDER BY e.workDate DESC, e.id DESC""")
    Page<PieceEntry> search(@Param("companyId") Long companyId, @Param("from") LocalDate from, @Param("to") LocalDate to,
                            @Param("employeeId") Long employeeId, @Param("productId") Long productId,
                            @Param("status") PieceEntry.Status status,
                            @Param("unrestricted") boolean unrestricted, @Param("employees") Collection<Long> employees,
                            Pageable pageable);

    /** Danh sách đã lọc quyền + khoảng ngày của cả công ty (tính tổng theo người). */
    List<PieceEntry> findByCompanyIdAndWorkDateBetween(Long companyId, LocalDate from, LocalDate to);

    boolean existsByProductId(Long productId);

    long countByEmployeeIdAndWorkDateBetween(Long employeeId, LocalDate from, LocalDate to);
}
