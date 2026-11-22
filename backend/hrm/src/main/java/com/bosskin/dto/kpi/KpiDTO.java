package com.bosskin.dto.kpi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** KPI tuỳ biến theo công ty (V65, docs/thiet-ke/kpi.md). */
public class KpiDTO {

    public static final Set<String> FIELD_TYPES = Set.of("NUMBER", "MONEY", "PERCENT", "TEXT", "TEXTAREA", "DATE", "BOOL", "SELECT", "FILE");
    public static final Set<String> NUMERIC_TYPES = Set.of("NUMBER", "MONEY", "PERCENT");
    public static final Set<String> AGGS = Set.of("SUM", "AVG", "COUNT", "MIN", "MAX", "LAST");

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Option {
        private String label;
        /** Giá trị số dùng trong tính toán (trường SELECT). */
        private BigDecimal value;
    }

    /** Trường của phần "Nội dung" (màn nhập bản ghi). */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class FieldDef {
        private String code;
        private String label;
        private String type;
        private boolean required;
        private String unit;
        private List<Option> options;
        /** Cách gộp theo kỳ cho biến công thức (SUM, AVG, COUNT, MIN, MAX, LAST). */
        private String agg;
    }

    /** Chỉ tiêu của phần "Mục tiêu": một trường số + cách gộp + trọng số. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class IndicatorDef {
        private String code;
        private String label;
        /** Mã trường nguồn. */
        private String field;
        private String agg;
        /** Trọng số (%), tổng các chỉ tiêu = 100. */
        private BigDecimal weight;
        /** HIGHER (càng cao càng tốt, mặc định) | LOWER (càng thấp càng tốt). */
        private String direction;
    }

    /** Bậc thang: điểm tổng ≥ {@code from} (%) → hệ số {@code factor}, xếp loại {@code label}. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ScaleStep {
        private BigDecimal from;
        private BigDecimal factor;
        private String label;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Spec {
        private List<FieldDef> fields;
        private List<IndicatorDef> indicators;
        private List<ScaleStep> scale;
        /** Trần tỷ lệ hoàn thành mỗi chỉ tiêu (%), mặc định 150. */
        private BigDecimal capPercent;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class SetUpsert {
        @NotBlank @Size(max = 20) private String code;
        @NotBlank @Size(max = 120) private String name;
        @Size(max = 500) private String description;
        @NotBlank private String periodType;
        @NotNull @Size(min = 1, max = 12) private List<Integer> calcMonths;
        private boolean active = true;
        private boolean selfEntry;
        @Size(max = 30) private List<Long> viewRoleIds;
        @Size(max = 30) private List<Long> writeRoleIds;
        @NotNull private Spec spec;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SetResponse {
        private Long id;
        private String code;
        private String name;
        private String description;
        private String periodType;
        private List<Integer> calcMonths;
        private boolean active;
        private boolean selfEntry;
        private int version;
        private List<Long> viewRoleIds;
        private List<Long> writeRoleIds;
        private Spec spec;
        /** Người gọi có ghi được bản ghi cho ai đó trong bộ này (không tính phạm vi từng người). */
        private boolean canWrite;
        private LocalDateTime createdAt;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AssignmentUpsert {
        @NotNull private Long employeeId;
        @NotNull private LocalDate fromDate;
        private LocalDate toDate;
    }

    /** Gán nhiều người cùng khoảng ngày; người lỗi (trùng ngày, ngoài phạm vi…) được bỏ qua và báo lại. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AssignmentBulk {
        @NotNull @jakarta.validation.constraints.Size(min = 1, max = 2000) private List<Long> employeeIds;
        @NotNull private LocalDate fromDate;
        private LocalDate toDate;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AssignmentBulkResult {
        private int created;
        private List<Skipped> skipped;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Skipped {
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        /** Mã lỗi {@code error.*}. */
        private String error;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AssignmentResponse {
        private Long id;
        private Long setId;
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private LocalDate fromDate;
        private LocalDate toDate;
    }

    /** Mục tiêu của một người ở một tháng tính: mã chỉ tiêu → mục tiêu. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class TargetUpsert {
        @NotNull private Long employeeId;
        @NotNull private Integer year;
        @NotNull private Integer month;
        @NotNull private Map<String, BigDecimal> targets;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TargetResponse {
        private Long employeeId;
        private int year;
        private int month;
        private Map<String, BigDecimal> targets;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class EntryUpsert {
        @NotNull private Long employeeId;
        @NotNull private LocalDate entryDate;
        @NotNull private Map<String, Object> values;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class FileView {
        private Long id;
        private String fieldCode;
        private String fileName;
        private String contentType;
        private long size;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EntryResponse {
        private Long id;
        private Long setId;
        private int setVersion;
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private LocalDate entryDate;
        private Map<String, Object> values;
        private List<FileView> files;
        /** Người gọi sửa / xoá được bản ghi này. */
        private boolean canEdit;
        private Long createdBy;
        private LocalDateTime createdAt;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PageResult<T> {
        private List<T> content;
        private long total;
    }

    /** Kết quả KPI của một người ở một kỳ (xem trước, không ghi). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class IndicatorResult {
        private String code;
        private String label;
        private BigDecimal actual;
        private BigDecimal target;
        /** Tỷ lệ hoàn thành sau khi cắt trần (%). */
        private BigDecimal completion;
        /** Tỷ lệ chưa cắt trần (%). */
        private BigDecimal rawCompletion;
        private BigDecimal weight;
        /** Thiếu mục tiêu (trống hoặc 0) → tỷ lệ 0. */
        private boolean missingTarget;
    }

    /** Kết quả của mọi người ở một tháng tính + khoảng ngày KPI (null nếu tháng đó không phải tháng tính). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ResultPage {
        private LocalDate from;
        private LocalDate to;
        private List<ResultRow> rows;
        /** Tổng số người sau lọc (trước phân trang) + đếm theo mức điểm: ≥ 100%, 60–99%, dưới 60%, chưa có mục tiêu. */
        private int total;
        private int high;
        private int mid;
        private int low;
        private int noTarget;
    }

    /** Kết quả KPI của một nhân viên ở một tháng tính (màn "Bản ghi & kết quả"). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ResultRow {
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private String departmentName;
        private Result result;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class Result {
        private Long setId;
        private String setCode;
        private Long employeeId;
        private LocalDate from;
        private LocalDate to;
        private int version;
        /** Tháng không thuộc "tháng tính" → mọi giá trị bằng 0, {@code inPeriod} = false. */
        private boolean inPeriod;
        private List<IndicatorResult> indicators;
        private BigDecimal score;
        private BigDecimal factor;
        private String grade;
        private Map<String, BigDecimal> fieldValues;
    }
}
