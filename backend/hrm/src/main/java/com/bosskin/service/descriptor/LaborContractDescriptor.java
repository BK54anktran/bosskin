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
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Excel hợp đồng lao động (V16): một dòng = một hợp đồng (số hợp đồng duy nhất trong công ty). Ghi qua {@link ContractService} (cùng đường
 * nhập của màn Hợp đồng nên dùng đúng kiểm tra loại / thời hạn / chồng ngày / quyền theo phòng ban). Phụ cấp ở loại {@code contract_allowance};
 * phụ lục không nhập qua Excel (xem màn hình). Không xoá, không chấm dứt qua Excel.
 */
@Component
@Order(87)
@RequiredArgsConstructor
public class LaborContractDescriptor implements ExcelEntityDescriptor<LaborContractDescriptor.Row> {

    private final ContractService service;
    private final ContractImportService imports;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String contractNo;
        private String employeeCode;
        private String employeeName;
        private String contractType;
        private String status;
        private String signDate;
        private String startDate;
        private String endDate;
        private String baseSalary;
        private String insuranceSalary;
        private String positionTitle;
        private String note;
        private String terminationDate;
    }

    @Override public String sheetKey() { return "excel.sheet.contract"; }
    @Override public String type()     { return "labor_contract"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.contract.no",            r -> r.getContractNo(),      (r, v) -> r.setContractNo(v)),
            ExcelColumn.ofI18n("excel.col.contract.employeeCode",  r -> r.getEmployeeCode(),    (r, v) -> r.setEmployeeCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.contract.employeeName", r -> r.getEmployeeName()),
            ExcelColumn.ofI18n("excel.col.contract.type",          r -> r.getContractType(),    (r, v) -> r.setContractType(v)),
            ExcelColumn.ofI18n("excel.col.contract.status",        r -> r.getStatus(),          (r, v) -> r.setStatus(v)),
            ExcelColumn.ofI18n("excel.col.contract.signDate",      r -> r.getSignDate(),        (r, v) -> r.setSignDate(v)),
            ExcelColumn.ofI18n("excel.col.contract.startDate",     r -> r.getStartDate(),       (r, v) -> r.setStartDate(v)),
            ExcelColumn.ofI18n("excel.col.contract.endDate",       r -> r.getEndDate(),         (r, v) -> r.setEndDate(v)),
            ExcelColumn.ofI18n("excel.col.contract.baseSalary", ExcelColumn.ColType.MONEY, r -> r.getBaseSalary(),      (r, v) -> r.setBaseSalary(v)),
            ExcelColumn.ofI18n("excel.col.contract.insuranceSalary", ExcelColumn.ColType.MONEY, r -> r.getInsuranceSalary(), (r, v) -> r.setInsuranceSalary(v)),
            ExcelColumn.ofI18n("excel.col.contract.positionTitle", r -> r.getPositionTitle(),   (r, v) -> r.setPositionTitle(v)),
            ExcelColumn.ofI18n("excel.col.contract.note",          r -> r.getNote(),            (r, v) -> r.setNote(v)),
            ExcelColumn.readOnlyI18n("excel.col.contract.terminationDate", r -> r.getTerminationDate())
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
        for (ContractDTO.Response c : service.list(companyId, userId, null)) {
            if (!search.isEmpty() && !nvl(c.getContractNo()).toLowerCase(Locale.ROOT).contains(search)
                && !nvl(c.getEmployeeCode()).toLowerCase(Locale.ROOT).contains(search)
                && !nvl(c.getEmployeeName()).toLowerCase(Locale.ROOT).contains(search)) continue;
            Row r = new Row();
            r.setContractNo(c.getContractNo());
            r.setEmployeeCode(c.getEmployeeCode());
            r.setEmployeeName(c.getEmployeeName());
            r.setContractType(c.getContractType());
            r.setStatus(c.getStatus());
            r.setSignDate(str(c.getSignDate()));
            r.setStartDate(str(c.getStartDate()));
            r.setEndDate(str(c.getEndDate()));
            r.setBaseSalary(money(c.getBaseSalary()));
            r.setInsuranceSalary(money(c.getInsuranceSalary()));
            r.setPositionTitle(nvl(c.getPositionTitle()));
            r.setNote(nvl(c.getNote()));
            r.setTerminationDate(str(c.getTerminationDate()));
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return nvl(row.getContractNo()).trim(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId, List<RowWithCommand<Row>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<Row> rw : rows) {
            int n = rw.rowNum();
            if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
            Row d = rw.data();
            if (d.getContractNo() == null || d.getContractNo().isBlank()) { results.add(SheetImportResult.RowResult.error(n, "error.contract.import_no_required")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (rw.command() == ImportCommand.DELETE) { results.add(SheetImportResult.RowResult.error(n, "error.contract.import_delete_unsupported")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            ContractDTO.ImportRow ir = new ContractDTO.ImportRow();
            ir.setContractNo(d.getContractNo()); ir.setEmployeeCode(d.getEmployeeCode()); ir.setContractType(d.getContractType());
            ir.setStatus(d.getStatus()); ir.setSignDate(d.getSignDate()); ir.setStartDate(d.getStartDate()); ir.setEndDate(d.getEndDate());
            ir.setBaseSalary(d.getBaseSalary()); ir.setInsuranceSalary(d.getInsuranceSalary());
            ir.setPositionTitle(d.getPositionTitle()); ir.setNote(d.getNote());
            ContractImportService.RowOutcome o = imports.processRow(companyId, user, ir, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.diff() == null) results.add(SheetImportResult.RowResult.ok(n));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.HR_CONTRACT)).orElse(false);
    }

    private static String str(Object o) { return o == null ? "" : o.toString(); }
    private static String money(BigDecimal v) { return v == null ? "" : v.stripTrailingZeros().toPlainString(); }
    private static String nvl(String s) { return s == null ? "" : s; }
}
