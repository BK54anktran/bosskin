package com.bosskin.controller.ops;

import com.bosskin.aipack.AiPackImportService;
import com.bosskin.aipack.AiPackService;
import com.bosskin.entity.account.User;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Gói cho AI: tạo gói ngữ cảnh, xem trước và nhập kết quả AI trả về (xem docs/thiet-ke/goi-ai.md). */
@RestController
@RequestMapping("/api/v1/ai-pack")
@RequiredArgsConstructor
public class AiPackController {

    private final AiPackService packService;
    private final AiPackImportService importService;

    public record ImportRequest(String json, String formulaEffectiveDate) {}

    @GetMapping("/sections")
    public ResponseEntity<List<AiPackService.SectionInfo>> sections(@AuthenticationPrincipal User user) {
        requireImport(user);
        return ResponseEntity.ok(packService.sections(user, LocaleContextHolder.getLocale()));
    }

    @PostMapping("/build")
    public ResponseEntity<AiPackService.BuildResult> build(@RequestBody AiPackService.BuildRequest req,
                                                            @AuthenticationPrincipal User user) {
        requireImport(user);
        return ResponseEntity.ok(packService.build(user, req, LocaleContextHolder.getLocale()));
    }

    @PostMapping("/preview")
    public ResponseEntity<AiPackImportService.Preview> preview(@RequestBody ImportRequest req,
                                                                @AuthenticationPrincipal User user) {
        requireImport(user);
        return ResponseEntity.ok(importService.preview(user, req.json(), req.formulaEffectiveDate(), LocaleContextHolder.getLocale()));
    }

    @PostMapping("/apply")
    public ResponseEntity<AiPackImportService.ApplyResult> apply(@RequestBody ImportRequest req,
                                                                  @AuthenticationPrincipal User user) {
        requireImport(user);
        return ResponseEntity.ok(importService.apply(user, req.json(), req.formulaEffectiveDate(), LocaleContextHolder.getLocale()));
    }

    private static void requireImport(User user) {
        if (!user.can("excel.import")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
