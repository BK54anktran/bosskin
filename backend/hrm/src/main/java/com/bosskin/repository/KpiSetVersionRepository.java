package com.bosskin.repository;

import com.bosskin.entity.KpiSetVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface KpiSetVersionRepository extends JpaRepository<KpiSetVersion, Long> {
    Optional<KpiSetVersion> findBySetIdAndVersion(Long setId, int version);
    List<KpiSetVersion> findBySetIdIn(Collection<Long> setIds);
}
