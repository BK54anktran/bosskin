package com.bosskin.repository.timeclock;

import com.bosskin.entity.timeclock.TimeclockDevice;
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

    /** Máy đang bật của công ty đang bật — dùng cho việc nền cảnh báo máy mất kết nối. */
    @org.springframework.data.jpa.repository.Query("SELECT d FROM TimeclockDevice d JOIN FETCH d.company c WHERE d.active = true AND c.active = true")
    List<TimeclockDevice> findAllActiveWithCompany();

    /** Số lượt quẹt đã nhận của máy — máy đã có lượt quẹt không xoá được. */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM TimeclockPunch p WHERE p.device.id = :deviceId")
    long countPunches(@org.springframework.data.repository.query.Param("deviceId") Long deviceId);

    /** Máy kiểu thăm dò (POLLING) đang bật, tới hạn gọi. */
    @org.springframework.data.jpa.repository.Query("SELECT d.id FROM TimeclockDevice d WHERE d.vendor IN :vendors AND d.active = true "
        + "AND d.pullNextAt IS NOT NULL AND d.pullNextAt <= :now ORDER BY d.pullNextAt")
    List<Long> findDuePollIds(@org.springframework.data.repository.query.Param("vendors") java.util.Collection<String> vendors,
                              @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    /** "Chiếm" lượt gọi: chỉ một instance cập nhật được (trả 1). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.pullNextAt = :next WHERE d.id = :id AND d.pullNextAt <= :now")
    int claimPull(@org.springframework.data.repository.query.Param("id") Long id,
                  @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,
                  @org.springframework.data.repository.query.Param("next") java.time.LocalDateTime next);

    /**
     * Ghi kết quả một lần đồng bộ kiểu thăm dò. {@code err} null (hoặc {@code truncated}: lấy được nhưng chưa hết) = thành công → cập nhật
     * {@code last_sync_ok_at} và {@code last_seen_at}; ngược lại ghi {@code last_error_at}. Lần lỗi không đẩy mốc {@code cursor}.
     */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.pullLastAt = :at, d.pullLastError = :err, d.pullNextAt = :next, "
        + "d.pullCursor = COALESCE(:cursor, d.pullCursor), "
        + "d.pullFailCount = CASE WHEN :ok = true THEN 0 ELSE d.pullFailCount + 1 END, "
        + "d.lastSyncOkAt = CASE WHEN :ok = true THEN :at ELSE d.lastSyncOkAt END, "
        + "d.lastErrorAt = CASE WHEN :err IS NULL THEN d.lastErrorAt ELSE :at END, "
        + "d.lastSeenAt = CASE WHEN :ok = true THEN :seen ELSE d.lastSeenAt END WHERE d.id = :id")
    int recordSync(@org.springframework.data.repository.query.Param("id") Long id,
                   @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at,
                   @org.springframework.data.repository.query.Param("err") String err,
                   @org.springframework.data.repository.query.Param("ok") boolean ok,
                   @org.springframework.data.repository.query.Param("next") java.time.LocalDateTime next,
                   @org.springframework.data.repository.query.Param("cursor") java.time.LocalDateTime cursor,
                   @org.springframework.data.repository.query.Param("seen") java.time.LocalDateTime seen);

    // ── Streaming (V62): giữ chỗ nghe máy giữa các instance ──

    @org.springframework.data.jpa.repository.Query("SELECT d.id FROM TimeclockDevice d WHERE d.vendor IN :vendors AND d.active = true")
    List<Long> findActiveIdsByVendors(@org.springframework.data.repository.query.Param("vendors") java.util.Collection<String> vendors);

    /** Chiếm / gia hạn chỗ nghe: được khi chưa ai giữ, chính mình giữ, hoặc chỗ cũ đã hết hạn (trả 1). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.streamOwner = :owner, d.streamLeaseUntil = :until WHERE d.id = :id "
        + "AND (d.streamOwner IS NULL OR d.streamOwner = :owner OR d.streamLeaseUntil IS NULL OR d.streamLeaseUntil < :now)")
    int claimStream(@org.springframework.data.repository.query.Param("id") Long id,
                    @org.springframework.data.repository.query.Param("owner") String owner,
                    @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,
                    @org.springframework.data.repository.query.Param("until") java.time.LocalDateTime until);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.streamOwner = NULL, d.streamLeaseUntil = NULL WHERE d.id = :id AND d.streamOwner = :owner")
    int releaseStream(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("owner") String owner);

    /** Có bằng chứng còn sống (tin, pong, xác nhận): cập nhật {@code last_seen_at}; xoá lỗi cũ. {@code event}: có cả tin sự kiện. */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.lastSeenAt = :at, d.pullLastAt = :at, d.pullLastError = NULL, d.lastSyncOkAt = :at, "
        + "d.lastEventAt = CASE WHEN :event = true THEN :at ELSE d.lastEventAt END WHERE d.id = :id")
    int streamAlive(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at,
                    @org.springframework.data.repository.query.Param("event") boolean event);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Query("UPDATE TimeclockDevice d SET d.pullLastAt = :at, d.pullLastError = :err, d.lastErrorAt = :at WHERE d.id = :id")
    int streamFailed(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("at") java.time.LocalDateTime at,
                     @org.springframework.data.repository.query.Param("err") String err);

    @org.springframework.data.jpa.repository.Query("SELECT d.company.id FROM TimeclockDevice d WHERE d.id = :id")
    java.util.Optional<Long> findCompanyIdById(@org.springframework.data.repository.query.Param("id") Long id);
}
