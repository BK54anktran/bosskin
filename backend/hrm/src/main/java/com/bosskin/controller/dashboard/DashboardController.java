package com.bosskin.controller.dashboard;

import com.bosskin.dto.dashboard.DashboardDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.dashboard.DashboardService;
import com.bosskin.service.dashboard.DashboardRiskService;
import com.bosskin.service.dashboard.DashboardAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;
    private final DashboardRiskService risks;
    private final DashboardAnalyticsService analytics;

    @GetMapping
    public ResponseEntity<DashboardDTO.Response> getDashboard(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        if (!user.can("dashboard.view")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(dashboardService.getDashboard(user, dashboardService.scopedDepartment(user, departmentId), date));
    }

    /** Giới hạn khoảng phân tích (ngày): chi phí theo ngày chạy công thức lương cho từng nhân viên × ngày nên phải chặn trên. */
    static final int MAX_ANALYTICS_DAYS = 93;

    @GetMapping("/analytics")
    public ResponseEntity<DashboardDTO.AnalyticsResponse> getAnalytics(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Integer year
    ) {
        if (!user.can("dashboard.view")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        // Không gửi khoảng ngày: 30 ngày gần nhất (app cũ gửi `year` vẫn chạy, lấy 30 ngày cuối của năm đó)
        LocalDate today = com.bosskin.core.CompanyZone.today();
        if (to == null) to = year != null && year < today.getYear() ? LocalDate.of(year, 12, 31) : today;
        if (from == null) from = to.minusDays(29);
        if (from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.dashboard.invalid_range");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1 > MAX_ANALYTICS_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.dashboard.range_too_long|" + MAX_ANALYTICS_DAYS);
        }
        return ResponseEntity.ok(analytics.getAnalytics(user, dashboardService.scopedDepartment(user, departmentId), from, to));
    }

    @GetMapping("/kpi")
    public ResponseEntity<DashboardDTO.KpiResponse> getKpi(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        if (!user.can("dashboard.view")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(dashboardService.getKpi(user, dashboardService.scopedDepartment(user, departmentId), date));
    }

    @GetMapping("/risks")
    public ResponseEntity<DashboardDTO.RiskResponse> getRisks(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        if (!user.can("dashboard.view")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(risks.getRisks(user, dashboardService.scopedDepartment(user, departmentId), date));
    }

    @GetMapping("/range")
    public ResponseEntity<DashboardDTO.RangeResponse> getRangeDashboard(
        @AuthenticationPrincipal User user,
        @RequestParam(required = false) Long departmentId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        if (!user.can("dashboard.view")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        if (from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.dashboard.invalid_range");
        }
        return ResponseEntity.ok(dashboardService.getRangeDashboard(user, dashboardService.scopedDepartment(user, departmentId), from, to));
    }
}
