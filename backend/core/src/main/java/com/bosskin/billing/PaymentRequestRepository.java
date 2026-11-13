package com.bosskin.billing;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

    Optional<PaymentRequest> findByIdAndDeletedFalse(Long id);

    /** Khoá dòng khi đổi trạng thái: hai thao tác cùng lúc trên một phiếu nối tiếp nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PaymentRequest r WHERE r.id = :id AND r.deleted = false")
    Optional<PaymentRequest> lockById(@Param("id") Long id);

    @Query("SELECT r FROM PaymentRequest r WHERE r.deleted = false"
        + " AND (:status IS NULL OR r.status = :status)"
        + " AND (:companyId IS NULL OR r.companyRefId = :companyId)"
        + " AND (:from IS NULL OR r.issueDate >= :from)"
        + " AND (:to IS NULL OR r.issueDate <= :to)"
        + " AND (:q IS NULL OR LOWER(r.customerName) LIKE :q OR LOWER(COALESCE(r.number, '')) LIKE :q OR LOWER(COALESCE(r.einvoiceNo, '')) LIKE :q)")
    Page<PaymentRequest> search(@Param("status") PaymentRequest.Status status, @Param("companyId") Long companyId,
                                @Param("from") LocalDate from, @Param("to") LocalDate to, @Param("q") String q, Pageable pageable);

    /** Phiếu đã gửi, chưa thu, có hạn thanh toán trong khoảng (dùng cho nhắc thu tiền). */
    @Query("SELECT r FROM PaymentRequest r WHERE r.deleted = false AND r.status = :status AND r.dueDate IS NOT NULL AND r.dueDate <= :latestDue")
    List<PaymentRequest> findDueUntil(@Param("status") PaymentRequest.Status status, @Param("latestDue") LocalDate latestDue);

    /** Tổng hợp theo trạng thái: [status, số phiếu, tổng tiền]. */
    @Query("SELECT r.status, COUNT(r), COALESCE(SUM(r.total), 0) FROM PaymentRequest r WHERE r.deleted = false GROUP BY r.status")
    List<Object[]> summarize();
}
