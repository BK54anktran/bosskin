package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyZone;
import com.bosskin.dto.payroll.PieceDTO;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.payroll.PieceService;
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

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Excel sản lượng (V68): khoá = (mã nhân viên, ngày, mã sản phẩm). Tạo bản ghi CHỜ DUYỆT, sửa số lượng / ghi chú, xoá — qua {@link PieceService#importEntry}
 * nên dùng đúng quyền ghi hộ, phạm vi phòng ban, kỳ khoá. KHÔNG duyệt / từ chối qua file (cột trạng thái chỉ để xem). Xuất theo tháng (bộ lọc "month" yyyy-MM, mặc định tháng này).
 */
@Component
@Order(132)
@RequiredArgsConstructor
public class PieceEntryDescriptor implements ExcelEntityDescriptor<PieceEntryDescriptor.Row> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PieceService service;
    private final UserRepository userRepo;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String empCode;
        private String empName;
        private String workDate;
        private String productCode;
        private String productName;
        private String quantity;
        private String note;
        private String status;
    }

    @Override public String sheetKey() { return "excel.sheet.piece_entry.list"; }
    @Override public String type()     { return "piece_entry"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.pieceEntry.empCode", r -> r.getEmpCode(), (r, v) -> r.setEmpCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.pieceEntry.empName", r -> r.getEmpName()),
            ExcelColumn.ofI18n("excel.col.pieceEntry.workDate", r -> r.getWorkDate(), (r, v) -> r.setWorkDate(v)),
            ExcelColumn.ofI18n("excel.col.pieceEntry.productCode", r -> r.getProductCode(), (r, v) -> r.setProductCode(v)),
            ExcelColumn.readOnlyI18n("excel.col.pieceEntry.productName", r -> r.getProductName()),
            ExcelColumn.ofI18n("excel.col.pieceEntry.quantity", ExcelColumn.ColType.INTEGER, r -> r.getQuantity(), (r, v) -> r.setQuantity(v)),
            ExcelColumn.ofI18n("excel.col.pieceEntry.note", r -> r.getNote(), (r, v) -> r.setNote(v)),
            ExcelColumn.readOnlyI18n("excel.col.pieceEntry.status", r -> r.getStatus())
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<FilterDefinition> filterDefinitions(Long companyId) {
        return List.of(FilterDefinition.text("month", "filter.month"));
    }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId) || userId == null) return List.of();
        User user = userRepo.findById(userId).orElse(null);
        if (user == null) return List.of();
        YearMonth ym;
        try { ym = YearMonth.parse(filters.getOrDefault("month", "").trim()); } catch (Exception e) { ym = YearMonth.from(CompanyZone.today()); }
        List<Row> out = new ArrayList<>();
        for (int page = 0; page < 50; page++) {
            PieceDTO.EntryPage p = service.listEntries(user, ym.atDay(1), ym.atEndOfMonth(), null, null, null, null, null, page, 200);
            for (PieceDTO.EntryResponse e : p.getContent()) {
                Row r = new Row();
                r.setEmpCode(e.getEmployeeCode());
                r.setEmpName(e.getEmployeeName());
                r.setWorkDate(e.getWorkDate().format(DATE_FMT));
                r.setProductCode(e.getProductCode());
                r.setProductName(e.getProductName());
                r.setQuantity(String.valueOf(e.getQuantity()));
                r.setNote(e.getNote() == null ? "" : e.getNote());
                r.setStatus(e.getStatus());
                out.add(r);
            }
            if ((long) (page + 1) * 200 >= p.getTotal()) break;
        }
        return out;
    }

    @Override
    public String getIdentifier(Row row) {
        return nvl(row.getEmpCode()).trim() + "|" + nvl(row.getWorkDate()).trim() + "|" + nvl(row.getProductCode()).trim();
    }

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
            if (blank(d.getEmpCode())) { results.add(SheetImportResult.RowResult.error(n, "error.leaveGrant.emp_required")); continue; }
            if (blank(d.getProductCode())) { results.add(SheetImportResult.RowResult.error(n, "error.piece.product_required")); continue; }
            if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
            if (user == null) { results.add(SheetImportResult.RowResult.error(n, "error.permission.denied")); continue; }
            LocalDate date;
            try { date = date(d.getWorkDate()); } catch (Exception e) { results.add(SheetImportResult.RowResult.error(n, "error.dependent.invalid_date")); continue; }
            boolean delete = rw.command() == ImportCommand.DELETE;
            int qty = 0;
            if (!delete) {
                try {
                    double q = Double.parseDouble(nvl(d.getQuantity()).trim().replace(',', '.'));
                    if (q != Math.rint(q)) throw new NumberFormatException("not integer");
                    qty = (int) q;
                } catch (NumberFormatException e) { results.add(SheetImportResult.RowResult.error(n, "error.piece.quantity_invalid")); continue; }
            }
            PieceService.EntryOutcome o = service.importEntry(user, d.getEmpCode(), date, d.getProductCode(), qty, d.getNote(), delete, rw.command() == ImportCommand.CREATE, dryRun);
            if (o.error() != null) results.add(SheetImportResult.RowResult.error(n, o.error()));
            else if (o.skipped()) results.add(SheetImportResult.RowResult.skip(n));
            else if (o.diff() == null) results.add(SheetImportResult.RowResult.ok(n));
            else if (o.diff().isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
            else results.add(SheetImportResult.RowResult.of(n, "OK", o.diff()));
        }
        return results;
    }

    private boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.pieceActive(c)).orElse(false);
    }

    private static LocalDate date(String v) {
        String s = nvl(v).trim();
        try { return LocalDate.parse(s, DATE_FMT); } catch (Exception ignore) { /* ISO */ }
        return LocalDate.parse(s);
    }

    private static String nvl(String s) { return s == null ? "" : s; }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
}
