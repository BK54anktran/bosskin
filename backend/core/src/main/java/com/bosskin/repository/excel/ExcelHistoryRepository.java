package com.bosskin.repository.excel;

import com.bosskin.entity.excel.ExcelHistory;
import com.bosskin.entity.excel.ExcelHistory.HistoryType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ExcelHistoryRepository extends JpaRepository<ExcelHistory, Long> {

    @Query("""
        SELECT h, COALESCE(u.email, 'System')
        FROM ExcelHistory h
        LEFT JOIN User u ON u.id = h.userId
        WHERE h.companyId = :companyId
        ORDER BY h.createdAt DESC
        """)
    List<Object[]> findWithPerformerByCompanyId(@Param("companyId") Long companyId, Pageable pageable);

    @Query("""
        SELECT h, COALESCE(u.email, 'System')
        FROM ExcelHistory h
        LEFT JOIN User u ON u.id = h.userId
        WHERE h.companyId = :companyId
          AND h.userId = :userId
          AND (:type IS NULL OR h.type = :type)
          AND (:module IS NULL OR h.module = :module OR h.module LIKE CONCAT('%', :module, '%'))
          AND (:dateFrom IS NULL OR CAST(h.createdAt AS localdate) >= :dateFrom)
          AND (:dateTo   IS NULL OR CAST(h.createdAt AS localdate) <= :dateTo)
        ORDER BY h.createdAt DESC
        """)
    Page<Object[]> findWithFilters(
        @Param("companyId") Long companyId,
        @Param("userId")    Long userId,
        @Param("type")      HistoryType type,
        @Param("module")    String module,
        @Param("dateFrom")  LocalDate dateFrom,
        @Param("dateTo")    LocalDate dateTo,
        Pageable pageable);

    /** Lịch sử của chính người dùng + mọi file XUẤT cùng công ty (ứng viên cho người có đủ quyền tải; service lọc tiếp theo quyền). */
    @Query("""
        SELECT h, COALESCE(u.email, 'System')
        FROM ExcelHistory h
        LEFT JOIN User u ON u.id = h.userId
        WHERE h.companyId = :companyId
          AND (h.userId = :userId OR h.type = com.bosskin.entity.excel.ExcelHistory.HistoryType.EXPORT)
          AND (:type IS NULL OR h.type = :type)
          AND (:module IS NULL OR h.module = :module OR h.module LIKE CONCAT('%', :module, '%'))
          AND (:dateFrom IS NULL OR CAST(h.createdAt AS localdate) >= :dateFrom)
          AND (:dateTo   IS NULL OR CAST(h.createdAt AS localdate) <= :dateTo)
        ORDER BY h.createdAt DESC
        """)
    List<Object[]> findOwnOrExports(
        @Param("companyId") Long companyId,
        @Param("userId")    Long userId,
        @Param("type")      HistoryType type,
        @Param("module")    String module,
        @Param("dateFrom")  LocalDate dateFrom,
        @Param("dateTo")    LocalDate dateTo,
        Pageable pageable);

    /** Gỡ liên kết tệp khỏi các dòng lịch sử (tệp đã bị xoá khỏi kho): dòng lịch sử còn, chỉ không còn tệp để tải lại. */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE ExcelHistory h SET h.fileUrl = NULL WHERE h.companyId = :companyId AND h.fileUrl LIKE CONCAT('%', :key)")
    int clearFile(@Param("companyId") Long companyId, @Param("key") String key);

    /** Dòng lịch sử còn tệp của một công ty (mới nhất trước) — để màn Quản lý file xét quyền từng tệp bằng {@link com.bosskin.service.excel.ExcelHistoryAccess}. */
    @Query("SELECT h FROM ExcelHistory h WHERE h.companyId = :companyId AND h.fileUrl IS NOT NULL ORDER BY h.id DESC")
    List<ExcelHistory> withFile(@Param("companyId") Long companyId, Pageable pageable);

    java.util.Optional<ExcelHistory> findFirstByCompanyIdAndFileUrlEndingWith(Long companyId, String keySuffix);

    interface FileRef { Long getCompanyId(); String getFileUrl(); }

    /** Tệp đã lưu của lịch sử Excel (khoá nằm trong URL) — để quét sổ tệp biết tệp {@code excel-history/} thuộc công ty nào. */
    @Query("SELECT h.companyId AS companyId, h.fileUrl AS fileUrl FROM ExcelHistory h WHERE h.fileUrl IS NOT NULL")
    List<FileRef> fileRefs();
}
