package com.bosskin.repository.payroll;

import com.bosskin.entity.payroll.SalaryGradeBand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SalaryGradeBandRepository extends JpaRepository<SalaryGradeBand, Long> {

    @Query("SELECT b FROM SalaryGradeBand b WHERE b.salaryGrade.id = :gradeId ORDER BY b.startHour, b.id")
    List<SalaryGradeBand> findByGrade(@Param("gradeId") Long gradeId);

    @Query("SELECT b FROM SalaryGradeBand b JOIN FETCH b.salaryGrade g WHERE g.company.id = :companyId ORDER BY g.code, b.startHour, b.id")
    List<SalaryGradeBand> findByCompany(@Param("companyId") Long companyId);
}
