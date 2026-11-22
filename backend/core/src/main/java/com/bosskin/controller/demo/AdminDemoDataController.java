package com.bosskin.controller.demo;

import com.bosskin.service.demo.DemoDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

/** System admin xem / thêm / xoá dữ liệu mẫu của một công ty (thẻ công ty ở /admin). */
@RestController
@RequestMapping("/admin/companies/{companyId}/demo-data")
@RequiredArgsConstructor
public class AdminDemoDataController {
    private final DemoDataService service;
    private final com.bosskin.audit.AuditService audit;

    @GetMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<DemoDataService.Status> status(@PathVariable long companyId) {
        return ResponseEntity.ok(service.status(companyId));
    }

    @PostMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<DemoDataService.Status> seed(@PathVariable long companyId,
                                                       @RequestHeader(value = "Accept-Language", required = false) String lang) {
        Locale locale = lang != null && lang.toLowerCase().startsWith("en") ? Locale.ENGLISH : Locale.forLanguageTag("vi");
        service.startSeed(companyId, null, locale, false);
        audit.log("DEMO_DATA_SEED").company(companyId).summary("start").save();
        return ResponseEntity.accepted().body(service.status(companyId));
    }

    @GetMapping("/clear-preview")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<DemoDataService.ClearPlan> preview(@PathVariable long companyId) {
        return ResponseEntity.ok(service.preview(companyId));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<DemoDataService.ClearResult> clear(@PathVariable long companyId) {
        DemoDataService.ClearResult res = service.clear(companyId);
        audit.log("DEMO_DATA_CLEAR").company(companyId).summary(res.deleted().values().stream().mapToLong(Long::longValue).sum() + " rows, kept " + res.kept().size()).save();
        return ResponseEntity.ok(res);
    }
}
