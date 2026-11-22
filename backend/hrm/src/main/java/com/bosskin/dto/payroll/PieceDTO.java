package com.bosskin.dto.payroll;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Lương theo sản phẩm (V68, docs/thiet-ke/luong-san-pham.md). */
public final class PieceDTO {
    private PieceDTO() {}

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ProductUpsert {
        /** Chỉ dùng khi tạo; mã không đổi. */
        private String code;
        private String name;
        private String unit;
        /** Không gửi = giữ nguyên (khi tạo: bật). */
        private Boolean active;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class PriceUpsert {
        @NotNull private LocalDate effectiveFrom;
        @NotNull private BigDecimal price;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PriceRow {
        private Long id;
        private LocalDate effectiveFrom;
        private BigDecimal price;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProductResponse {
        private Long id;
        private String code;
        private String name;
        private String unit;
        private boolean active;
        /** Đơn giá hiệu lực hôm nay (null = chưa có mốc giá nào ≤ hôm nay). */
        private BigDecimal currentPrice;
        /** Mới nhất trước. */
        private List<PriceRow> prices;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class EntryUpsert {
        /** Trống = chính mình. */
        private Long employeeId;
        @NotNull private LocalDate workDate;
        @NotNull private Long productId;
        private int quantity;
        private String note;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class RejectRequest {
        private String reason;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class BulkApproveRequest {
        @NotNull private LocalDate from;
        @NotNull private LocalDate to;
        /** Trống = mọi nhân viên người gọi duyệt được. */
        private List<Long> employeeIds;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BulkApproveResult {
        private int approved;
        private int skipped;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EntryResponse {
        private Long id;
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private String departmentName;
        private LocalDate workDate;
        private Long productId;
        private String productCode;
        private String productName;
        private String unit;
        private int quantity;
        private String note;
        private String status;
        /** Thành tiền tạm tính = số lượng × đơn giá hiệu lực × hệ số bậc lương hiện tại (null nếu chưa có giá). */
        private BigDecimal amount;
        private String rejectReason;
        private Long createdBy;
        private LocalDateTime createdAt;
        private LocalDateTime approvedAt;
        /** Người gọi sửa / xoá được bản ghi này. */
        private boolean canEdit;
        /** Người gọi duyệt / từ chối được bản ghi này. */
        private boolean canReview;
    }

    /** Nhân viên ở bậc theo sản phẩm mà người gọi ghi được sản lượng (chính mình hoặc trong phạm vi PIECE_EDIT). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EmployeeOption {
        private Long id;
        private String code;
        private String name;
        private String departmentName;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EntryPage {
        private List<EntryResponse> content;
        private long total;
        /** Tổng thành tiền tạm tính của các bản ghi trong trang (null bị bỏ qua). */
        private BigDecimal pageAmount;
    }
}
