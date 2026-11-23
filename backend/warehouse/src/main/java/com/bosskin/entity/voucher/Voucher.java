package com.bosskin.entity.voucher;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Phiếu kho (nhập / xuất / chuyển / tồn): bảng wh_documents. Ghi sổ rồi không sửa; huỷ bằng phiếu đảo. */
@Entity
@Table(name = "wh_documents")
@SQLDelete(sql = "UPDATE wh_documents SET deleted = true WHERE id = ?")
@SQLRestriction("deleted = false")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Voucher extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, length = 10)
    private DocType docType;

    @Column(name = "doc_no", nullable = false, length = 30)
    private String docNo;

    @Column(name = "doc_date", nullable = false)
    private LocalDate docDate;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(name = "to_warehouse_id")
    private Long toWarehouseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private DocStatus status = DocStatus.DRAFT;

    @Column(length = 120)
    private String counterparty;

    @Column(length = 255)
    private String reason;

    @Column(name = "reverses_id")
    private Long reversesId;

    @Column(name = "template_id")
    private Long templateId;

    @Column(name = "template_name", length = 120)
    private String templateName;

    @Column(name = "source_type", length = 30)
    private String sourceType;

    @Column(name = "source_id")
    private Long sourceId;

    @Column(name = "line_count", nullable = false)
    @Builder.Default
    private int lineCount = 0;

    @Column(nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "posted_by")
    private Long postedBy;

    @Column(name = "posted_at")
    private LocalDateTime postedAt;
}
