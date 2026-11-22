package com.bosskin.repository.workflow;

import com.bosskin.entity.workflow.WorkflowRequest;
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
        WHERE r.companyId = :companyId AND r.status = com.bosskin.entity.workflow.WorkflowRequest.Status.PENDING
          AND EXISTS (SELECT 1 FROM WorkflowApprover a WHERE a.requestId = r.id AND a.stepIndex = r.currentStep AND a.userId = :userId)
        ORDER BY r.id DESC""")
    Page<WorkflowRequest> findPendingFor(@Param("companyId") Long companyId, @Param("userId") Long userId, Pageable pageable);

    /** Đơn chờ tôi duyệt, có lọc: trạng thái (luôn PENDING nên bỏ qua), mẫu đơn, từ khoá (tên mẫu / người gửi; "" = không lọc). */
    @Query("""
        SELECT r FROM WorkflowRequest r
        WHERE r.companyId = :companyId AND r.status = com.bosskin.entity.workflow.WorkflowRequest.Status.PENDING
          AND (:templateId IS NULL OR r.templateId = :templateId)
          AND (:kw = '' OR r.templateName LIKE CONCAT('%', :kw, '%') OR r.requesterName LIKE CONCAT('%', :kw, '%'))
          AND EXISTS (SELECT 1 FROM WorkflowApprover a WHERE a.requestId = r.id AND a.stepIndex = r.currentStep AND a.userId = :userId)
        ORDER BY r.id DESC""")
    Page<WorkflowRequest> searchPendingFor(@Param("companyId") Long companyId, @Param("userId") Long userId,
                                           @Param("templateId") Long templateId, @Param("kw") String kw, Pageable pageable);

    @Query("""
        SELECT r FROM WorkflowRequest r
        WHERE r.companyId = :companyId AND r.requesterUserId = :userId
          AND (:status IS NULL OR r.status = :status) AND (:templateId IS NULL OR r.templateId = :templateId)
          AND (:kw = '' OR r.templateName LIKE CONCAT('%', :kw, '%') OR r.requesterName LIKE CONCAT('%', :kw, '%'))
        ORDER BY r.id DESC""")
    Page<WorkflowRequest> searchMine(@Param("companyId") Long companyId, @Param("userId") Long userId,
                                     @Param("status") WorkflowRequest.Status status, @Param("templateId") Long templateId,
                                     @Param("kw") String kw, Pageable pageable);

    @Query("""
        SELECT COUNT(r) FROM WorkflowRequest r
        WHERE r.companyId = :companyId AND r.status = com.bosskin.entity.workflow.WorkflowRequest.Status.PENDING
          AND EXISTS (SELECT 1 FROM WorkflowApprover a WHERE a.requestId = r.id AND a.stepIndex = r.currentStep AND a.userId = :userId)""")
    long countPendingFor(@Param("companyId") Long companyId, @Param("userId") Long userId);

    /** Đơn cho người quản lý quy trình: toàn công ty (unrestricted) hoặc đơn của chính mình / của nhân viên thuộc các phòng ban trong phạm vi. */
    @Query("""
        SELECT r FROM WorkflowRequest r
        WHERE r.companyId = :companyId AND (:status IS NULL OR r.status = :status) AND (:templateId IS NULL OR r.templateId = :templateId)
          AND (:kw = '' OR r.templateName LIKE CONCAT('%', :kw, '%') OR r.requesterName LIKE CONCAT('%', :kw, '%'))
          AND (r.requesterUserId = :userId OR r.templateId NOT IN :hidden)
          AND (:unrestricted = true OR r.requesterUserId = :userId
               OR EXISTS (SELECT 1 FROM Employee e WHERE e.id = r.requesterEmployeeId AND e.department.id IN :depts))
        ORDER BY r.id DESC""")
    Page<WorkflowRequest> findForManage(@Param("companyId") Long companyId, @Param("status") WorkflowRequest.Status status,
                                        @Param("templateId") Long templateId, @Param("kw") String kw,
                                        @Param("unrestricted") boolean unrestricted, @Param("userId") Long userId,
                                        @Param("depts") java.util.Collection<Long> depts,
                                        @Param("hidden") java.util.Collection<Long> hidden, Pageable pageable);

    boolean existsByTemplateId(Long templateId);
}
