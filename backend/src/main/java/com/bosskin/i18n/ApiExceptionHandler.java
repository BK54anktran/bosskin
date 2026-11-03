package com.bosskin.i18n;

import jakarta.servlet.http.HttpServletRequest;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    private final com.bosskin.service.notify.AlertService alerts;

    public ApiExceptionHandler(com.bosskin.service.notify.AlertService alerts) {
        this.alerts = alerts;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handle(ResponseStatusException ex, HttpServletRequest request) {
        final String reason = ex.getReason() != null ? ex.getReason() : ex.getMessage();
        // Backend trả mã lỗi ("error.x.y" hoặc "error.x.y|tham số"); FE dịch theo ngôn ngữ người dùng.
        final String message = reason;
        final HttpStatusCode status = ex.getStatusCode();

        return build(status, message, request);
    }

    /** Trùng khoá unique / vi phạm ràng buộc DB: trả 409 với mã lỗi, không lộ câu SQL. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Vi phạm ràng buộc dữ liệu tại {}: {}", request.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT,
            "error.data.conflict", request);
    }

    /**
     * Mọi lỗi còn lại. Lỗi chuẩn của Spring (400 validate, 404, 405…) giữ đúng mã HTTP;
     * lỗi không lường trước trả 500 với mã chung, chi tiết chỉ ghi log — không lộ ra client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleOther(Exception ex, HttpServletRequest request) throws Exception {
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex; // để Spring Security xử lý 401/403 như cũ
        }
        // Người dùng đóng kết nối / huỷ yêu cầu giữa chừng (vd. bản đồ kéo / thu phóng huỷ các ô đang tải): không phải lỗi máy chủ,
        // không còn gì để trả về nên không ghi 500 và không báo cảnh báo vận hành.
        if (isClientAbort(ex)) {
            log.debug("Client ngắt kết nối {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName());
            return null;
        }
        if (ex instanceof org.springframework.beans.TypeMismatchException
                || ex instanceof org.springframework.http.converter.HttpMessageNotReadableException
                || ex instanceof jakarta.validation.ConstraintViolationException
                || ex instanceof org.springframework.web.multipart.MultipartException
                || ex instanceof IllegalArgumentException) {
            return build(HttpStatus.BAD_REQUEST,
                "error.bad_request", request);
        }
        if (ex instanceof ErrorResponse er) {
            HttpStatusCode status = er.getStatusCode();
            String key = status.value() == 404 ? "error.not_found" : "error.bad_request";
            return build(status, key, request);
        }
        log.error("Lỗi không xử lý tại {} {}", request.getMethod(), request.getRequestURI(), ex);
        // Log của máy chủ chỉ giữ đuôi dài của stack trace nên thêm một dòng gọn: loại lỗi + 6 khung đầu của mã bosskin
        StringBuilder top = new StringBuilder();
        int n = 0;
        for (StackTraceElement e : ex.getStackTrace()) {
            if (e.getClassName().startsWith("com.bosskin") && n++ < 6) top.append(" <- ").append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
        }
        log.error("LOI500 rid={} {} {}{}", com.bosskin.config.RequestIdFilter.current(), ex.getClass().getName(), String.valueOf(ex.getMessage()).replaceAll("[\\r\\n]+", " "), top);
        alerts.unhandledError(request.getMethod(), request.getRequestURI(), com.bosskin.config.RequestIdFilter.current(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
            "error.internal", request);
    }

    /** Lỗi do phía client đóng kết nối khi máy chủ đang ghi phản hồi. */
    static boolean isClientAbort(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof org.springframework.web.context.request.async.AsyncRequestNotUsableException
                    || t.getClass().getName().endsWith("ClientAbortException")) return true;
            if (t instanceof java.io.IOException io && io.getMessage() != null) {
                String m = io.getMessage().toLowerCase();
                if (m.contains("broken pipe") || m.contains("connection reset") || m.contains("connection was aborted")) return true;
            }
            if (t.getCause() == t) break;
        }
        return false;
    }

    private ResponseEntity<Map<String, Object>> build(HttpStatusCode status, String message, HttpServletRequest request) {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", HttpStatus.valueOf(status.value()).getReasonPhrase());
        body.put("message", message);
        body.put("path", request.getRequestURI());
        // Bước 2: mã request để người dùng báo lỗi, đội vận hành tra log
        body.put("requestId", com.bosskin.config.RequestIdFilter.current());
        return ResponseEntity.status(status).body(body);
    }
}
