package com.bosskin.service.workflow;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.DepartmentRepository;
import com.bosskin.repository.company.PositionRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.leave.LeaveTypeRepository;
import com.bosskin.repository.location.WorkLocationRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.bosskin.repository.shift.WorkShiftRepository;


import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.bosskin.service.company.DeptScopeService;

/**
 * Danh sách có sẵn của công ty để ô "Chọn một" của quy trình tự tạo lấy lựa chọn (thay vì gõ tay): phòng ban, chức vụ,
 * bậc lương, loại phép, ca làm, địa điểm làm việc. Chỉ trả id + tên, không trả số tiền hay thông tin nhạy cảm.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkflowSourceService {

    public static final String CUSTOM = "CUSTOM";
    public static final Set<String> SOURCES =
        Set.of("DEPARTMENT", "POSITION", "SALARY_GRADE", "LEAVE_TYPE", "WORK_SHIFT", "WORK_LOCATION");

    private final DepartmentRepository departments;
    private final PositionRepository positions;
    private final SalaryGradeRepository grades;
    private final LeaveTypeRepository leaveTypes;
    private final WorkShiftRepository shifts;
    private final WorkLocationRepository locations;
    private final EmployeeRepository employeeRepository;
    private final DeptScopeService deptScopeService;
    private final CompanyRepository companyRepository;

    /** id → tên, theo tên tăng dần; nguồn lạ → rỗng. */
    public Map<Long, String> load(Long companyId, String source) {
        Map<Long, String> out = new LinkedHashMap<>();
        switch (source == null ? "" : source) {
            case "DEPARTMENT" -> departments.findByCompanyIdOrderByLevelAscNameAsc(companyId).forEach(d -> out.put(d.getId(), d.getName()));
            case "POSITION" -> positions.findByCompanyId(companyId).forEach(p -> out.put(p.getId(), p.getName()));
            case "SALARY_GRADE" -> grades.findByCompanyId(companyId).forEach(g -> out.put(g.getId(), g.getName()));
            case "LEAVE_TYPE" -> leaveTypes.findByCompanyIdAndDeletedFalseOrderByNameAsc(companyId).stream()
                .filter(t -> t.isActive()).forEach(t -> out.put(t.getId(), t.getName()));
            case "WORK_SHIFT" -> shifts.findByCompanyIdAndActiveTrue(companyId).forEach(s -> out.put(s.getId(), s.getName()));
            case "WORK_LOCATION" -> {
                // Công ty tắt "Quản lý địa điểm" thì danh mục không còn dùng được
                if (companyRepository.findById(companyId).map(com.bosskin.core.HrmCompany::workLocationsActive).orElse(false)) {
                    locations.findByCompanyIdAndActiveTrueAndDirectEntryFalseOrderByNameAsc(companyId).forEach(l -> out.put(l.getId(), l.getName()));
                }
            }
            default -> { }
        }
        return sortByName(out);
    }

    public List<Map<String, Object>> options(User user, String source) {
        List<Map<String, Object>> list = new ArrayList<>();
        Map<Long, String> m = "EMPLOYEE".equals(source) ? employees(user) : load(user.getCompanyId(), source);
        m.forEach((id, name) -> list.add(Map.of("id", id, "name", name)));
        return list;
    }

    /**
     * Nhân viên đang làm mà người dùng được chọn ở ô "Nhân viên": có EMPLOYEE_VIEW → theo phạm vi phòng ban của quyền đó;
     * luôn gồm chính mình và cấp dưới trực tiếp (kể cả khi không có quyền xem nhân viên).
     */
    public Map<Long, String> employees(User user) {
        Map<Long, String> out = new LinkedHashMap<>();
        for (Employee e : visibleEmployees(user)) {
            out.put(e.getId(), e.getFullName() + " · " + e.getEmployeeCode()
                + (e.getDepartment() != null ? " · " + e.getDepartment().getName() : ""));
        }
        return sortByName(out);
    }

    /** Người dùng có được chọn nhân viên này không (cùng luật với {@link #visibleEmployees}); nhân viên đã nghỉ thì không. */
    public boolean canPick(User user, Employee e) {
        if (e == null || e.getStatus() == Employee.Status.INACTIVE) return false;
        Set<Long> scope = user.hasPermission("EMPLOYEE_VIEW") ? deptScopeService.resolvedScopes(user.getId(), "EMPLOYEE_VIEW") : null;
        Long my = user.getEmployeeId();
        boolean mine = e.getId().equals(my) || (e.getManager() != null && e.getManager().getId().equals(my));
        boolean viewable = scope != null && (scope.isEmpty() || (e.getDepartment() != null && scope.contains(e.getDepartment().getId())));
        return mine || viewable;
    }

    /** Cùng luật với {@link #employees}: danh sách nhân viên (đối tượng) người dùng được chọn, chưa sắp xếp. */
    public List<Employee> visibleEmployees(User user) {
        Long companyId = user.getCompanyId();
        Set<Long> scope = user.hasPermission("EMPLOYEE_VIEW") ? deptScopeService.resolvedScopes(user.getId(), "EMPLOYEE_VIEW") : null;
        Long myEmployeeId = user.getEmployeeId();
        List<Employee> out = new ArrayList<>();
        for (Employee e : employeeRepository.findByCompanyId(companyId)) {
            if (e.getStatus() == Employee.Status.INACTIVE) continue;
            boolean mine = e.getId().equals(myEmployeeId) || (e.getManager() != null && e.getManager().getId().equals(myEmployeeId));
            boolean viewable = scope != null && (scope.isEmpty() || (e.getDepartment() != null && scope.contains(e.getDepartment().getId())));
            if (mine || viewable) out.add(e);
        }
        return out;
    }

    private static Map<Long, String> sortByName(Map<Long, String> in) {
        List<Map.Entry<Long, String>> es = new ArrayList<>(in.entrySet());
        es.sort(Comparator.comparing(e -> String.valueOf(e.getValue()), String.CASE_INSENSITIVE_ORDER));
        Map<Long, String> out = new LinkedHashMap<>();
        es.forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }
}
