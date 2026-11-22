package com.bosskin.service.employee;

import com.bosskin.core.PositionUsage;
import com.bosskin.repository.employee.EmployeeJobHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Nhân sự báo cho lõi: chức vụ còn nằm trong quá trình công tác của nhân viên thì không xoá được. */
@Component
@RequiredArgsConstructor
public class JobHistoryPositionUsage implements PositionUsage {

    private final EmployeeJobHistoryRepository jobHistoryRepository;

    @Override
    public boolean inUse(Long positionId) {
        return jobHistoryRepository.countUsingPosition(positionId) > 0;
    }
}
