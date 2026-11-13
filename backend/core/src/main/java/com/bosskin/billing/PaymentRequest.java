package com.bosskin.billing;

import com.bosskin.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Đề nghị thanh toán gửi khách (V78) — sổ nội bộ của BossKin, KHÔNG phải hoá đơn GTGT.
 * {@code companyRefId} cố ý không có khoá ngoại (chứng từ phải còn khi công ty bị xoá dữ liệu); tên khách được chép vào phiếu.
 */
@Entity
@Table(name = "payment_requests")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class PaymentRequest extends BaseEntity {

    public enum Status { DRAFT, SENT, PAID, CANCELLED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** DN-yyyy-nnnn; NULL khi còn nháp (cấp lúc chuyển sang SENT). */
    @Column(name = "number", length = 20)
    private String number;

    @Column(name = "company_ref_id")
    private Long companyRefId;

    @Column(name = "customer_name", nullable = false, length = 200)
    private String customerName;

    @Column(name = "customer_tax_code", length = 30)
    private String customerTaxCode;

    @Column(name = "customer_address", length = 300)
    private String customerAddress;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "period_from")
    private LocalDate periodFrom;

    @Column(name = "period_to")
    private LocalDate periodTo;

    @Column(name = "subtotal", nullable = false)
    @Builder.Default
    private long subtotal = 0;

    @Column(name = "tax_percent", nullable = false)
    @Builder.Default
    private int taxPercent = 0;

    @Column(name = "tax_amount", nullable = false)
    @Builder.Default
    private long taxAmount = 0;

    @Column(name = "total", nullable = false)
    @Builder.Default
    private long total = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.DRAFT;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "paid_at")
    private LocalDate paidAt;

    @Column(name = "paid_amount")
    private Long paidAmount;

    @Column(name = "payment_method", length = 30)
    private String paymentMethod;

    @Column(name = "payment_note", length = 300)
    private String paymentNote;

    @Column(name = "einvoice_no", length = 40)
    private String einvoiceNo;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "deleted", nullable = false)
    @Builder.Default
    private boolean deleted = false;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo ASC")
    @Builder.Default
    private List<PaymentRequestLine> lines = new ArrayList<>();

    public boolean isEditable() { return status == Status.DRAFT; }
}
