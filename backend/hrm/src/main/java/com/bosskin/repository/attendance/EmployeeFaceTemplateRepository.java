package com.bosskin.repository.attendance;

import com.bosskin.entity.attendance.EmployeeFaceTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmployeeFaceTemplateRepository extends JpaRepository<EmployeeFaceTemplate, Long> {

    Optional<EmployeeFaceTemplate> findByEmployeeIdAndCompanyId(Long employeeId, Long companyId);

    boolean existsByEmployeeIdAndCompanyId(Long employeeId, Long companyId);

    @Modifying
    @Query("DELETE FROM EmployeeFaceTemplate t WHERE t.employeeId = :employeeId AND t.companyId = :companyId")
    int deleteByEmployee(@Param("employeeId") Long employeeId, @Param("companyId") Long companyId);
}
