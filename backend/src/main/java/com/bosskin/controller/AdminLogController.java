package com.bosskin.controller;

import com.bosskin.service.LogTailService;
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
}
