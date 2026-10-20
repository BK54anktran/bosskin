package com.bosskin.repository;

import com.bosskin.entity.TimeBand;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TimeBandRepository extends JpaRepository<TimeBand, Long> {

    /** Mọi khung đã tạo (kể cả ngừng dùng), theo thứ tự hiển thị. */
    List<TimeBand> findByCompanyIdOrderBySortOrderAscStartTimeAscIdAsc(Long companyId);

    List<TimeBand> findByCompanyIdAndActiveTrueOrderBySortOrderAscStartTimeAscIdAsc(Long companyId);

    Optional<TimeBand> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndCodeIgnoreCase(Long companyId, String code);
}
