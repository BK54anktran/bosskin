package com.bosskin.repository.notification;

import com.bosskin.entity.notification.FcmNotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface FcmNotificationLogRepository extends JpaRepository<FcmNotificationLog, Long> {

    List<FcmNotificationLog> findByUserIdOrderByIdDesc(Long userId);

    @Transactional
    @Modifying
    @Query("DELETE FROM FcmNotificationLog l WHERE l.sentAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
