package com.bosskin.repository.timeclock;

import com.bosskin.entity.timeclock.TimeclockSyncLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

public interface TimeclockSyncLogRepository extends JpaRepository<TimeclockSyncLog, Long> {

    Page<TimeclockSyncLog> findByDeviceIdAndCompanyIdOrderByAtDescIdDesc(Long deviceId, Long companyId, Pageable pageable);

    @Modifying
    @Transactional
    @Query("DELETE FROM TimeclockSyncLog l WHERE l.at < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
