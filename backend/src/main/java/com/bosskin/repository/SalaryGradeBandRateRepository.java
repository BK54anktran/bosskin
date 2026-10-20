package com.bosskin.repository;

import com.bosskin.entity.SalaryGradeBandRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SalaryGradeBandRateRepository extends JpaRepository<SalaryGradeBandRate, Long> {

    @Query("SELECT r FROM SalaryGradeBandRate r JOIN FETCH r.timeBand WHERE r.salaryGrade.id = :gradeId")
    List<SalaryGradeBandRate> findByGrade(@Param("gradeId") Long gradeId);

    @Query("SELECT r FROM SalaryGradeBandRate r JOIN FETCH r.timeBand WHERE r.salaryGrade.id IN :gradeIds")
    List<SalaryGradeBandRate> findByGrades(@Param("gradeIds") Collection<Long> gradeIds);

    void deleteBySalaryGradeId(Long gradeId);
}
