package com.bosskin.controller.ops;

import com.bosskin.service.ops.LogTailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

/** System admin xem đuôi log máy chủ (file prod: {@code /data/logs/bosskin.log}); tìm theo mã request / chữ bất kỳ. */
@RestController
@RequestMapping("/admin/logs")
@RequiredArgsConstructor
public class AdminLogController {

    private final LogTailService logTailService;

    /** @param q lọc bản ghi chứa chữ này (vd. mã request {@code b1daccc6…}, {@code LOI500}, {@code ERROR}). */
    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<String> tail(@RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "100") int entries) throws IOException {
        if (!logTailService.available()) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "error.log.not_available");
        }
        int n = Math.max(1, Math.min(entries, 500));
        return ResponseEntity.ok(String.join("\n", logTailService.tail(q, n)));
    }

    /** Danh sách file log (hiện hành + đã xoay vòng). */
    @GetMapping("/files")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<java.util.List<String>> files() throws IOException {
        return ResponseEntity.ok(logTailService.files());
    }

    /** Tải nguyên một file log theo tên lấy từ {@code /files}. */
    @GetMapping("/download")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<org.springframework.core.io.Resource> download(
            @RequestParam(defaultValue = "bosskin.log") String name) throws IOException {
        java.nio.file.Path p = logTailService.resolve(name);
        if (p == null) throw new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "error.log.not_available");
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"" + name + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new org.springframework.core.io.FileSystemResource(p));
    }
}
