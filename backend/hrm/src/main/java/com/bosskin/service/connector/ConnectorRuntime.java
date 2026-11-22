package com.bosskin.service.connector;

import com.bosskin.util.AppJson;
import com.bosskin.core.SecretBox;
import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.entity.account.User;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.service.timeclock.TimeclockAdmsService;
import com.bosskin.service.timeclock.TimeclockAdmsService.DeviceRef;
import com.bosskin.service.timeclock.TimeclockGenericService;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.TimeclockDriver.Mode;
import com.bosskin.service.connector.TimeclockDriver.Secrets;
import com.bosskin.service.connector.TimeclockDriver.SyncContext;
import com.bosskin.service.connector.TimeclockDriver.SyncResult;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import com.bosskin.service.timeclock.TimeclockPunchService;
import com.bosskin.service.timeclock.TimeclockSyncLogService;

/**
 * Vòng đời kết nối của mọi máy kiểu thăm dò (V62): đọc cấu hình + bí mật, chọn driver, tính khoảng cần lấy từ mốc đã lấy tới (gối {@value #OVERLAP_MINUTES} phút),
 * gọi driver, ghép công qua {@code TimeclockPunchService.ingest}, ghi kết quả (mốc, lỗi, đồng bộ thành công) và hẹn lần sau. Các instance không gọi trùng
 * nhờ "chiếm lượt" bằng {@code UPDATE} có điều kiện.
 *
 * <p>Mốc ({@code pull_cursor}, giờ địa phương công ty): chỉ đẩy khi đồng bộ thành công; lần lỗi giữ nguyên; lần bị cắt (chạm giới hạn mà chưa hết) dừng ở lượt
 * mới nhất đã đọc nên lần sau lấy tiếp — không bỏ sót. Chống trùng dựa trên khoá (máy, mã, giờ) và (máy, mã bản ghi nguồn) ở {@code TimeclockPunchService}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConnectorRuntime {

    public static final int OVERLAP_MINUTES = 30;
    public static final long BUDGET_SECONDS = 60;
    public static final int MAX_RECORDS = 20_000;
    static final String SECRET_PURPOSE = "timeclock-conn";
    private static final ObjectMapper OM = AppJson.MAPPER;

    private final DriverRegistry registry;
    private final TimeclockDeviceRepository deviceRepo;
    private final TimeclockAdmsService adms;
    private final TimeclockGenericService generic;
    private final com.bosskin.service.timeclock.TimeclockSyncLogService syncLog;

    @Value("${app.jwt.secret:}")
    private String jwtSecret;

    // ── Cấu hình & bí mật ──────────────────────────────────────────────

    /** Cấu hình + bí mật đã giải mã của máy. HTTP_PULL dùng cột V61 ({@code pull_json}, {@code pull_secret}); loại khác dùng {@code driver_json}, {@code secrets_json}. */
    public record Loaded(JsonNode config, Secrets secrets) {}

    public Loaded load(TimeclockDevice d) {
        try {
            if (TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())) {
                if (d.getPullJson() == null) throw new ConnectorException("config");
                Map<String, String> sec = new HashMap<>();
                if (d.getPullSecret() != null) {
                    String v = SecretBox.decrypt(d.getPullSecret(), jwtSecret, TimeclockPullService.SECRET_PURPOSE);
                    if (v == null) throw new ConnectorException("secret");
                    sec.put("password", v);
                }
                return new Loaded(OM.readTree(d.getPullJson()), new Secrets(sec));
            }
            if (d.getDriverJson() == null) throw new ConnectorException("config");
            Map<String, String> sec = new HashMap<>();
            if (d.getSecretsJson() != null && !d.getSecretsJson().isBlank()) {
                Map<String, String> enc = OM.readValue(d.getSecretsJson(), new tools.jackson.core.type.TypeReference<>() {});
                for (var e : enc.entrySet()) {
                    String v = SecretBox.decrypt(e.getValue(), jwtSecret, SECRET_PURPOSE);
                    if (v == null) throw new ConnectorException("secret");
                    sec.put(e.getKey(), v);
                }
            }
            return new Loaded(OM.readTree(d.getDriverJson()), new Secrets(sec));
        } catch (JacksonException e) {
            throw new ConnectorException("config", e);
        }
    }

    /** Mã hoá bí mật mới để lưu ({@code secrets_json}). */
    public String encryptSecret(String plain) {
        return SecretBox.encrypt(plain, jwtSecret, SECRET_PURPOSE);
    }

    public String decryptSecret(String boxed) {
        return SecretBox.decrypt(boxed, jwtSecret, SECRET_PURPOSE);
    }

    // ── Đồng bộ kiểu thăm dò ───────────────────────────────────────────

    /** Gọi ngay (nút "Gọi ngay"). Lỗi gọi → 502 {@code error.timeclock.pull_failed|<mã>}; kết quả cũng được ghi vào máy. */
    public TimeclockDTO.IngestResult syncNow(User user, Long deviceId) {
        TimeclockDevice d = deviceRepo.findByIdAndCompanyId(deviceId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.timeclock.device_not_found"));
        if (!TimeclockDevice.POLLING_VENDORS.contains(d.getVendor())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.not_pull");
        }
        try {
            return sync(d, true, user.getId());
        } catch (ConnectorException f) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "error.timeclock.pull_failed|" + f.code());
        }
    }

    /** Việc nền: gọi các máy kiểu thăm dò tới hạn (đồng bộ trên luồng gọi). */
    public void pollDue() {
        pollDue(Runnable::run);
    }

    /** Như {@link #pollDue()} nhưng giao việc gọi từng máy cho {@code executor} (không giữ luồng lập lịch chung). */
    public void pollDue(Executor executor) {
        LocalDateTime now = TimeclockPullService.sysNow();
        for (Long id : deviceRepo.findDuePollIds(TimeclockDevice.POLLING_VENDORS, now)) {
            TimeclockDevice d = deviceRepo.findById(id).orElse(null);
            if (d == null) continue;
            Loaded l;
            int interval = TimeclockPullService.DEFAULT_INTERVAL;
            try {
                l = load(d);
                interval = registry.find(d.getVendor()).map(dr -> dr.intervalSeconds(l.config())).orElse(interval);
            } catch (ConnectorException ignored) {
                // cấu hình hỏng: vẫn chiếm lượt để ghi lỗi, tránh quét lại mỗi 30 giây
            }
            if (deviceRepo.claimPull(id, now, now.plusSeconds(interval)) != 1) continue;
            executor.execute(() -> {
                try {
                    sync(d);
                } catch (ConnectorException f) {
                    log.debug("Gọi máy chấm công {} ({}) lỗi: {}", id, d.getVendor(), f.code());
                } catch (RuntimeException e) {
                    log.warn("Gọi máy chấm công {} lỗi bất ngờ", id, e);
                }
            });
        }
    }

    TimeclockDTO.IngestResult sync(TimeclockDevice d) {
        return sync(d, false, null);
    }

    private final java.util.concurrent.ConcurrentHashMap<Long, Boolean> lastTruncated = new java.util.concurrent.ConcurrentHashMap<>();

    /** Một lần đồng bộ + ghi nhật ký (V63) cả khi thành công lẫn thất bại. manual: người dùng bấm "Gọi ngay". */
    TimeclockDTO.IngestResult sync(TimeclockDevice d, boolean manual, Long userId) {
        long t0 = System.nanoTime();
        try {
            TimeclockDTO.IngestResult r = doSync(d);
            syncLog.recordPoll(d.getId(), manual, userId, true, null, lastTruncated.remove(d.getId()) != null ? "truncated" : null, r, (System.nanoTime() - t0) / 1_000_000);
            return r;
        } catch (ConnectorException f) {
            lastTruncated.remove(d.getId());
            syncLog.recordPoll(d.getId(), manual, userId, false, f.code(), null, null, (System.nanoTime() - t0) / 1_000_000);
            throw f;
        } catch (RuntimeException e) {
            lastTruncated.remove(d.getId());
            syncLog.recordPoll(d.getId(), manual, userId, false, "internal", null, null, (System.nanoTime() - t0) / 1_000_000);
            throw e;
        }
    }

    private TimeclockDTO.IngestResult doSync(TimeclockDevice d) {
        LocalDateTime attempt = TimeclockPullService.sysNow();
        int interval = TimeclockPullService.DEFAULT_INTERVAL;
        try {
            TimeclockDriver driver = registry.find(d.getVendor()).filter(x -> x.mode() == Mode.POLLING).orElseThrow(() -> new ConnectorException("driver"));
            Loaded l = load(d);
            interval = driver.intervalSeconds(l.config());
            DeviceRef ref = adms.usableRef(d.getId()).orElseThrow(() -> new ConnectorException("unavailable"));
            TimeclockMapping mapping = TimeclockGenericService.readMapping(d.getMappingJson());
            ZoneId zone = ref.zone();
            LocalDateTime nowLocal = ZonedDateTime.now(zone).toLocalDateTime();
            LocalDateTime from = nowLocal.minusMinutes(driver.windowMinutes(l.config()));
            if (d.getPullCursor() != null && d.getPullCursor().minusMinutes(OVERLAP_MINUTES).isAfter(from)) {
                from = d.getPullCursor().minusMinutes(OVERLAP_MINUTES);
            }
            long deadline = System.nanoTime() + BUDGET_SECONDS * 1_000_000_000L;
            SyncResult r = driver.poll(new SyncContext(d, l.config(), l.secrets(), mapping, zone, from, nowLocal, MAX_RECORDS, deadline));
            TimeclockDTO.IngestResult res = generic.storeIncoming(d.getId(), zone, r.punches(), r.invalid());
            // Bị cắt: mốc chỉ tới lượt mới nhất đã đọc (lần sau lấy tiếp); không thì tới bây giờ
            LocalDateTime cursor = nowLocal;
            if (r.truncated()) {
                // Lần sau đọc tiếp từ ĐÚNG giờ cuối đã đọc (cộng phần gối để trừ lại, không lùi về trong vùng gối); giờ cuối lấy theo mọi dòng đọc được,
                // kể cả dòng không dùng được, để trang toàn dòng không phải chấm công không làm mốc đứng yên.
                LocalDateTime last = r.lastAt() != null ? r.lastAt()
                    : r.punches().stream().map(Incoming::at).max(Comparator.naturalOrder()).orElse(from);
                cursor = last.plusMinutes(OVERLAP_MINUTES);
            }
            deviceRepo.recordSync(d.getId(), attempt, r.truncated() ? "truncated" : null, true, attempt.plusSeconds(interval), cursor, nowLocal);
            if (r.truncated()) lastTruncated.put(d.getId(), Boolean.TRUE);
            return res;
        } catch (ConnectorException f) {
            // lỗi: gọi lại sớm hơn một chu kỳ, lùi dần theo số lần lỗi liên tiếp (lần lỗi này chưa được tính vào d.getPullFailCount())
            int fresh = deviceRepo.findById(d.getId()).map(TimeclockDevice::getPullFailCount).orElse(0) + 1;
            deviceRepo.recordSync(d.getId(), attempt, f.code(), false, attempt.plusSeconds(retryDelaySeconds(fresh, interval)), null, null);
            throw f;
        }
    }

    /** Chờ bao lâu sau lần lỗi thứ {@code failures} liên tiếp: 30 giây, 60, 120… nhưng không quá một chu kỳ gọi bình thường. */
    public static int retryDelaySeconds(int failures, int intervalSeconds) {
        long d = 30L << Math.max(0, Math.min(failures - 1, 20));
        return (int) Math.max(1, Math.min(d, Math.max(30, intervalSeconds)));
    }
}
