package com.bosskin.aipack;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.User;
import com.bosskin.i18n.AppText;
import com.bosskin.service.ExcelModulePermissions;
import com.bosskin.service.UniversalExcelService;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ExcelI18n;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Phần của gói sinh TỰ ĐỘNG từ một loại Excel: cột (khoá, tên, ví dụ, ghi chú) và dữ liệu hiện có đều lấy từ
 * {@link UniversalExcelService#exportTable} — cùng bộ cột, cùng bộ lọc / phạm vi quyền, cùng cách đổi giá trị thành chữ với file
 * Excel xuất, nên gói luôn đồng bộ với Excel và không có đường đọc dữ liệu riêng.
 */
final class DescriptorSection implements AiPackSection {

    /** Tối đa số dòng hiện có đưa vào gói cho mỗi loại. */
    static final int MAX_ROWS = 200;

    /** Loại xuất theo tháng: chỉ đưa tháng hiện tại vào gói (xuất cả năm sẽ quá lớn). */
    private static final Set<String> MONTHLY_TYPES = Set.of("shift_assignment", "attendance", "payroll");

    private final ExcelEntityDescriptor<?> desc;
    private final UniversalExcelService excel;
    private final ExcelI18n i18n;
    private final int order;
    private final String feature;

    DescriptorSection(ExcelEntityDescriptor<?> desc, UniversalExcelService excel, ExcelI18n i18n, int order, String feature) {
        this.desc = desc;
        this.excel = excel;
        this.i18n = i18n;
        this.order = order;
        this.feature = feature;
    }

    @Override public String key() { return desc.type(); }
    @Override public int order() { return order; }
    @Override public Set<String> importTypes() { return desc.importable() ? Set.of(desc.type()) : Set.of(); }

    @Override
    public boolean available(User user) {
        boolean allowed = desc.importable() ? ExcelModulePermissions.canImport(user, desc.type())
            : ExcelModulePermissions.canExport(user, desc.type());
        return allowed && (feature == null || !user.isFeatureDisabled(feature));
    }

    @Override
    public String title(Locale locale) { return i18n.resolve(desc.sheetKey(), locale); }

    @Override
    public void write(Ctx ctx) {
        StringBuilder md = ctx.md();
        Locale loc = ctx.locale();
        String type = desc.type();
        boolean personalType = AiPackRegistry.PERSONAL_TYPES.contains(type);
        boolean canView = ExcelModulePermissions.canExport(ctx.user(), type) && ctx.user().can("excel.export");
        boolean withRows = canView && (!personalType || ctx.includePersonal());

        Map<String, String> filters = new LinkedHashMap<>();
        if (MONTHLY_TYPES.contains(type)) {
            java.time.LocalDate today = com.bosskin.core.CompanyZone.today();
            filters.put("year", String.valueOf(today.getYear()));
            filters.put("month", String.valueOf(today.getMonthValue()));
        }
        UniversalExcelService.ExportTable table = excel.exportTable(type, ctx.user().getCompanyId(), ctx.user().getId(), filters,
            loc, withRows, ctx.includeMoney(), MAX_ROWS);

        md.append("### ").append(title(loc)).append(" — `").append(type).append("`\n\n");
        md.append(AppText.msgIn(loc, desc.importable() ? "aipack.cols.head" : "aipack.cols.headReadOnly")).append("\n\n");
        md.append("| key | ").append(AppText.msgIn(loc, "aipack.cols.name")).append(" | ")
            .append(AppText.msgIn(loc, "aipack.cols.example")).append(" | ")
            .append(AppText.msgIn(loc, "aipack.cols.note")).append(" |\n|---|---|---|---|\n");
        for (UniversalExcelService.TableColumn c : table.columns()) {
            md.append("| `").append(c.key()).append("` | ").append(cell(c.label()))
                .append(c.importable() || !desc.importable() ? "" : " *(" + AppText.msgIn(loc, "aipack.readonly") + ")*").append(" | ")
                .append(cell(c.example())).append(" | ").append(cell(c.note())).append(" |\n");
        }
        md.append('\n');
        if (!canView) {
            md.append(AppText.msgIn(loc, "aipack.noViewPermission")).append("\n\n");
            return;
        }
        if (personalType && !ctx.includePersonal()) {
            md.append(AppText.msgIn(loc, "aipack.personal.off")).append("\n\n");
            return;
        }
        md.append(AppText.msgIn(loc, "aipack.current", table.total()));
        if (table.total() > MAX_ROWS) md.append(' ').append(AppText.msgIn(loc, "aipack.truncated", MAX_ROWS));
        md.append("\n\n");
        if (table.rows().isEmpty()) return;
        md.append("```json\n");
        // CCCD / MST / số tài khoản / sổ BHXH không đi ra khỏi hệ thống kể cả khi người xuất có quyền xem dữ liệu nhạy cảm (người phụ thuộc là bên thứ ba);
        // giữ 4 số cuối: gửi lại bản che thì nhập giữ nguyên giá trị cũ (SensitiveData.incoming).
        md.append(String.join(",\n", table.rows().stream().map(r -> Json.write(maskSensitive(r))).toList())).append("\n```\n\n");
    }

    /** Một dòng ví dụ (khoá cột → ví dụ) cho phần "Định dạng trả về". */
    Map<String, Object> exampleRow(Locale loc) {
        Map<String, Object> o = new LinkedHashMap<>();
        for (UniversalExcelService.TableColumn c : excel.exportTable(desc.type(), 0L, 0L, Map.of(), loc, false, true, 0).columns()) {
            if (c.importable() && !c.example().isEmpty()) o.put(c.key(), c.example());
        }
        unpackJsonCells(o);
        return o;
    }

    private static final Set<String> SENSITIVE_KEYS = Set.of("dependent.taxCode", "dependent.identityNo", "employee.identityCard",
        "employee.bankAccount", "employee.taxCode", "employee.socialInsuranceNo");

    private static Map<String, Object> maskSensitive(Map<String, String> row) {
        Map<String, Object> out = new LinkedHashMap<>(row);
        for (String k : SENSITIVE_KEYS) {
            Object v = out.get(k);
            if (v instanceof String sv && !sv.isEmpty()) out.put(k, com.bosskin.core.SensitiveData.mask(sv));
        }
        unpackJsonCells(out);
        return out;
    }

    /** Ô cấu hình JSON (chuỗi) → đối tượng JSON lồng nhau, để AI đọc / viết trực tiếp; chuỗi không phải JSON giữ nguyên. */
    static void unpackJsonCells(Map<String, Object> row) {
        for (String k : AiPackRegistry.JSON_COLUMNS) {
            Object v = row.get(k);
            if (!(v instanceof String sv) || sv.isBlank()) continue;
            try {
                com.fasterxml.jackson.databind.JsonNode n = Json.MAPPER.readTree(sv);
                if (n != null && n.isObject()) row.put(k, n);
            } catch (Exception ignore) { /* giữ chuỗi */ }
        }
    }

    static String featureOfType(String type) {
        return switch (type) {
            case "work_location" -> CompanyFeatures.SHIFT_LOCATION;
            case "shift" -> CompanyFeatures.SHIFT_BASIC;
            case "shift_rotation" -> CompanyFeatures.SHIFT_ROTATION;
            case "dependent" -> CompanyFeatures.PAY_DEPENDENT;
            case "job_history" -> CompanyFeatures.HR_JOBHISTORY;
            case "labor_contract" -> CompanyFeatures.HR_CONTRACT;
            case "contract_allowance" -> CompanyFeatures.HR_CONTRACT;
            case "holiday" -> CompanyFeatures.CAL_HOLIDAY;
            case "piece_product" -> CompanyFeatures.PIECE;
            case "piece_price" -> CompanyFeatures.PIECE;
            case "piece_entry" -> CompanyFeatures.PIECE;
            case "kpi_set" -> CompanyFeatures.KPI;
            case "kpi_assignment" -> CompanyFeatures.KPI;
            case "kpi_target" -> CompanyFeatures.KPI;
            case "workflow_template" -> CompanyFeatures.WORKFLOW;
            case "kpi_entry" -> CompanyFeatures.KPI;
            case "shift_registration_round" -> CompanyFeatures.SHIFT_REGISTRATION;
            case "document_type" -> CompanyFeatures.HR_DOCUMENT;
            case "time_band" -> CompanyFeatures.TIME_BAND;
            case "salary_grade_band_rate" -> CompanyFeatures.TIME_BAND;
            case "work_calendar" -> CompanyFeatures.CAL_WORKCAL;
            case "timeclock_device" -> CompanyFeatures.TIMECLOCK;
            case "leave_accrual_rule" -> CompanyFeatures.LEAVE_ACCRUAL;
            case "leave_type" -> CompanyFeatures.LEAVE_BASIC;
            case "salary_grade", "formula_variable", "salary_formula" -> CompanyFeatures.PAY_FORMULA;
            case "shift_assignment" -> CompanyFeatures.SHIFT_BASIC;
            case "attendance" -> CompanyFeatures.ATT_SHEET;
            case "payroll" -> CompanyFeatures.PAY_BASIC;
            case "leave_grant" -> CompanyFeatures.LEAVE_BALANCE;
            default -> null;
        };
    }

    private static String cell(String s) {
        return s == null ? "" : s.replace("|", "\\|").replace("\n", " ");
    }
}
