package com.bosskin.repository.customtable;

import com.bosskin.entity.customtable.CustomTableColumn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface CustomTableColumnRepository extends JpaRepository<CustomTableColumn, Long> {
    List<CustomTableColumn> findByTableIdOrderBySortOrderAscIdAsc(Long tableId);
    List<CustomTableColumn> findByTableIdInOrderBySortOrderAscIdAsc(Collection<Long> tableIds);
}
