package com.bosskin.controller;

import com.bosskin.service.TimeclockAdmsService;
import com.bosskin.service.TimeclockAdmsService.DeviceRef;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cổng nhận dữ liệu của máy chấm công họ ZKTeco (ADMS / iClock, V59). Nằm ngoài {@code /api/v1}: máy không đăng nhập,
 * chỉ gửi số serial — máy phải được công ty khai báo trước, máy lạ bị bỏ qua (vẫn trả OK để máy không thử lại mãi).
 * Chuỗi bảo mật riêng ở {@code SecurityConfig} ({@code /iclock/**} công khai). Mã phản hồi và dòng phản hồi bắt tay
 * theo các cài đặt ADMS mã nguồn mở, <b>chưa kiểm chứng trên máy thật</b>.
 */
@RestController
@RequestMapping(value = "/iclock", produces = MediaType.TEXT_PLAIN_VALUE)
@RequiredArgsConstructor
public class IclockController {

    private final TimeclockAdmsService adms;

    /** Bắt tay: máy hỏi tuỳ chọn; lúc khác (không có {@code options}) chỉ là nhịp kiểm tra. */
    @GetMapping("/cdata")
    public ResponseEntity<String> handshake(HttpServletRequest req) {
        Map<String, List<String>> q = query(req);
        Optional<DeviceRef> device = adms.authenticate(first(q, "SN"), clientIp(req));
        if (device.isEmpty() || first(q, "options") == null) return ok("OK");
        int offsetHours = ZonedDateTime.now(device.get().zone()).getOffset().getTotalSeconds() / 3600;
        return ok("GET OPTION FROM: " + TimeclockAdmsService.normalizeSerial(first(q, "SN")) + "\n"
            + "ATTLOGStamp=None\nOPERLOGStamp=None\nATTPHOTOStamp=None\nErrorDelay=30\nDelay=10\n"
            + "TransTimes=00:00;14:05\nTransInterval=1\nTransFlag=TransData AttLog\n"
            + "TimeZone=" + offsetHours + "\nRealtime=1\nEncrypt=None\n");
    }

    /** Máy đẩy dữ liệu. Chỉ bảng ATTLOG (lượt quẹt) được xử lý; các bảng khác trả OK và bỏ qua. */
    @PostMapping("/cdata")
    public ResponseEntity<String> upload(HttpServletRequest req) throws IOException {
        // Đọc thân yêu cầu TRƯỚC, rồi mới phân tích query: gọi getParameter() với form urlencoded sẽ nuốt mất thân.
        byte[] body = req.getInputStream().readNBytes(TimeclockAdmsService.MAX_BODY_BYTES + 1);
        if (body.length > TimeclockAdmsService.MAX_BODY_BYTES) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).contentType(MediaType.TEXT_PLAIN).body("ERROR");
        }
        Map<String, List<String>> q = query(req);
        Optional<DeviceRef> device = adms.authenticate(first(q, "SN"), clientIp(req));
        if (device.isEmpty() || !"ATTLOG".equalsIgnoreCase(first(q, "table"))) return ok("OK");
        int n = adms.ingest(device.get(), new String(body, StandardCharsets.UTF_8));
        return ok("OK: " + n);
    }

    /** Máy hỏi lệnh từ server (nhịp tim). Giai đoạn 1 chưa gửi lệnh nào. */
    @GetMapping("/getrequest")
    public ResponseEntity<String> getRequest(HttpServletRequest req) {
        adms.authenticate(first(query(req), "SN"), clientIp(req));
        return ok("OK");
    }

    @PostMapping("/devicecmd")
    public ResponseEntity<String> deviceCmd() { return ok("OK"); }

    @GetMapping("/ping")
    public ResponseEntity<String> ping() { return ok("OK"); }

    @PostMapping("/fdata")
    public ResponseEntity<String> fdata() { return ok("OK"); }

    private static ResponseEntity<String> ok(String text) {
        return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(text);
    }

    private static Map<String, List<String>> query(HttpServletRequest req) {
        String qs = req.getQueryString();
        if (qs == null || qs.isBlank()) return Map.of();
        return UriComponentsBuilder.newInstance().query(qs).build().getQueryParams();
    }

    /** Giá trị đầu của tham số, không phân biệt hoa thường tên tham số. */
    private static String first(Map<String, List<String>> q, String key) {
        for (var e : q.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key) && !e.getValue().isEmpty()) {
                String v = e.getValue().get(0);
                return v == null ? null : java.net.URLDecoder.decode(v, StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
