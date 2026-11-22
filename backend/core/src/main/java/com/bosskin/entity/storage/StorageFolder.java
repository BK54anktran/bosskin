package com.bosskin.entity.storage;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Thư mục người dùng tự tạo trong màn Quản lý file (khu vực "File của công ty"); lồng nhiều cấp qua {@code parentId}. */
@Entity
@Table(name = "storage_folders")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class StorageFolder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
