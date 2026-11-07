package com.bosskin.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface LoginEventRepository extends JpaRepository<LoginEvent, Long> {

    /** companyId null = mọi công ty (chỉ system admin). Các bộ lọc null = bỏ qua. */
    @Query("""
        SELECT e FROM LoginEvent e
        WHERE (:companyId IS NULL OR e.companyId = :companyId)
          AND (:type IS NULL OR e.eventType = :type)
          AND (:email IS NULL OR e.email LIKE CONCAT('%', :email, '%'))
          AND (:from IS NULL OR e.createdAt >= :from)
          AND (:to IS NULL OR e.createdAt < :to)
        ORDER BY e.id DESC
        """)
    Page<LoginEvent> search(@Param("companyId") Long companyId,
                            @Param("type") String type,
                            @Param("email") String email,
                            @Param("from") LocalDateTime from,
                            @Param("to") LocalDateTime to,
                            Pageable pageable);
}
