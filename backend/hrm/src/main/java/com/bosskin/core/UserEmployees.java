package com.bosskin.core;

import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.employee.EmployeeRepository;
import org.springframework.stereotype.Component;

/**
 * Nhân viên gắn với một tài khoản. Lõi chỉ giữ {@code users.employee_id} (một số); nhân sự tra ra nhân viên ở đây
 * (đi qua bộ nhớ đệm của phiên JPA đang mở nên một yêu cầu không tra hai lần).
 */
@Component
public class UserEmployees {

    private static volatile EmployeeRepository repo;

    public UserEmployees(EmployeeRepository employeeRepository) { repo = employeeRepository; }

    /** Nhân viên của tài khoản; null nếu tài khoản không gắn nhân viên (admin công ty, system admin đăng nhập thay) hoặc nhân viên đã bị xoá. */
    public static Employee of(User user) {
        if (user == null || user.getEmployeeId() == null) return null;
        EmployeeRepository r = repo;
        return r == null ? null : r.findById(user.getEmployeeId()).orElse(null);
    }

    /** Họ tên nhân viên của tài khoản; null nếu không có. */
    public static String fullNameOf(User user) {
        Employee e = of(user);
        return e == null ? null : e.getFullName();
    }

    /** Họ tên nhân viên, không có thì email của tài khoản. */
    public static String nameOrEmail(User user) {
        String n = fullNameOf(user);
        return n != null ? n : user.getEmail();
    }
}
