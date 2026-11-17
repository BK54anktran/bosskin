package com.bosskin.repository;

import com.bosskin.entity.StorageFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StorageFileRepository extends JpaRepository<StorageFile, Long> {

    List<StorageFile> findByCompanyIdAndCategoryAndDeletedAtIsNull(Long companyId, String category);

    Optional<StorageFile> findByStorageKey(String storageKey);

    List<StorageFile> findByStorageKeyIn(Collection<String> keys);

    /** Dòng thống kê: công ty × loại → số tệp, tổng byte (chỉ tệp còn trong kho). */
    interface Usage {
        Long getCompanyId();
        String getCategory();
        long getFiles();
        long getBytes();
    }

    @Query("""
        SELECT f.companyId AS companyId, f.category AS category, COUNT(f) AS files, COALESCE(SUM(f.sizeBytes), 0) AS bytes
        FROM StorageFile f WHERE f.deletedAt IS NULL GROUP BY f.companyId, f.category
        """)
    List<Usage> usageAll();

    /** Dòng còn hiệu lực có khoá bắt đầu bằng tiền tố (để đối chiếu với kho sau khi quét). */
    @Query("SELECT f FROM StorageFile f WHERE f.deletedAt IS NULL AND f.storageKey LIKE CONCAT(:prefix, '%')")
    List<StorageFile> liveUnder(@Param("prefix") String prefix);

    interface TreeRow { String getCategory(); String getMonth(); long getFiles(); long getBytes(); }

    @Query("SELECT DISTINCT f.category FROM StorageFile f WHERE f.companyId = :companyId AND f.deletedAt IS NULL")
    List<String> categories(@Param("companyId") Long companyId);

    /** Cây thư mục: loại × tháng tạo, chỉ tệp người dùng được xem ({@code open} = mọi tệp của loại, {@code own} = chỉ tệp do chính mình tạo). */
    @Query("""
        SELECT f.category AS category, FUNCTION('DATE_FORMAT', f.createdAt, '%Y-%m') AS month, COUNT(f) AS files, COALESCE(SUM(f.sizeBytes), 0) AS bytes
        FROM StorageFile f
        WHERE f.companyId = :companyId AND f.deletedAt IS NULL
          AND (f.category IN :open OR (f.category IN :own AND f.createdBy = :uid) OR f.id IN :ids)
        GROUP BY f.category, FUNCTION('DATE_FORMAT', f.createdAt, '%Y-%m')
        """)
    List<TreeRow> tree(@Param("companyId") Long companyId, @Param("open") Collection<String> open,
                       @Param("own") Collection<String> own, @Param("uid") Long uid, @Param("ids") Collection<Long> ids);

    @Query("""
        SELECT f FROM StorageFile f
        WHERE f.companyId = :companyId AND f.deletedAt IS NULL
          AND (f.category IN :open OR (f.category IN :own AND f.createdBy = :uid) OR f.id IN :ids)
          AND (:category IS NULL OR f.category = :category)
          AND (:folderId IS NULL OR f.folderId = :folderId)
          AND (:month IS NULL OR FUNCTION('DATE_FORMAT', f.createdAt, '%Y-%m') = :month)
          AND (:kw IS NULL OR LOWER(COALESCE(f.fileName, f.storageKey)) LIKE LOWER(CONCAT('%', :kw, '%')))
        ORDER BY f.createdAt DESC, f.id DESC
        """)
    org.springframework.data.domain.Page<StorageFile> search(@Param("companyId") Long companyId, @Param("open") Collection<String> open,
        @Param("own") Collection<String> own, @Param("uid") Long uid, @Param("ids") Collection<Long> ids, @Param("category") String category, @Param("folderId") Long folderId, @Param("month") String month,
        @Param("kw") String kw, org.springframework.data.domain.Pageable pageable);
}
