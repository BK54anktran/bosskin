package com.bosskin.it.platform;

import com.bosskin.service.attendance.CheckInOutReminderScheduler;
import com.bosskin.service.contract.ContractService;
import com.bosskin.service.document.DocumentService;
import com.bosskin.service.JobClaimService;
import com.bosskin.service.leave.LeaveService;
import com.bosskin.service.leave.LeaveAccrualService;
import com.bosskin.service.shift.ShiftReminderScheduler;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import com.bosskin.service.RateLimiter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Chạy NHIỀU bản API cùng lúc: mô phỏng bằng cách gọi cùng một việc nền từ nhiều luồng (mỗi luồng = một bản API,
 * dùng chung một CSDL). Việc gửi thông báo / cộng phép chỉ được xảy ra đúng một lần.
 * Việc nền thật cũng chạy trong context test, nên mọi khẳng định đều đếm theo tài khoản / công ty của riêng test này.
 */
class MultiInstanceSafetyTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);      // HC 08:00–17:00
    private static final int INSTANCES = 4;

    @Autowired ShiftReminderScheduler shiftReminder;
    @Autowired CheckInOutReminderScheduler checkInOutReminder;
    @Autowired LeaveService leaveService;
    @Autowired LeaveAccrualService accrual;
    @Autowired ContractService contractService;
    @Autowired DocumentService documentService;
    @Autowired JobClaimService jobClaims;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.bosskin.security.LoginAttemptService loginAttempts;
    @Autowired com.bosskin.service.RateLimiter rateLimiter;

    /** Chạy {@code job} đồng thời ở {@link #INSTANCES} luồng, cùng xuất phát; trả kết quả từng luồng. */
    private <T> List<T> concurrently(Callable<T> job) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(INSTANCES);
        try {
            CountDownLatch ready = new CountDownLatch(INSTANCES);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<T>> fs = new ArrayList<>();
            for (int i = 0; i < INSTANCES; i++) {
                fs.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return job.call();
                }));
            }
            ready.await();
            go.countDown();
            List<T> out = new ArrayList<>();
            for (Future<T> f : fs) out.add(f.get());
            return out;
        } finally {
            pool.shutdownNow();
        }
    }

    private int inbox(long userId, String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND type = ?", Integer.class, userId, type);
    }

    private void enableReminders(Fixture.TestCompany c, Fixture.Emp e) {
        api.patch(c.tokenOf(e), "/api/v1/profile/notification-settings", Map.of(
            "fcmToken", "fcm-multi-" + UUID.randomUUID() + "-0000000000", "shiftReminderMinutes", 30, "checkInOutNotifMinutes", 5)).expectOk();
    }

    @Test
    @DisplayName("JobClaimService: cùng (việc, khoá) chỉ một luồng chiếm được; khoá khác thì chiếm riêng")
    void claimIsExclusive() throws Exception {
        String key = "k-" + UUID.randomUUID();
        List<Boolean> got = concurrently(() -> jobClaims.tryClaim("test-job", key));
        assertThat(got.stream().filter(b -> b).count()).isEqualTo(1);
        assertThat(jobClaims.tryClaim("test-job", key)).as("lượt sau cũng không chiếm lại").isFalse();
        assertThat(jobClaims.tryClaim("test-job", key + "-b")).isTrue();
        assertThat(jobClaims.tryClaim("other-job", key)).isTrue();
    }

    @Test
    @DisplayName("Nhắc trước giờ vào ca: nhiều bản cùng quét (đồng thời và nối tiếp) chỉ nhắc một lần; sang ca khác vẫn nhắc")
    void shiftReminderSentOnce() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        enableReminders(c, e);
        c.assign(e, "HC", MON);

        clock.set(MON.atTime(7, 40));
        concurrently(() -> { shiftReminder.sendShiftReminders(); return null; });
        shiftReminder.sendShiftReminders();
        clock.set(MON.atTime(7, 41));
        shiftReminder.sendShiftReminders();
        assertThat(inbox(e.userId(), "SHIFT_REMINDER")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT reminder_sent_at IS NOT NULL FROM shift_assignments WHERE employee_id = ? AND work_date = ?",
            Boolean.class, e.id(), MON)).isTrue();

        // Phân ca của ngày khác là một lượt nhắc riêng
        LocalDate tue = MON.plusDays(1);
        c.assign(e, "HC", tue);
        clock.set(tue.atTime(7, 40));
        concurrently(() -> { shiftReminder.sendShiftReminders(); return null; });
        assertThat(inbox(e.userId(), "SHIFT_REMINDER")).isEqualTo(2);
    }

    @Test
    @DisplayName("Nhắc check-in và check-out: mỗi loại đúng một lần dù nhiều bản cùng quét")
    void checkInOutReminderSentOnce() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(7);
        enableReminders(c, e);
        c.assign(e, "HC", MON);

        clock.set(MON.atTime(7, 57));
        concurrently(() -> { checkInOutReminder.sendCheckInOutReminders(); return null; });
        checkInOutReminder.sendCheckInOutReminders();
        assertThat(inbox(e.userId(), "CHECK_IN_REMINDER")).isEqualTo(1);
        assertThat(inbox(e.userId(), "CHECK_OUT_REMINDER")).isZero();

        clock.set(MON.atTime(17, 10));
        concurrently(() -> { checkInOutReminder.sendCheckInOutReminders(); return null; });
        checkInOutReminder.sendCheckInOutReminders();
        assertThat(inbox(e.userId(), "CHECK_IN_REMINDER")).isEqualTo(1);
        assertThat(inbox(e.userId(), "CHECK_OUT_REMINDER")).isEqualTo(1);
    }

    @Test
    @DisplayName("Cộng phép tự động: nhiều bản cùng chạy một ngày chỉ cộng một lần cho mỗi nhân viên")
    void leaveAccrualNotDoubled() throws Exception {
        var c = fixture.standardCompany();
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("name", "Phép tháng");
        rule.put("grantDays", 1);
        rule.put("frequency", "MONTHLY");
        rule.put("dayOfMonth", 30);
        rule.put("active", true);
        api.post(c.adminToken, "/api/v1/leaves/accrual-rules", rule).expectOk();

        LocalDate day = LocalDate.of(2026, 11, 30);
        List<Integer> created = concurrently(() -> accrual.runAccrualForCompany(c.id, day).get("created"));
        int total = created.stream().mapToInt(Integer::intValue).sum();
        int grants = jdbc.queryForObject("SELECT COUNT(*) FROM leave_grants WHERE company_id = ? AND source = 'AUTO'", Integer.class, c.id);
        assertThat(grants).as("mỗi nhân viên một quỹ").isEqualTo(total).isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM (SELECT employee_id FROM leave_grants WHERE company_id = ? AND source = 'AUTO' GROUP BY employee_id HAVING COUNT(*) > 1) x",
            Integer.class, c.id)).as("không nhân viên nào bị cộng đôi").isZero();
        assertThat(accrual.runAccrualForCompany(c.id, day).get("created")).as("chạy lại sau đó").isZero();
    }

    @Test
    @DisplayName("Cảnh báo hợp đồng sắp hết hạn hằng ngày: nhiều bản cùng chạy chỉ gửi một lần cho mỗi người nhận")
    void contractExpiringNotifiedOnce() throws Exception {
        clock.set(LocalDateTime.of(2026, 10, 10, 7, 30));
        var c = fixture.standardCompany();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeId", c.emp(5).id());
        m.put("contractNo", "HD-MULTI");
        m.put("contractType", "FIXED_TERM");
        m.put("status", "ACTIVE");
        m.put("signDate", "2026-01-01");
        m.put("startDate", "2026-01-01");
        m.put("endDate", "2026-10-17");        // còn đúng 7 ngày
        m.put("baseSalary", 8_000_000);
        api.post(c.adminToken, "/api/v1/contracts", m).expectOk();

        concurrently(() -> { contractService.dailyJob(); return null; });
        int first = companyInbox(c, "CONTRACT_EXPIRING");
        assertThat(first).as("có người nhận").isGreaterThan(0);
        contractService.dailyJob();
        concurrently(() -> { contractService.dailyJob(); return null; });
        assertThat(companyInbox(c, "CONTRACT_EXPIRING")).as("chạy thêm không gửi thêm").isEqualTo(first);
    }

    @Test
    @DisplayName("Cảnh báo tài liệu sắp hết hạn hằng ngày: nhiều bản cùng chạy chỉ gửi một lần cho mỗi người nhận")
    void documentExpiringNotifiedOnce() throws Exception {
        clock.set(LocalDateTime.of(2026, 10, 10, 7, 35));
        var c = fixture.standardCompany();
        long typeId = 0;
        for (var t : api.get(c.adminToken, "/api/v1/document-types").expectOk().body()) {
            if ("CCCD".equals(t.get("code").asString())) typeId = t.get("id").asLong();
        }
        Map<String, String> p = new LinkedHashMap<>();
        p.put("employeeId", String.valueOf(c.emp(5).id()));
        p.put("typeId", String.valueOf(typeId));
        p.put("expiresOn", "2026-10-17");      // còn đúng 7 ngày
        api.uploadWith(c.adminToken, "/api/v1/employee-documents", "CCCD.pdf", "application/pdf",
            "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8), p).expectOk();

        concurrently(() -> { documentService.dailyJob(); return null; });
        int first = companyInbox(c, "DOCUMENT_EXPIRING");
        assertThat(first).as("có người nhận").isGreaterThan(0);
        documentService.dailyJob();
        concurrently(() -> { documentService.dailyJob(); return null; });
        assertThat(companyInbox(c, "DOCUMENT_EXPIRING")).isEqualTo(first);
    }

    @Test
    @DisplayName("Chống dò mật khẩu: lượt sai từ nhiều bản cùng lúc đều được đếm và khoá hiệu lực ở mọi bản; đăng nhập đúng / gỡ khoá xoá bộ đếm")
    void loginAttemptsSharedAcrossInstances() throws Exception {
        String email = "multi-" + UUID.randomUUID() + "@x.test";
        concurrently(() -> { loginAttempts.recordFailure(email); return null; });          // 4 lượt sai đồng thời
        assertThat(jdbc.queryForObject("SELECT failures FROM login_attempts WHERE email_key = ?", Integer.class, email)).isEqualTo(INSTANCES);
        loginAttempts.checkNotLocked(email);                                                 // 4 < 5: chưa khoá
        loginAttempts.recordFailure(email);                                                  // lượt thứ 5
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> loginAttempts.checkNotLocked(email));
        assertThat(loginAttempts.unlock(email, "admin@x.test")).isTrue();
        loginAttempts.checkNotLocked(email);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM login_attempts WHERE email_key = ?", Integer.class, email)).isZero();

        loginAttempts.recordFailure(email);
        loginAttempts.recordSuccess(email);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM login_attempts WHERE email_key = ?", Integer.class, email)).isZero();
    }

    @Test
    @DisplayName("Giới hạn tần suất dùng chung: vượt ngưỡng thì từ chối, không vượt quá ngưỡng cộng số bản đang chạy khi tranh nhau")
    void rateLimiterShared() throws Exception {
        String bucket = "test:" + UUID.randomUUID();
        for (int i = 0; i < 3; i++) assertThat(rateLimiter.tryAcquire(bucket, 3, 60)).isTrue();
        assertThat(rateLimiter.tryAcquire(bucket, 3, 60)).isFalse();
        String b2 = "test:" + UUID.randomUUID();
        long granted = concurrently(() -> rateLimiter.tryAcquire(b2, 2, 60)).stream().filter(x -> x).count();
        assertThat(granted).isBetween(2L, (long) INSTANCES);
        assertThat(rateLimiter.tryAcquire(b2, 2, 60)).isFalse();
    }

    private int companyInbox(Fixture.TestCompany c, String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM user_notifications n JOIN users u ON u.id = n.user_id WHERE u.company_id = ? AND n.type = ?",
            Integer.class, c.id, type);
    }
}
