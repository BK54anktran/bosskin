package com.bosskin.aipack;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.User;
import com.bosskin.i18n.AppText;
import com.bosskin.service.ExcelModulePermissions;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ExcelI18n;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Phần của gói sinh TỰ ĐỘNG từ một descriptor Excel: danh sách cột (khoá, tên, bắt buộc, ví dụ, ghi chú) và dữ liệu hiện có.
 * Cột / ví dụ / ghi chú lấy từ chính danh sách cột nhập Excel nên không lệch khi thêm cột. Nhân viên chỉ đưa cấu trúc cột
 * (không đưa dữ liệu cá nhân vào gói).
 */
final class DescriptorSection implements AiPackSection {

    /** Tối đa số dòng hiện có đưa vào gói cho mỗi loại. */
    static final int MAX_ROWS = 200;

    private final ExcelEntityDescriptor<?> desc;
    private final ExcelI18n i18n;
    private final int order;
    private final String feature;

    DescriptorSection(ExcelEntityDescriptor<?> desc, ExcelI18n i18n, int order, String feature) {
        this.desc = desc;
        this.i18n = i18n;
        this.order = order;
        this.feature = feature;
    }

    @Override public String key() { return desc.type(); }
    @Override public int order() { return order; }
    @Override public Set<String> importTypes() { return Set.of(desc.type()); }

    @Override
    public boolean available(User user) {
        if (!ExcelModulePermissions.canImport(user, desc.type())) return false;
        return feature == null || !user.isFeatureDisabled(feature);
    }

    @Override
    public String title(Locale locale) { return i18n.resolve(desc.sheetKey(), locale); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public void write(Ctx ctx) {
        StringBuilder md = ctx.md();
        Locale loc = ctx.locale();
        List<ExcelColumn<Object>> cols = ((List<ExcelColumn<Object>>) (List) desc.columns()).stream()
            .filter(c -> c.isImportable() && !c.isHidden()).toList();
        md.append("### ").append(title(loc)).append(" — `").append(desc.type()).append("`\n\n");
        md.append(AppText.msgIn(loc, "aipack.cols.head")).append("\n\n");
        md.append("| key | ").append(AppText.msgIn(loc, "aipack.cols.name")).append(" | ")
            .append(AppText.msgIn(loc, "aipack.cols.example")).append(" | ")
            .append(AppText.msgIn(loc, "aipack.cols.note")).append(" |\n|---|---|---|---|\n");
        for (ExcelColumn<Object> c : cols) {
            md.append("| `").append(c.getColumnKey()).append("` | ").append(cell(header(c, loc))).append(" | ")
                .append(cell(extra(c, "excel.example.", loc))).append(" | ")
                .append(cell(extra(c, "excel.note.", loc))).append(" |\n");
        }
        md.append('\n');
        if ("employee".equals(desc.type())) {
            md.append(AppText.msgIn(loc, "aipack.employee.noData")).append("\n\n");
            return;
        }
        if (!ExcelModulePermissions.canExport(ctx.user(), desc.type())) {
            md.append(AppText.msgIn(loc, "aipack.noViewPermission")).append("\n\n");
            return;
        }
        List<?> rows = ((ExcelEntityDescriptor<Object>) desc).loadForExport(ctx.user().getCompanyId(), ctx.user().getId());
        md.append(AppText.msgIn(loc, "aipack.current", rows.size()));
        if (rows.size() > MAX_ROWS) md.append(' ').append(AppText.msgIn(loc, "aipack.truncated", MAX_ROWS));
        md.append("\n\n");
        if (rows.isEmpty()) return;
        md.append("```json\n");
        List<String> lines = new ArrayList<>();
        for (Object row : rows.subList(0, Math.min(rows.size(), MAX_ROWS))) {
            Map<String, Object> o = new LinkedHashMap<>();
            for (ExcelColumn<Object> c : cols) {
                if (!ctx.includeMoney() && c.getColType() == ExcelColumn.ColType.MONEY) continue;
                Object v = c.getValue(row);
                if (v == null || String.valueOf(v).isBlank()) continue;
                o.put(c.getColumnKey(), String.valueOf(v));
            }
            lines.add(Json.write(o));
        }
        md.append(String.join(",\n", lines)).append("\n```\n\n");
    }

    /** Một dòng ví dụ (khoá cột → ví dụ) cho phần "Định dạng trả về". */
    Map<String, String> exampleRow(Locale loc) {
        Map<String, String> o = new LinkedHashMap<>();
        @SuppressWarnings({"unchecked", "rawtypes"})
        List<ExcelColumn<Object>> cols = (List) desc.columns();
        for (ExcelColumn<Object> c : cols) {
            if (!c.isImportable() || c.isHidden()) continue;
            String ex = extra(c, "excel.example.", loc);
            if (!ex.isEmpty()) o.put(c.getColumnKey(), ex);
        }
        return o;
    }

    static String featureOfType(String type) {
        return switch (type) {
            case "work_location" -> CompanyFeatures.SHIFT_LOCATION;
            case "shift" -> CompanyFeatures.SHIFT_BASIC;
            case "leave_type" -> CompanyFeatures.LEAVE_BASIC;
            case "salary_grade", "formula_variable", "salary_formula" -> CompanyFeatures.PAY_FORMULA;
            default -> null;
        };
    }

    private String header(ExcelColumn<?> c, Locale loc) {
        return c.isI18n() ? i18n.resolve(c.getHeaderKey(), loc) : (c.getHeader() == null ? "" : c.getHeader());
    }

    private String extra(ExcelColumn<?> c, String prefix, Locale loc) {
        if (!c.isI18n() || !c.getHeaderKey().startsWith("excel.col.")) return "";
        String k = prefix + c.getHeaderKey().substring("excel.col.".length());
        String v = i18n.resolve(k, loc);
        return v.equals(k) ? "" : v;
    }

    private static String cell(String s) {
        return s == null ? "" : s.replace("|", "\\|").replace("\n", " ");
    }
}
