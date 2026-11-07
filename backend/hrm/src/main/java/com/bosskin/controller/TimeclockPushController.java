package com.bosskin.controller;

import com.bosskin.dto.TimeclockDTO;
import com.bosskin.service.TimeclockAdmsService.DeviceRef;
import com.bosskin.service.TimeclockGenericService;
import com.bosskin.service.TimeclockMappingParser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Địa chỉ nhận dữ liệu của máy chấm công loại chung (V60). Công khai (nằm dưới {@code /api/v1/public}); máy nhận biết bằng mã
 * bí mật (trong địa chỉ hoặc header {@code X-Timeclock-Token} / {@code Authorization: Bearer}) của máy đã khai báo. Cách đọc
 * dữ liệu do công ty khai báo cho máy đó. Trả JSON số lượt theo trạng thái.
 */
@RestController
@RequestMapping("/api/v1/public/timeclock/push")
@RequiredArgsConstructor
public class TimeclockPushController {

    private final TimeclockGenericService generic;

    @RequestMapping(value = {"", "/{token}"}, method = {RequestMethod.POST, RequestMethod.PUT, RequestMethod.GET})
    public TimeclockDTO.IngestResult push(@PathVariable(required = false) String token, HttpServletRequest req) throws IOException {
        // Đọc thân yêu cầu TRƯỚC rồi mới phân tích tham số (form urlencoded: getParameter() nuốt mất thân).
        byte[] body = req.getInputStream().readNBytes(TimeclockMappingParser.MAX_BODY_BYTES + 1);
        if (body.length > TimeclockMappingParser.MAX_BODY_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "error.timeclock.body_too_large");
        }
        String secret = token != null ? token : headerToken(req);
        DeviceRef device = generic.authenticateToken(secret, clientIp(req))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "error.timeclock.token_invalid"));
        String text = new String(body, StandardCharsets.UTF_8);
        Map<String, String> params = new LinkedHashMap<>(query(req.getQueryString()));
        String type = req.getContentType();
        if (type != null && type.toLowerCase().contains("application/x-www-form-urlencoded")) params.putAll(query(text));
        return generic.push(device, text, params, headers(req));
    }

    /** Header của yêu cầu cho cách đọc dữ liệu (trường dạng {@code header:Tên}); bỏ các header mang bí mật, giới hạn số lượng và độ dài. */
    private static Map<String, String> headers(HttpServletRequest req) {
        Map<String, String> out = new LinkedHashMap<>();
        var names = req.getHeaderNames();
        while (names != null && names.hasMoreElements() && out.size() < 50) {
            String n = names.nextElement();
            String l = n.toLowerCase();
            if (l.equals("authorization") || l.equals("cookie") || l.equals("proxy-authorization") || l.equals("x-timeclock-token")) continue;
            String v = req.getHeader(n);
            if (v != null && v.length() <= 300) out.put(n, v);
        }
        return out;
    }

    private static String headerToken(HttpServletRequest req) {
        String h = req.getHeader("X-Timeclock-Token");
        if (h != null && !h.isBlank()) return h.trim();
        String a = req.getHeader("Authorization");
        return a != null && a.regionMatches(true, 0, "Bearer ", 0, 7) ? a.substring(7).trim() : null;
    }

    private static Map<String, String> query(String qs) {
        Map<String, String> out = new LinkedHashMap<>();
        if (qs == null || qs.isBlank()) return out;
        Map<String, List<String>> q = UriComponentsBuilder.newInstance().query(qs).build().getQueryParams();
        q.forEach((k, v) -> {
            if (!v.isEmpty() && v.get(0) != null) out.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v.get(0), StandardCharsets.UTF_8));
        });
        return out;
    }

    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
