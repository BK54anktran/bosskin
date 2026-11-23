package com.bosskin.repository.voucher;

import com.bosskin.entity.voucher.TemplateField;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TemplateFieldRepository extends JpaRepository<TemplateField, Long> {
    List<TemplateField> findByTemplateIdOrderBySortOrderAscIdAsc(Long templateId);
    List<TemplateField> findByCompanyIdOrderBySortOrderAscIdAsc(Long companyId);
}
