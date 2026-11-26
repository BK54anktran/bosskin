package com.bosskin.dto.voucher;

import com.bosskin.entity.voucher.DocStatus;
import com.bosskin.entity.voucher.DocType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** DTO của phiếu kho, dòng phiếu, trường tuỳ chọn và dán / nhập dòng (hợp đồng: docs/thiet-ke/warehouse-api.md). */
public final class VoucherDTO {

    private VoucherDTO() {}

    // ───── Phản hồi ─────

    @Getter @Builder
    public static class Summary {
        private Long id;
        private String docNo;
        private DocType docType;
        private LocalDate docDate;
        private Long warehouseId;
        private String warehouseCode;
        private String warehouseName;
        private Long toWarehouseId;
        private String toWarehouseName;
        private DocStatus status;
        private String counterparty;
        private String reason;
        private int lineCount;
        private Long templateId;
        private String templateName;
        private Long reversesId;
        private String createdByName;
        private String postedByName;
        private LocalDateTime postedAt;
        private String sourceType;
    }

    @Getter @Builder
    public static class Detail {
        private Long id;
        private String docNo;
        private DocType docType;
        private LocalDate docDate;
        private Long warehouseId;
        private String warehouseCode;
        private String warehouseName;
        private Long toWarehouseId;
        private String toWarehouseName;
        private DocStatus status;
        private String counterparty;
        private String reason;
        private int lineCount;
        private Long templateId;
        private String templateName;
        private Long reversesId;
        private String createdByName;
        private String postedByName;
        private LocalDateTime postedAt;
        private String sourceType;
        private List<FieldDef> fields;
        private Map<String, Object> headerValues;
        private boolean canEdit;
        private boolean canPost;
    }

    @Getter @Builder
    public static class FieldDef {
        private Long id;
        private String scope;
        private String code;
        private String label;
        private String labelEn;
        private String fieldType;
        private boolean required;
        private List<Option> options;
        private BigDecimal minValue;
        private BigDecimal maxValue;
        private boolean showInPrint;
        private boolean filterEnabled;
        private int sortOrder;
    }

    @Getter @Setter @Builder @lombok.NoArgsConstructor @lombok.AllArgsConstructor
    public static class Option {
        private String value;
        private String label;
        private String labelEn;
    }

    @Getter @Builder
    public static class Part {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private BigDecimal quantity;
    }

    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Line {
        private Long id;
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private String kind;
        private boolean hasBom;
        private boolean ownStock;
        private BigDecimal quantity;
        private BigDecimal bookQuantity;
        /** Chỉ có khi người xem có WAREHOUSE_COST_VIEW. */
        private BigDecimal unitCost;
        private String note;
        private int sortOrder;
        private BigDecimal stock;
        private boolean willBeNegative;
        private Map<String, Object> fields;
        private List<Part> parts;
    }

    @Getter @Builder
    public static class LineSummary {
        private long lineCount;
        private BigDecimal totalQuantity;
        private long negativeCount;
        private long uncountedCount;
    }

    @Getter @Builder
    public static class LinesResult {
        private int added;
        private int merged;
        private long lineCount;
    }

    @Getter @Builder
    public static class CancelResult {
        private Detail voucher;
        private Detail reversal;
    }

    // ───── Yêu cầu ─────

    @Getter @Setter
    public static class Create {
        private DocType docType;
        private LocalDate docDate;
        private Long warehouseId;
        private Long toWarehouseId;
        private String counterparty;
        private String reason;
        private Long templateId;
    }

    @Getter @Setter
    public static class UpdateHeader {
        private LocalDate docDate;
        private Long warehouseId;
        private Long toWarehouseId;
        private String counterparty;
        private String reason;
    }

    @Getter @Setter
    public static class HeaderValues {
        private Map<String, Object> values;
    }

    @Getter @Setter
    public static class LineInput {
        private Long itemId;
        private BigDecimal quantity;
        private BigDecimal unitCost;
        private String note;
        private Map<String, Object> fields;
    }

    @Getter @Setter
    public static class AddLines {
        private List<LineInput> lines;
    }

    @Getter @Setter
    public static class PatchLine {
        private BigDecimal quantity;
        private boolean quantitySet;
        private BigDecimal unitCost;
        private boolean unitCostSet;
        private String note;
        private boolean noteSet;
        private Map<String, Object> fields;

        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; this.quantitySet = true; }
        public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; this.unitCostSet = true; }
        public void setNote(String note) { this.note = note; this.noteSet = true; }
    }

    @Getter @Setter
    public static class DeleteLines {
        private List<Long> lineIds;
    }

    // ───── Dán / nhập dòng ─────

    @Getter @Setter
    public static class PasteRow {
        private String code;
        private BigDecimal quantity;
        private BigDecimal unitCost;
        private String note;
    }

    @Getter @Setter
    public static class PastePreviewRequest {
        private List<PasteRow> rows;
    }

    @Getter @Setter
    public static class ApplyRow {
        private Long itemId;
        private BigDecimal quantity;
        private BigDecimal unitCost;
        private String note;
    }

    @Getter @Setter
    public static class PasteApplyRequest {
        private List<ApplyRow> rows;
    }

    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class PasteResultRow {
        private int index;
        private String code;
        private String status;
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String matchedType;
        private List<Hit> candidates;
        private String message;
    }

    @Getter @Builder
    public static class PastePreview {
        private int validCount;
        private int notFoundCount;
        private int ambiguousCount;
        private List<PasteResultRow> rows;
    }

    /** Gợi ý hàng (cùng dạng ItemHit của hợp đồng). */
    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Hit {
        private Long id;
        private String code;
        private String name;
        private String unit;
        private String kind;
        private boolean hasBom;
        private boolean ownStock;
        private BigDecimal stock;
        private String matchedCode;
        private String matchedType;
    }

    @Getter @Builder
    public static class PdfLink {
        private String url;
        private java.time.Instant expiresAt;
        private String fileName;
    }
}
