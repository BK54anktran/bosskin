package com.bosskin.repository.shift;

import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.shift.WorkShift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface ShiftAssignmentRepository extends JpaRepository<ShiftAssignment, Long> {

    List<ShiftAssignment> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);

    /** Phân ca của nhân viên đang làm do một quản lý trực tiếp, trong khoảng ngày — nguồn cho báo vắng (V41) / quên check-out (V42); việc nền tự lọc theo cột "đã báo". */
    @Query("""
        SELECT a FROM ShiftAssignment a
        LEFT JOIN FETCH a.shift
        JOIN FETCH a.employee e
        WHERE e.manager.id = :managerEmployeeId
          AND e.status = com.bosskin.entity.employee.Employee.Status.ACTIVE
          AND a.workDate BETWEEN :from AND :to
        ORDER BY a.workDate, a.id
        """)
    List<ShiftAssignment> findManagedAssignments(
        @org.springframework.data.repository.query.Param("managerEmployeeId") Long managerEmployeeId,
        @org.springframework.data.repository.query.Param("from") LocalDate from,
        @org.springframework.data.repository.query.Param("to") LocalDate to
    );

    /** Chiếm quyền báo vắng cho phân ca: chỉ MỘT lần gọi (một instance) nhận 1, các lần sau nhận 0 (V41). */
    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("UPDATE ShiftAssignment a SET a.absentAlertSentAt = :at WHERE a.id = :id AND a.absentAlertSentAt IS NULL")
    int claimAbsentAlert(
        @org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at
    );

    /**
     * Chiếm lượt nhắc trước giờ vào ca (cột {@code reminder_sent_at}) — chỉ MỘT bản API chiếm được (trả 1).
     * Chạy trong giao dịch riêng, commit ngay để bản khác thấy dấu ngay cả khi giao dịch ngoài còn dài.
     */
    @Modifying
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @Query("UPDATE ShiftAssignment a SET a.reminderSentAt = :at WHERE a.id = :id AND a.reminderSentAt IS NULL")
    int claimShiftReminder(
        @org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at
    );

    /** Như {@link #claimShiftReminder} cho nhắc check-in ({@code check_in_notif_sent_at}). */
    @Modifying
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @Query("UPDATE ShiftAssignment a SET a.checkInNotifSentAt = :at WHERE a.id = :id AND a.checkInNotifSentAt IS NULL")
    int claimCheckInNotif(
        @org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at
    );

    /** Như {@link #claimShiftReminder} cho nhắc check-out ({@code check_out_notif_sent_at}). */
    @Modifying
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @Query("UPDATE ShiftAssignment a SET a.checkOutNotifSentAt = :at WHERE a.id = :id AND a.checkOutNotifSentAt IS NULL")
    int claimCheckOutNotif(
        @org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at
    );

    /** Như {@link #claimAbsentAlert} nhưng cho báo quên check-out (V42), cột đánh dấu riêng. */
    @Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query("UPDATE ShiftAssignment a SET a.missedCheckoutAlertSentAt = :at WHERE a.id = :id AND a.missedCheckoutAlertSentAt IS NULL")
    int claimMissedCheckoutAlert(
        @org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at
    );

    @Query(value = """
        SELECT *
        FROM shift_assignments
        WHERE employee_id = :employeeId
          AND work_date = :workDate
        ORDER BY id DESC
        """, nativeQuery = true)
    List<ShiftAssignment> findAllByEmployeeIdAndWorkDateIncludingDeleted(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("workDate") LocalDate workDate
    );

    @Modifying
    @Query(value = """
        UPDATE shift_assignments
        SET deleted = TRUE
        WHERE id = :id
        """, nativeQuery = true)
    int softDeleteById(@org.springframework.data.repository.query.Param("id") Long id);

    @Modifying
    @Query(value = """
        UPDATE shift_assignments
        SET deleted = TRUE
        WHERE employee_id = :employeeId
          AND work_date = :workDate
          AND deleted = FALSE
        """, nativeQuery = true)
    int softDeleteByEmployeeIdAndWorkDate(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("workDate") LocalDate workDate
    );

    @Query("""
        SELECT a FROM ShiftAssignment a
        LEFT JOIN FETCH a.shift
        WHERE a.employee.id = :employeeId
          AND a.workDate = :workDate
        ORDER BY a.id
        """)
    List<ShiftAssignment> findByEmployeeIdAndWorkDateWithShift(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("workDate") LocalDate workDate
    );

    @Query("""
        SELECT a FROM ShiftAssignment a
        LEFT JOIN FETCH a.shift
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE e.company.id = :companyId
          AND a.workDate BETWEEN :from AND :to
        ORDER BY a.workDate, e.fullName
        """)
    List<ShiftAssignment> findByCompanyAndDateRange(Long companyId, LocalDate from, LocalDate to);

    /** Báo cáo địa điểm làm việc (V35): gồm cả nhân viên chưa có phòng ban và phân ca chưa gắn địa điểm. */
    @Query("""
        SELECT a FROM ShiftAssignment a
        LEFT JOIN FETCH a.shift
        LEFT JOIN FETCH a.workLocation
        JOIN FETCH a.employee e
        LEFT JOIN FETCH e.department
        WHERE e.company.id = :companyId
          AND a.workDate BETWEEN :from AND :to
        ORDER BY a.workDate, e.fullName
        """)
    List<ShiftAssignment> findForLocationReport(Long companyId, LocalDate from, LocalDate to);

    @Query("""
        SELECT a FROM ShiftAssignment a
        LEFT JOIN FETCH a.shift
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE e.company.id = :companyId
          AND a.workDate = :date
        ORDER BY e.fullName, a.id
        """)
    List<ShiftAssignment> findByCompanyAndDate(
        @org.springframework.data.repository.query.Param("companyId") Long companyId,
        @org.springframework.data.repository.query.Param("date") LocalDate date
    );

    @Query("""
        SELECT a FROM ShiftAssignment a
        LEFT JOIN FETCH a.shift
        WHERE a.employee.id = :employeeId
          AND a.workDate BETWEEN :from AND :to
        ORDER BY a.workDate
        """)
    List<ShiftAssignment> findByEmployeeAndDateRange(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("from") LocalDate from,
        @org.springframework.data.repository.query.Param("to") LocalDate to
    );

    @Modifying
    @Query(value = """
        UPDATE shift_assignments
        SET deleted = TRUE
        WHERE employee_id IN (:empIds)
          AND work_date BETWEEN :from AND :to
          AND deleted = FALSE
        """, nativeQuery = true)
    int softDeleteByEmployeeIdsAndDateRange(
        @org.springframework.data.repository.query.Param("empIds") java.util.List<Long> empIds,
        @org.springframework.data.repository.query.Param("from") LocalDate from,
        @org.springframework.data.repository.query.Param("to") LocalDate to
    );

    @Query("""
        SELECT DISTINCT a.shift
        FROM ShiftAssignment a
        JOIN a.employee e
        WHERE e.id = :employeeId
          AND e.company.id = :companyId
          AND a.shift IS NOT NULL
          AND a.shift.active = true
        ORDER BY a.shift.name
        """)
    List<WorkShift> findDistinctActiveShiftsByEmployeeAndCompany(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("companyId") Long companyId
    );

    @Query("""
        SELECT a FROM ShiftAssignment a
        WHERE a.employee.id = :employeeId
          AND a.workDate = :workDate
          AND a.deleted = false
          AND a.reminderSentAt IS NULL
          AND (
            (a.customStartTime IS NOT NULL
              AND a.customStartTime > :now
              AND a.customStartTime <= :targetTime)
            OR (a.customStartTime IS NULL
              AND a.snapshotStartTime > :now
              AND a.snapshotStartTime <= :targetTime)
          )
        """)
    List<ShiftAssignment> findForReminder(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("workDate") LocalDate workDate,
        @org.springframework.data.repository.query.Param("now") LocalTime now,
        @org.springframework.data.repository.query.Param("targetTime") LocalTime targetTime
    );

    /**
     * Ca có giờ bắt đầu hiệu lực = targetStart và chưa gửi thông báo check-in.
     * Scheduler dùng targetStart = now + checkInOutNotifMinutes.
     */
    @Query("""
        SELECT a FROM ShiftAssignment a
        WHERE a.employee.id = :employeeId
          AND a.workDate = :workDate
          AND a.deleted = false
          AND a.checkInNotifSentAt IS NULL
          AND (
            (a.customStartTime IS NOT NULL AND a.customStartTime = :targetStart)
            OR (a.customStartTime IS NULL AND a.snapshotStartTime = :targetStart)
          )
        """)
    List<ShiftAssignment> findForCheckInNotif(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("workDate") LocalDate workDate,
        @org.springframework.data.repository.query.Param("targetStart") LocalTime targetStart
    );

    /**
     * Ca có giờ kết thúc hiệu lực = targetEnd và chưa gửi thông báo check-out.
     * Scheduler dùng targetEnd = now - checkInOutNotifMinutes.
     */
    @Query("""
        SELECT a FROM ShiftAssignment a
        WHERE a.employee.id = :employeeId
          AND a.workDate = :workDate
          AND a.deleted = false
          AND a.checkOutNotifSentAt IS NULL
          AND (
            (a.customEndTime IS NOT NULL AND a.customEndTime = :targetEnd)
            OR (a.customEndTime IS NULL AND a.snapshotEndTime IS NOT NULL AND a.snapshotEndTime = :targetEnd)
          )
        """)
    List<ShiftAssignment> findForCheckOutNotif(
        @org.springframework.data.repository.query.Param("employeeId") Long employeeId,
        @org.springframework.data.repository.query.Param("workDate") LocalDate workDate,
        @org.springframework.data.repository.query.Param("targetEnd") LocalTime targetEnd
    );


    /** Phân ca của một ca mẫu từ ngày {@code from} trở đi (để cập nhật snapshot khi sửa ca). */
    List<ShiftAssignment> findByShift_IdAndWorkDateGreaterThanEqual(Long shiftId, LocalDate from);
}
