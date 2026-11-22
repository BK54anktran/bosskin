package com.bosskin.entity.kpi;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Tệp / ảnh đính kèm bản ghi KPI (V66). {@code entryId} null = đã tải lên nhưng chưa gắn vào bản ghi nào. */
@Entity
@Table(name = "kpi_files")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class KpiFile {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "set_id", nullable = false)
    private Long setId;

    @Column(name = "entry_id")
    private Long entryId;

    @Column(name = "field_code", length = 20)
    private String fieldCode;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "file_key", nullable = false)
    private String fileKey;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
