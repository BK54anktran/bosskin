package com.bosskin.repository.item;

import com.bosskin.entity.item.ItemCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ItemCodeRepository extends JpaRepository<ItemCode, Long> {
    List<ItemCode> findByItemIdOrderByIdAsc(Long itemId);
    List<ItemCode> findByCompanyIdAndCode(Long companyId, String code);
}
