package com.bosskin.repository.kpi;

import com.bosskin.entity.kpi.KpiFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface KpiFileRepository extends JpaRepository<KpiFile, Long> {
    List<KpiFile> findByEntryId(Long entryId);
    List<KpiFile> findByEntryIdIn(Collection<Long> entryIds);
    List<KpiFile> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);
    Optional<KpiFile> findByIdAndCompanyId(Long id, Long companyId);
}
