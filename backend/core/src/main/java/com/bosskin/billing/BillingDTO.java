package com.bosskin.billing;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTO của quản lý đề nghị thanh toán + gói (system admin, V78). */
public final class BillingDTO {
    private BillingDTO() {}

    // ── Bảng giá ─────────────────────────────────────────────────────
    @Getter @Setter
    public static class ItemUpsert {
        private String code;          // chỉ khi tạo mới; mã không đổi
        private String name;
        private Long unitPrice;
        private Boolean active;
        private Integer sortOrder;
    }

    @Getter @Builder
    public static class ItemResponse {
        private Long id;
        private String code;
        private String name;
        private long unitPrice;
        private boolean active;
        private int sortOrder;
    }

    /** Một mục trong gói (chép tên + giá lúc chọn). */
    @Getter @Setter @Builder @lombok.NoArgsConstructor @lombok.AllArgsConstructor
    public static class PlanItem {
        private String code;
        private String name;
        private long unitPrice;
    }

    // ── Gói của công ty ──────────────────────────────────────────────
    @Getter @Setter
    public static class SubscriptionUpsert {
        private Integer seats;
        private LocalDate periodFrom;
        private LocalDate periodTo;
        /** Mã các mục trong bảng giá; giá + tên được chép vào gói. */
        private List<String> itemCodes;
        private String note;
    }

    @Getter @Builder
    public static class SubscriptionResponse {
        private Long companyId;
        private String companyCode;
        private String companyName;
        private String companyPlan;          // ACTIVE | TRIAL
        private LocalDate trialExpiresAt;
        private boolean configured;          // đã khai gói chưa
        private int seats;
        private LocalDate periodFrom;
        private LocalDate periodTo;
        private Integer daysLeft;            // âm = đã quá kỳ
        private List<PlanItem> items;
        private long monthlyAmount;          // số người × tổng đơn giá các mục (chưa thuế)
        private String note;
    }

    // ── Phiếu ────────────────────────────────────────────────────────
    @Getter @Setter
    public static class LineInput {
        private String itemCode;
        private String name;
        private Integer seats;
        private Long unitPrice;
        private Integer months;
    }

    @Getter @Setter
    public static class RequestUpsert {
        private Long companyRefId;
        private String customerName;
        private String customerTaxCode;
        private String customerAddress;
        private LocalDate issueDate;
        private LocalDate dueDate;
        private LocalDate periodFrom;
        private LocalDate periodTo;
        private Integer taxPercent;
        private String note;
        private List<LineInput> lines;
    }

    /** Lập phiếu nháp từ gói đang khai của công ty. */
    @Getter @Setter
    public static class FromSubscription {
        private Integer months;
        private LocalDate periodFrom;     // trống = ngày sau kỳ gói hiện tại (hoặc hôm nay nếu chưa có kỳ)
        private LocalDate issueDate;
        private LocalDate dueDate;
        private Integer taxPercent;
        private String note;
    }

    @Getter @Setter
    public static class PayRequest {
        private LocalDate paidAt;
        private Long paidAmount;          // trống = đúng tổng phiếu; khác tổng → 409
        private String paymentMethod;
        private String paymentNote;
    }

    @Getter @Setter
    public static class NotePatch {
        private String note;
        private String einvoiceNo;
    }

    @Getter @Builder
    public static class LineResponse {
        private Long id;
        private int lineNo;
        private String itemCode;
        private String name;
        private int seats;
        private long unitPrice;
        private int months;
        private long amount;
    }

    @Getter @Builder
    public static class RequestResponse {
        private Long id;
        private String number;
        private Long companyRefId;
        private String companyName;           // tên công ty hiện tại trên BossKin (null nếu khách ngoài / công ty không còn)
        private String customerName;
        private String customerTaxCode;
        private String customerAddress;
        private LocalDate issueDate;
        private LocalDate dueDate;
        private LocalDate periodFrom;
        private LocalDate periodTo;
        private long subtotal;
        private int taxPercent;
        private long taxAmount;
        private long total;
        private String totalInWords;
        private String status;
        private boolean overdue;              // đã gửi, chưa thu, quá hạn
        private Integer daysToDue;            // âm = quá hạn; null khi không có hạn / đã xong
        private LocalDateTime sentAt;
        private LocalDate paidAt;
        private Long paidAmount;
        private String paymentMethod;
        private String paymentNote;
        private String einvoiceNo;
        private String note;
        private LocalDateTime createdAt;
        private List<LineResponse> lines;
    }

    @Getter @Builder
    public static class Summary {
        private long draftCount;
        private long sentCount;
        private long paidCount;
        private long cancelledCount;
        private long outstandingTotal;        // tổng các phiếu đã gửi chưa thu
        private long overdueCount;
        private long overdueTotal;
        private long paidTotal;
    }
}
