package com.bosskin.controller.demo;

import com.bosskin.entity.account.User;
import com.bosskin.service.demo.DemoDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/**
 * Dữ liệu mẫu của công ty: xem trạng thái, thêm (chạy nền, trả 202), xem trước việc xoá, xoá.
 * Cần quyền quản lý cài đặt công ty; chạy với phạm vi cả công ty nên người dùng bị giới hạn phòng ban không dùng được.
 */
@RestController
@RequestMapping("/api/v1/demo-data")
@RequiredArgsConstructor
public class DemoDataController {
    private final DemoDataService service;
    private final com.bosskin.audit.AuditService audit;

    private static void check(User user) {
        if (user == null || user.getCompanyId() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if (!user.hasPermission("COMPANY_SETTING_MANAGE")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    @GetMapping
    public ResponseEntity<DemoDataService.Status> status(@AuthenticationPrincipal User user) {
        check(user);
        return ResponseEntity.ok(service.status(user.getCompanyId()));
    }

    @PostMapping
    public ResponseEntity<DemoDataService.Status> seed(@AuthenticationPrincipal User user,
                                                       @RequestHeader(value = "Accept-Language", required = false) String lang) {
        check(user);
        Locale locale = lang != null && lang.toLowerCase().startsWith("en") ? Locale.ENGLISH : Locale.forLanguageTag("vi");
        service.startSeed(user.getCompanyId(), user.getId(), locale, false);
        audit.log("DEMO_DATA_SEED").summary("start").save();
        return ResponseEntity.accepted().body(service.status(user.getCompanyId()));
    }

    @GetMapping("/clear-preview")
    public ResponseEntity<DemoDataService.ClearPlan> clearPreview(@AuthenticationPrincipal User user) {
        check(user);
        return ResponseEntity.ok(service.preview(user.getCompanyId()));
    }

    @DeleteMapping
    public ResponseEntity<DemoDataService.ClearResult> clear(@AuthenticationPrincipal User user) {
        check(user);
        DemoDataService.ClearResult res = service.clear(user.getCompanyId());
        audit.log("DEMO_DATA_CLEAR").summary(res.deleted().values().stream().mapToLong(Long::longValue).sum() + " rows, kept " + res.kept().size()).save();
        return ResponseEntity.ok(res);
    }
}
