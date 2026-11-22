package com.bosskin.service.descriptor;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.setting.CompanySettingDTO;
import com.bosskin.entity.account.User;
import com.bosskin.i18n.AppText;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.CompanySettingService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Excel cài đặt công ty dạng khoá–giá trị ({@link CompanySettingKeys}). Xuất = cấu hình hiện tại; nhập = đọc cấu hình hiện tại rồi CHỈ chồng các dòng
 * có giá trị (ô trống = giữ nguyên, "-" = bỏ giá trị với khoá có thể trống) và lưu một lần qua {@link CompanySettingService#update}
 * (không bao giờ gửi bản thiếu làm các công tắc khác bị tắt). Khoá có quyền riêng (KPI / lương sản phẩm / khung giờ / tỷ lệ BH công ty đóng)
 * được kiểm theo người nhập; mỗi khoá đổi được ghi nhật ký cũ → mới. Nhập sau mọi danh mục khác (@Order 5: cài đặt đi trước để công tắc
 * tính năng bật trước khi nhập khung giờ, địa điểm…).
 */
@Component
@Order(5)
@RequiredArgsConstructor
public class CompanySettingDescriptor implements ExcelEntityDescriptor<CompanySettingDescriptor.Row> {

    private final CompanySettingService service;
    private final UserRepository userRepo;
    private final com.bosskin.repository.payroll.PayrollRepository payrollRepo;
    private final AuditService audit;

    @Data
    public static class Row {
        private String key;
        private String value;
        private String group;
        private String label;
        private String hint;
    }

    @Override public String sheetKey() { return "excel.sheet.company_setting.list"; }
    @Override public String type()     { return "company_setting"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.readOnlyI18n("excel.col.setting.group", r -> r.getGroup()),
            ExcelColumn.ofI18n("excel.col.setting.key",   r -> r.getKey(),   (r, v) -> r.setKey(v)),
            ExcelColumn.readOnlyI18n("excel.col.setting.label", r -> r.getLabel()),
            ExcelColumn.ofI18n("excel.col.setting.value", r -> r.getValue(), (r, v) -> r.setValue(v)),
            ExcelColumn.readOnlyI18n("excel.col.setting.hint",  r -> r.getHint())
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        CompanySettingDTO.Response cur = service.getByCompanyId(companyId);
        List<Row> out = new ArrayList<>();
        for (CompanySettingKeys.Key k : CompanySettingKeys.ALL) {
            Row r = new Row();
            r.setKey(k.key());
            r.setValue(canonical(k.kind(), k.get().apply(cur)));
            r.setGroup(AppText.msg("setting.group." + k.group()));
            r.setLabel(AppText.msg("setting." + k.key()));
            r.setHint(hint(k));
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return row.getKey() == null ? "" : row.getKey().trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId,
                                                        List<RowWithCommand<Row>> rows, boolean dryRun) {
        CompanySettingDTO.Response cur = service.getByCompanyId(companyId);
        CompanySettingDTO.Upsert upsert = CompanySettingKeys.toUpsert(cur);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        Map<String, String> changes = new LinkedHashMap<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            try {
                if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                Row d = rw.data();
                if (rw.command() == ImportCommand.DELETE) {
                    results.add(SheetImportResult.RowResult.error(n, "error.company_setting.cannot_delete")); continue;
                }
                Optional<CompanySettingKeys.Key> found = CompanySettingKeys.find(d.getKey());
                if (found.isEmpty()) {
                    results.add(SheetImportResult.RowResult.error(n, "error.company_setting.key_unknown|" + getIdentifier(d))); continue;
                }
                CompanySettingKeys.Key k = found.get();
                if (d.getValue() == null || d.getValue().isBlank()) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                if (d.getValue().trim().equals("-") && !k.nullable()) {
                    results.add(SheetImportResult.RowResult.error(n, "error.company_setting.not_clearable|" + k.key())); continue;
                }
                if (k.perm() != null && user != null && !user.hasPermission(k.perm())) {
                    results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue;
                }
                String old = canonical(k.kind(), k.get().apply(cur));
                // Áp lên bản sao riêng của khoá để biết giá trị chuẩn hoá mới (và báo lỗi định dạng ngay ở xem trước)
                CompanySettingDTO.Upsert probe = CompanySettingKeys.toUpsert(cur);
                k.set().accept(probe, d.getValue());
                String now = canonical(k.kind(), d.getValue().trim().equals("-") ? null : parsed(k, d.getValue()));
                if (old.equals(now)) { results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange")); continue; }
                // Đổi ngày chốt kỳ lương khi còn phiếu nháp làm kỳ lệch (phiếu nháp đã tính theo ngày chốt cũ): phải xử lý phiếu nháp trước
                if ("payroll.payrollCutoffDay".equals(k.key()) && payrollRepo.countDraftByCompany(companyId) > 0) {
                    results.add(SheetImportResult.RowResult.error(n, "error.company_setting.cutoff_has_drafts")); continue;
                }
                k.set().accept(upsert, d.getValue());
                changes.put(k.key(), old + " → " + now);
                results.add(SheetImportResult.RowResult.of(n, "OK", k.key() + ": " + (old.isEmpty() ? "∅" : old) + " → " + (now.isEmpty() ? "∅" : now)));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(n, e.getMessage()));
            }
        }
        if (!dryRun && !changes.isEmpty()) {
            service.update(companyId, upsert);
            audit.log("COMPANY_SETTING_IMPORT").entity("COMPANY", companyId).summary(String.join(",", changes.keySet()))
                .detail(AuditService.map("changes", changes)).save();
        }
        return results;
    }

    /** Giá trị đã đọc theo kiểu của khoá (để so với giá trị hiện tại). */
    private static Object parsed(CompanySettingKeys.Key k, String v) {
        return switch (k.kind()) {
            case BOOL -> CompanySettingKeys.b(v);
            case INT -> CompanySettingKeys.i(v);
            case DECIMAL -> CompanySettingKeys.d(v);
            case TIME -> CompanySettingKeys.t(v);
            case TEXT -> v.trim();
        };
    }

    private static String canonical(CompanySettingKeys.Kind kind, Object o) {
        if (o == null) return "";
        return switch (kind) {
            case BOOL, INT, TEXT, TIME -> String.valueOf(o);
            case DECIMAL -> o instanceof BigDecimal bd ? bd.stripTrailingZeros().toPlainString()
                : new BigDecimal(String.valueOf(o)).stripTrailingZeros().toPlainString();
        };
    }

    private static String hint(CompanySettingKeys.Key k) {
        String specific = AppText.msg("setting.hint." + k.key());
        String base = specific.equals("setting.hint." + k.key()) ? AppText.msg("setting.kind." + k.kind().name()) : specific;
        return base + (k.aiWritable() ? "" : " · " + AppText.msg("setting.excelOnly"));
    }
}
