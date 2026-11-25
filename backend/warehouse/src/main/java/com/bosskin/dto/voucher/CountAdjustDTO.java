package com.bosskin.dto.voucher;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTO điều chỉnh chênh lệch tồn từ phiếu tồn (đếm): xem trước chênh lệch và sinh phiếu nhập (thừa) / phiếu xuất (thiếu) nháp. */
public final class CountAdjustDTO {

    private CountAdjustDTO() {}

    /** Một mặt hàng của phiếu tồn: số đếm so với tồn sổ sách HIỆN TẠI của kho (có thể đã đổi từ lúc đếm). */
    @Getter @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Line {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        /** Số đếm thực tế. */
        private BigDecimal counted;
        /** Tồn sổ sách lúc ghi sổ phiếu tồn. */
        private BigDecimal bookAtCount;
        /** Tồn sổ sách hiện tại. */
        private BigDecimal currentBook;
        /** Chênh lệch = số đếm − tồn hiện tại: dương = thừa (sẽ nhập), âm = thiếu (sẽ xuất). */
        private BigDecimal variance;
        /** Đã có phiếu điều chỉnh (chưa huỷ) cho hàng này từ phiếu tồn này. */
        private boolean alreadyAdjusted;
        /** Giá vốn hiện tại và trị giá chênh lệch; chỉ khi xem được giá vốn. */
        private BigDecimal unitCost;
        private BigDecimal value;
    }

    @Getter @Builder
    public static class Preview {
        private Long countDocId;
        private String countDocNo;
        private LocalDate countDate;
        private Long warehouseId;
        private boolean costVisible;
        private List<Line> lines;
    }

    @Getter @Setter
    public static class Request {
        /** Chỉ điều chỉnh các hàng này; null / rỗng = mọi hàng còn chênh lệch và chưa điều chỉnh. */
        private List<Long> itemIds;
    }

    /** Phiếu nháp đã tạo (null nếu không có hàng thừa / thiếu); người dùng xem lại rồi ghi sổ để xác nhận. */
    @Getter @Builder
    public static class Result {
        private VoucherDTO.Detail receipt;
        private VoucherDTO.Detail issue;
        /** Số hàng bỏ qua (không chênh lệch hoặc đã điều chỉnh). */
        private int skipped;
    }
}
