package com.bosskin.dto.stock;

import com.bosskin.dto.WhPage;
import com.bosskin.dto.voucher.VoucherDTO;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTO tồn kho, thẻ kho, mức dùng thực tế, tổng quan (hợp đồng: docs/thiet-ke/warehouse-api.md). */
public final class StockDTO {

    private StockDTO() {}

    /** Một dòng tồn. avgCost / value / costKnown chỉ có khi người xem có WAREHOUSE_COST_VIEW. */
    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Row {
        private Long warehouseId;
        private String warehouseCode;
        private String warehouseName;
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private String kind;
        private String itemGroup;
        private BigDecimal quantity;
        private BigDecimal minStock;
        private String status;
        private BigDecimal avgCost;
        private BigDecimal value;
        private Boolean costKnown;
    }

    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class LedgerRow {
        private Long movementId;
        private Long docId;
        private String docNo;
        private String docType;
        private LocalDate docDate;
        private String description;
        private Long warehouseId;
        private String warehouseCode;
        private BigDecimal inQty;
        private BigDecimal outQty;
        private BigDecimal balanceAfter;
        private BigDecimal unitCost;
        private BigDecimal value;
        private String createdByName;
        private LocalDateTime postedAt;
        /** Tên sản phẩm có BOM mà lần xuất này làm ra (dòng ghi ở thẻ vật tư). */
        private String forProduct;
        /** Phần giá vốn của dòng xuất này là giá tạm (xuất vượt tồn), chưa được nhập bù: số lượng ban đầu của lớp. Chỉ khi xem được giá vốn. */
        private BigDecimal provisionalQty;
    }

    @Getter @Builder
    public static class Ledger {
        private VoucherDTO.Hit item;
        private BigDecimal opening;
        private BigDecimal closing;
        private WhPage<LedgerRow> entries;
    }

    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class UsageRow {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private LocalDate periodFrom;
        private LocalDate periodTo;
        private BigDecimal countOpening;
        private BigDecimal received;
        private BigDecimal countClosing;
        private BigDecimal actualUsage;
        private BigDecimal recorded;
        private BigDecimal unrecorded;
        private String warning;
    }

    @Getter @Builder
    public static class OverviewStock {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private String warehouseCode;
        private BigDecimal quantity;
        private BigDecimal minStock;
    }

    @Getter @Builder
    public static class Overview {
        private long itemCount;
        private long warehouseCount;
        private long draftCount;
        private List<OverviewStock> belowMin;
        private List<OverviewStock> negative;
    }

    /** Điều chỉnh giá vốn hàng xuất khi nhập bù (chỉ người có quyền xem giá vốn). */
    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CostAdjustment {
        private Long id;
        private String kind;
        private Long warehouseId;
        private String warehouseCode;
        private Long itemId;
        private String itemCode;
        private String itemName;
        private Long issueDocId;
        private String issueDocNo;
        private Long receiptDocId;
        private String receiptDocNo;
        private BigDecimal quantity;
        private BigDecimal provisionalCost;
        private BigDecimal actualCost;
        private BigDecimal deltaValue;
        private LocalDateTime createdAt;
    }

    /** Một dòng báo cáo Nhập – Xuất – Tồn. Giá trị (…Value) chỉ có khi người xem có quyền xem giá vốn. */
    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ReportRow {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private Long warehouseId;
        private String warehouseCode;
        private BigDecimal openingQty;
        private BigDecimal inQty;
        private BigDecimal outQty;
        private BigDecimal closingQty;
        private BigDecimal openingValue;
        private BigDecimal inValue;
        private BigDecimal outValue;
        private BigDecimal closingValue;
    }

    @Getter @Builder
    public static class Report {
        private LocalDate from;
        private LocalDate to;
        private String groupBy;
        private boolean costVisible;
        /** Cộng toàn bộ kết quả lọc (không chỉ trang hiện tại). */
        private ReportRow totals;
        private WhPage<ReportRow> rows;
    }
}
