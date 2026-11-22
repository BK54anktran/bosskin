package com.bosskin.service.document;

import com.bosskin.core.StorageAccessPolicy;
import com.bosskin.entity.account.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.bosskin.service.timeclock.PunchPhotoCleanup;
import com.bosskin.service.timeclock.PunchPhotoService;
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.storage.StorageRegistry;

/**
 * Quyền xem tệp của nhân sự trong màn Quản lý file: tài liệu nhân sự / KPI / quy trình cần quyền XEM của chính nghiệp vụ đó VÀ được xem cả công ty
 * (không bị giới hạn phòng ban) — màn quản lý file không có thông tin phòng ban của từng tệp nên không cho đi vòng qua phạm vi. Người bị giới hạn
 * phòng ban dùng màn riêng của nghiệp vụ (Tài liệu, KPI, Quy trình).
 */
@Component
@RequiredArgsConstructor
public class HrmStorageAccessPolicy implements StorageAccessPolicy {

    private final com.bosskin.service.company.DeptScopeService deptScopeService;

    @PersistenceContext EntityManager em;

    @Override
    public Access accessTo(User user, String category) {
        String perm = switch (category) {
            case StorageRegistry.DOCUMENT -> "EMPLOYEE_DOCUMENT_VIEW";
            case HrmStorageCategoryResolver.KPI -> "KPI_VIEW";
            case HrmStorageCategoryResolver.WORKFLOW -> "WORKFLOW_VIEW";
            case PunchPhotoService.CATEGORY -> "FACE_MANAGE";
            default -> null;
        };
        if (perm == null) return null;
        if (!user.can(perm)) return Access.NONE;
        if (user.getId() != null && !deptScopeService.resolvedScopes(user.getId(), perm).isEmpty()) return Access.NONE;
        return Access.ALL;
    }

    /**
     * Chỉ tài liệu nhân sự xoá được từ màn quản lý file (cần quyền SỬA tài liệu, xem cả công ty): bản ghi tài liệu được đánh dấu xoá cùng lúc.
     * Tệp KPI và quy trình là chứng từ của bản ghi / đơn đã có nên không xoá ở đây; ảnh chấm công tự xoá theo số ngày giữ (PunchPhotoCleanup).
     */
    @Override
    public Boolean canDelete(User user, com.bosskin.entity.storage.StorageFile file) {
        return switch (file.getCategory()) {
            case StorageRegistry.DOCUMENT -> user.can("EMPLOYEE_DOCUMENT_EDIT")
                && (user.getId() == null || deptScopeService.resolvedScopes(user.getId(), "EMPLOYEE_DOCUMENT_EDIT").isEmpty());
            case HrmStorageCategoryResolver.KPI, HrmStorageCategoryResolver.WORKFLOW, PunchPhotoService.CATEGORY -> false;
            default -> null;
        };
    }

    @Override
    public void beforeDelete(User user, com.bosskin.entity.storage.StorageFile file) {
        if (StorageRegistry.DOCUMENT.equals(file.getCategory())) {
            em.createNativeQuery("UPDATE employee_documents SET deleted = 1 WHERE company_id = :c AND file_key = :k")
                .setParameter("c", file.getCompanyId()).setParameter("k", file.getStorageKey()).executeUpdate();
        }
    }
}
