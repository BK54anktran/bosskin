package com.bosskin.repository.voucher;

import com.bosskin.entity.voucher.TemplateItem;
import com.bosskin.entity.voucher.TemplateItemId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TemplateItemRepository extends JpaRepository<TemplateItem, TemplateItemId> {
}
