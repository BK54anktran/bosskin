package com.bosskin.repository.workflow;

import com.bosskin.entity.workflow.WorkflowApprover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkflowApproverRepository extends JpaRepository<WorkflowApprover, Long> {
    List<WorkflowApprover> findByRequestIdAndStepIndex(Long requestId, int stepIndex);
    List<WorkflowApprover> findByRequestId(Long requestId);
    boolean existsByRequestIdAndStepIndexAndUserId(Long requestId, int stepIndex, Long userId);
    void deleteByRequestIdAndStepIndex(Long requestId, int stepIndex);
}
