package com.bosskin.repository.item;

import com.bosskin.entity.item.BomLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BomLineRepository extends JpaRepository<BomLine, Long> {
    List<BomLine> findByProductIdOrderByIdAsc(Long productId);
    boolean existsByProductId(Long productId);
    boolean existsByItemId(Long itemId);

    /** Xoá cứng toàn bộ định mức của sản phẩm (thay cả danh sách); chạy ngay, trước các lệnh chèn mới. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM BomLine b WHERE b.productId = :productId")
    int deleteByProductId(@Param("productId") Long productId);
}
