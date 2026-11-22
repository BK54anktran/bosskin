package com.bosskin.security;

import com.bosskin.core.FeatureRoutes;
import com.bosskin.entity.account.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * V26: chặn API của tính năng mà công ty đã tắt (bảng {@link FeatureRoutes}) → 403 {@code error.company.feature_disabled}.
 * Chỉ áp cho tài khoản công ty (và system admin đang đăng nhập thay công ty); system admin thuần không bị chặn.
 */
@Component
public class FeatureRouteInterceptor implements HandlerInterceptor {

    private static final org.springframework.util.AntPathMatcher PATHS = new org.springframework.util.AntPathMatcher();

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof User user)) return true;
        // Mặc định từ chối theo module: đường dẫn của module chưa bật bị chặn dù chưa khai báo tính năng nào
        String module = com.bosskin.core.CompanyFeatures.moduleOfPath(request.getRequestURI());
        if (module != null && !user.enabledModules().contains(module)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.module_disabled");
        }
        // Khung Excel chung ở lõi: dùng được khi có module đang bật (có loại dữ liệu Excel) mà cổng riêng còn bật
        if (PATHS.match(com.bosskin.core.CompanyFeatures.EXCEL_PATH, request.getRequestURI())
                && !com.bosskin.core.CompanyFeatures.excelAccessible(user.enabledModules(), user::isFeatureDisabled)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.feature_disabled");
        }
        String feature = FeatureRoutes.featureOf(request.getMethod(), request.getRequestURI());
        if (feature != null && user.isFeatureDisabled(feature)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.company.feature_disabled");
        }
        return true;
    }
}
