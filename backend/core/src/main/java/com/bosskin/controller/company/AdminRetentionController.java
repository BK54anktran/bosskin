package com.bosskin.controller.company;

import com.bosskin.audit.AuditService;
import com.bosskin.service.company.RetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** System admin xem / chạy tay việc tự xoá dữ liệu theo thời hạn lưu (RetentionService). Xoá thật chỉ khi RETENTION_ENABLED=true. */
@RestController
@RequestMapping("/admin/retention")
@RequiredArgsConstructor
public class AdminRetentionController {

    private final RetentionService service;
    private final AuditService audit;

    /** Danh sách công ty / số yêu cầu dùng thử sẽ bị xoá nếu chạy ngay bây giờ. Không xoá gì. */
    @GetMapping("/preview")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public RetentionService.Report preview() {
        return service.preview();
    }

    /** Chạy một lượt. Mặc định {@code dryRun=true} (chỉ liệt kê); {@code dryRun=false} xoá thật và cần RETENTION_ENABLED=true. */
    @PostMapping("/run")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public RetentionService.RunResult run(@RequestBody(required = false) Map<String, Object> body) {
        boolean dry = body == null || !Boolean.FALSE.equals(body.get("dryRun"));
        audit.log("RETENTION_RUN").summary(dry ? "dryRun" : "xoá thật").save();
        return service.run(dry);
    }
}
