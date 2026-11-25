package com.bosskin.repository.item;

import com.bosskin.entity.item.ItemCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ItemCodeRepository extends JpaRepository<ItemCode, Long> {
    List<ItemCode> findByItemIdOrderByIdAsc(Long itemId);
    List<ItemCode> findByCompanyIdAndCode(Long companyId, String code);
    List<ItemCode> findByItemIdIn(Collection<Long> itemIds);

    /** Xoá cứng toàn bộ mã phụ của hàng (thay cả danh sách); chạy ngay, trước các lệnh chèn mới. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM ItemCode c WHERE c.itemId = :itemId")
    int deleteByItemId(@Param("itemId") Long itemId);
}
