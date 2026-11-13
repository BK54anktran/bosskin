package com.bosskin.support;

import com.bosskin.config.ClockConfig;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Đồng hồ cho test: mặc định chạy theo giờ thật; {@link #set} để đứng yên ở một thời điểm
 * (giờ Việt Nam), {@link #reset} để về giờ thật. IntegrationTest tự reset trước mỗi test.
 */
public class MutableClock extends Clock {

    /**
     * Thử trước tương lai: {@code -Dit.clock.plusDays=60} đẩy "hôm nay" của nghiệp vụ lên 60 ngày khi test không tự đặt giờ —
     * để tìm test viết cứng ngày sẽ hỏng khi thời gian trôi. Mặc định 0 (giờ thật).
     */
    private static final java.time.Duration SHIFT = java.time.Duration.ofDays(Long.getLong("it.clock.plusDays", 0L));

    private final AtomicReference<Instant> fixed = new AtomicReference<>();

    public void set(LocalDateTime vietnamTime) {
        fixed.set(vietnamTime.atZone(ClockConfig.ZONE).toInstant());
    }

    public void reset() {
        fixed.set(null);
    }

    @Override public ZoneId getZone() { return ClockConfig.ZONE; }
    @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
    @Override public Instant instant() {
        Instant f = fixed.get();
        return f != null ? f : Instant.now().plus(SHIFT);
    }
}
