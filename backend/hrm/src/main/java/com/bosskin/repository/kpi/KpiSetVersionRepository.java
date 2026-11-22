package com.bosskin.repository.kpi;

import com.bosskin.entity.kpi.KpiSetVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface KpiSetVersionRepository extends JpaRepository<KpiSetVersion, Long> {
    Optional<KpiSetVersion> findBySetIdAndVersion(Long setId, int version);
    List<KpiSetVersion> findBySetIdIn(Collection<Long> setIds);
}
