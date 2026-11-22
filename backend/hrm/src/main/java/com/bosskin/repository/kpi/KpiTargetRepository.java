package com.bosskin.repository.kpi;

import com.bosskin.entity.kpi.KpiTarget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KpiTargetRepository extends JpaRepository<KpiTarget, Long> {
    List<KpiTarget> findBySetIdAndPeriodYearAndPeriodMonth(Long setId, int year, int month);
    List<KpiTarget> findBySetIdAndEmployeeIdAndPeriodYearAndPeriodMonth(Long setId, Long employeeId, int year, int month);
    List<KpiTarget> findByCompanyIdAndPeriodYearAndPeriodMonth(Long companyId, int year, int month);
}
