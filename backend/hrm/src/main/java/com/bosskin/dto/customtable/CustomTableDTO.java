package com.bosskin.dto.customtable;

import lombok.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** DTO của bảng dữ liệu tuỳ biến (V115). */
public class CustomTableDTO {

    /** Một cột khi lưu bảng: {@code key} rỗng = cột mới; cột cũ không có trong danh sách bị ẩn (dữ liệu giữ nguyên). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ColumnUpsert {
        private String key;
        private String label;
        private String groupLabel;
        private String description;
        private String type;
        private Boolean required;
        private List<String> options;
        private Integer decimals;
        private Boolean showInList;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TableUpsert {
        private String code;
        private String name;
        private String icon;
        private Boolean showInMenu;
        private Integer menuOrder;
        private List<Long> viewRoleIds;
        private List<Long> editRoleIds;
        private String selfEntry;
        private String addLabel;
        private List<ColumnUpsert> columns;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ColumnResponse {
        private String key;
        private String label;
        private String groupLabel;
        private String description;
        private String type;
        private boolean required;
        private List<String> options;
        private int decimals;
        private boolean showInList;
        private boolean archived;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TableResponse {
        private Long id;
        private String code;
        private String name;
        private String icon;
        private boolean showInMenu;
        private int menuOrder;
        private List<Long> viewRoleIds;
        private List<Long> editRoleIds;
        private String selfEntry;
        private String addLabel;
        private List<ColumnResponse> columns;
        private long recordCount;
        /** Người gọi có xem được dòng / sửa dòng / quản lý bảng này không (cho giao diện bật tắt nút). */
        private boolean canView;
        private boolean canEdit;
        private boolean canManage;
        /** Bảng có cột Nhân viên / Phòng ban / Ngày (cột đầu tiên mỗi kiểu) — giao diện chỉ hiện bộ lọc tương ứng. */
        private boolean hasEmployee;
        private boolean hasDepartment;
        private boolean hasDate;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MenuItem {
        private String code;
        private String name;
        private String icon;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class RecordUpsert {
        /** Giá trị theo khoá cột (c1, c2…). */
        private Map<String, Object> values;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RecordResponse {
        private Long id;
        private Map<String, Object> values;
        private Long employeeId;
        private String employeeName;
        private Long departmentId;
        private String departmentName;
        private LocalDate recordDate;
        private boolean canEdit;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RecordPage {
        private List<RecordResponse> items;
        private long total;
        private int page;
        private int size;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EmployeeOption {
        private Long id;
        private String code;
        private String name;
        private String department;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EmployeeOptionPage {
        private List<EmployeeOption> items;
        private long total;
        private int page;
        private int size;
    }

    /** Nhập hàng loạt bằng JSON (cho MCP / tích hợp): {@code id} trống = thêm dòng, có = sửa dòng đó; tất cả hoặc không dòng nào. */
    @Getter @Setter @NoArgsConstructor
    public static class BulkRequest {
        private List<BulkRow> rows;
    }

    @Getter @Setter @NoArgsConstructor
    public static class BulkRow {
        private Long id;
        private Map<String, Object> values;
    }
}
