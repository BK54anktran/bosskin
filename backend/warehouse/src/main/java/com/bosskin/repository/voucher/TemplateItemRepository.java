package com.bosskin.repository.voucher;

import com.bosskin.entity.voucher.TemplateItem;
import com.bosskin.entity.voucher.TemplateItemId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TemplateItemRepository extends JpaRepository<TemplateItem, TemplateItemId> {
    long countByTemplateId(Long templateId);

    List<TemplateItem> findByTemplateIdOrderBySortOrderAscItemIdAsc(Long templateId);

    /** Số hàng của từng mẫu trong công ty (khoá = id mẫu), một truy vấn cho cả danh sách. */
    @Query("SELECT t.templateId, COUNT(t) FROM TemplateItem t WHERE t.companyId = :companyId GROUP BY t.templateId")
    List<Object[]> countByCompany(Long companyId);
}
