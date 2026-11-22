package com.bosskin.repository.workflow;

import com.bosskin.entity.workflow.WorkflowTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowTemplateRepository extends JpaRepository<WorkflowTemplate, Long> {
    List<WorkflowTemplate> findByCompanyIdOrderByNameAsc(Long companyId);
    List<WorkflowTemplate> findByCompanyIdAndActiveTrueOrderByNameAsc(Long companyId);
    /** Mẫu có giới hạn vai trò xem, KỂ CẢ mẫu đã xoá mềm (đơn cũ của mẫu đã xoá vẫn phải bị che): [id, view_role_ids]. */
    @org.springframework.data.jpa.repository.Query(
        value = "SELECT id, view_role_ids FROM workflow_templates WHERE company_id = :companyId AND view_role_ids IS NOT NULL",
        nativeQuery = true)
    List<Object[]> findViewRestrictions(@org.springframework.data.repository.query.Param("companyId") Long companyId);
    Optional<WorkflowTemplate> findByIdAndCompanyId(Long id, Long companyId);
}
