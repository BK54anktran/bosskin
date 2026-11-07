package com.bosskin.aipack;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.User;
import com.bosskin.service.UniversalExcelService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.UniversalImportDiff;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Nhập lại kết quả của AI: JSON → các dòng (khoá cột → giá trị) → đúng đường nhập Excel (xem trước / nhập), nên cùng kiểm tra,
 * cùng quyền, cùng nhật ký với nhập file. Luôn xem trước trước khi nhập; nhập thật bị từ chối khi xem trước còn lỗi.
 */
@Service
@RequiredArgsConstructor
public class AiPackImportService implements com.bosskin.service.ExcelAltImport {

    static final int MAX_JSON_CHARS = 1_000_000;
    /** Số dòng tối đa mỗi loại trong một lần nhập từ AI (chặn AI tạo hàng loạt dữ liệu rác). */
    static final int MAX_ROWS_PER_TYPE = 500;
    private static final String FORMULA = "salary_formula";
    private static final String EFFECTIVE_KEY = "formula.effectiveDate";

    private final AiPackRegistry registry;
    private final UniversalExcelService excel;
    private final AuditService audit;

    /** Kết quả đọc JSON: dòng theo loại + vấn đề phát hiện lúc đọc + dữ liệu đi kèm. */
    record Parsed(Map<String, List<Map<String, String>>> rows, Map<String, List<UniversalImportDiff>> problems,
                  String fingerprint, List<String> assumptions) {}

    public record Preview(Map<String, List<UniversalImportDiff>> diffs, String fingerprint, List<String> assumptions,
                          boolean hasFormula) {}

    public record ApplyResult(int ok, int error, int skip, String fingerprint) {}

    public Preview preview(User user, String json, String formulaEffectiveDate, Locale locale) {
        Set<String> types = registry.importTypes(user);
        Parsed p = parse(json, types, formulaEffectiveDate);
        Map<String, List<UniversalImportDiff>> out = new LinkedHashMap<>();
        if (!p.rows().isEmpty()) {
            byte[] file = excel.workbookFromMultiRows(p.rows(), locale, types);
            out.putAll(excel.previewImport(user.getCompanyId(), user.getId(), file, types));
        }
        p.problems().forEach((t, list) -> out.computeIfAbsent(t, k -> new ArrayList<>()).addAll(0, list));
        return new Preview(out, p.fingerprint(), p.assumptions(), p.rows().containsKey(FORMULA));
    }

    public ApplyResult apply(User user, String json, String formulaEffectiveDate, Locale locale) {
        ResponseEntity<byte[]> res = applyAsFile(user, json, formulaEffectiveDate, locale);
        String summary = res.getHeaders().getFirst("X-Import-Summary");
        return new ApplyResult(count(summary, "ok"), count(summary, "error"), count(summary, "skip"), "");
    }

    /** Như {@link #apply} nhưng trả đúng phản hồi của nhập Excel (file kết quả + X-Import-Summary) cho đường nhập chung. */
    // Không bọc giao dịch ngoài: nhập Excel từng sheet tự commit (có sheet dùng REQUIRES_NEW), bọc ngoài sẽ làm sheet sau không thấy dữ liệu sheet trước.
    // An toàn nhờ bước kiểm trước: còn lỗi xem trước thì không ghi gì.
    public ResponseEntity<byte[]> applyAsFile(User user, String json, String formulaEffectiveDate, Locale locale) {
        Set<String> types = registry.importTypes(user);
        Parsed p = parse(json, types, formulaEffectiveDate);
        boolean parseErrors = p.problems().values().stream().flatMap(List::stream).anyMatch(UniversalImportDiff::hasError);
        if (p.rows().isEmpty() || parseErrors) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.has_errors");
        }
        byte[] file = excel.workbookFromMultiRows(p.rows(), locale, types);
        Map<String, List<UniversalImportDiff>> diffs = excel.previewImport(user.getCompanyId(), user.getId(), file, types);
        if (diffs.values().stream().flatMap(List::stream).anyMatch(UniversalImportDiff::hasError)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.has_errors");
        }
        ResponseEntity<byte[]> res = excel.importAll(user.getCompanyId(), user.getId(), file, locale, types);
        String summary = res.getHeaders().getFirst("X-Import-Summary");
        int ok = count(summary, "ok"), err = count(summary, "error"), skip = count(summary, "skip");
        audit.log("AI_PACK_IMPORT").entity("AI_PACK", p.fingerprint())
            .summary(String.join(",", p.rows().keySet()))
            .detail(AuditService.map("types", p.rows().keySet(), "ok", ok, "error", err, "skip", skip,
                "rows", p.rows().values().stream().mapToInt(List::size).sum()))
            .save();
        return res;
    }

    // ─── Điểm mở rộng của đường nhập Excel chung (core/service/ExcelAltImport) ───

    @Override public boolean accepts(byte[] bytes) { return looksLikeJson(bytes); }

    @Override public void require(User user) {
        com.bosskin.core.CompanyFeatures.require(user, com.bosskin.core.CompanyFeatures.AI_PACK);
    }

    @Override public Map<String, List<UniversalImportDiff>> previewDiffs(User user, String text, String formulaEffectiveDate, Locale locale) {
        return preview(user, text, formulaEffectiveDate, locale).diffs();
    }

    @Override public ResponseEntity<byte[]> applyImport(User user, String text, String formulaEffectiveDate, Locale locale) {
        return applyAsFile(user, text, formulaEffectiveDate, locale);
    }

    /** File tải lên là JSON của gói AI (bắt đầu bằng "{") chứ không phải .xlsx. */
    public static boolean looksLikeJson(byte[] bytes) {
        for (byte b : bytes) {
            if (b == ' ' || b == '\n' || b == '\r' || b == '\t') continue;
            return b == '{' || b == (byte) 0xEF;
        }
        return false;
    }

    // ─── Đọc JSON ────────────────────────────────────────────────────────────

    Parsed parse(String raw, Set<String> allowedTypes, String formulaEffectiveDate) {
        if (raw == null || raw.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.json_empty");
        if (raw.length() > MAX_JSON_CHARS) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.json_too_large");
        JsonNode root = readTolerant(raw);
        if (root == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.json_invalid");
        if (!root.isObject() || !root.has("data") || !root.get("data").isObject()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.json_no_data");
        }
        if (!root.hasNonNull("bosskinPack")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.version_missing");
        if (!"1".equals(root.path("bosskinPack").asText(""))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.version_unsupported");
        }
        if (root.path("packFingerprint").asText("").isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.fingerprint_missing");
        }
        if (root.get("data").isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.data_empty");
        String effective = null;
        if (formulaEffectiveDate != null && !formulaEffectiveDate.isBlank()) {
            try {
                effective = LocalDate.parse(formulaEffectiveDate.trim()).toString();
            } catch (DateTimeParseException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.aipack.effective_date_invalid");
            }
        }

        Map<String, List<Map<String, String>>> rows = new LinkedHashMap<>();
        Map<String, List<UniversalImportDiff>> problems = new LinkedHashMap<>();
        var it = root.get("data").fields();
        while (it.hasNext()) {
            var e = it.next();
            String type = e.getKey();
            List<UniversalImportDiff> pl = new ArrayList<>();
            ExcelEntityDescriptor<?> desc = registry.descriptor(type);
            if (desc == null) {
                pl.add(UniversalImportDiff.error(0, type, "error.aipack.type_unknown|" + type));
            } else if (!allowedTypes.contains(type)) {
                pl.add(UniversalImportDiff.error(0, type, "error.aipack.type_not_allowed|" + type));
            } else if (!e.getValue().isArray() || e.getValue().isEmpty()) {
                pl.add(UniversalImportDiff.error(0, type, "error.aipack.rows_invalid|" + type));
            } else if (e.getValue().size() > MAX_ROWS_PER_TYPE) {
                pl.add(UniversalImportDiff.error(0, type, "error.aipack.too_many_rows|" + type + "|" + MAX_ROWS_PER_TYPE));
            } else {
                Set<String> keys = importableKeys(desc);
                Set<String> readOnly = readOnlyKeys(desc);
                List<Map<String, String>> list = new ArrayList<>();
                Set<String> unknownSeen = new java.util.LinkedHashSet<>();
                int idx = 0;
                for (JsonNode row : e.getValue()) {
                    idx++;
                    if (!row.isObject()) {
                        pl.add(UniversalImportDiff.error(idx, type, "error.aipack.row_invalid|" + type + "|" + idx));
                        continue;
                    }
                    Map<String, String> m = new LinkedHashMap<>();
                    List<String> rowUnknown = new ArrayList<>();
                    var fi = row.fields();
                    while (fi.hasNext()) {
                        var f = fi.next();
                        if (!keys.contains(f.getKey())) {
                            if (readOnly.contains(f.getKey())) continue; // cột chỉ để xem (tên phòng ban, số nhân viên…): bỏ qua, không báo
                            rowUnknown.add(f.getKey());
                            continue;
                        }
                        JsonNode v = f.getValue();
                        if (v.isNull()) continue;
                        if (v.isContainerNode()) {
                            // Ô cấu hình JSON: AI gửi đối tượng lồng nhau thì đổi thành chuỗi JSON (đúng dạng ô của Excel); cột khác phải là chữ / số
                            if (AiPackRegistry.JSON_COLUMNS.contains(f.getKey()) && v.isObject()) {
                                m.put(f.getKey(), v.toString());
                                continue;
                            }
                            pl.add(UniversalImportDiff.error(idx, type, "error.aipack.value_invalid|" + type + "|" + idx + "|" + f.getKey()));
                            continue;
                        }
                        m.put(f.getKey(), v.isNumber() ? v.decimalValue().stripTrailingZeros().toPlainString() : v.asText());
                    }
                    if ("company_setting".equals(type)) {
                        String sk = m.get("setting.key");
                        if (sk != null && !com.bosskin.service.descriptor.CompanySettingKeys.aiWritable(sk)) {
                            pl.add(UniversalImportDiff.error(idx, sk, "error.aipack.setting_not_ai_writable|" + sk.trim()));
                            continue;
                        }
                    }
                    if (FORMULA.equals(type)) {
                        if (effective != null) m.put(EFFECTIVE_KEY, effective);
                        String d = m.get(EFFECTIVE_KEY);
                        try {
                            if (d != null && LocalDate.parse(d.trim()).isBefore(com.bosskin.core.CompanyZone.today())) {
                                pl.add(UniversalImportDiff.error(idx, type, "error.aipack.effective_date_past"));
                            }
                        } catch (DateTimeParseException ignored) { /* ngày sai định dạng do bộ nhập công thức báo */ }
                    }
                    if (m.isEmpty()) {
                        // Mọi khoá của dòng đều lạ / chỉ để xem: một lỗi duy nhất kèm các khoá lạ, không đưa dòng rỗng sang bước dựng file
                        // (sẽ ra "File trống" khó hiểu) và không xả một cảnh báo cho từng khoá.
                        String shown = rowUnknown.stream().limit(6).collect(Collectors.joining(", "))
                            + (rowUnknown.size() > 6 ? ", …" : "");
                        pl.add(UniversalImportDiff.error(idx, type, "error.aipack.row_empty|" + type + "|" + idx + "|" + shown));
                        continue;
                    }
                    for (String k : rowUnknown) {
                        if (unknownSeen.add(k)) {
                            pl.add(new UniversalImportDiff(idx, "WARN", type, null, "error.aipack.column_unknown|" + type + "|" + k));
                        }
                    }
                    list.add(m);
                }
                if (!list.isEmpty()) rows.put(type, list);
            }
            if (!pl.isEmpty()) problems.put(type, pl);
        }
        List<String> assumptions = new ArrayList<>();
        JsonNode a = root.get("assumptions");
        if (a != null && a.isArray()) a.forEach(n -> { if (n.isTextual() && assumptions.size() < 30) assumptions.add(n.asText()); });
        return new Parsed(rows, problems, root.path("packFingerprint").asText(""), assumptions);
    }

    /** Chịu lỗi nhẹ: bỏ rào ```json, lấy từ "{" đầu tới "}" cuối. */
    private static JsonNode readTolerant(String raw) {
        int s = raw.indexOf('{'), e = raw.lastIndexOf('}');
        if (s < 0 || e <= s) return null;
        try {
            return Json.MAPPER.readTree(raw.substring(s, e + 1));
        } catch (Exception ex) {
            return null;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Set<String> importableKeys(ExcelEntityDescriptor<?> desc) {
        return ((List<ExcelColumn<Object>>) (List) desc.columns()).stream()
            .filter(c -> c.isImportable() && !c.isHidden()).map(ExcelColumn::getColumnKey).collect(Collectors.toSet());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Set<String> readOnlyKeys(ExcelEntityDescriptor<?> desc) {
        return ((List<ExcelColumn<Object>>) (List) desc.columns()).stream()
            .filter(c -> !c.isImportable()).map(ExcelColumn::getColumnKey).collect(Collectors.toSet());
    }

    private static int count(String summary, String key) {
        if (summary == null) return 0;
        var m = java.util.regex.Pattern.compile("\"" + key + "\":(\\d+)").matcher(summary);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
}
