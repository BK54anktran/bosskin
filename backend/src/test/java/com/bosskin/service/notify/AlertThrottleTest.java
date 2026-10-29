package com.bosskin.service.notify;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AlertThrottleTest {

    @Test
    void sameKeyIsSuppressedInsideWindowAndCountedAfterwards() {
        AtomicLong now = new AtomicLong(1_000_000);
        AlertThrottle t = new AlertThrottle(now::get);
        Duration w = Duration.ofMinutes(5);
        assertEquals(0, t.tryAcquire("a", w), "lần đầu được gửi, chưa bị chặn lần nào");
        assertEquals(-1, t.tryAcquire("a", w));
        assertEquals(-1, t.tryAcquire("a", w));
        now.addAndGet(Duration.ofMinutes(4).toMillis());
        assertEquals(-1, t.tryAcquire("a", w), "vẫn trong cửa sổ");
        now.addAndGet(Duration.ofMinutes(2).toMillis());
        assertEquals(3, t.tryAcquire("a", w), "hết cửa sổ: gửi và báo đã gộp 3 lần");
        assertEquals(-1, t.tryAcquire("a", w));
    }

    @Test
    void differentKeysAreIndependent() {
        AlertThrottle t = new AlertThrottle(() -> 5_000L);
        Duration w = Duration.ofMinutes(5);
        assertEquals(0, t.tryAcquire("a", w));
        assertEquals(0, t.tryAcquire("b", w));
    }
}
