package com.bosskin.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** IP máy gọi sau proxy: chỉ tin X-Forwarded-For khi cấu hình bật, và lấy phần tử do proxy của mình nối (từ phải sang). */
class ClientIpTest {

    @Test
    void defaultIgnoresForwardedHeader() {
        assertEquals("10.0.0.5", ClientIp.resolve("10.0.0.5", "1.2.3.4", false, 1));
    }

    @Test
    void oneProxyTakesLastEntryNotClientSuppliedFirst() {
        // client tự khai "6.6.6.6", proxy nối IP thật 203.0.113.9 vào cuối
        assertEquals("203.0.113.9", ClientIp.resolve("10.0.0.5", "6.6.6.6, 203.0.113.9", true, 1));
        assertEquals("203.0.113.9", ClientIp.resolve("10.0.0.5", "203.0.113.9", true, 1));
    }

    @Test
    void twoProxiesSkipTheInnerOne() {
        assertEquals("203.0.113.9", ClientIp.resolve("10.0.0.5", "6.6.6.6, 203.0.113.9, 172.16.0.2", true, 2));
        assertEquals("6.6.6.6", ClientIp.resolve("10.0.0.5", "6.6.6.6", true, 3));     // chuỗi ngắn hơn số lớp: lấy đầu danh sách
    }

    @Test
    void missingOrGarbageFallsBackToRemoteAddr() {
        assertEquals("10.0.0.5", ClientIp.resolve("10.0.0.5", null, true, 1));
        assertEquals("10.0.0.5", ClientIp.resolve("10.0.0.5", "  ", true, 1));
        assertEquals("10.0.0.5", ClientIp.resolve("10.0.0.5", "<script>", true, 1));
        assertEquals("10.0.0.5", ClientIp.resolve("10.0.0.5", "x".repeat(100), true, 1));
    }

    @Test
    void ipv6Accepted() {
        assertEquals("2001:db8::1", ClientIp.resolve("10.0.0.5", "2001:db8::1", true, 1));
    }
}
