package com.bosskin.it.document;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Tính năng PDF_EXPORT (system admin bật / tắt theo công ty): tắt thì mọi API tải PDF trả 403, API khác của tính năng gốc vẫn dùng được. */
class PdfExportFeatureTest extends IntegrationTest {

    private String sys() {
        return api.post(null, "/admin/auth/login", Map.of("email", "sysadmin@test.local", "password", "Test-SysAdmin-123"))
            .expectOk().text("accessToken");
    }

    @Test
    @DisplayName("PDF_EXPORT tắt → /pdf và /pdf-link (lương, hợp đồng, bảng công) 403 feature_disabled; bật lại → qua cổng tính năng")
    void toggle() {
        var c = fixture.standardCompany();
        String sys = sys();
        String t = c.adminToken;
        String[] urls = {
            "/api/v1/payrolls/payslips-pdf?year=2026&month=11",
            "/api/v1/payrolls/payslips-pdf-link?year=2026&month=11",
            "/api/v1/payrolls/1/pdf", "/api/v1/payrolls/1/pdf-link",
            "/api/v1/payrolls/self/1/pdf", "/api/v1/payrolls/self/1/pdf-link",
            "/api/v1/contracts/1/pdf", "/api/v1/contracts/1/pdf-link",
            "/api/v1/attendances/timesheet-pdf?employeeId=1&from=2026-11-01&to=2026-11-30",
            "/api/v1/attendances/timesheet-pdf-link?employeeId=1&from=2026-11-01&to=2026-11-30",
            "/api/v1/attendances/self/timesheet-pdf?from=2026-11-01&to=2026-11-30",
            "/api/v1/attendances/self/timesheet-pdf-link?from=2026-11-01&to=2026-11-30"
        };

        List<String> off = CompanyFeatures.ALL.stream().filter(f -> !f.equals("PDF_EXPORT")).toList();
        api.put(sys, "/admin/companies/" + c.id, Map.of("features", off)).expectOk();
        for (String u : urls) {
            var r = api.get(t, u);
            assertThat(r.status()).as(u).isEqualTo(403);
            assertThat(r.raw()).as(u).contains("error.company.feature_disabled");
        }
        // phần còn lại của tính năng gốc không bị ảnh hưởng
        assertThat(api.get(t, "/api/v1/payrolls?year=2026&month=11").status()).isEqualTo(200);

        api.put(sys, "/admin/companies/" + c.id, Map.of("features", CompanyFeatures.ALL)).expectOk();
        for (String u : urls) {
            var r = api.get(t, u);
            assertThat(r.raw()).as(u).doesNotContain("error.company.feature_disabled");
        }
    }
}
