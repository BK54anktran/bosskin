package com.bosskin.security;

import com.bosskin.entity.sysadmin.SystemAdmin;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.sysadmin.SystemAdminRepository;
import com.bosskin.repository.account.UserRepository;
import java.util.Set;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final SystemAdminRepository systemAdminRepository;
    private final CompanyRepository companyRepository;
    private final java.util.List<com.bosskin.core.CompanySwitches> companySwitches;
    private final java.time.Clock clock;
    private final com.bosskin.repository.sysadmin.McpApiKeyRepository mcpKeyRepository;

    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);
        try {
            final String email = jwtUtil.extractUsername(jwt);
            final String type  = jwtUtil.extractType(jwt);

            if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                if (JwtUtil.TYPE_SYSTEM.equals(type)) {
                    SystemAdmin admin = systemAdminRepository.findByEmail(email).orElse(null);
                    if (admin != null && admin.isEnabled() && jwtUtil.isTokenValid(jwt, admin)) {
                        setAuth(admin, request);
                    }
                } else if (!JwtUtil.TYPE_COMPANY.equals(type)) {
                    // Refresh token (type REFRESH) hoặc token lạ: không dùng làm access token
                } else if (jwtUtil.isImpersonateToken(jwt)) {
                    // Sysadmin impersonate: full quyền, không gắn với employee nào.
                    // Kiểm lại trong DB: email phải là system admin còn hoạt động.
                    Long companyId = jwtUtil.extractCompanyId(jwt);
                    boolean sysAdminActive = systemAdminRepository.findByEmail(email)
                        .map(SystemAdmin::isEnabled).orElse(false);
                    Long mcpKeyId = jwtUtil.extractMcpKeyId(jwt);
                    // Token của khoá MCP: đọc lại khoá trong DB ở mỗi request — khoá phải còn bật, chưa hết hạn, công ty còn trong danh sách,
                    // và quyền lấy từ DB (không tin quyền ghi trong token) nên sửa / hạ quyền khoá có hiệu lực ngay.
                    com.bosskin.entity.sysadmin.McpApiKey mcpKey = mcpKeyId == null ? null : mcpKeyRepository.findById(mcpKeyId).orElse(null);
                    boolean keyOk = mcpKeyId == null
                        || (mcpKey != null && companyId != null && mcpKey.getCompanyIds().contains(companyId)
                            && mcpKey.usableAt(java.time.LocalDateTime.now(clock)));
                    if (sysAdminActive && keyOk && companyId != null && !jwtUtil.isTokenExpired(jwt)) {
                        com.bosskin.entity.company.Company company = companyRepository.findById(companyId).orElse(null);
                        if (company != null && company.isActive()) {
                            Set<String> perms = mcpKey != null ? new java.util.HashSet<>(mcpKey.getPermissions()) : jwtUtil.extractPermissions(jwt);
                            SysAdminImpersonateUser imp = new SysAdminImpersonateUser(email, companyId, company, perms);
                            java.util.Set<String> off = new java.util.HashSet<>();
                            for (var sw : companySwitches) off.addAll(sw.inactiveOf(companyId));
                            imp.setSwitchesOffLoaded(off);
                            if (mcpKeyId != null) imp.restrictedToPermissions();
                            setAuth(imp, request);
                        }
                    }
                } else {
                    Long companyId = jwtUtil.extractCompanyId(jwt);
                    User user = (companyId != null)
                        ? userRepository.findByEmailAndCompanyId(email, companyId).orElse(null)
                        : userRepository.findByEmail(email).orElse(null);
                    if (user != null && user.isEnabled() && !user.isDeleted()
                            && jwtUtil.isTokenValid(jwt, user)
                            && user.getCompanyId() != null
                            && companyRepository.existsUsable(user.getCompanyId(), java.time.LocalDate.now(clock))) {
                        if (user.isMustChangePassword() && !allowedBeforePasswordChange(request)) {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json;charset=UTF-8");
                            response.getWriter().write(
                                "{\"status\":403,\"message\":\"error.auth.password_change_required\"}");
                            return;
                        }
                        companyRepository.findById(user.getCompanyId())
                            .ifPresent(co -> {
                                user.setDisabledFeaturesLoaded(co.disabledFeatureSet());
                                user.setEnabledModulesLoaded(co.enabledModuleSet());
                                user.setCompanyTimezoneLoaded(co.getTimezone());
                                java.util.Set<String> off = new java.util.HashSet<>();
                                for (var sw : companySwitches) off.addAll(sw.inactiveOf(co.getId()));
                                user.setSwitchesOffLoaded(off);
                            });
                        setAuth(user, request);
                    }
                }
            }
        } catch (Exception ignored) { }

        filterChain.doFilter(request, response);
    }

    /** Khi còn phải đổi mật khẩu (V7): chỉ cho xem hồ sơ, đổi mật khẩu và các API /auth. */
    static boolean allowedBeforePasswordChange(HttpServletRequest req) {
        String path = req.getRequestURI();
        String m = req.getMethod();
        if (path.startsWith("/api/v1/auth/")) return true;
        if ("GET".equals(m) && path.equals("/api/v1/profile")) return true;
        return "PATCH".equals(m) && path.equals("/api/v1/profile/password");
    }

    private void setAuth(org.springframework.security.core.userdetails.UserDetails principal,
                         HttpServletRequest request) {
        var auth = new UsernamePasswordAuthenticationToken(
            principal, null, principal.getAuthorities()
        );
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
