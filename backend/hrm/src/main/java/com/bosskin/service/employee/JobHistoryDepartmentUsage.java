package com.bosskin.service.employee;

import com.bosskin.core.DepartmentUsage;
import com.bosskin.repository.employee.EmployeeJobHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Nhân sự báo cho lõi: phòng ban còn nằm trong lịch chuyển công tác SẮP TỚI của nhân viên thì không xoá được
 * (đến ngày hiệu lực sẽ gán nhân viên vào phòng đã xoá). Mốc đã qua không chặn — lịch sử vẫn đọc được, tên phòng
 * lấy ngoài bộ lọc xoá mềm ({@link JobHistoryService#deptName}).
 */
@Component
@RequiredArgsConstructor
public class JobHistoryDepartmentUsage implements DepartmentUsage {

    private final EmployeeJobHistoryRepository jobHistoryRepository;
    private final Clock clock;

    @Override
    public boolean inUse(Long departmentId) {
        return jobHistoryRepository.countUsingDepartmentAfter(departmentId, LocalDate.now(clock)) > 0;
    }
}
