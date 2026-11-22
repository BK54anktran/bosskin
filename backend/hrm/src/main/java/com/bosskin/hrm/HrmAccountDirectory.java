package com.bosskin.hrm;

import com.bosskin.core.AccountDirectory;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.account.User;
import com.bosskin.repository.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Nhân sự trả lời cho lõi: tài khoản gắn với nhân viên nào (tên, ảnh, mã, phòng ban). */
@Component
@RequiredArgsConstructor
public class HrmAccountDirectory implements AccountDirectory {

    private final EmployeeRepository employees;

    private static Person toPerson(Employee e) {
        return new Person(e.getId(), e.getEmployeeCode(), e.getFullName(), e.getAvatar(),
            e.getDepartment() == null ? null : e.getDepartment().getId(),
            e.getDepartment() == null ? null : e.getDepartment().getName());
    }

    @Override
    @Transactional(readOnly = true)
    public Person personOf(User user) {
        if (user == null || user.getEmployeeId() == null) return null;
        return employees.findAllByIdInFetchDepartment(List.of(user.getEmployeeId())).stream().findFirst().map(HrmAccountDirectory::toPerson).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Person> personsOf(Collection<User> users) {
        List<Long> ids = users.stream().map(User::getEmployeeId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        Map<Long, Person> byEmployee = employees.findAllByIdInFetchDepartment(ids).stream()
            .collect(Collectors.toMap(Employee::getId, HrmAccountDirectory::toPerson));
        Map<Long, Person> out = new HashMap<>();
        for (User u : users) {
            Person p = u.getEmployeeId() == null ? null : byEmployee.get(u.getEmployeeId());
            if (p != null) out.put(u.getId(), p);
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public Person findPerson(Long personId, Long companyId) {
        if (personId == null) return null;
        return employees.findByIdAndCompanyIdFetchDepartment(personId, companyId).map(HrmAccountDirectory::toPerson).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Long departmentIdOfUser(Long userId) {
        return employees.findByUserIdFetch(userId)
            .map(e -> e.getDepartment() != null ? e.getDepartment().getId() : null)
            .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> displayNamesOf(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Map<Long, String> out = new HashMap<>();
        for (Object[] r : employees.fullNamesByUserIds(userIds)) out.put(((Number) r[0]).longValue(), (String) r[1]);
        return out;
    }
}
