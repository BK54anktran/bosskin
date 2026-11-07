package com.bosskin.repository;

import com.bosskin.entity.WorkflowAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkflowActionRepository extends JpaRepository<WorkflowAction, Long> {
    List<WorkflowAction> findByRequestIdOrderByIdAsc(Long requestId);
}
