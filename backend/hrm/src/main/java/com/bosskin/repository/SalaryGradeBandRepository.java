package com.bosskin.repository;

import com.bosskin.entity.SalaryGradeBand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SalaryGradeBandRepository extends JpaRepository<SalaryGradeBand, Long> {

    @Query("SELECT b FROM SalaryGradeBand b JOIN FETCH b.timeBand WHERE b.salaryGrade.id = :gradeId ORDER BY b.startHour")
    List<SalaryGradeBand> findByGrade(@Param("gradeId") Long gradeId);
}
