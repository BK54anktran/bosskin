package com.bosskin.hrm;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Chuỗi bảo mật của cổng máy chấm công (tách từ SecurityConfig của lõi). */
@Configuration
public class TimeclockSecurityConfig {
    // ── Chain 3: /iclock/** — máy chấm công họ ZKTeco (ADMS, V59): không đăng nhập, nhận biết máy bằng số serial đã khai báo ──
    @Bean @Order(3)
    public SecurityFilterChain timeclockFilterChain(HttpSecurity http) throws Exception {
        return http
            .securityMatcher("/iclock/**")
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .build();
    }
}
