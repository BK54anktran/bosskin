package com.bosskin.controller.location;

import com.bosskin.audit.AuditService;
import com.bosskin.service.location.MapTileS3SyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Việc chạy một lần của system admin: đưa các ô bản đồ đang có trên đĩa API lên S3 và dọn phần thừa (xem {@link MapTileS3SyncService}).
 * Mặc định chạy thử ({@code dryRun=true}, không ghi, không xoá); muốn thật thì {@code dryRun=false}; muốn xoá bản cục bộ sau khi đã
 * đối chiếu có trên S3 thì thêm {@code deleteLocal=true}.
 */
@RestController
@RequestMapping("/admin/map-tiles")
@RequiredArgsConstructor
public class AdminMapTileController {

    private final MapTileS3SyncService sync;
    private final AuditService audit;

    @GetMapping("/s3-sync")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public MapTileS3SyncService.Result status() {
        return sync.status();
    }

    @PostMapping("/s3-sync")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public MapTileS3SyncService.Result start(@RequestParam(defaultValue = "true") boolean dryRun,
                                             @RequestParam(defaultValue = "false") boolean deleteLocal) {
        var r = sync.start(dryRun, deleteLocal);
        if (!dryRun && "RUNNING".equals(r.state())) {
            audit.log("MAP_TILE_S3_SYNC").summary("deleteLocal=" + deleteLocal).save();
        }
        return r;
    }
}
