package com.bosskin.dto.timeclock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

/**
 * Cấu hình để server gọi vào máy / phần mềm hãng lấy lượt quẹt (V61). Phản hồi được đọc bằng {@link TimeclockMapping} của máy.
 *
 * <p>Trong địa chỉ, giá trị header và thân có thể dùng: {@code {from}}, {@code {to}} (giờ địa phương công ty, định dạng
 * {@code placeholderFormat}, mặc định {@code yyyy-MM-dd'T'HH:mm:ss}; dùng {@code xxx} trong mẫu để kèm múi giờ),
 * {@code {fromEpoch}}, {@code {toEpoch}} (giây), {@code {username}}, {@code {password}} (tên đăng nhập / mật khẩu đã lưu — để đặt khoá API vào
 * header hoặc tham số), {@code {token}} (sau bước đăng nhập), {@code {page}}, {@code {offset}}, {@code {pageSize}} (phân trang). Khoảng thời gian = từ (bây giờ − {@code windowMinutes}) tới bây giờ; lượt đã có thì bỏ qua nên cửa sổ gối nhau là an toàn.
 * Không hỗ trợ kết nối WebSocket (máy chỉ đẩy qua WebSocket thì chưa dùng được).
 */
@Getter @Setter @NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TimeclockPull {
    public static final String NONE = "NONE";
    public static final String BASIC = "BASIC";
    public static final String DIGEST = "DIGEST";
    public static final String BEARER = "BEARER";

    private String url;
    /** GET (mặc định) hoặc POST. */
    private String method;
    private Map<String, String> headers;
    /**
     * Tham số URL tuỳ chỉnh (thêm / sửa / xoá từng tham số, như {@code headers}): nối vào cuối {@code url} lúc gọi, giá trị có thể dùng biến {@code {…}}.
     * Không gửi (null) khi sửa từ màn hình cũ = giữ nguyên; rỗng = xoá hết.
     */
    private Map<String, String> queryParams;
    /**
     * Tên header / tham số URL được BẢO VỆ (biểu tượng khoá): giá trị không xuất ra gói AI / Excel, không trả cho màn hình (hiện {@code ********};
     * gửi lại dấu đó = giữ giá trị đã lưu). Không gửi (null) = màn hình cũ: dòng đã có giữ trạng thái đã lưu, dòng mới thêm theo mặc định
     * (tên không nằm trong danh sách tên an toàn thì khoá). Có gửi (kể cả rỗng) = đúng danh sách đó.
     */
    private java.util.List<String> lockedHeaders;
    private java.util.List<String> lockedParams;
    /** Thân yêu cầu (POST), có thể chứa {from} / {to}. */
    private String body;
    private String authType;
    private String username;
    /** Mật khẩu (BASIC / DIGEST) hoặc token (BEARER): chỉ nhận vào, không bao giờ trả ra. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;
    /** Chu kỳ gọi, giây (30–86400, mặc định 300). */
    private Integer intervalSeconds;
    /** Hạn một yêu cầu HTTP, giây (5–120, mặc định 20). Không gửi (null) từ màn hình cũ = giữ giá trị đã lưu. */
    private Integer timeoutSeconds;
    /** Số lần thử lại tức thì khi lỗi tạm thời (kết nối, quá hạn, 429, 5xx), 0–3, mặc định 0. Không gửi (null) từ màn hình cũ = giữ giá trị đã lưu. */
    private Integer maxRetries;
    /** Lấy dữ liệu của bao nhiêu phút gần nhất (10–44640, mặc định 1440). */
    private Integer windowMinutes;
    private String placeholderFormat;
    /** Múi giờ của {from}/{to}: COMPANY (mặc định), UTC, tên IANA hoặc độ lệch. */
    private String placeholderZone;

    // ── Đăng nhập lấy token trước khi gọi (tuỳ chọn) ──
    /** Có địa chỉ này thì mỗi lần gọi server đăng nhập trước, lấy token (đường dẫn trong JSON phản hồi, hoặc header phản hồi) rồi dùng {@code {token}}. */
    private String loginUrl;
    private String loginMethod;
    private String loginBody;
    /** Đường dẫn chấm tới token trong JSON phản hồi đăng nhập. */
    private String tokenPath;
    /** Hoặc tên header phản hồi chứa token / mã phiên. */
    private String tokenHeader;

    // ── Phân trang (tuỳ chọn) ──
    /** Số bản ghi mỗi trang; có giá trị thì gọi lặp ({@code {page}} từ 1, {@code {offset}} từ 0, {@code {pageSize}}) tới khi trang thiếu / rỗng hoặc đủ {@code maxPages}. */
    private Integer pageSize;
    private Integer maxPages;
}
