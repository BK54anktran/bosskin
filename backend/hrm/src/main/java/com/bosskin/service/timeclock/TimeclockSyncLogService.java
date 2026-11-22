package com.bosskin.service.timeclock;

import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.entity.timeclock.TimeclockSyncLog;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.repository.timeclock.TimeclockSyncLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/**
 * Nhật ký đồng bộ máy chấm công (V63). Ghi log KHÔNG BAO GIỜ làm hỏng việc đồng bộ: lỗi ghi chỉ được ghi vào log ứng dụng.
 * Mỗi dòng ghi trong giao dịch riêng để vẫn còn khi lần đồng bộ bị huỷ.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimeclockSyncLogService {

    static final int MAX_PAGE = 100;

    private final TimeclockSyncLogRepository logRepo;
    private final TimeclockDeviceRepository deviceRepo;

    @Value("${app.timeclock.log-retention-days:90}")
    private int retentionDays;

    /** Ghi một lần gọi kiểu thăm dò. {@code result} null khi lỗi. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordPoll(Long deviceId, boolean manual, Long userId, boolean ok, String errorCode, String note,
                           TimeclockDTO.IngestResult result, long durationMs) {
        write(deviceId, TimeclockSyncLog.KIND_POLL, manual ? TimeclockSyncLog.RUN_MANUAL : TimeclockSyncLog.RUN_AUTO, userId, ok, errorCode, note, result, durationMs);
    }

    /** Ghi một thay đổi trạng thái của phiên nghe liên tục. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordStream(Long deviceId, boolean ok, String errorCode, String note) {
        write(deviceId, TimeclockSyncLog.KIND_STREAM, TimeclockSyncLog.RUN_AUTO, null, ok, errorCode, note, null, 0);
    }

    private void write(Long deviceId, String kind, String runBy, Long userId, boolean ok, String errorCode, String note,
                       TimeclockDTO.IngestResult r, long durationMs) {
        try {
            Long companyId = deviceRepo.findCompanyIdById(deviceId).orElse(null);
            if (companyId == null) return;
            logRepo.save(TimeclockSyncLog.builder().companyId(companyId).deviceId(deviceId).at(TimeclockPullService.sysNow()).kind(kind).runBy(runBy)
                .userId(userId).ok(ok).errorCode(cut(errorCode, 100)).note(cut(note, 100))
                .received(r == null ? 0 : r.getReceived()).applied(r == null ? 0 : r.getApplied()).duplicate(r == null ? 0 : r.getDuplicate())
                .unmapped(r == null ? 0 : r.getUnmapped()).rejected(r == null ? 0 : r.getRejected()).existing(r == null ? 0 : r.getExisting())
                .invalid(r == null ? 0 : r.getInvalid()).durationMs((int) Math.min(Integer.MAX_VALUE, Math.max(0, durationMs))).build());
        } catch (RuntimeException e) {
            log.warn("Không ghi được nhật ký đồng bộ máy {}", deviceId, e);
        }
    }

    private static String cut(String s, int max) {
        return s == null ? null : (s.length() <= max ? s : s.substring(0, max));
    }

    @Transactional(readOnly = true)
    public Page<TimeclockDTO.SyncLogResponse> page(Long companyId, Long deviceId, int page, int size) {
        if (deviceRepo.findByIdAndCompanyId(deviceId, companyId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.timeclock.device_not_found");
        }
        return logRepo.findByDeviceIdAndCompanyIdOrderByAtDescIdDesc(deviceId, companyId, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE)))
            .map(l -> TimeclockDTO.SyncLogResponse.builder().id(l.getId()).at(l.getAt()).kind(l.getKind()).runBy(l.getRunBy()).userId(l.getUserId())
                .ok(l.isOk()).errorCode(l.getErrorCode()).note(l.getNote()).received(l.getReceived()).applied(l.getApplied()).duplicate(l.getDuplicate())
                .unmapped(l.getUnmapped()).rejected(l.getRejected()).existing(l.getExisting()).invalid(l.getInvalid()).durationMs(l.getDurationMs()).build());
    }

    /** Dọn dòng cũ hơn {@code app.timeclock.log-retention-days} ngày (≤ 0 = giữ mãi). Trả số dòng đã xoá. */
    public int purgeOld() {
        if (retentionDays <= 0) return 0;
        return logRepo.deleteOlderThan(TimeclockPullService.sysNow().minusDays(retentionDays));
    }
}
