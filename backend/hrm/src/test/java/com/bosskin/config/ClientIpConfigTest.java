package com.bosskin.config;

import com.bosskin.util.ClientIp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chỉ MỘT nơi xử lý X-Forwarded-For: máy chủ web (native / framework) hoặc app (none) — không bao giờ cả hai. */
class ClientIpConfigTest {

    @AfterEach
    void reset() { ClientIp.configure(false, 1); }

    @Test
    void appReadsHeaderOnlyWhenWebServerDoesNot() {
        assertTrue(ClientIpConfig.effectiveTrust(true, "none"));
        assertTrue(ClientIpConfig.effectiveTrust(true, null));
        assertTrue(ClientIpConfig.effectiveTrust(true, " NONE "));
        assertFalse(ClientIpConfig.effectiveTrust(true, "native"));
        assertFalse(ClientIpConfig.effectiveTrust(true, "FRAMEWORK"));
        assertFalse(ClientIpConfig.effectiveTrust(false, "none"));
    }

    /**
     * Tái hiện lỗi: với native, máy chủ web đã đặt getRemoteAddr = IP thật và để lại trong header phần client tự khai.
     * App đọc lại header sẽ lấy đúng IP giả đó → vượt giới hạn tần suất theo IP.
     */
    @Test
    void nativeStrategyIgnoresLeftoverClientSuppliedHeader() {
        apply(true, "native");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("203.0.113.9");                 // IP thật do máy chủ web lấy ra
        req.addHeader("X-Forwarded-For", "6.6.6.6");      // phần còn sót lại: client tự khai
        assertEquals("203.0.113.9", ClientIp.of(req));
    }

    @Test
    void noneStrategyWithTrustReadsProxyAppendedEntry() {
        apply(true, "none");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.5");
        req.addHeader("X-Forwarded-For", "6.6.6.6, 203.0.113.9");
        assertEquals("203.0.113.9", ClientIp.of(req));
    }

    private static void apply(boolean trust, String strategy) {
        ClientIpConfig cfg = new ClientIpConfig();
        ReflectionTestUtils.setField(cfg, "trustForwardedFor", trust);
        ReflectionTestUtils.setField(cfg, "trustedHops", 1);
        ReflectionTestUtils.setField(cfg, "forwardStrategy", strategy);
        cfg.apply();
    }
}
