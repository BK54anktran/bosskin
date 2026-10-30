package com.bosskin.aipack;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.User;
import com.bosskin.i18n.AppText;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Tạo gói cho AI: ghép các phần có mặt của người dùng vào khung prompt (resources/aipack/prompt_*.md). */
@Service
@RequiredArgsConstructor
public class AiPackService {

    /** Trần kích thước gói (ký tự); vượt thì bắt thu hẹp phạm vi. */
    static final int MAX_CHARS = 400_000;
    static final int MAX_NEED = 4000;

    private final AiPackRegistry registry;
    private final AuditService audit;

    public record SectionInfo(String key, String title, List<String> importTypes) {}

    public record BuildRequest(String mode, List<String> scope, String need, Boolean includeMoney, Boolean includePersonal) {}

    public record BuildResult(String markdown, String fileName, String fingerprint, List<String> sections) {}

    @Transactional(readOnly = true)
    public List<SectionInfo> sections(User user, Locale locale) {
        return registry.sections(user, Set.of()).stream()
            .map(s -> new SectionInfo(s.key(), s.title(locale), List.copyOf(s.importTypes()))).toList();
    }

    @Transactional
    public BuildResult build(User user, BuildRequest req, Locale locale) {
        String mode = "SETUP".equalsIgnoreCase(req.mode()) ? "SETUP" : "ADJUST";
        Set<String> scope = req.scope() == null ? Set.of() : Set.copyOf(req.scope());
        List<AiPackSection> sections = registry.sections(user, scope);
        if (sections.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.aipack.no_sections");
        }
        String need = req.need() == null ? "" : req.need().strip();
        if (need.length() > MAX_NEED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.need_too_long|" + MAX_NEED);
        }
        boolean money = req.includeMoney() == null || req.includeMoney();
        boolean personal = Boolean.TRUE.equals(req.includePersonal());

        AiPackSection.Ctx ctx = new AiPackSection.Ctx(user, locale, new StringBuilder(), money, personal);
        for (AiPackSection s : sections) s.write(ctx);
        String context = ctx.md().toString();
        if (context.length() > MAX_CHARS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.too_large");
        }
        String fingerprint = fingerprint(context);

        Set<String> types = new java.util.LinkedHashSet<>();
        Map<String, List<Map<String, String>>> example = new LinkedHashMap<>();
        for (AiPackSection s : sections) {
            types.addAll(s.importTypes());
            DescriptorSection d = registry.descriptorSection(s.key());
            if (d != null && !AiPackRegistry.PERSONAL_TYPES.contains(s.key()) && !s.importTypes().isEmpty()) example.put(s.key(), List.of(d.exampleRow(locale)));
        }
        Map<String, Object> exampleJson = new LinkedHashMap<>();
        exampleJson.put("bosskinPack", "1");
        exampleJson.put("packFingerprint", fingerprint);
        exampleJson.put("mode", mode);
        exampleJson.put("data", example);
        exampleJson.put("assumptions", List.of(AppText.msgIn(locale, "aipack.example.assumption")));

        String body = template(locale)
            .replace("{{GENERATED}}", com.bosskin.core.CompanyZone.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
            .replace("{{FINGERPRINT}}", fingerprint)
            .replace("{{MODE_TEXT}}", AppText.msgIn(locale, "aipack.mode." + mode))
            .replace("{{TYPES}}", types.stream().map(t -> "`" + t + "`").collect(java.util.stream.Collectors.joining(", ")))
            .replace("{{NEED}}", need.isEmpty() ? AppText.msgIn(locale, "aipack.need.empty") : need)
            .replace("{{EXAMPLE}}", Json.pretty(exampleJson))
            .replace("{{CONTEXT}}", context);

        String name = "bosskin-ai-pack-" + com.bosskin.core.CompanyZone.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".md";
        audit.log("AI_PACK_EXPORT").entity("AI_PACK", fingerprint)
            .summary(String.join(",", sections.stream().map(AiPackSection::key).toList()))
            .detail(AuditService.map("sections", sections.stream().map(AiPackSection::key).toList(), "mode", mode,
                "includeMoney", money, "includePersonal", personal, "chars", body.length(), "hasNeed", !need.isEmpty()))
            .save();
        return new BuildResult(body, name, fingerprint, sections.stream().map(AiPackSection::key).toList());
    }

    static String fingerprint(String context) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(context.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) sb.append(String.format("%02x", h[i]));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String template(Locale locale) {
        String file = "en".equalsIgnoreCase(locale.getLanguage()) ? "aipack/prompt_en.md" : "aipack/prompt_vi.md";
        try (InputStream in = AiPackService.class.getClassLoader().getResourceAsStream(file)) {
            if (in == null) throw new IllegalStateException(file);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(file, e);
        }
    }
}
