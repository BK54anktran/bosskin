package com.bosskin.config;

import com.bosskin.security.JwtAuthFilter;
import com.bosskin.security.RestAuthenticationEntryPoint;
import com.bosskin.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsServiceImpl userDetailsService;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    // ── Chain 1: /admin/** — chỉ SYSTEM_ADMIN token ────────────────────
    @Bean @Order(1)
    public SecurityFilterChain adminFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/admin/**")
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/admin/auth/login", "/admin/auth/2fa/**").permitAll()
                .anyRequest().hasRole("SYSTEM_ADMIN")
            )
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(restAuthenticationEntryPoint))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    // ── Chain 0: /actuator/** — chỉ mở health (EB / load balancer), còn lại chặn ──
    @Bean @Order(0)
    public SecurityFilterChain actuatorFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/actuator/**")
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .anyRequest().denyAll()
            )
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .build();
    }

    // ── Chain 1b: /mcp — máy chủ MCP của system admin; tự xác thực bằng khoá MCP trong McpController ──
    @Bean @Order(3)
    public SecurityFilterChain mcpFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/mcp", "/mcp/**")
            .csrf(AbstractHttpConfigurer::disable)
            // Khoá có thể nằm trong địa chỉ (/mcp/<khoá>): không gửi Referer đi nơi khác.
            .headers(h -> h.referrerPolicy(r -> r.policy(
                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .build();
    }

    // ── Chain 2: /api/v1/** — Company user token với permissions ───────
    @Bean @Order(2)
    public SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/api/v1/**")
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout",
                    "/api/v1/auth/2fa/**", "/api/v1/public/**").permitAll()
                .anyRequest().authenticated()
            )
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(restAuthenticationEntryPoint))
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        var provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @org.springframework.beans.factory.annotation.Value("${app.cors.allowed-origins}")
    private List<String> corsAllowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        var config = new CorsConfiguration();
        // Chỉ các origin trong whitelist (CORS_ALLOWED_ORIGINS, phân tách bằng dấu phẩy).
        // App Android không bị CORS chi phối; whitelist chỉ áp cho bản web.
        config.setAllowedOriginPatterns(corsAllowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization", "Content-Disposition"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        var source = new UrlBasedCorsConfigurationSource();
        // Thứ tự đăng ký quan trọng: Spring lấy mẫu KHỚP ĐẦU TIÊN, nên mẫu cụ thể (/mcp) phải đứng trước "/**".
        // /mcp: trình kết nối của ứng dụng Claude (claude.ai) gọi kèm Origin lạ; không chấp nhận thì bị "Invalid CORS request" (403)
        // ngay bước kiểm tra đầu tiên. An toàn vì đường này không dùng cookie / phiên (không có thông tin xác thực tự gửi theo trình duyệt,
        // allowCredentials = false), chỉ nhận khoá MCP bí mật ở header hoặc địa chỉ.
        var mcp = new CorsConfiguration();
        mcp.setAllowedOriginPatterns(List.of("*"));
        mcp.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
        mcp.setAllowedHeaders(List.of("*"));
        mcp.setExposedHeaders(List.of("Mcp-Session-Id", "WWW-Authenticate"));
        mcp.setAllowCredentials(false);
        mcp.setMaxAge(3600L);
        source.registerCorsConfiguration("/mcp", mcp);
        source.registerCorsConfiguration("/mcp/**", mcp);
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
