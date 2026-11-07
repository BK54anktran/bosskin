package com.bosskin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Máy chấm công và lượt quẹt (V59). */
public class TimeclockDTO {

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class DeviceResponse {
        private Long id;
        private String vendor;
        private String serialNo;
        private String name;
        private boolean active;
        private LocalDate acceptFrom;
        private LocalDateTime lastSeenAt;
        private String lastIp;
        private LocalDateTime lastPunchAt;
        /** Trạng thái hoạt động: DISABLED (đã tắt) | NEVER (chưa kết nối lần nào) | ONLINE | OFFLINE (quá lâu không kết nối) | ERROR (lần gọi vào máy gần nhất lỗi). */
        private String status;
        /** Cách đọc dữ liệu (máy loại chung, hoặc máy khác khi dùng nhập file); null = chưa khai báo. */
        private TimeclockMapping mapping;
        /** Máy HTTP_PULL: cách gọi vào máy (không có mật khẩu). */
        private TimeclockPull pull;
        /** Máy HTTP_PULL: đã lưu mật khẩu / token. */
        private boolean pullHasSecret;
        private LocalDateTime pullLastAt;
        /** Mã lỗi lần gọi gần nhất ({@code http_401}, {@code timeout}, {@code connect}…); null = thành công. */
        private String pullLastError;
        /** Số lần đồng bộ lỗi liên tiếp (0 = lần gần nhất thành công). */
        private int consecutiveFailures;
        /** Máy loại chung: đã có mã bí mật nhận dữ liệu. */
        private boolean hasToken;
        /** Còn thiếu bí mật để bật máy (suy ra từ dữ liệu): HTTP_PULL có kiểu xác thực mà chưa có mật khẩu / token, hoặc máy loại chung chưa có mã nhận dữ liệu. Máy tạo từ gói AI / Excel thường ở trạng thái này. */
        private boolean pendingSecret;
        /** Cấu hình riêng của driver (ZK_TCP, WEBSOCKET, MQTT…) — KHÔNG có bí mật; chỉ người quản lý mới thấy. */
        private com.fasterxml.jackson.databind.JsonNode driverConfig;
        /** Tên các bí mật đã lưu (vd. {@code commKey}) — không bao giờ trả giá trị. */
        private java.util.List<String> secretsSet;
        private Integer configVersion;
        private LocalDateTime configUpdatedAt;
        private LocalDateTime lastSyncOkAt;
        private LocalDateTime lastErrorAt;
        private LocalDateTime lastEventAt;
        /** Mã bí mật nhận dữ liệu — chỉ trả đúng một lần, khi tạo máy hoặc tạo lại mã; lần khác là null. */
        private String ingestToken;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class DeviceUpsert {
        /** Chỉ dùng khi tạo: ZK_ADMS (mặc định), GENERIC, HTTP_PULL, ZK_TCP, WEBSOCKET hoặc MQTT. */
        @Size(max = 20)
        private String vendor;
        /** Chỉ dùng khi tạo: mã mẫu có sẵn ({@code GET /timeclock/templates}); {@code mapping} / {@code pull} gửi kèm thì ghi đè phần tương ứng của mẫu. */
        @Size(max = 40)
        private String template;
        /** Giá trị các trường của mẫu (host, tên đăng nhập, mật khẩu…). */
        private java.util.Map<String, String> templateValues;
        /** Cách đọc dữ liệu; bắt buộc với máy GENERIC và HTTP_PULL. Trống khi sửa = giữ nguyên. */
        private TimeclockMapping mapping;
        /** Cách gọi vào máy; bắt buộc với máy HTTP_PULL. Trống khi sửa = giữ nguyên; mật khẩu trống = giữ mật khẩu cũ. */
        private TimeclockPull pull;
        /** Cấu hình của driver mới (ZK_TCP…): JSON object, không chứa bí mật. Trống khi sửa = giữ nguyên. */
        private com.fasterxml.jackson.databind.JsonNode driverConfig;
        /** Bí mật (vd. {@code commKey}): chỉ ghi. Thiếu khoá = giữ giá trị cũ; chuỗi rỗng = xoá. */
        private java.util.Map<String, String> secrets;
        /** Chỉ dùng khi tạo; không đổi được sau đó. */
        @Size(max = 40)
        private String serialNo;
        @NotBlank @Size(max = 100)
        private String name;
        /** Trống = bật. */
        private Boolean active;
        /** Trống = hôm nay (lúc tạo) / giữ nguyên (lúc sửa). */
        private LocalDate acceptFrom;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PunchResponse {
        private Long id;
        private Long deviceId;
        private String deviceName;
        private String code;
        private LocalDateTime punchedAt;
        private Long employeeId;
        private String employeeCode;
        private String employeeName;
        private String status;
        /** Mã lỗi {@code error.timeclock.*} khi bị từ chối. */
        private String reason;
        private Long attendanceId;
        private LocalDateTime receivedAt;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UnmappedResponse {
        private String code;
        private long punchCount;
        private LocalDateTime lastPunchAt;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class AssignRequest {
        @NotNull
        private Long employeeId;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ReprocessRequest {
        @NotNull
        private LocalDate from;
        @NotNull
        private LocalDate to;
    }

    /** Kết quả xử lý lại: số lượt theo trạng thái mới. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ReprocessResult {
        private int applied;
        private int duplicate;
        private int unmapped;
        private int rejected;
    }

    /** Một mẫu cấu hình có sẵn. {@code verified} = đã đối chiếu với dữ liệu thật của máy (hiện chưa mẫu nào). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PresetResponse {
        private String id;
        private boolean verified;
        private TimeclockMapping mapping;
    }

    /** Thử cấu hình trên dữ liệu mẫu: không ghi gì. QUERY: mẫu là chuỗi tham số {@code code=1001&time=…}. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class MappingTestRequest {
        @NotNull
        private TimeclockMapping mapping;
        @NotNull @Size(max = 65536)
        private String sample;
        /** Header giả định của yêu cầu máy đẩy lên (cho trường dạng {@code header:Tên}); tối đa 30 header. */
        @Size(max = 30)
        private java.util.Map<String, String> headers;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ParsedRow {
        private int line;
        private String code;
        private LocalDateTime at;
        /** Mã lỗi {@code error.timeclock.row_*}; null = đọc được. */
        private String error;
        /** Xem trước nhập file: NEW | EXISTING | BEFORE_ACCEPT | UNMAPPED | INVALID. */
        private String status;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MappingTestResponse {
        private int total;
        private int valid;
        private int invalid;
        private java.util.List<ParsedRow> rows;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ImportPreview {
        private int total;
        private int invalid;
        private int newCount;
        private int existing;
        private int beforeAcceptFrom;
        private int unmapped;
        private java.util.List<UnmappedResponse> unmappedCodes;
        /** Tối đa 100 dòng đầu + các dòng lỗi. */
        private java.util.List<ParsedRow> rows;
    }

    /** Kết quả nhận dữ liệu (máy đẩy qua HTTP hoặc nhập file): số lượt theo trạng thái. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class IngestResult {
        private int received;
        private int applied;
        private int duplicate;
        private int unmapped;
        private int rejected;
        /** Lượt đã có từ trước (máy gửi lại). */
        private int existing;
        /** Dòng không đọc được. */
        private int invalid;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TemplateField {
        private String key;
        /** TEXT | PASSWORD | SELECT. */
        private String type;
        private boolean required;
        private String defaultValue;
        private java.util.List<String> options;
    }

    /** Mẫu cấu hình theo hãng: chỉ cần nhập các {@code fields}, phần còn lại điền sẵn. Tên hiển thị do app dịch theo {@code id}. */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TemplateResponse {
        private String id;
        /** PUSH (máy đẩy lên) hoặc PULL (server gọi vào máy). */
        private String mode;
        /** Loại máy sẽ được tạo: ZK_ADMS | GENERIC | HTTP_PULL. */
        private String vendor;
        /** Đã đối chiếu với máy / tài liệu chính thức chưa (hiện chưa mẫu nào). */
        private boolean verified;
        private java.util.List<TemplateField> fields;
        private TimeclockMapping mapping;
        private TimeclockPull pull;
    }

    /** Thử kết nối: {@code deviceId} có thì dùng bí mật đã lưu của máy đó cho khoá không gửi kèm. Không ghi gì. */
    @Getter @Setter @NoArgsConstructor @AllArgsConstructor
    public static class ConnectionTestRequest {
        @NotBlank @Size(max = 20)
        private String vendor;
        private Long deviceId;
        private com.fasterxml.jackson.databind.JsonNode driverConfig;
        private java.util.Map<String, String> secrets;
        private TimeclockMapping mapping;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ConnectionTestResponse {
        private boolean ok;
        /** Mã lỗi ngắn ({@code auth}, {@code timeout}, {@code connect}…); null = thành công. */
        private String error;
        /** Tổng số bản ghi máy trả về (gồm dòng không đọc được). */
        private int total;
        /** Vài dòng mới nhất; mã nhân viên đã che. */
        private java.util.List<PreviewRow> rows;
        private String note;
    }

    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PreviewRow {
        private String code;
        private LocalDateTime at;
    }

    /** Một dòng nhật ký đồng bộ (V63). */
    @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SyncLogResponse {
        private Long id;
        private LocalDateTime at;
        /** POLL | STREAM. */
        private String kind;
        /** AUTO | MANUAL. */
        private String runBy;
        private Long userId;
        private boolean ok;
        private String errorCode;
        private String note;
        private int received;
        private int applied;
        private int duplicate;
        private int unmapped;
        private int rejected;
        private int existing;
        private int invalid;
        private int durationMs;
    }
}
