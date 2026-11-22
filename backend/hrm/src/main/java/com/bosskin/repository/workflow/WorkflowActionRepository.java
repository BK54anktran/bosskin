package com.bosskin.repository.workflow;

import com.bosskin.entity.workflow.WorkflowAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkflowActionRepository extends JpaRepository<WorkflowAction, Long> {
    List<WorkflowAction> findByRequestIdOrderByIdAsc(Long requestId);
}
