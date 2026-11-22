package com.bosskin.service.storage;

import com.bosskin.entity.storage.StorageFile;
import com.bosskin.repository.storage.StorageFileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Sổ tệp lưu trữ: nơi ghi tệp gọi {@link #record} ngay sau khi lưu để DB nhớ kích thước (thống kê dung lượng theo công ty / loại).
 * Ghi sổ KHÔNG bao giờ làm hỏng việc lưu tệp: lỗi chỉ ghi log, lượt quét đối chiếu ({@code StorageScanService}) sẽ bù sau.
 * Bộ nhớ đệm phiếu in không ghi sổ từng tệp (số lượng lớn, tự dọn).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StorageRegistry {

    /** Mã loại tệp dùng chung; module có loại riêng tự khai báo mã (vd. nhân sự: {@code HrmStorageCategoryResolver}). Thêm loại mới → thêm nhãn ở màn Lưu trữ (FE) + {@code messages}. */
    public static final String DOCUMENT = "DOCUMENT", EXCEL_HISTORY = "EXCEL_HISTORY",
        UPLOAD = "UPLOAD", OTHER = "OTHER",
        /** Ảnh đại diện: tệp tải lên qua {@code /upload/image?folder=avatars} (khoá {@code company-<id>/avatars/…}). */
        AVATAR = "AVATAR",
        /** Tệp người dùng tải lên thư mục tự tạo ("File của công ty"). */
        FOLDER = "FOLDER";

    private final StorageFileRepository repo;

    public void record(Long companyId, String key, String category, long sizeBytes, String fileName, String contentType, Long createdBy) {
        record(companyId, key, category, sizeBytes, fileName, contentType, createdBy, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long companyId, String key, String category, long sizeBytes, String fileName, String contentType, Long createdBy, Long folderId) {
        if (companyId == null || key == null || key.isBlank() || key.length() > 500) return;
        try {
            StorageFile f = repo.findByStorageKey(key).orElseGet(StorageFile::new);
            f.setCompanyId(companyId);
            f.setStorageKey(key);
            f.setCategory(category == null ? OTHER : category);
            f.setFileName(trim(fileName, 255));
            f.setContentType(trim(contentType, 100));
            f.setSizeBytes(Math.max(0, sizeBytes));
            f.setCreatedBy(createdBy);
            f.setFolderId(folderId);
            if (f.getCreatedAt() == null) f.setCreatedAt(LocalDateTime.now());
            f.setDeletedAt(null);
            repo.save(f);
        } catch (RuntimeException e) {
            log.warn("Ghi sổ tệp lưu trữ lỗi ({}): {}", category, e.getClass().getSimpleName());
        }
    }

    private static String trim(String s, int max) { return s == null ? null : s.length() > max ? s.substring(0, max) : s; }
}
