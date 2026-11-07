package com.bosskin.core;

import java.util.Map;

/**
 * Điểm mở rộng "ai thuộc phòng ban / chức vụ nào": lõi quản lý cây phòng ban và chức vụ nhưng không biết thành viên là nhân viên;
 * module cài đặt (nhân sự) trả số liệu và kiểm tra người tồn tại.
 */
public interface DepartmentMembers {

    /** Số thành viên của từng phòng ban trong công ty (khoá = id phòng ban; phòng không có thành viên có thể vắng mặt). */
    Map<Long, Long> countByDepartment(Long companyId);

    /** Số thành viên của một phòng ban. */
    long countIn(Long departmentId);

    /** Số thành viên của từng chức vụ trong công ty (khoá = id chức vụ). */
    Map<Long, Long> countByPosition(Long companyId);

    /** Số thành viên giữ một chức vụ. */
    long countInPosition(Long positionId, Long companyId);

    /** Tổng số thành viên của công ty. */
    long countInCompany(Long companyId);

    /** Họ tên người {@code personId}; null nếu không có. */
    String nameOf(Long personId);

    /** Người {@code personId} có thuộc công ty {@code companyId} không (kiểm quản lý phòng ban hợp lệ). */
    boolean existsPerson(Long personId, Long companyId);
}
