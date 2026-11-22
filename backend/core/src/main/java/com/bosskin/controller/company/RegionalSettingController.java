package com.bosskin.controller.company;

import com.bosskin.dto.company.RegionalDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.company.RegionalSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Khu vực & tiền tệ của công ty cho mọi app (Nhân sự, Kho…). Màn Cài đặt công ty của nhân sự vẫn đọc / ghi qua
 * {@code /company-settings} (cùng {@link RegionalSettingService}); app khác dùng API gọn này.
 */
@RestController
@RequestMapping("/api/v1/company/regional")
@RequiredArgsConstructor
public class RegionalSettingController {

    private final RegionalSettingService regionalSettingService;

    @GetMapping
    public ResponseEntity<RegionalDTO> get(@AuthenticationPrincipal User user) {
        if (user == null || user.getCompanyId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return ResponseEntity.ok(regionalSettingService.get(user.getCompanyId()));
    }

    @PutMapping
    public ResponseEntity<RegionalDTO> update(@AuthenticationPrincipal User user, @RequestBody RegionalDTO body) {
        if (user == null || user.getCompanyId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!user.hasPermission("COMPANY_SETTING_MANAGE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        return ResponseEntity.ok(regionalSettingService.update(user.getCompanyId(), body));
    }
}
