package com.bosskin.repository.attendance;

import com.bosskin.entity.attendance.Attendance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    @Query("SELECT a FROM Attendance a JOIN a.employee e WHERE a.id = :id AND e.company.id = :companyId AND a.deleted = false")
    java.util.Optional<Attendance> findByIdAndCompanyId(
        @org.springframework.data.repository.query.Param("id") Long id,
        @org.springframework.data.repository.query.Param("companyId") Long companyId
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE e.id = :employeeId AND a.date = :date AND a.deleted = false
        ORDER BY a.id
        """)
    List<Attendance> findByEmployeeIdAndDate(
        @Param("employeeId") Long employeeId,
        @Param("date") LocalDate date
    );

    boolean existsByShiftAssignment_Id(Long shiftAssignmentId);

    /** Các dòng công (chưa xoá) của một phân ca — dùng xét "đã check-in chưa" (V41). */
    @Query("SELECT a FROM Attendance a WHERE a.shiftAssignment.id = :shiftAssignmentId AND a.deleted = false")
    List<Attendance> findLiveByShiftAssignmentId(@Param("shiftAssignmentId") Long shiftAssignmentId);

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE e.id = :employeeId AND a.date = :date AND a.deleted = false
          AND (:shiftAssignmentId IS NULL AND a.shiftAssignment IS NULL
               OR a.shiftAssignment.id = :shiftAssignmentId)
        """)
    Optional<Attendance> findByEmployeeIdAndDateAndShift(
        @Param("employeeId") Long employeeId,
        @Param("date") LocalDate date,
        @Param("shiftAssignmentId") Long shiftAssignmentId
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE e.company.id = :companyId
          AND a.date = :date AND a.deleted = false
        ORDER BY e.fullName, a.id
        """)
    List<Attendance> findByCompanyAndDate(
        @Param("companyId") Long companyId,
        @Param("date") LocalDate date
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE e.company.id = :companyId
          AND a.date = :date AND a.deleted = false
          AND (:departmentId IS NULL OR e.department.id = :departmentId)
        ORDER BY e.fullName, a.id
        """)
    List<Attendance> findByCompanyAndDateAndDept(
        @Param("companyId") Long companyId,
        @Param("date") LocalDate date,
        @Param("departmentId") Long departmentId
    );

    @Query(value = """
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE YEAR(a.date) = :year AND MONTH(a.date) = :month
          AND e.company.id = :companyId
          AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:departmentId IS NULL OR e.department.id = :departmentId)
        ORDER BY a.date DESC
        """,
        countQuery = """
        SELECT COUNT(a) FROM Attendance a
        JOIN a.employee e
        WHERE YEAR(a.date) = :year AND MONTH(a.date) = :month
          AND e.company.id = :companyId
          AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:departmentId IS NULL OR e.department.id = :departmentId)
        """)
    Page<Attendance> findByMonthWithFilters(
        @Param("year") int year,
        @Param("month") int month,
        @Param("companyId") Long companyId,
        @Param("employeeId") Long employeeId,
        @Param("departmentId") Long departmentId,
        Pageable pageable
    );

    @Query(value = """
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE YEAR(a.date) = :year AND MONTH(a.date) = :month
          AND e.company.id = :companyId
          AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND e.department.id IN :deptIds
        ORDER BY a.date DESC
        """,
        countQuery = """
        SELECT COUNT(a) FROM Attendance a
        JOIN a.employee e
        WHERE YEAR(a.date) = :year AND MONTH(a.date) = :month
          AND e.company.id = :companyId
          AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND e.department.id IN :deptIds
        """)
    Page<Attendance> findByMonthWithDeptScope(
        @Param("year") int year,
        @Param("month") int month,
        @Param("companyId") Long companyId,
        @Param("employeeId") Long employeeId,
        @Param("deptIds") Collection<Long> deptIds,
        Pageable pageable
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE a.employee.id = :employeeId
          AND a.date BETWEEN :from AND :to
          AND a.deleted = false
        ORDER BY a.date, a.id
        """)
    List<Attendance> findByEmployeeAndDateRange(
        @Param("employeeId") Long employeeId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE a.employee.id = :employeeId
          AND a.date BETWEEN :from AND :to
          AND a.approved = true AND a.deleted = false
        ORDER BY a.date, a.id
        """)
    List<Attendance> findApprovedByEmployeeAndDateRange(
        @Param("employeeId") Long employeeId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to
    );


    @Query("""
        SELECT a FROM Attendance a
        WHERE a.employee.id = :employeeId
          AND YEAR(a.date) = :year AND MONTH(a.date) = :month
          AND a.deleted = false
        ORDER BY a.date, a.id
        """)
    List<Attendance> findByEmployeeAndMonth(
        @Param("employeeId") Long employeeId,
        @Param("year") int year,
        @Param("month") int month
    );

    @Query("""
        SELECT COUNT(a) FROM Attendance a
        WHERE a.employee.id = :employeeId
          AND YEAR(a.date) = :year AND MONTH(a.date) = :month
          AND a.status = :status AND a.deleted = false
        """)
    long countByStatusAndMonth(
        @Param("employeeId") Long employeeId,
        @Param("year") int year,
        @Param("month") int month,
        @Param("status") Attendance.Status status
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        LEFT JOIN FETCH e.salaryGrade sg
        WHERE e.company.id = :companyId
          AND a.date BETWEEN :from AND :to
          AND a.deleted = false
        ORDER BY e.fullName, a.date
        """)
    List<Attendance> findByCompanyAndDateRange(
        @Param("companyId") Long companyId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to
    );

    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        LEFT JOIN FETCH e.salaryGrade sg
        WHERE e.company.id = :companyId
          AND a.date BETWEEN :from AND :to
          AND a.deleted = false
          AND (:departmentId IS NULL OR e.department.id = :departmentId)
        ORDER BY e.fullName, a.date
        """)
    List<Attendance> findByCompanyAndDateRangeAndDept(
        @Param("companyId") Long companyId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("departmentId") Long departmentId
    );

    @Query(value = """
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId
          AND a.approved = true AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:departmentId IS NULL OR e.department.id = :departmentId)
        ORDER BY a.date DESC
        """,
        countQuery = """
        SELECT COUNT(a) FROM Attendance a
        JOIN a.employee e
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId
          AND a.approved = true AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:departmentId IS NULL OR e.department.id = :departmentId)
        """)
    Page<Attendance> findByPeriodWithFilters(
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("companyId") Long companyId,
        @Param("employeeId") Long employeeId,
        @Param("departmentId") Long departmentId,
        Pageable pageable
    );

    @Query(value = """
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId
          AND a.approved = true AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND e.department.id IN :deptIds
        ORDER BY a.date DESC
        """,
        countQuery = """
        SELECT COUNT(a) FROM Attendance a
        JOIN a.employee e
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId
          AND a.approved = true AND a.deleted = false
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND e.department.id IN :deptIds
        """)
    Page<Attendance> findByPeriodWithDeptScope(
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("companyId") Long companyId,
        @Param("employeeId") Long employeeId,
        @Param("deptIds") Collection<Long> deptIds,
        Pageable pageable
    );

    /** Danh sách ghi chú lúc chấm (V37): dòng công có ghi chú vào hoặc ra; {@code kw} rỗng = không lọc, khác rỗng = "%chữ thường%". */
    @Query(value = """
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId AND a.deleted = false
          AND (COALESCE(a.checkInNote, '') <> '' OR COALESCE(a.checkOutNote, '') <> '')
          AND (:status = 'ALL'
               OR (:status = 'OPEN' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote))))
               OR (:status = 'DONE' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote)))))
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:kw = '' OR LOWER(e.fullName) LIKE :kw OR LOWER(e.employeeCode) LIKE :kw)
        ORDER BY a.date DESC, a.id DESC
        """,
        countQuery = """
        SELECT COUNT(a) FROM Attendance a
        JOIN a.employee e
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId AND a.deleted = false
          AND (COALESCE(a.checkInNote, '') <> '' OR COALESCE(a.checkOutNote, '') <> '')
          AND (:status = 'ALL'
               OR (:status = 'OPEN' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote))))
               OR (:status = 'DONE' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote)))))
          AND (:employeeId IS NULL OR e.id = :employeeId)
          AND (:kw = '' OR LOWER(e.fullName) LIKE :kw OR LOWER(e.employeeCode) LIKE :kw)
        """)
    Page<Attendance> findPunchNotes(
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("companyId") Long companyId,
        @Param("employeeId") Long employeeId,
        @Param("kw") String kw,
        @Param("status") String status,
        Pageable pageable
    );

    @Query(value = """
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId AND a.deleted = false
          AND (COALESCE(a.checkInNote, '') <> '' OR COALESCE(a.checkOutNote, '') <> '')
          AND (:status = 'ALL'
               OR (:status = 'OPEN' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote))))
               OR (:status = 'DONE' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote)))))
          AND e.department.id IN :deptIds
          AND (:kw = '' OR LOWER(e.fullName) LIKE :kw OR LOWER(e.employeeCode) LIKE :kw)
        ORDER BY a.date DESC, a.id DESC
        """,
        countQuery = """
        SELECT COUNT(a) FROM Attendance a
        JOIN a.employee e
        WHERE a.date BETWEEN :from AND :to
          AND e.company.id = :companyId AND a.deleted = false
          AND (COALESCE(a.checkInNote, '') <> '' OR COALESCE(a.checkOutNote, '') <> '')
          AND (:status = 'ALL'
               OR (:status = 'OPEN' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND NOT EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote))))
               OR (:status = 'DONE' AND (
                    (COALESCE(a.checkInNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_IN AND h.noteSnapshot = a.checkInNote))
                 OR (COALESCE(a.checkOutNote, '') <> '' AND EXISTS (SELECT 1 FROM com.bosskin.entity.attendance.AttendanceNoteHandling h WHERE h.attendanceId = a.id AND h.kind = com.bosskin.entity.attendance.AttendanceNoteHandling.Kind.CHECK_OUT AND h.noteSnapshot = a.checkOutNote)))))
          AND e.department.id IN :deptIds
          AND (:kw = '' OR LOWER(e.fullName) LIKE :kw OR LOWER(e.employeeCode) LIKE :kw)
        """)
    Page<Attendance> findPunchNotesWithDeptScope(
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("companyId") Long companyId,
        @Param("deptIds") Collection<Long> deptIds,
        @Param("kw") String kw,
        @Param("status") String status,
        Pageable pageable
    );

    // Top nhân viên đi muộn — trả về [employeeId, employeeCode, fullName, deptName, lateCount]
    @Query("""
        SELECT e.id, e.employeeCode, e.fullName,
               COALESCE(d.name, ''),
               COUNT(DISTINCT a.date) as lateCount
        FROM Attendance a
        JOIN a.employee e
        LEFT JOIN e.department d
        WHERE e.company.id = :companyId
          AND a.date BETWEEN :from AND :to
          AND a.deleted = false
          AND a.approved = true
          AND e.status <> com.bosskin.entity.employee.Employee.Status.INACTIVE
          AND a.status = com.bosskin.entity.attendance.Attendance.Status.LATE
          AND (:departmentId IS NULL OR d.id = :departmentId)
        GROUP BY e.id, e.employeeCode, e.fullName, d.name
        ORDER BY lateCount DESC
        """)
    List<Object[]> findTopLateEmployees(
        @Param("companyId") Long companyId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("departmentId") Long departmentId,
        Pageable pageable
    );

    // Nhân viên đã check-in hôm nay nhưng chưa check-out (risk: missing checkout)
    @Query("""
        SELECT a FROM Attendance a
        JOIN FETCH a.employee e
        JOIN FETCH e.department d
        WHERE e.company.id = :companyId
          AND a.date = :date
          AND a.checkIn IS NOT NULL
          AND a.checkOut IS NULL
          AND a.overrideCheckOutAt IS NULL
          AND a.deleted = false
          AND (:deptId IS NULL OR d.id = :deptId)
        ORDER BY a.checkIn
        """)
    List<Attendance> findMissingCheckout(@Param("companyId") Long companyId,
                                          @Param("date") LocalDate date,
                                          @Param("deptId") Long deptId);

    // Thống kê chấm công theo ngày — [date, presentCount, lateCount, absentCount, totalActualHours]
    @Query("""
        SELECT a.date,
               SUM(CASE WHEN a.status = com.bosskin.entity.attendance.Attendance.Status.PRESENT THEN 1 ELSE 0 END),
               SUM(CASE WHEN a.status = com.bosskin.entity.attendance.Attendance.Status.LATE    THEN 1 ELSE 0 END),
               SUM(CASE WHEN a.status = com.bosskin.entity.attendance.Attendance.Status.ABSENT  THEN 1 ELSE 0 END),
               COALESCE(SUM(a.snapActualHours), 0)
        FROM Attendance a
        JOIN a.employee e
        LEFT JOIN e.department d
        WHERE e.company.id = :companyId
          AND a.date BETWEEN :from AND :to
          AND a.deleted = false
          AND (:departmentId IS NULL OR d.id = :departmentId)
        GROUP BY a.date
        ORDER BY a.date
        """)
    List<Object[]> findDailyAttendanceSummary(
        @Param("companyId") Long companyId,
        @Param("from") LocalDate from,
        @Param("to") LocalDate to,
        @Param("departmentId") Long departmentId
    );

    /** Lượt tự chấm vào có toạ độ mà chưa đánh dấu địa điểm đã lưu: [id, vĩ độ, kinh độ] (bù địa điểm thêm sau). */
    @Query("""
        SELECT a.id, a.checkInLatitude, a.checkInLongitude FROM Attendance a JOIN a.employee e LEFT JOIN a.checkInLocation loc
        WHERE e.company.id = :companyId AND a.deleted = false AND a.date BETWEEN :from AND :to
          AND loc.id IS NULL AND a.checkInLatitude IS NOT NULL AND a.checkInLongitude IS NOT NULL
        """)
    List<Object[]> findUnmarkedCheckIns(@Param("companyId") Long companyId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
        SELECT a.id, a.checkOutLatitude, a.checkOutLongitude FROM Attendance a JOIN a.employee e LEFT JOIN a.checkOutLocation loc
        WHERE e.company.id = :companyId AND a.deleted = false AND a.date BETWEEN :from AND :to
          AND loc.id IS NULL AND a.checkOutLatitude IS NOT NULL AND a.checkOutLongitude IS NOT NULL
        """)
    List<Object[]> findUnmarkedCheckOuts(@Param("companyId") Long companyId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** SQL gốc: địa điểm có xoá mềm nên JPQL UPDATE bị Hibernate nối sai bảng; chỉ điền ô đang trống. */
    @Modifying
    @Query(nativeQuery = true, value = "UPDATE attendances SET check_in_location_id = :locId WHERE id IN (:ids) AND check_in_location_id IS NULL")
    int markCheckInLocation(@Param("locId") Long locId, @Param("ids") Collection<Long> ids);

    /** SQL gốc: địa điểm có xoá mềm nên JPQL UPDATE bị Hibernate nối sai bảng; chỉ điền ô đang trống. */
    @Modifying
    @Query(nativeQuery = true, value = "UPDATE attendances SET check_out_location_id = :locId WHERE id IN (:ids) AND check_out_location_id IS NULL")
    int markCheckOutLocation(@Param("locId") Long locId, @Param("ids") Collection<Long> ids);

    /** Bỏ dấu địa điểm đã lưu khỏi các lượt chấm khi địa điểm bị xoá (lượt chấm coi như chưa gán địa điểm, màn hình hiện lại toạ độ). SQL gốc: địa điểm có xoá mềm nên JPQL bị nối sai bảng. */
    @Modifying
    @Query(nativeQuery = true, value = "UPDATE attendances SET check_in_location_id = NULL WHERE check_in_location_id = :locId")
    int clearCheckInLocation(@Param("locId") Long locId);

    @Modifying
    @Query(nativeQuery = true, value = "UPDATE attendances SET check_out_location_id = NULL WHERE check_out_location_id = :locId")
    int clearCheckOutLocation(@Param("locId") Long locId);
}
