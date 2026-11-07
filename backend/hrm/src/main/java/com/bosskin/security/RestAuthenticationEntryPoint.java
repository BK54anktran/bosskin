package com.bosskin.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Yêu cầu chưa xác thực (không có token, token hết hạn / sai) → 401, không phải 403.
 * Mặc định Spring Security trả 403 cho trường hợp này nên app (chỉ refresh token khi gặp 401) không tự làm mới phiên:
 * mở app sau một thời gian dài là mọi API báo 403 cho tới khi đăng nhập lại. 403 chỉ còn nghĩa "đã đăng nhập nhưng thiếu quyền".
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"status\":401,\"message\":\"error.auth.unauthorized\"}");
    }
}
