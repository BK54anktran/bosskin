package com.bosskin.dto.company;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DepartmentDTO {

    @Data
    public static class CreateRequest {
        @NotBlank
        @Size(max = 100)
        private String name;

        @NotBlank
        @Size(max = 20)
        private String code;

        private String description;
        private Long parentId;
        private Long managerId;
        /** Trường lõi không biết (module khác bổ sung, vd. chấm công của phòng ban) — giữ nguyên tên khoá JSON; xem {@code DepartmentExtension}. */
        @JsonIgnore
        private Map<String, Object> extras = new LinkedHashMap<>();

        @JsonAnySetter
        public void putExtra(String key, Object value) { extras.put(key, value); }
    }

    @Data
    @Builder
    public static class Response {
        private Long id;
        private String name;
        private String code;
        private String description;
        private Long parentId;
        private String parentName;
        private int level;
        private int employeeCount;
        private Long managerId;
        private String managerName;
        private List<Response> children;
        /** Trường bổ sung của module (đưa ra JSON phẳng). */
        @JsonIgnore
        private Map<String, Object> extras;

        @JsonAnyGetter
        public Map<String, Object> anyExtras() { return extras == null ? Map.of() : extras; }
    }

    @Data
    @Builder
    public static class FlatItem {
        private Long id;
        private String name;
        private String code;
        private String description;
        private Long parentId;
        private String parentName;
        private String parentCode;
        private int level;
        private int employeeCount;
        /** Trường bổ sung của module (đưa ra JSON phẳng). */
        @JsonIgnore
        private Map<String, Object> extras;

        @JsonAnyGetter
        public Map<String, Object> anyExtras() { return extras == null ? Map.of() : extras; }
    }

    @Data
    public static class ImportRow {
        private String code;
        private String name;
        private String parentCode;
        private String description;
        /** Ô của cột bổ sung do module khai báo (khoá cột → giá trị chữ). */
        private Map<String, String> extras = new LinkedHashMap<>();

        public String extra(String key) { return extras.get(key); }

        public void putExtra(String key, String value) { extras.put(key, value); }
        /** "x", "X", "1", "true" → xóa phòng ban này */
        private String delete;

        public boolean isMarkedDelete() {
            if (delete == null) return false;
            String v = delete.trim().toLowerCase();
            return v.equals("x") || v.equals("delete") || v.equals("1") || v.equals("true");
        }
    }

    @Data
    @Builder
    public static class ImportDiff {
        /** "CREATE" | "UPDATE" | "NO_CHANGE" | "DELETE" */
        private String action;
        private String code;
        private String name;
        private String parentCode;
        private String description;
        /** Giá trị hiển thị của phần bổ sung (khoá phẳng: latitude, longitude, radiusMeters… do module quyết định). */
        @JsonIgnore
        private Map<String, String> extras;

        @JsonAnyGetter
        public Map<String, String> anyExtras() { return extras == null ? Map.of() : extras; }

        private java.util.List<FieldChange> changes;
        /** Cảnh báo liên đới khi xóa (nhân viên, chức vụ, phòng con) */
        private java.util.List<String> warnings;
    }

    @Data
    @Builder
    public static class FieldChange {
        private String field;
        private String oldValue;
        private String newValue;
    }
}
