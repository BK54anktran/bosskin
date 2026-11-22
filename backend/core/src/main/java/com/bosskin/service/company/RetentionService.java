package com.bosskin.service.company;
import com.bosskin.service.JobClaimService;


import com.bosskin.audit.AuditService;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.trial.TrialRequest;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.trial.TrialRequestRepository;
import com.bosskin.service.notify.NotifyMessage;
import com.bosskin.service.notify.NotifyService;
import com.bosskin.service.notify.NotifyTopics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Tự xoá dữ liệu theo thời hạn lưu đã công bố ở Chính sách bảo vệ dữ liệu / Điều khoản dịch vụ:
 * <ul>
 *   <li>công ty dùng thử hết hạn quá {@code trialGraceDays} (90) ngày mà không chuyển sang gói trả phí;</li>
 *   <li>công ty bị vô hiệu hoá (chấm dứt) quá {@code deactivatedMonths} (6) tháng;</li>
 *   <li>yêu cầu dùng thử không thành khách (NEW / CONTACTED / REJECTED) cũ hơn {@code trialRequestMonths} (6) tháng.</li>
 * </ul>
 * Xoá cứng, không hoàn tác — nên MẶC ĐỊNH TẮT ({@code RETENTION_ENABLED=false}) và khi bật mặc định chỉ chạy thử
 * ({@code RETENTION_DRY_RUN=true}: chỉ báo danh sách sẽ bị xoá). Mỗi lượt xoá tối đa {@code maxPerRun} công ty; {@code protectCodes} không bao giờ bị xoá.
 * Nhật ký thao tác và nhật ký đăng nhập: chính sách chỉ cam kết giữ TỐI THIỂU 12 tháng nên không bị xoá riêng ở đây (chỉ đi theo công ty khi công ty bị xoá).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RetentionService {

    public record Candidate(Long id, String code, String reason, String since, long daysOver) {}
    public record Report(boolean enabled, boolean dryRun, int trialGraceDays, int deactivatedMonths, int trialRequestMonths,
                         List<Candidate> companies, long trialRequests) {}
    public record Done(String code, String reason, int tables, long rows, int files) {}
    public record RunResult(boolean dryRun, List<Candidate> candidates, List<Done> done, long trialRequestsDeleted) {}

    private final CompanyRepository companies;
    private final TrialRequestRepository trialRequests;
    private final CompanyPurgeService purge;
    private final NotifyService notify;
    private final AuditService audit;
    private final Clock clock;
    private final JobClaimService jobClaims;

    @Value("${app.retention.enabled:false}") private boolean enabled;
    @Value("${app.retention.dry-run:true}") private boolean dryRun;
    @Value("${app.retention.trial-grace-days:90}") private int trialGraceDays;
    @Value("${app.retention.deactivated-months:6}") private int deactivatedMonths;
    @Value("${app.retention.trial-request-months:6}") private int trialRequestMonths;
    @Value("${app.retention.max-companies-per-run:3}") private int maxPerRun;
    @Value("${app.retention.protect-codes:}") private String protectCodes;
    @Value("${app.notify.admin-url:https://app.bosskin.io.vn/admin}") private String adminUrl;

    private static final List<TrialRequest.Status> UNCONVERTED = List.of(TrialRequest.Status.NEW, TrialRequest.Status.CONTACTED, TrialRequest.Status.REJECTED);

    private Set<String> protectedCodes() {
        Set<String> s = new HashSet<>();
        for (String c : protectCodes.split("[,;\\s]+")) if (!c.isBlank()) s.add(c.trim().toUpperCase(Locale.ROOT));
        return s;
    }

    /** Danh sách sẽ bị xoá nếu chạy bây giờ (không xoá gì). */
    public Report preview() {
        return new Report(enabled, dryRun, trialGraceDays, deactivatedMonths, trialRequestMonths, candidates(),
            trialRequests.countByStatusInAndCreatedAtBefore(UNCONVERTED, LocalDateTime.now(clock).minusMonths(trialRequestMonths)));
    }

    List<Candidate> candidates() {
        LocalDate today = LocalDate.now(clock);
        Set<String> protect = protectedCodes();
        Map<Long, Candidate> out = new LinkedHashMap<>();
        for (Company c : companies.findTrialExpiredBefore(today.minusDays(trialGraceDays))) {
            if (protect.contains(c.getCode().toUpperCase(Locale.ROOT)) || c.getTrialExpiresAt() == null) continue;
            out.put(c.getId(), new Candidate(c.getId(), c.getCode(), "trial", c.getTrialExpiresAt().toString(),
                java.time.temporal.ChronoUnit.DAYS.between(c.getTrialExpiresAt(), today)));
        }
        for (Company c : companies.findDeactivatedBefore(LocalDateTime.now(clock).minusMonths(deactivatedMonths))) {
            if (protect.contains(c.getCode().toUpperCase(Locale.ROOT)) || c.getDeactivatedAt() == null || c.isActive()) continue;
            out.putIfAbsent(c.getId(), new Candidate(c.getId(), c.getCode(), "deactivated", c.getDeactivatedAt().toLocalDate().toString(),
                java.time.temporal.ChronoUnit.DAYS.between(c.getDeactivatedAt().toLocalDate(), today)));
        }
        return new ArrayList<>(out.values());
    }

    /**
     * Chạy một lượt. {@code dry=true}: chỉ trả danh sách. {@code dry=false}: xoá thật, nhưng chỉ khi {@code RETENTION_ENABLED=true}
     * (không thì 409 {@code error.retention.disabled}).
     */
    public RunResult run(boolean dry) {
        if (!dry && !enabled) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.retention.disabled");
        List<Candidate> list = candidates();
        if (dry) return new RunResult(true, list, List.of(), 0);
        List<Done> done = new ArrayList<>();
        for (Candidate c : list) {
            if (done.size() >= maxPerRun) break;
            try {
                CompanyPurgeService.Result r = purge.purge(c.id());
                done.add(new Done(c.code(), c.reason(), r.tables(), r.rows(), r.files()));
                audit.log("RETENTION_PURGE").entity("COMPANY", c.id())
                    .summary(c.code() + " · " + c.reason() + " · " + r.rows() + " dòng / " + r.tables() + " bảng / " + r.files() + " tệp")
                    .detail(AuditService.map("reason", c.reason(), "since", c.since(), "tables", r.perTable())).save();
                announce(c, r);
            } catch (RuntimeException e) {
                log.error("Xoá dữ liệu công ty {} lỗi (đã huỷ giao dịch, không xoá gì): {}", c.code(), e.toString());
                throw e;
            }
        }
        long deleted = trialRequests.deleteByStatusInAndCreatedAtBefore(UNCONVERTED, LocalDateTime.now(clock).minusMonths(trialRequestMonths));
        if (deleted > 0) {
            audit.log("RETENTION_TRIAL_REQUESTS").summary(deleted + " yêu cầu dùng thử quá " + trialRequestMonths + " tháng").save();
        }
        return new RunResult(false, list, done, deleted);
    }

    private void announce(Candidate c, CompanyPurgeService.Result r) {
        try {
            Locale vi = AppText.localeOf("vi");
            String reason = AppText.msgIn(vi, "notify.retention.reason." + c.reason());
            notify.publish(NotifyMessage.of(NotifyTopics.RETENTION, AppText.msgIn(vi, "notify.retention.title", c.code()))
                .severity(NotifyMessage.Severity.WARN)
                .text(AppText.msgIn(vi, "notify.retention.text", c.code(), String.valueOf(c.id()), String.valueOf(r.rows()), String.valueOf(r.tables()), reason))
                .url(adminUrl).build());
        } catch (RuntimeException e) {
            log.warn("Không báo được việc xoá dữ liệu công ty: {}", e.getClass().getSimpleName());
        }
    }

    /** Hằng ngày 03:40 giờ VN. Tắt → không làm gì; bật + dry-run → chỉ ghi log danh sách. */
    @Scheduled(cron = "${app.retention.cron:0 40 3 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void scheduled() {
        if (!enabled) return;
        // Nhiều bản API: chỉ một bản chạy lượt của ngày (xoá cứng, không để hai bản cùng xoá / cùng báo)
        if (!jobClaims.tryClaim("retention", LocalDate.now(clock).toString())) return;
        RunResult r = run(dryRun);
        if (r.dryRun()) {
            if (!r.candidates().isEmpty()) log.info("Thời hạn lưu (chạy thử): {} công ty sẽ bị xoá: {}", r.candidates().size(),
                r.candidates().stream().map(Candidate::code).toList());
        } else if (!r.done().isEmpty() || r.trialRequestsDeleted() > 0) {
            log.info("Thời hạn lưu: đã xoá {} công ty, {} yêu cầu dùng thử", r.done().size(), r.trialRequestsDeleted());
        }
    }
}
