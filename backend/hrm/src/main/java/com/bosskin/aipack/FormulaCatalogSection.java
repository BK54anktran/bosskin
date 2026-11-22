package com.bosskin.aipack;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.service.excel.ExcelModulePermissions;
import com.bosskin.service.payroll.FormulaEngine;
import com.bosskin.service.kpi.KpiService;
import com.bosskin.service.payroll.PieceVariableService;
import com.bosskin.service.payroll.SalaryGradeBandService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Danh mục biến và hàm được dùng trong công thức: biến hệ thống (kèm mô tả), biến theo khung giờ / KPI / sản phẩm của CHÍNH công ty
 * (chỉ khi tính năng bật) và các hàm. AI chỉ được dùng tên có trong danh sách này (biến Global của công ty nằm ở phần Biến công thức).
 */
@Component
@RequiredArgsConstructor
class FormulaCatalogSection implements AiPackSection {

    private final SalaryGradeBandService gradeBandService;
    private final KpiService kpiService;
    private final PieceVariableService pieceVariableService;

    @Override public String key() { return "formula_catalog"; }
    @Override public int order() { return 65; }

    @Override
    public boolean available(User user) {
        return ExcelModulePermissions.canImport(user, "salary_formula") && !user.isFeatureDisabled(CompanyFeatures.PAY_FORMULA);
    }

    @Override
    public String title(Locale locale) { return AppText.msgIn(locale, "aipack.catalog.short"); }

    @Override
    public void write(Ctx ctx) {
        StringBuilder md = ctx.md();
        Locale loc = ctx.locale();
        Long companyId = ctx.user().getCompanyId();
        md.append("### ").append(AppText.msgIn(loc, "aipack.catalog.title")).append("\n\n").append(AppText.msgIn(loc, "aipack.catalog.intro")).append("\n\n");

        Map<String, Map<String, String>> byCat = new LinkedHashMap<>();
        FormulaEngine.SYSTEM_VARS.forEach((name, sv) ->
            byCat.computeIfAbsent(AppText.msgIn(loc, FormulaEngine.categoryKey(sv.category())), k -> new TreeMap<>())
                .put(name, AppText.msgIn(loc, "var.desc." + name)));
        byCat.forEach((cat, vars) -> {
            md.append("**").append(cat).append("**\n\n");
            vars.forEach((n, d) -> md.append("- `").append(n).append("` — ").append(d).append('\n'));
            md.append('\n');
        });

        Map<String, String> extra = new TreeMap<>();
        gradeBandService.variableInfo(companyId, (k, a) -> AppText.msgIn(loc, k, a)).forEach((n, d) -> extra.put(n, d[0]));
        kpiService.variableInfo(companyId, (k, a) -> AppText.msgIn(loc, k, a)).forEach((n, d) -> extra.put(n, d[0]));
        pieceVariableService.info(companyId, (k, a) -> AppText.msgIn(loc, k, a)).forEach((n, d) -> extra.put(n, d[0]));
        if (!extra.isEmpty()) {
            md.append("**").append(AppText.msgIn(loc, "aipack.catalog.company")).append("**\n\n");
            // Tên bộ KPI / sản phẩm / khung giờ do công ty đặt: để trong khối mã (là dữ liệu, không phải chỉ dẫn cho AI)
            md.append("```text\n");
            extra.forEach((n, d) -> md.append(n).append(" — ").append(d.replace('\n', ' ').replace("```", "'''")).append('\n'));
            md.append("```\n\n");
        }

        md.append("**").append(AppText.msgIn(loc, "aipack.catalog.functions")).append("**\n\n");
        md.append(AppText.msgIn(loc, "aipack.catalog.functionsList", String.join(", ", new TreeMap<>(
            FormulaEngine.BUILTIN_FUNCTIONS.stream().collect(java.util.stream.Collectors.toMap(f -> f, f -> f))).keySet())))
            .append("\n\n");
    }
}
