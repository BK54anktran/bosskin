package com.bosskin.config;

import com.bosskin.util.ClientIp;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * Nạp cấu hình cho {@link ClientIp}: có tự đọc X-Forwarded-For không (mặc định KHÔNG) và sau bao nhiêu lớp proxy.
 *
 * <p>CHỈ MỘT nơi được xử lý header: khi {@code server.forward-headers-strategy} là {@code native}, Tomcat đã tự lấy IP thật
 * ra {@code getRemoteAddr()} (chỉ khi proxy gọi vào có IP nội bộ) và ĐỂ LẠI trong header phần do client tự khai — đọc header
 * thêm lần nữa sẽ lấy đúng phần giả đó. Vì vậy lúc ấy luôn dùng {@code getRemoteAddr()}, bỏ qua {@code trust-forwarded-for}.
 * {@code framework} cũng bị bỏ qua (header đã bị ẩn) nhưng KHÔNG an toàn cho giới hạn tần suất / nhật ký: Spring lấy phần tử
 * ĐẦU của header, tức phần client tự khai — đừng dùng {@code framework} ở prod.
 */
@Slf4j
@Configuration
public class ClientIpConfig {

    @Value("${app.client-ip.trust-forwarded-for:false}")
    private boolean trustForwardedFor;
    @Value("${app.client-ip.trusted-hops:1}")
    private int trustedHops;
    @Value("${server.forward-headers-strategy:none}")
    private String forwardStrategy;

    @PostConstruct
    void apply() {
        boolean effective = effectiveTrust(trustForwardedFor, forwardStrategy);
        if (trustForwardedFor && !effective) {
            log.warn("IP máy gọi: forward-headers-strategy={} đã xử lý X-Forwarded-For nên bỏ qua TRUST_FORWARDED_FOR (dùng getRemoteAddr)", forwardStrategy);
        }
        if ("framework".equalsIgnoreCase(forwardStrategy == null ? "" : forwardStrategy.trim())) {
            log.warn("IP máy gọi: forward-headers-strategy=framework lấy phần tử ĐẦU của X-Forwarded-For (client tự khai, giả được) — dùng native hoặc none");
        }
        log.info("IP máy gọi: forward-headers-strategy={}, tự đọc X-Forwarded-For={}, số lớp proxy={}", forwardStrategy, effective, trustedHops);
        ClientIp.configure(effective, trustedHops);
    }

    /** Chỉ tự đọc header khi máy chủ web KHÔNG xử lý nó (strategy none / trống). */
    static boolean effectiveTrust(boolean trust, String strategy) {
        String s = strategy == null ? "" : strategy.trim().toLowerCase(java.util.Locale.ROOT);
        return trust && (s.isEmpty() || s.equals("none"));
    }
}
