package com.bosskin.controller;

import com.bosskin.dto.TimeBandDTO;
import com.bosskin.entity.User;
import com.bosskin.service.TimeBandService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Khung giờ tính công (V38). Xem danh sách: PAYROLL_VIEW hoặc TIME_BAND_MANAGE; tạo / sửa: TIME_BAND_MANAGE (chỉ Admin).
 * Đơn giá theo khung của bậc lương: xem PAYROLL_VIEW, sửa PAYROLL_CREATE (quyền sửa bậc lương hiện có).
 */
@RestController
@RequiredArgsConstructor
public class TimeBandController {

    private final TimeBandService service;

    @GetMapping("/api/v1/time-bands")
    public List<TimeBandDTO.Response> list(@AuthenticationPrincipal User user) {
        if (!user.hasPermission("PAYROLL_VIEW")) require(user, "TIME_BAND_MANAGE");
        service.requireEnabled(user);
        return service.list(user.getCompany().getId());
    }

    @PostMapping("/api/v1/time-bands")
    @ResponseStatus(HttpStatus.CREATED)
    public TimeBandDTO.Response create(@Valid @RequestBody TimeBandDTO.Upsert req, @AuthenticationPrincipal User user) {
        require(user, "TIME_BAND_MANAGE");
        service.requireEnabled(user);
        return service.create(user.getCompany().getId(), req);
    }

    @PutMapping("/api/v1/time-bands/{id}")
    public TimeBandDTO.Response update(@PathVariable Long id, @Valid @RequestBody TimeBandDTO.Upsert req,
                                       @AuthenticationPrincipal User user) {
        require(user, "TIME_BAND_MANAGE");
        service.requireEnabled(user);
        return service.update(id, user.getCompany().getId(), req);
    }

    @GetMapping("/api/v1/salary-grades/{id}/band-rates")
    public List<TimeBandDTO.GradeRate> gradeRates(@PathVariable Long id, @AuthenticationPrincipal User user) {
        require(user, "PAYROLL_VIEW");
        service.requireEnabled(user);
        return service.gradeRates(id, user.getCompany().getId());
    }

    @PutMapping("/api/v1/salary-grades/{id}/band-rates")
    public List<TimeBandDTO.GradeRate> saveGradeRates(@PathVariable Long id, @RequestBody TimeBandDTO.GradeRatesRequest req,
                                                      @AuthenticationPrincipal User user) {
        require(user, "PAYROLL_VIEW");
        require(user, "PAYROLL_CREATE");
        service.requireEnabled(user);
        return service.saveGradeRates(id, user.getCompany().getId(), req);
    }

    @GetMapping("/api/v1/salary-grades/{id}/bands")
    public List<TimeBandDTO.GradeBand> gradeBands(@PathVariable Long id, @AuthenticationPrincipal User user) {
        require(user, "PAYROLL_VIEW");
        service.requireEnabled(user);
        return service.gradeBands(id, user.getCompany().getId());
    }

    @PutMapping("/api/v1/salary-grades/{id}/bands")
    public List<TimeBandDTO.GradeBand> saveGradeBands(@PathVariable Long id, @RequestBody TimeBandDTO.GradeBandsRequest req,
                                                      @AuthenticationPrincipal User user) {
        require(user, "PAYROLL_VIEW");
        require(user, "PAYROLL_CREATE");
        service.requireEnabled(user);
        return service.saveGradeBands(id, user.getCompany().getId(), req);
    }

    private static void require(User user, String permission) {
        if (user == null || !user.hasPermission(permission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
