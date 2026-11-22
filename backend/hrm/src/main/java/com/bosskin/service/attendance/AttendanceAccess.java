package com.bosskin.service.attendance;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalTime;
import java.util.Set;
import com.bosskin.service.company.DeptScopeService;

/** Truy cập "người gọi" và kiểm phạm vi dùng chung cho các service Chấm công (quyền chức năng vẫn kiểm ở controller). */
@Component
@RequiredArgsConstructor
public class AttendanceAccess {

    private final EmployeeRepository employeeRepository;
    private final CompanyRepository companyRepository;
    private final DeptScopeService deptScopeService;

    /** Khoảng giờ "ngày" của công ty (chế độ ngày / đêm): [bắt đầu, kết thúc]; tắt chế độ → cả ngày 00:00–23:59. */
    public record DayWindow(LocalTime start, LocalTime end) {}

    public DayWindow dayWindow(Company company) {
        var s = com.bosskin.core.HrmCompany.of(company);
        if (s.isAttendanceDayNightMode()) {
            return new DayWindow(s.getDayStartTime() != null ? s.getDayStartTime() : LocalTime.of(6, 0),
                s.getDayEndTime() != null ? s.getDayEndTime() : LocalTime.of(22, 0));
        }
        return new DayWindow(LocalTime.MIDNIGHT, LocalTime.of(23, 59));
    }

    public Employee getSelfEmployee(User user) {
        if (user == null || user.getEmployeeId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.user.employee_not_linked");
        }
        return employeeRepository.findById(user.getEmployeeId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
    }

    public Company getSelfCompany(User user) {
        if (user == null || user.getCompany() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.auth.invalid_session");
        }
        return companyRepository.findById(user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
    }

    /**
     * Người duyệt/bỏ duyệt công (A1): có quyền ATTENDANCE_APPROVE (kiểm ở endpoint),
     * nhân viên nằm trong phạm vi xem, và không phải công của chính mình.
     */
    public void requireCanApprove(User user, Employee employee) {
        requireViewScope(user, employee.getDepartment().getId());
        requireNotOwnAttendance(user, employee);
    }

    public void requireNotOwnAttendance(User user, Employee employee) {
        if (user.getEmployeeId() != null && user.getEmployeeId().equals(employee.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.cannot_approve_own");
        }
    }

    public void requireViewScope(User user, Long deptId) {
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        if (!scope.isEmpty() && !scope.contains(deptId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }
}
