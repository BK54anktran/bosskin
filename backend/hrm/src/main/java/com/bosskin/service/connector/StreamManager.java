package com.bosskin.service.connector;

import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.timeclock.TimeclockAdmsService;
import com.bosskin.service.timeclock.TimeclockGenericService;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.TimeclockDriver.PunchSink;
import com.bosskin.service.connector.TimeclockDriver.StreamContext;
import com.bosskin.service.connector.TimeclockDriver.StreamSession;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import com.bosskin.service.timeclock.TimeclockSyncLogService;

/**
 * Quản lý các máy kiểu streaming (WebSocket, MQTT…): chỉ MỘT instance nghe một máy nhờ "giữ chỗ" trong CSDL ({@code stream_owner} + {@code stream_lease_until},
 * gia hạn mỗi {@value #TICK_SECONDS} giây, hết hạn sau {@value #LEASE_SECONDS} giây — instance chết thì instance khác tiếp quản). Mở phiên khi máy bật / đổi cấu hình
 * ({@code config_version}), đóng khi máy tắt, bị xoá, mất chỗ hoặc công ty không còn dùng được tính năng. Driver tự kết nối lại; ở đây chỉ đẩy lượt quẹt vào
 * {@code storeIncoming} (đồng bộ) và ghi bằng chứng còn sống / lỗi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StreamManager {

    public static final int TICK_SECONDS = 15;
    static final int LEASE_SECONDS = 60;

    private final DriverRegistry registry;
    private final TimeclockDeviceRepository deviceRepo;
    private final TimeclockAdmsService adms;
    private final TimeclockGenericService generic;
    private final ConnectorRuntime runtime;
    private final com.bosskin.service.timeclock.TimeclockSyncLogService syncLog;

    private final String owner = "node-" + UUID.randomUUID().toString().substring(0, 8);
    private final Map<Long, Running> running = new ConcurrentHashMap<>();
    private final AtomicInteger seq = new AtomicInteger();
    private final ScheduledExecutorService pool = Executors.newScheduledThreadPool(3, r -> {
        Thread t = new Thread(r, "timeclock-stream-" + seq.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    /** Trạng thái đã ghi nhật ký gần nhất của mỗi máy (OK hoặc mã lỗi): chỉ ghi khi đổi, không ghi từng lần thử nối lại. */
    private final Map<Long, String> loggedState = new ConcurrentHashMap<>();

    private record Running(int version, StreamSession session) {}

    /** Gọi định kỳ từ {@link ConnectorScheduler}; lỗi không làm dừng việc nền. */
    public void tick() {
        try {
            reconcile();
        } catch (RuntimeException e) {
            log.warn("Quản lý kết nối streaming lỗi", e);
        }
    }

    /** Một vòng: đóng phiên không còn hợp lệ, gia hạn chỗ, mở phiên mới. Công khai để test gọi trực tiếp. */
    public synchronized void reconcile() {
        List<Long> ids = deviceRepo.findActiveIdsByVendors(TimeclockDevice.STREAMING_VENDORS);
        for (Long id : List.copyOf(running.keySet())) {
            if (!ids.contains(id)) stop(id);
        }
        LocalDateTime now = TimeclockPullService.sysNow();
        for (Long id : ids) {
            try {
                TimeclockDevice d = deviceRepo.findById(id).orElse(null);
                var ref = d == null ? null : adms.usableRef(id).orElse(null);
                if (d == null || ref == null) { stop(id); continue; }
                if (deviceRepo.claimStream(id, owner, now, now.plusSeconds(LEASE_SECONDS)) != 1) { stop(id); continue; }
                Running r = running.get(id);
                if (r != null && r.version() == d.getConfigVersion()) continue;
                stop(id);
                open(d, ref.zone());
            } catch (ConnectorException e) {
                deviceRepo.streamFailed(id, now, e.code());
            } catch (RuntimeException e) {
                log.warn("Mở kết nối streaming máy {} lỗi", id, e);
                deviceRepo.streamFailed(id, now, "internal");
            }
        }
    }

    private void open(TimeclockDevice d, ZoneId zone) {
        TimeclockDriver driver = registry.find(d.getVendor()).filter(x -> x.mode() == TimeclockDriver.Mode.STREAMING).orElseThrow(() -> new ConnectorException("driver"));
        ConnectorRuntime.Loaded l = runtime.load(d);
        TimeclockMapping mapping = TimeclockGenericService.readMapping(d.getMappingJson());
        Long id = d.getId();
        PunchSink sink = new PunchSink() {
            @Override public void accept(Incoming punch) {
                generic.storeIncoming(id, zone, List.of(punch), 0);
                deviceRepo.streamAlive(id, TimeclockPullService.sysNow(), true);
            }
            @Override public void alive() {
                deviceRepo.streamAlive(id, TimeclockPullService.sysNow(), false);
                if (!"OK".equals(loggedState.put(id, "OK"))) syncLog.recordStream(id, true, null, "CONNECTED");
            }
            @Override public void invalid() { log.debug("Máy {}: tin không đọc được", id); }
            @Override public void failed(String code) {
                deviceRepo.streamFailed(id, TimeclockPullService.sysNow(), code);
                if (!code.equals(loggedState.put(id, code))) syncLog.recordStream(id, false, code, null);
            }
        };
        StreamSession s = driver.open(new StreamContext(d, l.config(), l.secrets(), mapping, zone, pool), sink);
        running.put(id, new Running(d.getConfigVersion(), s));
        loggedState.remove(id);
        syncLog.recordStream(id, true, null, "SESSION_OPENED");
    }

    private void stop(Long id) {
        Running r = running.remove(id);
        if (r == null) return;
        try {
            r.session().close();
        } catch (RuntimeException e) {
            log.debug("Đóng phiên máy {} lỗi", id, e);
        }
        deviceRepo.releaseStream(id, owner);
        loggedState.remove(id);
        syncLog.recordStream(id, true, null, "SESSION_CLOSED");
    }

    public int runningCount() {
        return running.size();
    }

    @PreDestroy
    void shutdown() {
        for (Long id : List.copyOf(running.keySet())) stop(id);
        pool.shutdownNow();
    }
}
