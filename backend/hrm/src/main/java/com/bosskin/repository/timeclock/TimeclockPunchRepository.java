package com.bosskin.repository.timeclock;

import com.bosskin.entity.timeclock.TimeclockPunch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TimeclockPunchRepository extends JpaRepository<TimeclockPunch, Long> {

    boolean existsByDeviceIdAndCodeAndPunchedAt(Long deviceId, String code, LocalDateTime punchedAt);

    /** V62: lượt đã nhận theo mã bản ghi do nguồn cấp. */
    boolean existsByDeviceIdAndSourceRef(Long deviceId, String sourceRef);

    Optional<TimeclockPunch> findByIdAndCompanyId(Long id, Long companyId);

    /** Có lượt đã ghi vào công của nhân viên trong khoảng [from, to] (trừ chính lượt đang xét) — để bỏ quẹt lặp. */
    @Query("""
        SELECT COUNT(p) > 0 FROM TimeclockPunch p
        WHERE p.employee.id = :employeeId AND p.status = com.bosskin.entity.timeclock.TimeclockPunch.Status.APPLIED
          AND p.id <> :selfId AND p.punchedAt BETWEEN :from AND :to
        """)
    boolean existsAppliedNear(@Param("employeeId") Long employeeId, @Param("selfId") Long selfId,
                              @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Mã chưa gán: số lượt và lần quẹt gần nhất, mới nhất trước. */
    @Query("""
        SELECT p.code, COUNT(p), MAX(p.punchedAt) FROM TimeclockPunch p
        WHERE p.company.id = :companyId AND p.status = com.bosskin.entity.timeclock.TimeclockPunch.Status.UNMAPPED
        GROUP BY p.code ORDER BY MAX(p.punchedAt) DESC
        """)
    List<Object[]> unmappedSummary(@Param("companyId") Long companyId);

    /** Id các lượt cần xử lý lại (theo thứ tự thời gian) của một mã. */
    @Query("""
        SELECT p.id FROM TimeclockPunch p
        WHERE p.company.id = :companyId AND p.code = :code AND p.status = com.bosskin.entity.timeclock.TimeclockPunch.Status.UNMAPPED
        ORDER BY p.punchedAt ASC, p.id ASC
        """)
    List<Long> findUnmappedIdsByCode(@Param("companyId") Long companyId, @Param("code") String code);

    /** Id các lượt bị từ chối / chưa gán trong khoảng, theo thứ tự thời gian — để xử lý lại. */
    @Query("""
        SELECT p.id FROM TimeclockPunch p
        WHERE p.company.id = :companyId AND p.status IN (com.bosskin.entity.timeclock.TimeclockPunch.Status.REJECTED,
              com.bosskin.entity.timeclock.TimeclockPunch.Status.UNMAPPED)
          AND p.punchedAt >= :from AND p.punchedAt < :to
        ORDER BY p.punchedAt ASC, p.id ASC
        """)
    List<Long> findRetryableIds(@Param("companyId") Long companyId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /**
     * Danh sách lượt quẹt. {@code all = true}: không giới hạn phòng ban (kể cả lượt chưa gán mã, chưa có nhân viên);
     * ngược lại chỉ lượt của nhân viên trong {@code deptIds}.
     */
    @Query(value = """
        SELECT p FROM TimeclockPunch p LEFT JOIN p.employee e LEFT JOIN e.department d
        WHERE p.company.id = :companyId AND p.punchedAt >= :from AND p.punchedAt < :to
          AND (:status IS NULL OR p.status = :status)
          AND (:deviceId IS NULL OR p.device.id = :deviceId)
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:all = true OR d.id IN :deptIds)
        ORDER BY p.punchedAt DESC, p.id DESC
        """,
        countQuery = """
        SELECT COUNT(p) FROM TimeclockPunch p LEFT JOIN p.employee e LEFT JOIN e.department d
        WHERE p.company.id = :companyId AND p.punchedAt >= :from AND p.punchedAt < :to
          AND (:status IS NULL OR p.status = :status)
          AND (:deviceId IS NULL OR p.device.id = :deviceId)
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:all = true OR d.id IN :deptIds)
        """)
    Page<TimeclockPunch> search(@Param("companyId") Long companyId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                @Param("status") TimeclockPunch.Status status, @Param("deviceId") Long deviceId,
                                @Param("employeeId") Long employeeId, @Param("all") boolean all,
                                @Param("deptIds") Collection<Long> deptIds, Pageable pageable);
}
