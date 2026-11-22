package com.bosskin.entity.storage;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Một tệp trong kho lưu trữ (S3 / local) kèm kích thước — nguồn để tính dung lượng theo công ty / loại. Xem {@code StorageRegistry}. */
@Entity
@Table(name = "storage_files")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class StorageFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Column(nullable = false, length = 30)
    private String category;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "content_type", length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "created_by")
    private Long createdBy;

    /** Thư mục người dùng tự tạo chứa tệp (chỉ tệp loại {@code FOLDER}); null = tệp thuộc loại cố định. */
    @Column(name = "folder_id")
    private Long folderId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** Đã không còn trong kho (đánh dấu khi quét đối chiếu); không tính vào dung lượng. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
