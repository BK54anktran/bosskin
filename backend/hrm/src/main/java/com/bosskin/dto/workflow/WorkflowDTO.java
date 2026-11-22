package com.bosskin.dto.workflow;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Quy trình tự tạo (V52): mẫu đơn + đơn đã gửi. */
public class WorkflowDTO {

    public static final Set<String> FIELD_TYPES =
        Set.of("TEXT", "TEXTAREA", "NUMBER", "MONEY", "DATE", "SELECT", "BOOL", "FILE", "EMPLOYEE");
    public static final Set<String> STEP_KINDS = Set.of("DIRECT_MANAGER", "MANAGER_LEVEL", "ROLE", "USER");
    /** Hành động tự đổi dữ liệu (đợt 2) → nguồn của ô "giá trị mới": SALARY_GRADE / POSITION / DEPARTMENT. */
    public static final java.util.Map<String, String> ACTIONS =
        java.util.Map.of("SET_SALARY_GRADE", "SALARY_GRADE", "SET_POSITION", "POSITION", "TRANSFER_DEPARTMENT", "DEPARTMENT");

    /** Một ô của biểu mẫu. {@code key} cố định để giá trị cũ vẫn khớp khi sửa nhãn. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FieldDef {
        private String key;
        private String label;
        private String type;
        private boolean required;
        private List<String> options;
        /** Chỉ cho ô SELECT: CUSTOM (tự nhập {@code options}, mặc định) hoặc lấy từ danh sách có sẵn của công ty. */
        private String source;
    }

    /** Một bước duyệt: quản lý trực tiếp, cấp trên N, một vai trò hoặc một người cụ thể. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @JsonIgnoreProperties(ignoreUnknown = true)
    public static class StepDef {
        private String name;
        private String kind;
        private Integer level;
        private Long roleId;
        private Long userId;
        /** Chỉ có ở phản hồi: tên vai trò / người được chỉ định. */
        private String targetName;
        /** APPROVE (mặc định) = bước duyệt; ACTION = hành động tự thực thi sau các bước duyệt trước nó. */
        private String type;
        /** Bước ACTION: mã hành động trong {@link #ACTIONS}. */
        private String action;
        /** Bước ACTION: tham số → khoá ô của biểu mẫu: employee (ô Nhân viên), value (ô chọn giá trị mới), date (ô Ngày hiệu lực). */
        private java.util.Map<String, String> params;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class TemplateUpsert {
        @NotBlank @Size(max = 120) private String name;
        @Size(max = 500) private String description;
        private boolean active = true;
        @NotNull @Size(min = 1, max = 30) private List<FieldDef> fields;
        @NotNull @Size(min = 1, max = 10) private List<StepDef> steps;
        /** Vai trò được gửi / được xem đơn của mẫu; trống = không giới hạn thêm. */
        @Size(max = 30) private List<Long> submitRoleIds;
        @Size(max = 30) private List<Long> viewRoleIds;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TemplateResponse {
        private Long id;
        private String name;
        private String description;
        private boolean active;
        private int version;
        private List<FieldDef> fields;
        private List<StepDef> steps;
        private List<Long> submitRoleIds;
        private List<Long> viewRoleIds;
        private LocalDateTime createdAt;
    }

    /** Vai trò và người dùng có thể chọn làm người duyệt khi dựng quy trình. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ApproverOptions {
        private List<Map<String, Object>> roles;
        private List<Map<String, Object>> users;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SubmitBody {
        @NotNull private Long templateId;
        private Map<String, Object> values;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ResubmitBody {
        private Map<String, Object> values;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class NoteBody {
        @Size(max = 1000) private String note;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Summary {
        private Long id;
        private String templateName;
        private String status;
        private Long requesterUserId;
        private String requesterName;
        private int currentStep;
        private int stepCount;
        private String currentStepName;
        private LocalDateTime createdAt;
        private LocalDateTime finishedAt;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class StepView {
        private String name;
        private String kind;
        /** APPROVE | ACTION */
        private String type;
        private String action;
        /** DONE | CURRENT | WAITING | REJECTED | CANCELLED | FAILED (bước hành động lỗi) */
        private String state;
        private List<String> approvers;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ActionView {
        private int step;
        private String action;
        private String actorName;
        private String note;
        private LocalDateTime at;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class FileView {
        private Long id;
        private String fieldKey;
        private String fileName;
        private String contentType;
        private long size;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Detail {
        private Long id;
        private Long templateId;
        private String templateName;
        private String status;
        private int currentStep;
        private Long requesterUserId;
        private String requesterName;
        private LocalDateTime createdAt;
        private LocalDateTime finishedAt;
        private List<FieldDef> fields;
        private Map<String, Object> values;
        /** Ô chọn nhân viên: id → tên hiển thị. */
        private Map<String, String> valueLabels;
        private List<StepView> steps;
        private List<ActionView> actions;
        private List<FileView> files;
        private boolean canAct;
        private boolean canResubmit;
        private boolean canCancel;
        /** Đơn dừng ở bước hành động lỗi và người xem có WORKFLOW_MANAGE: được thực thi lại. */
        private boolean canRetry;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PageResult<T> {
        private List<T> content;
        private long total;
    }
}
