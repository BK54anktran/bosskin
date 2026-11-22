package com.bosskin.hrm;

import com.bosskin.core.DepartmentMembers;
import com.bosskin.repository.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/** Nhân sự trả lời cho lõi: ai (nhân viên) thuộc phòng ban / chức vụ nào. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HrmDepartmentMembers implements DepartmentMembers {

    private final EmployeeRepository employees;

    @Override
    public Map<Long, Long> countByDepartment(Long companyId) {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] r : employees.countByDepartment(companyId)) {
            if (r[0] != null) m.put(((Number) r[0]).longValue(), ((Number) r[1]).longValue());
        }
        return m;
    }

    @Override
    public long countIn(Long departmentId) { return employees.countByDepartmentId(departmentId); }

    @Override
    public Map<Long, Long> countByPosition(Long companyId) {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] r : employees.countByPosition(companyId)) m.put(((Number) r[0]).longValue(), ((Number) r[1]).longValue());
        return m;
    }

    @Override
    public long countInPosition(Long positionId, Long companyId) { return employees.countByPositionIdAndCompanyId(positionId, companyId); }

    @Override
    public long countInCompany(Long companyId) { return employees.countByCompanyId(companyId); }

    @Override
    public boolean existsPerson(Long personId, Long companyId) { return employees.existsByIdAndCompanyId(personId, companyId); }

    @Override
    public String nameOf(Long personId) {
        return personId == null ? null : employees.findById(personId).map(e -> e.getFullName()).orElse(null);
    }
}
