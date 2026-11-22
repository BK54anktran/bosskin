package com.bosskin.controller.payroll;

import com.bosskin.dto.payroll.SalaryGradeBandDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.payroll.SalaryGradeBandService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Khung giờ tính lương của bậc lương theo giờ (V97). Quyền như sửa bậc lương. */
@RestController
@RequiredArgsConstructor
public class SalaryGradeBandController {

    private final SalaryGradeBandService service;

    @GetMapping("/api/v1/salary-grades/{id}/bands")
    public List<SalaryGradeBandDTO.Band> list(@PathVariable Long id, @AuthenticationPrincipal User user) {
        require(user, "PAYROLL_VIEW");
        return service.list(id, user.getCompany().getId());
    }

    @PutMapping("/api/v1/salary-grades/{id}/bands")
    public List<SalaryGradeBandDTO.Band> save(@PathVariable Long id, @RequestBody SalaryGradeBandDTO.SaveRequest req,
                                              @AuthenticationPrincipal User user) {
        require(user, "PAYROLL_VIEW");
        require(user, "PAYROLL_CREATE");
        return service.save(id, user.getCompany().getId(), req);
    }

    private static void require(User user, String permission) {
        if (user == null || !user.hasPermission(permission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
