package com.bosskin.it.company;

import com.bosskin.service.company.RetentionService;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** V73 — tự xoá dữ liệu theo thời hạn lưu: chỉ xoá công ty quá hạn, công ty khác nguyên vẹn, chạy thử không xoá gì. */
@TestPropertySource(properties = {"app.retention.enabled=true", "app.retention.max-companies-per-run=1000"})
class RetentionTest extends IntegrationTest {

    @Autowired RetentionService retention;
    @Autowired JdbcTemplate jdbc;

    private long count(String table, long companyId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE company_id = ?", Long.class, companyId);
    }

    @Test
    @DisplayName("Công ty bị vô hiệu hoá quá 6 tháng bị xoá sạch dữ liệu + ẩn danh dòng công ty; công ty khác và công ty chưa quá hạn nguyên vẹn; chạy thử không xoá")
    void deactivated_company_purged_others_untouched() {
        var old = fixture.standardCompany();
        var recent = fixture.standardCompany();
        var other = fixture.standardCompany();
        jdbc.update("UPDATE companies SET active = 0, deactivated_at = DATE_SUB(NOW(), INTERVAL 7 MONTH) WHERE id = ?", old.id);
        jdbc.update("UPDATE companies SET active = 0, deactivated_at = DATE_SUB(NOW(), INTERVAL 2 MONTH) WHERE id = ?", recent.id);
        long otherEmployees = count("employees", other.id);
        long recentEmployees = count("employees", recent.id);
        assertThat(count("employees", old.id)).isPositive();

        // chạy thử: chỉ liệt kê
        var dry = retention.run(true);
        assertThat(dry.candidates()).extracting(RetentionService.Candidate::code).contains(old.code).doesNotContain(recent.code, other.code);
        assertThat(count("employees", old.id)).isPositive();

        var r = retention.run(false);
        assertThat(r.done()).extracting(RetentionService.Done::code).contains(old.code);
        assertThat(count("employees", old.id)).isZero();
        assertThat(count("departments", old.id)).isZero();
        assertThat(count("users", old.id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM attendances a JOIN employees e ON e.id = a.employee_id WHERE e.company_id = ?", Long.class, old.id)).isZero();
        // dòng công ty còn lại, đã ẩn danh + đánh dấu
        var row = jdbc.queryForMap("SELECT name, code, phone, email, signup_email, active, purged_at FROM companies WHERE id = ?", old.id);
        assertThat(row.get("name")).isEqualTo(row.get("code"));
        assertThat(row.get("email")).isNull();
        assertThat(row.get("purged_at")).isNotNull();
        // công ty khác nguyên vẹn
        assertThat(count("employees", other.id)).isEqualTo(otherEmployees);
        assertThat(count("employees", recent.id)).isEqualTo(recentEmployees);
        // chạy lại không xử lý lại công ty đã xoá
        assertThat(retention.run(false).done()).extracting(RetentionService.Done::code).doesNotContain(old.code);
    }

    @Test
    @DisplayName("Công ty dùng thử hết hạn quá 90 ngày bị xoá; mã trong danh sách bảo vệ thì không")
    void expired_trial_purged() {
        var old = fixture.standardCompany();
        var fresh = fixture.standardCompany();
        jdbc.update("UPDATE companies SET plan = 'TRIAL', trial_expires_at = DATE_SUB(CURDATE(), INTERVAL 100 DAY) WHERE id = ?", old.id);
        jdbc.update("UPDATE companies SET plan = 'TRIAL', trial_expires_at = DATE_SUB(CURDATE(), INTERVAL 30 DAY) WHERE id = ?", fresh.id);
        var r = retention.run(false);
        assertThat(r.done()).extracting(RetentionService.Done::code).contains(old.code).doesNotContain(fresh.code);
        assertThat(count("employees", old.id)).isZero();
        assertThat(count("employees", fresh.id)).isPositive();
    }

    @Test
    @DisplayName("Tắt (RETENTION_ENABLED=false) thì xoá thật bị từ chối 409, chạy thử vẫn được")
    void disabled_refuses_real_run() {
        org.springframework.test.util.ReflectionTestUtils.setField(retention, "enabled", false);
        try {
            assertThatThrownBy(() -> retention.run(false)).hasMessageContaining("error.retention.disabled");
            assertThat(retention.run(true).dryRun()).isTrue();
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(retention, "enabled", true);
        }
    }
}
