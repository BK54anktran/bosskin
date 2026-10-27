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

    boolean existsBySerialNo(String serialNo);

    /** Số lượt quẹt đã nhận của máy — máy đã có lượt quẹt không xoá được. */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM TimeclockPunch p WHERE p.device.id = :deviceId")
    long countPunches(@org.springframework.data.repository.query.Param("deviceId") Long deviceId);
}
