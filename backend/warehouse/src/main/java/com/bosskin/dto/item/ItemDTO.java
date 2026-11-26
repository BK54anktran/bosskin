package com.bosskin.dto.item;

import com.bosskin.entity.item.CodeType;
import com.bosskin.entity.item.ItemKind;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** DTO của hàng (sản phẩm / vật tư), mã phụ và định mức BOM — dạng JSON theo docs/thiet-ke/warehouse-api.md. */
public final class ItemDTO {
    private ItemDTO() {}

    @Getter @Setter
    public static class Response {
        private Long id;
        private String code;
        private String name;
        private String unit;
        private ItemKind kind;
        private String itemGroup;
        private BigDecimal minStock;
        private BigDecimal purchasePrice;
        private String description;
        private String imageUrl;
        private boolean active;
        private boolean hasBom;
        private boolean ownStock;
        /** Chỉ khi lọc theo kho: tồn ở kho đó (null với sản phẩm có định mức không có tồn riêng). */
        private BigDecimal stock;
        private List<CodeDTO> codes = new ArrayList<>();
    }

    /** Tạo / sửa hàng: mã không đổi sau khi tạo (gửi đúng mã cũ thì bỏ qua). Trường không gửi khi sửa → null (xoá). */
    @Getter @Setter
    public static class Upsert {
        private String code;
        private String name;
        private String unit;
        private ItemKind kind;
        private String itemGroup;
        private BigDecimal minStock;
        private BigDecimal purchasePrice;
        private String description;
        private String imageUrl;
        /** Không gửi → giữ nguyên khi sửa, bật khi tạo. */
        private Boolean active;
        /** Chỉ cho sản phẩm có định mức. Không gửi → giữ nguyên khi sửa, tắt khi tạo. */
        private Boolean ownStock;
    }

    @Getter @Setter
    public static class ActiveRequest {
        private boolean active;
    }

    @Getter @Setter
    public static class CodeDTO {
        private Long id;
        private CodeType codeType;
        private String code;
        private String supplier;
        private String note;
    }

    @Getter @Setter
    public static class CodesRequest {
        private List<CodeDTO> codes = new ArrayList<>();
    }

    @Getter @Setter
    public static class BomLineResponse {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private BigDecimal quantity;
        private String note;
    }

    @Getter @Setter
    public static class BomLineRequest {
        private Long itemId;
        private BigDecimal quantity;
        private String note;
    }

    @Getter @Setter
    public static class BomRequest {
        private List<BomLineRequest> lines = new ArrayList<>();
    }

    /** Một kết quả gợi ý khi tìm hàng (ô tìm hàng, quét mã). */
    @Getter @Setter
    public static class Hit {
        private Long id;
        private String code;
        private String name;
        private String unit;
        private ItemKind kind;
        private boolean hasBom;
        private boolean ownStock;
        /** Tồn ở kho {@code warehouseId} (chỉ khi gửi kho và người gọi được thấy kho đó). */
        private BigDecimal stock;
        private String matchedCode;
        private CodeType matchedType;
    }
}
