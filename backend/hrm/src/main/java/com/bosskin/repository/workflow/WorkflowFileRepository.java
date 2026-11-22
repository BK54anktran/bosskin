package com.bosskin.repository.workflow;

import com.bosskin.entity.workflow.WorkflowFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WorkflowFileRepository extends JpaRepository<WorkflowFile, Long> {
    List<WorkflowFile> findByRequestId(Long requestId);
    List<WorkflowFile> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);
    Optional<WorkflowFile> findByIdAndCompanyId(Long id, Long companyId);
}
