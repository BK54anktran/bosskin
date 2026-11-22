package com.bosskin.service.document;

import com.bosskin.core.StorageCategoryResolver;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bosskin.service.timeclock.PunchPhotoService;
import com.bosskin.service.storage.StorageRegistry;

/** Nhận ra tệp thuộc tài liệu nhân sự / KPI / quy trình (bảng của nhân sự trỏ tới khoá tệp) để quét sổ tệp gán đúng loại cho tệp có từ trước. */
@Component
public class HrmStorageCategoryResolver implements StorageCategoryResolver {

    public static final String KPI = "KPI", WORKFLOW = "WORKFLOW";

    @PersistenceContext EntityManager em;

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, String> categorize(Collection<String> keys) {
        Map<String, String> out = new HashMap<>();
        if (keys.isEmpty()) return out;
        String[][] sources = {
            {"employee_documents", StorageRegistry.DOCUMENT}, {"kpi_files", KPI}, {"workflow_files", WORKFLOW}};
        for (String[] s : sources) {
            List<String> found = em.createNativeQuery("SELECT file_key FROM " + s[0] + " WHERE file_key IN (:keys)")
                .setParameter("keys", keys).getResultList();
            for (String k : found) out.put(k, s[1]);
        }
        for (String col : new String[]{"check_in_photo_key", "check_out_photo_key"}) {
            List<String> found = em.createNativeQuery("SELECT " + col + " FROM attendances WHERE " + col + " IN (:keys)")
                .setParameter("keys", keys).getResultList();
            for (String k : found) out.put(k, PunchPhotoService.CATEGORY);
        }
        return out;
    }
}
