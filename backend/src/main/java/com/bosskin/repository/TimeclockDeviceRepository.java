package com.bosskin.repository;

import com.bosskin.entity.TimeclockDevice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TimeclockDeviceRepository extends JpaRepository<TimeclockDevice, Long> {

    List<TimeclockDevice> findByCompanyIdOrderByNameAsc(Long companyId);

    Optional<TimeclockDevice> findByIdAndCompanyId(Long id, Long companyId);

    /** Máy theo số serial (không phân biệt hoa thường theo collation). */
    Optional<TimeclockDevice> findBySerialNo(String serialNo);

    Optional<TimeclockDevice> findByIngestTokenHash(String ingestTokenHash);

    boolean existsBySerialNo(String serialNo);

    /** Số lượt quẹt đã nhận của máy — máy đã có lượt quẹt không xoá được. */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM TimeclockPunch p WHERE p.device.id = :deviceId")
    long countPunches(@org.springframework.data.repository.query.Param("deviceId") Long deviceId);

    /** Máy HTTP_PULL đang bật, tới hạn gọi. */
    @org.springframework.data.jpa.repository.Query("SELECT d.id FROM TimeclockDevice d WHERE d.vendor = 'HTTP_PULL' AND d.active = true "
        + "AND d.pullNextAt IS NOT NULL AND d.pullNextAt <= :now ORDER BY d.pullNextAt")
    List<Long> findDuePullIds(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    /** "Chiếm" lượt gọi: chỉ một instance cập nhật được (trả 1). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.pullNextAt = :next WHERE d.id = :id AND d.pullNextAt <= :now")
    int claimPull(@org.springframework.data.repository.query.Param("id") Long id,
                  @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,
                  @org.springframework.data.repository.query.Param("next") java.time.LocalDateTime next);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.pullLastAt = :at, d.pullLastError = :err, d.pullNextAt = :next, d.pullCursor = COALESCE(:cursor, d.pullCursor) WHERE d.id = :id")
    int recordPull(@org.springframework.data.repository.query.Param("id") Long id,
                   @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at,
                   @org.springframework.data.repository.query.Param("err") String err,
                   @org.springframework.data.repository.query.Param("next") java.time.LocalDateTime next,
                   @org.springframework.data.repository.query.Param("cursor") java.time.LocalDateTime cursor);
}
