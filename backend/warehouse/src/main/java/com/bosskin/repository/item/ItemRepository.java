package com.bosskin.repository.item;

import com.bosskin.entity.item.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {
    Optional<Item> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Item> findByCompanyIdAndCode(Long companyId, String code);
    boolean existsByCompanyIdAndCode(Long companyId, String code);
    List<Item> findByCompanyIdAndIdIn(Long companyId, Collection<Long> ids);

    /** Các nhóm hàng đang dùng của công ty (để chọn / lọc). */
    @Query("SELECT DISTINCT i.itemGroup FROM Item i WHERE i.companyId = :companyId AND i.itemGroup IS NOT NULL ORDER BY i.itemGroup")
    List<String> findGroups(@Param("companyId") Long companyId);
}
