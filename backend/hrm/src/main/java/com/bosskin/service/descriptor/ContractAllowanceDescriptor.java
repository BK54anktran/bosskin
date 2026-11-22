package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.ContractDTO;
import com.bosskin.entity.User;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.UserRepository;
import com.bosskin.service.contract.ContractService;
import com.bosskin.service.contract.ContractImportService;
import com.bosskin.util.ExcelColumn;
import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.FilterDefinition;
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

/**
 * Excel phụ cấp gốc của hợp đồng, kiểu GỘP: mỗi dòng thêm / sửa đúng phụ cấp có mã đó (ô trống = giữ giá trị cũ), dòng DELETE = bỏ phụ cấp đó; phụ cấp không nhắc tới giữ nguyên. Hợp đồng phải đã có (nhập hợp đồng trước — {@code labor_contract} có thứ tự nhập sớm hơn).
 */
@Component
@Order(88)
@RequiredArgsConstructor
public class ContractAllowanceDescriptor implements ExcelEntityDescriptor<ContractAllowanceDescriptor.Row> {

    private final ContractService service;
    private final ContractImportService imports;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String contractNo;
        private String code;
        private String name;
        private String amount;
        private String insurable;
        private String taxable;
    }

    @Override public String sheetKey() { return "excel.sheet.contractAllowance"; }
    @Override public String type()     { return "contract_allowance"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.contract.no",        r -> r.getContractNo(), (r, v) -> r.setContractNo(v)),
            ExcelColumn.ofI18n("excel.col.allowance.code",     r -> r.getCode(),       (r, v) -> r.setCode(v)),
            ExcelColumn.ofI18n("excel.col.allowance.name",     r -> r.getName(),       (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.allowance.amount", ExcelColumn.ColType.MONEY, r -> r.getAmount(),     (r, v) -> r.setAmount(v)),
            ExcelColumn.ofI18n("excel.col.allowance.insurable", r -> r.getInsurable(), (r, v) -> r.setInsurable(v)),
            ExcelColumn.ofI18n("excel.col.allowance.taxable",  r -> r.getTaxable(),    (r, v) -> r.setTaxable(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("search", "filter.search"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId) || userId == null) return List.of();
        String search = filters.getOrDefault("search", "").trim().toLowerCase(Locale.ROOT);
        List<Row> out = new ArrayList<>();
        for (ContractDTO.AllowanceExportRow a : imports.allowanceRows(service.list(companyId, userId, null))) {
            if (!search.isEmpty() && !a.contractNo().toLowerCase(Locale.ROOT).contains(search)) continue;
            Row r = new Row();
            r.setContractNo(a.contractNo());
            r.setCode(a.allowance().getCode());
            r.setName(a.allowance().getName());
            r.setAmount(a.allowance().getAmount() == null ? "" : a.allowance().getAmount().stripTrailingZeros().toPlainString());
            r.setInsurable(a.allowance().isInsurable() ? "1" : "0");
            r.setTaxable(a.allowance().isTaxable() ? "1" : "0");
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return nvl(row.getContractNo()).trim() + "|" + nvl(row.getCode()).trim().toUpperCase(Locale.ROOT); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        SheetImportResult.RowResult[] results = new SheetImportResult.RowResult[rows.size()];
        // Gom theo số hợp đồng: bộ phụ cấp mới = các dòng không DELETE
        Map<String, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            RowWithCommand<Row> rw = rows.get(i);
            int n = rw.rowNum();
            if (rw.command() == null) { results[i] = SheetImportResult.RowResult.skip(n); continue; }
            Row d = rw.data();
            if (d.getContractNo() == null || d.getContractNo().isBlank()) { results[i] = SheetImportResult.RowResult.error(n, "error.contract.import_no_required"); continue; }
            if (!enabled) { results[i] = SheetImportResult.RowResult.error(n, "error.company.feature_disabled"); continue; }
            if (user == null) { results[i] = SheetImportResult.RowResult.error(n, "error.permission.denied"); continue; }
            groups.computeIfAbsent(d.getContractNo().trim(), k -> new ArrayList<>()).add(i);
        }
        for (Map.Entry<String, List<Integer>> g : groups.entrySet()) {
            List<ContractDTO.AllowanceImportRow> upserts = new ArrayList<>();
            java.util.Set<String> removes = new java.util.HashSet<>();
            for (int i : g.getValue()) {
                RowWithCommand<Row> rw = rows.get(i);
                Row d = rw.data();
                if (d.getCode() == null || d.getCode().isBlank()) continue;
                if (rw.command() == ImportCommand.DELETE) { removes.add(d.getCode().trim().toUpperCase(Locale.ROOT)); continue; }
                ContractDTO.AllowanceImportRow ir = new ContractDTO.AllowanceImportRow();
                ir.setContractNo(g.getKey()); ir.setCode(d.getCode()); ir.setName(d.getName()); ir.setAmount(d.getAmount());
                ir.setInsurable(d.getInsurable()); ir.setTaxable(d.getTaxable());
                upserts.add(ir);
            }
            ContractImportService.RowOutcome o = imports.processAllowances(companyId, user, g.getKey(), upserts, removes, dryRun);
            for (int i : g.getValue()) {
                int n = rows.get(i).rowNum();
                results[i] = o.error() != null ? SheetImportResult.RowResult.error(n, o.error())
                    : o.diff() == null || o.diff().isEmpty() ? SheetImportResult.RowResult.of(n, "OK", "preview.noChange")
                    : SheetImportResult.RowResult.of(n, "OK", o.diff());
            }
        }
        return new ArrayList<>(List.of(results));
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.HR_CONTRACT)).orElse(false);
    }

    private static boolean bool(String v, boolean def) {
        if (v == null || v.isBlank()) return def;
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("1") || s.equals("x") || s.equals("true") || s.equals("yes") || s.equals("có") || s.equals("co");
    }
    private static String nvl(String s) { return s == null ? "" : s; }
}
