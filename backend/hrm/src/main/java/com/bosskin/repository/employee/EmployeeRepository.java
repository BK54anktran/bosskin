package com.bosskin.repository.employee;

import com.bosskin.entity.employee.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByIdAndCompanyId(Long id, Long companyId);
    List<Employee> findByCompanyId(Long companyId);
    boolean existsByEmailAndCompanyId(String email, Long companyId);
    boolean existsByEmployeeCodeAndCompanyId(String employeeCode, Long companyId);
    Optional<Employee> findByEmployeeCodeAndCompanyId(String employeeCode, Long companyId);
    long countByCompanyId(Long companyId);
    long countByCompanyIdAndDepartmentId(Long companyId, Long departmentId);
    /** Quân số hiện có (loại NV đã nghỉ việc INACTIVE) — dùng cho các số liệu Tổng quan. */
    long countByCompanyIdAndStatusNot(Long companyId, Employee.Status status);
    long countByCompanyIdAndDepartmentIdAndStatusNot(Long companyId, Long departmentId, Employee.Status status);

    /** D10: số NV theo phòng ban trong một câu (cây phòng ban trước đây nạp toàn bộ NV từng phòng). */
    /** Khoá dòng nhân viên tới hết giao dịch: nối tiếp các yêu cầu tạo phiếu lương cùng nhân viên (kiểm tra chồng ngày rồi mới ghi). */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e.id FROM Employee e WHERE e.id = :id")
    List<Long> lockById(@Param("id") Long id);

    @Query("SELECT e.department.id, COUNT(e) FROM Employee e WHERE e.company.id = :companyId GROUP BY e.department.id")
    List<Object[]> countByDepartment(@Param("companyId") Long companyId);
    long countByPositionIdAndCompanyId(Long positionId, Long companyId);
    long countByDepartmentId(Long departmentId);
    boolean existsByIdAndCompanyId(Long id, Long companyId);

    /** Số NV theo chức vụ trong công ty (DepartmentMembers.countByPosition). */
    @Query("SELECT e.position.id, COUNT(e) FROM Employee e WHERE e.company.id = :companyId AND e.position IS NOT NULL GROUP BY e.position.id")
    List<Object[]> countByPosition(@Param("companyId") Long companyId);

    /** Nhân viên kèm phòng ban (AccountDirectory): một truy vấn, không N+1. */
    @Query("SELECT e FROM Employee e JOIN FETCH e.department WHERE e.id IN :ids")
    List<Employee> findAllByIdInFetchDepartment(@Param("ids") Collection<Long> ids);

    @Query("SELECT e FROM Employee e JOIN FETCH e.department WHERE e.id = :id AND e.company.id = :companyId")
    Optional<Employee> findByIdAndCompanyIdFetchDepartment(@Param("id") Long id, @Param("companyId") Long companyId);

    /** (id tài khoản, họ tên nhân viên gắn tài khoản) cho các tài khoản đã gắn nhân viên. */
    @Query("SELECT u.id, e.fullName FROM User u JOIN Employee e ON e.id = u.employeeId WHERE u.id IN :userIds")
    List<Object[]> fullNamesByUserIds(@Param("userIds") Collection<Long> userIds);
    long countBySalaryGradeId(Long salaryGradeId);

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        LEFT JOIN FETCH e.position p
        WHERE e.company.id = :companyId
        ORDER BY e.fullName
        """)
    List<Employee> findAllByCompanyIdFetchDepartment(@Param("companyId") Long companyId);

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        LEFT JOIN FETCH e.position p
        WHERE e.company.id = :companyId
          AND d.id IN :deptIds
        ORDER BY e.fullName
        """)
    List<Employee> findAllByCompanyIdAndDepartmentIdInFetchDepartment(
        @Param("companyId") Long companyId,
        @Param("deptIds") Collection<Long> deptIds
    );

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department
        LEFT JOIN FETCH e.position
        WHERE e.id = (SELECT u.employeeId FROM User u WHERE u.id = :userId)
        """)
    Optional<Employee> findByUserIdFetch(@Param("userId") Long userId);

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        LEFT JOIN FETCH e.position p
        WHERE e.company.id = :companyId
          AND (:search IS NULL
               OR e.fullName LIKE CONCAT('%',:search,'%')
               OR e.email    LIKE CONCAT('%',:search,'%')
               OR e.employeeCode LIKE CONCAT('%',:search,'%'))
          AND (:departmentId IS NULL OR d.id = :departmentId)
          AND (:status IS NULL OR e.status = :status)
        """)
    Page<Employee> findAllWithFilters(
        @Param("companyId")    Long companyId,
        @Param("search")       String search,
        @Param("departmentId") Long departmentId,
        @Param("status")       Employee.Status status,
        Pageable pageable
    );

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        LEFT JOIN FETCH e.position p
        WHERE e.company.id = :companyId
          AND d.id IN :deptIds
          AND (:search IS NULL
               OR e.fullName LIKE CONCAT('%',:search,'%')
               OR e.email    LIKE CONCAT('%',:search,'%')
               OR e.employeeCode LIKE CONCAT('%',:search,'%'))
          AND (:status IS NULL OR e.status = :status)
        """)
    Page<Employee> findAllWithDeptScope(
        @Param("companyId") Long companyId,
        @Param("deptIds")   Collection<Long> deptIds,
        @Param("search")    String search,
        @Param("status")    Employee.Status status,
        Pageable pageable
    );

    // ── Dashboard KPI queries ─────────────────────────────────────────────────

    @Query("""
        SELECT COUNT(e) FROM Employee e
        WHERE e.company.id = :companyId
          AND e.joinDate BETWEEN :from AND :to
          AND (:deptId IS NULL OR e.department.id = :deptId)
        """)
    long countJoinedBetween(@Param("companyId") Long companyId,
                             @Param("from") LocalDate from,
                             @Param("to") LocalDate to,
                             @Param("deptId") Long deptId);

    @Query(value = """
        SELECT COUNT(*) FROM employees
        WHERE company_id = :companyId
          AND deleted = 0
          AND leave_date BETWEEN :from AND :to
          AND (:deptId IS NULL OR department_id = :deptId)
        """, nativeQuery = true)
    long countResignedBetween(@Param("companyId") Long companyId,
                               @Param("from") LocalDate from,
                               @Param("to") LocalDate to,
                               @Param("deptId") Long deptId);

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        WHERE e.company.id = :companyId
          AND e.salaryGrade IS NULL
          AND e.status = com.bosskin.entity.employee.Employee.Status.ACTIVE
          AND (:deptId IS NULL OR d.id = :deptId)
        ORDER BY e.fullName
        """)
    List<Employee> findActiveMissingSalaryGrade(@Param("companyId") Long companyId,
                                                @Param("deptId") Long deptId);

    /** Nhân viên đang làm không có hợp đồng nào đang hiệu lực (nháp / đã chấm dứt không tính). */
    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        WHERE e.company.id = :companyId
          AND e.status = com.bosskin.entity.employee.Employee.Status.ACTIVE
          AND NOT EXISTS (SELECT 1 FROM LaborContract c WHERE c.employee.id = e.id AND c.deleted = false
                          AND c.status = com.bosskin.entity.contract.LaborContract.Status.ACTIVE)
          AND (:deptId IS NULL OR d.id = :deptId)
        ORDER BY e.fullName
        """)
    List<Employee> findActiveWithoutActiveContract(@Param("companyId") Long companyId,
                                                   @Param("deptId") Long deptId);

    /** Bước K — gỡ quản lý trực tiếp của cấp dưới khi quản lý nghỉ / bị xoá. */
    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "UPDATE employees SET manager_id = NULL WHERE manager_id = :managerId AND deleted = 0", nativeQuery = true)
    int clearManager(@Param("managerId") Long managerId);

    /** Bước K — cấp dưới trực tiếp đang làm. */
    boolean existsByManagerIdAndStatusNot(Long managerId, Employee.Status status);

    @Query("SELECT e FROM Employee e JOIN FETCH e.department WHERE e.manager.id = :managerId AND e.status <> com.bosskin.entity.employee.Employee.Status.INACTIVE")
    List<Employee> findDirectReports(@Param("managerId") Long managerId);

    /** Nhân viên theo mã trên máy chấm công (V59). */
    java.util.Optional<Employee> findByCompanyIdAndTimeclockCode(Long companyId, String timeclockCode);

    boolean existsByCompanyIdAndTimeclockCodeAndIdNot(Long companyId, String timeclockCode, Long id);

    boolean existsByCompanyIdAndTimeclockCode(Long companyId, String timeclockCode);
}
