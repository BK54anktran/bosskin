package com.bosskin.dto.voucher;

import com.bosskin.entity.voucher.DocType;
import com.bosskin.entity.voucher.FieldScope;
import com.bosskin.entity.voucher.FieldType;
import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** DTO của mẫu phiếu (hợp đồng: docs/thiet-ke/warehouse-api.md mục "Mẫu phiếu"). */
public class TemplateDTO {

    /** Một lựa chọn của trường kiểu SELECT. */
    @Data
    public static class Option {
        private String value;
        private String label;
        private String labelEn;
    }

    /** Trường tuỳ chọn của mẫu (đầu phiếu hoặc dòng hàng); cùng dạng với VoucherFieldDef của phiếu. */
    @Data
    public static class FieldDef {
        private Long id;
        private FieldScope scope;
        private String code;
        private String label;
        private String labelEn;
        private FieldType fieldType;
        private boolean required;
        private List<Option> options = new ArrayList<>();
        private BigDecimal minValue;
        private BigDecimal maxValue;
        private boolean showInPrint = true;
        private boolean filterEnabled;
        private int sortOrder;
    }

    @Data
    public static class Response {
        private Long id;
        private String code;
        private String name;
        private DocType docType;
        private String description;
        private int sortOrder;
        private boolean active;
        private long itemCount;
        private List<FieldDef> fields = new ArrayList<>();
    }

    /** Tạo / sửa mẫu: PUT thay cả danh sách trường. */
    @Data
    public static class Upsert {
        /** Bắt buộc khi tạo; khi sửa không gửi = giữ nguyên. */
        private String code;
        private String name;
        private DocType docType;
        private String description;
        private int sortOrder;
        private Boolean active;
        private List<FieldDef> fields = new ArrayList<>();
    }

    @Data
    public static class ActiveRequest {
        private boolean active;
    }

    /** Một hàng của mẫu. */
    @Data
    public static class ItemRow {
        private Long itemId;
        private String itemCode;
        private String itemName;
        private String unit;
        private int sortOrder;
    }

    @Data
    public static class ItemIds {
        private List<Long> itemIds = new ArrayList<>();
    }

    @Data
    public static class AddResult {
        private int added;
        private int skipped;
        private long itemCount;
    }

    @Data
    public static class RemoveResult {
        private int removed;
        private long itemCount;
    }
}
