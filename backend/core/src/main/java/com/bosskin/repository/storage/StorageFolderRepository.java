package com.bosskin.repository.storage;

import com.bosskin.entity.storage.StorageFolder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StorageFolderRepository extends JpaRepository<StorageFolder, Long> {

    List<StorageFolder> findByCompanyIdOrderByNameAsc(Long companyId);

    Optional<StorageFolder> findByIdAndCompanyId(Long id, Long companyId);

    long countByCompanyId(Long companyId);

    boolean existsByParentId(Long parentId);

    interface Count { Long getFolderId(); long getFiles(); long getBytes(); }

    /** Số tệp + dung lượng nằm TRỰC TIẾP trong từng thư mục (chỉ tệp còn trong kho). */
    @Query("""
        SELECT f.folderId AS folderId, COUNT(f) AS files, COALESCE(SUM(f.sizeBytes), 0) AS bytes
        FROM StorageFile f WHERE f.companyId = :companyId AND f.deletedAt IS NULL AND f.folderId IS NOT NULL GROUP BY f.folderId
        """)
    List<Count> counts(@Param("companyId") Long companyId);

    @Query("SELECT COUNT(f) FROM StorageFile f WHERE f.folderId = :folderId AND f.deletedAt IS NULL")
    long liveFiles(@Param("folderId") Long folderId);

    /** Tệp đã xoá (còn dòng trong sổ) vẫn giữ khoá ngoại tới thư mục → gỡ liên kết trước khi xoá thư mục. */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE StorageFile f SET f.folderId = NULL WHERE f.folderId = :folderId AND f.deletedAt IS NOT NULL")
    int detachDeletedFiles(@Param("folderId") Long folderId);
}
