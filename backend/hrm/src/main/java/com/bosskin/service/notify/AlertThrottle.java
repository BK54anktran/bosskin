package com.bosskin.service.notify;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Chống spam cảnh báo: cùng một khoá chỉ được gửi một lần trong mỗi cửa sổ; các lần bị chặn được đếm để
 * lần gửi kế tiếp báo "lặp lại N lần". Bộ nhớ trong một instance (đủ cho cảnh báo vận hành; chạy nhiều instance thì mỗi cái tự chống spam).
 */
@Component
public class AlertThrottle {

    private static final int MAX_KEYS = 500;

    private static final class Slot {
        long lastSent;
        int suppressed;
    }

    private final ConcurrentHashMap<String, Slot> slots = new ConcurrentHashMap<>();
    private final LongSupplier nowMillis;

    public AlertThrottle() { this(System::currentTimeMillis); }

    AlertThrottle(LongSupplier nowMillis) { this.nowMillis = nowMillis; }

    /**
     * @return số lần đã bị chặn kể từ lần gửi trước (≥ 0) nếu được phép gửi lúc này; −1 nếu phải bỏ qua (và tính thêm một lần bị chặn)
     */
    public int tryAcquire(String key, Duration window) {
        long now = nowMillis.getAsLong();
        if (slots.size() > MAX_KEYS) evict(now, window);
        Slot s = slots.computeIfAbsent(key, k -> new Slot());
        synchronized (s) {
            if (s.lastSent != 0 && now - s.lastSent < window.toMillis()) {
                s.suppressed++;
                return -1;
            }
            int repeated = s.suppressed;
            s.suppressed = 0;
            s.lastSent = now;
            return repeated;
        }
    }

    private void evict(long now, Duration window) {
        slots.entrySet().removeIf(e -> now - e.getValue().lastSent > window.toMillis() * 2);
        if (slots.size() > MAX_KEYS) slots.clear();   // tránh phình bộ nhớ khi bão khoá khác nhau
    }
}
