package com.bosskin.entity.workflow;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Tệp / ảnh đính kèm đơn quy trình (V52). {@code requestId} null = đã tải lên nhưng chưa gắn vào đơn nào. */
@Entity
@Table(name = "workflow_files")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class WorkflowFile {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "request_id")
    private Long requestId;

    @Column(name = "field_key", length = 40)
    private String fieldKey;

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
