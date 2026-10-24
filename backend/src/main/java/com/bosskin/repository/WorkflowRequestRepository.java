package com.bosskin.repository;

import com.bosskin.entity.WorkflowRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface WorkflowRequestRepository extends JpaRepository<WorkflowRequest, Long> {

    Optional<WorkflowRequest> findByIdAndCompanyId(Long id, Long companyId);

    /** Khoá dòng đơn khi đổi trạng thái: hai người duyệt / bấm đúp cùng lúc phải đi lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM WorkflowRequest r WHERE r.id = :id AND r.companyId = :companyId")
    Optional<WorkflowRequest> findByIdAndCompanyIdForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    Page<WorkflowRequest> findByCompanyIdAndRequesterUserIdOrderByIdDesc(Long companyId, Long userId, Pageable pageable);

    Page<WorkflowRequest> findByCompanyIdOrderByIdDesc(Long companyId, Pageable pageable);

    Page<WorkflowRequest> findByCompanyIdAndStatusOrderByIdDesc(Long companyId, WorkflowRequest.Status status, Pageable pageable);

    /** Đơn đang chờ {@code userId} duyệt ở bước hiện tại. */
    @Query("""
        SELECT r FROM WorkflowRequest r
        WHERE r.companyId = :companyId AND r.status = com.bosskin.entity.WorkflowRequest.Status.PENDING
          AND EXISTS (SELECT 1 FROM WorkflowApprover a WHERE a.requestId = r.id AND a.stepIndex = r.currentStep AND a.userId = :userId)
        ORDER BY r.id DESC""")
    Page<WorkflowRequest> findPendingFor(@Param("companyId") Long companyId, @Param("userId") Long userId, Pageable pageable);

    @Query("""
        SELECT COUNT(r) FROM WorkflowRequest r
        WHERE r.companyId = :companyId AND r.status = com.bosskin.entity.WorkflowRequest.Status.PENDING
          AND EXISTS (SELECT 1 FROM WorkflowApprover a WHERE a.requestId = r.id AND a.stepIndex = r.currentStep AND a.userId = :userId)""")
    long countPendingFor(@Param("companyId") Long companyId, @Param("userId") Long userId);

    boolean existsByTemplateId(Long templateId);
}
