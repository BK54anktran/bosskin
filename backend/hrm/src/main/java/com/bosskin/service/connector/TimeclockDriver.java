package com.bosskin.service.connector;

import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import com.bosskin.service.attendance.AttendancePunchService;
import com.bosskin.service.timeclock.TimeclockPunchService;

/**
 * Driver giao thức của nền tảng kết nối máy chấm công (V62). Driver chỉ lo giao tiếp với thiết bị / nguồn: xác thực giao thức, đọc dữ liệu,
 * đổi thành {@link Incoming} chuẩn hoá. Mọi lượt quẹt đều đi qua {@code TimeclockPunchService.ingest} → {@code AttendancePunchService}:
 * thêm driver mới (một {@code @Component} implement giao diện này) KHÔNG phải sửa logic ghép công.
 *
 * <p>Hai vòng đời:
 * <ul>
 *   <li>{@link Mode#POLLING}: runtime gọi {@link #poll} theo chu kỳ (kết nối → đọc → trả danh sách → ngắt). Mốc đã lấy tới, chống chiếm lượt
 *       giữa nhiều instance và ghi kết quả do runtime làm.</li>
 *   <li>{@link Mode#STREAMING}: runtime gọi {@link #open} một lần; driver tự giữ kết nối / đăng ký, nhận sự kiện liên tục, tự kết nối lại,
 *       đẩy từng lượt vào {@link PunchSink}. Chỉ một instance nghe một máy (giữ chỗ trong CSDL).</li>
 * </ul>
 *
 * <p>Driver KHÔNG được: thực thi mã từ cấu hình, để dữ liệu thiết bị quyết định địa chỉ kết nối, mở kết nối ra ngoài mà không qua {@link NetGuard}.
 */
public interface TimeclockDriver {

    enum Mode { POLLING, STREAMING }

    /** Mã loại máy ({@code timeclock_devices.vendor}). */
    String type();

    Mode mode();

    /** Tên các bí mật driver cần (vd. {@code password}, {@code commKey}). API nhận trong {@code secrets}; không bao giờ trả ra. */
    default Set<String> secretKeys() {
        return Set.of();
    }

    /**
     * Kiểm tra và chuẩn hoá cấu hình (JSON object, KHÔNG chứa bí mật). {@code secrets} là các bí mật hiệu lực (mới gửi + đã lưu) để kiểm "thiếu bí mật".
     * Sai → {@code ResponseStatusException} 400 {@code error.timeclock.config_invalid|<lý do>}.
     */
    ObjectNode normalize(JsonNode config, Map<String, String> secrets);

    /** Driver này cần "cách đọc dữ liệu" ({@code mapping}) của máy (HTTP, WebSocket, MQTT: dữ liệu tự mô tả; ZK TCP: nhị phân cố định nên không). */
    default boolean needsMapping() {
        return false;
    }

    /** Chu kỳ gọi (giây) — chỉ POLLING. */
    default int intervalSeconds(JsonNode config) {
        return 300;
    }

    /** Cửa sổ lấy dữ liệu (phút) khi chưa có mốc — chỉ POLLING. */
    default int windowMinutes(JsonNode config) {
        return 1440;
    }

    /** POLLING: lấy lượt quẹt từ {@link SyncContext#from()}. Lỗi → {@link ConnectorException}. */
    default SyncResult poll(SyncContext ctx) {
        throw new UnsupportedOperationException(type());
    }

    /** STREAMING: mở phiên nghe (trả ngay; kết nối thật và kết nối lại chạy nền). */
    default StreamSession open(StreamContext ctx, PunchSink sink) {
        throw new UnsupportedOperationException(type());
    }

    /** Thử kết nối + đọc xem trước một lượng nhỏ dữ liệu. KHÔNG được ghi gì (không ingest). */
    TestResult test(TestContext ctx);

    // ── Kiểu dữ liệu dùng chung ────────────────────────────────────────

    /** Bí mật đã giải mã của một máy. */
    record Secrets(Map<String, String> values) {
        public String get(String key) {
            return values.get(key);
        }
    }

    /**
     * {@code device} chỉ để đọc các cột thường (id, tên, mốc…); KHÔNG gọi {@code getCompany()} (LAZY, ngoài giao dịch).
     * {@code from}/{@code now}: giờ địa phương của công ty ({@code from} = mốc đã lấy tới trừ phần gối, không xa hơn cửa sổ).
     */
    record SyncContext(TimeclockDevice device, JsonNode config, Secrets secrets, TimeclockMapping mapping, ZoneId zone,
                       LocalDateTime from, LocalDateTime now, int maxRecords, long deadlineNanos) {}

    /** {@code truncated}: chạm giới hạn mà chưa hết dữ liệu (lần sau lấy tiếp từ lượt mới nhất đã đọc). {@code invalid}: số dòng không đọc được. */
    record SyncResult(List<Incoming> punches, boolean truncated, int invalid, LocalDateTime lastAt) {
        public SyncResult(List<Incoming> punches, boolean truncated, int invalid) { this(punches, truncated, invalid, null); }
    }

    record StreamContext(TimeclockDevice device, JsonNode config, Secrets secrets, TimeclockMapping mapping, ZoneId zone,
                         ScheduledExecutorService executor) {}

    /** Nơi driver streaming đẩy kết quả vào. {@link #accept} ingest ĐỒNG BỘ: ném lỗi hệ thống để nguồn gửi lại (vd. MQTT không xác nhận). */
    interface PunchSink {
        void accept(Incoming punch);

        /** Có bằng chứng còn sống (tin nhắn, pong, xác nhận) — cập nhật trạng thái. Kết nối mở mà không có tín hiệu thì KHÔNG gọi. */
        void alive();

        /** Một tin nhận được nhưng không đọc được. */
        void invalid();

        /** Phiên đang lỗi (mã ngắn như {@link ConnectorException#code()}); driver sẽ tự kết nối lại. */
        void failed(String code);
    }

    interface StreamSession extends AutoCloseable {
        @Override
        void close();
    }

    record TestContext(JsonNode config, Secrets secrets, TimeclockMapping mapping, ZoneId zone, int maxPreview, long deadlineNanos) {}

    /** Một dòng xem trước (chưa che; runtime che mã nhân viên trước khi trả ra API). */
    record PreviewRow(String code, LocalDateTime at, String error) {}

    record TestResult(boolean ok, String error, List<PreviewRow> rows, int total, String note) {
        public static TestResult failed(String code) {
            return new TestResult(false, code, List.of(), 0, null);
        }
    }
}
