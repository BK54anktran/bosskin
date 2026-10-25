package com.bosskin.repository;

import com.bosskin.entity.WorkflowTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowTemplateRepository extends JpaRepository<WorkflowTemplate, Long> {
    List<WorkflowTemplate> findByCompanyIdOrderByNameAsc(Long companyId);
    List<WorkflowTemplate> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    Optional<WorkflowTemplate> findByIdAndCompanyId(Long id, Long companyId);
}
