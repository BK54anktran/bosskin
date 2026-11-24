package com.bosskin.service.voucher;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.dto.voucher.VoucherDTO;
import com.bosskin.entity.account.User;
import com.bosskin.entity.company.Company;
import com.bosskin.i18n.AppText;
import com.bosskin.print.PrintCacheService;
import com.bosskin.print.PrintFormat;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPage.*;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.service.warehouse.WhAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

import static com.bosskin.print.PrintPage.line;

/**
 * In phiếu kho ra PDF (khung {@link PrintPage}, không logo BossKin): đầu phiếu + trường tuỳ chọn có "in ra phiếu" + bảng dòng hàng + chữ ký.
 * Quyền xem và phạm vi kho kiểm trong {@link VoucherService#get}; giá vốn / đơn giá chỉ in khi có quyền xem giá vốn. Phiếu không chứa giờ in
 * (mã băm bộ nhớ đệm đổi theo nội dung). Tối đa {@link VoucherLineService#MAX_LINES} dòng (giới hạn của phiếu).
 */
@Service
@RequiredArgsConstructor
public class VoucherPrintService {

    private final VoucherService vouchers;
    private final VoucherLineService lines;
    private final CompanyRepository companies;
    private final PrintCacheService cache;
    private final WhAccess access;
    private final AuditService audit;

    @Transactional
    public StorageLinkDTO pdfLink(User user, Long id) {
        VoucherDTO.Detail v = vouchers.get(user, id);
        Locale locale = LocaleContextHolder.getLocale();
        Company company = companies.findById(user.getCompanyId()).orElse(null);
        PrintPage page = page(user, v, locale, company);
        audit.log("WH_DOC_PRINT").entity("WH_DOCUMENT", id).summary(v.getDocNo()).save();
        return cache.pdfLink(user.getCompanyId(), "warehouse-voucher", page, "phieu-" + v.getDocNo());
    }

    private PrintPage page(User user, VoucherDTO.Detail v, Locale locale, Company company) {
        String type = t(locale, "warehouse.print.type." + v.getDocType());
        String cur = company == null ? null : company.getCurrencyCode();
        PrintPage page = PrintPage.create(locale, type + " " + v.getDocNo())
            .title(type)
            .subtitle((company == null || company.getName() == null ? "" : company.getName() + " · ") + t(locale, "warehouse.print.no") + ": " + v.getDocNo())
            .meta(line(t(locale, "warehouse.print.status") + ": ", Span.b(t(locale, "warehouse.print.status." + v.getStatus()))));

        List<List<Span>> info = new ArrayList<>();
        info.add(line(t(locale, "warehouse.print.date") + ": ", Span.b(PrintFormat.date(v.getDocDate()))));
        info.add(line(t(locale, v.getToWarehouseId() == null ? "warehouse.print.warehouse" : "warehouse.print.fromWarehouse") + ": ", Span.b(nz(v.getWarehouseName()))));
        if (v.getToWarehouseId() != null) info.add(line(t(locale, "warehouse.print.toWarehouse") + ": ", Span.b(nz(v.getToWarehouseName()))));
        if (notBlank(v.getCounterparty())) info.add(line(t(locale, "warehouse.print.counterparty") + ": " + v.getCounterparty()));
        if (notBlank(v.getReason())) info.add(line(t(locale, "warehouse.print.reason") + ": " + v.getReason()));
        boolean en = "en".equalsIgnoreCase(locale.getLanguage());
        List<VoucherDTO.FieldDef> lineFields = new ArrayList<>();
        if (v.getFields() != null) {
            for (VoucherDTO.FieldDef f : v.getFields()) {
                if (!f.isShowInPrint()) continue;
                if ("LINE".equals(f.getScope())) { if (lineFields.size() < 3) lineFields.add(f); continue; }
                Object val = v.getHeaderValues() == null ? null : v.getHeaderValues().get(f.getCode());
                if (val == null || val.toString().isBlank()) continue;
                info.add(line(label(f, en) + ": " + show(f, val, en)));
            }
        }
        @SuppressWarnings("unchecked") List<Span>[] arr = info.toArray(new List[0]);
        page.section(t(locale, "warehouse.print.info")).block(BlockStyle.NORMAL, arr);

        boolean count = "COUNT".equals(v.getDocType().name());
        boolean cost = "RECEIPT".equals(v.getDocType().name()) && access.canSeeCost(user);
        PrintPage.Table table = new PrintPage.Table()
            .col("#", Width.NARROW, Align.RIGHT)
            .col(t(locale, "warehouse.print.colCode"), Width.MEDIUM, Align.LEFT)
            .col(t(locale, "warehouse.print.colName"), Width.AUTO, Align.LEFT)
            .col(t(locale, "warehouse.print.colUnit"), Width.NARROW, Align.LEFT);
        if (count) table.col(t(locale, "warehouse.print.colBook"), Width.MEDIUM, Align.RIGHT);
        table.col(t(locale, count ? "warehouse.print.colCounted" : "warehouse.print.colQuantity"), Width.MEDIUM, Align.RIGHT);
        if (cost) table.col(t(locale, "warehouse.print.colCost"), Width.MEDIUM, Align.RIGHT).col(t(locale, "warehouse.print.colAmount"), Width.WIDE, Align.RIGHT);
        for (VoucherDTO.FieldDef f : lineFields) table.col(label(f, en), Width.MEDIUM, Align.LEFT);

        BigDecimal totalQty = BigDecimal.ZERO, totalAmount = BigDecimal.ZERO;
        int n = 0;
        int pageNo = 0;
        while (true) {
            var chunk = lines.list(user, v.getId(), null, false, pageNo++, 500);
            for (VoucherDTO.Line l : chunk.getContent()) {
                List<Cell> cells = new ArrayList<>();
                cells.add(Cell.of(++n));
                cells.add(Cell.b(l.getItemCode()));
                cells.add(Cell.of(l.getItemName()));
                cells.add(Cell.of(l.getUnit()));
                if (count) cells.add(Cell.of(qty(locale, l.getBookQuantity())));
                cells.add(Cell.b(qty(locale, l.getQuantity())));
                if (cost) {
                    BigDecimal amount = l.getQuantity() == null || l.getUnitCost() == null ? null : l.getQuantity().multiply(l.getUnitCost());
                    if (amount != null) totalAmount = totalAmount.add(amount);
                    cells.add(Cell.of(PrintFormat.money(locale, l.getUnitCost(), cur)));
                    cells.add(Cell.of(PrintFormat.money(locale, amount, cur)));
                }
                for (VoucherDTO.FieldDef f : lineFields) {
                    Object val = l.getFields() == null ? null : l.getFields().get(f.getCode());
                    cells.add(Cell.of(val == null ? "" : show(f, val, en)));
                }
                if (l.getQuantity() != null) totalQty = totalQty.add(l.getQuantity());
                table.row(cells.toArray(new Cell[0]));
            }
            if (chunk.getContent().size() < 500 || n >= VoucherLineService.MAX_LINES) break;
        }
        page.section(t(locale, "warehouse.print.lines")).table(table);
        List<Total> totals = new ArrayList<>();
        totals.add(Total.of(t(locale, "warehouse.print.totalLines"), String.valueOf(n)));
        totals.add(Total.of(t(locale, "warehouse.print.totalQuantity"), qty(locale, totalQty)));
        if (cost) totals.add(Total.grand(t(locale, "warehouse.print.totalAmount"), PrintFormat.money(locale, totalAmount, cur)));
        page.totals(totals);
        PrintPage.Table sign = new PrintPage.Table()
            .col(t(locale, "warehouse.print.signMaker"), Width.AUTO, Align.CENTER)
            .col(t(locale, "warehouse.print.signKeeper"), Width.AUTO, Align.CENTER)
            .col(t(locale, "warehouse.print.signApprover"), Width.AUTO, Align.CENTER)
            .row(Cell.of("\n\n\n"), Cell.of("\n\n\n"), Cell.of("\n\n\n"));
        page.table(sign);
        return page;
    }

    private static String label(VoucherDTO.FieldDef f, boolean en) { return en && notBlank(f.getLabelEn()) ? f.getLabelEn() : f.getLabel(); }

    private static String show(VoucherDTO.FieldDef f, Object val, boolean en) {
        String s = val.toString();
        if ("SELECT".equals(f.getFieldType()) && f.getOptions() != null) {
            for (VoucherDTO.Option o : f.getOptions()) if (s.equals(o.getValue())) return en && notBlank(o.getLabelEn()) ? o.getLabelEn() : o.getLabel();
        }
        if ("BOOLEAN".equals(f.getFieldType())) return "true".equalsIgnoreCase(s) ? "✓" : "";
        return s;
    }

    private static String qty(Locale locale, BigDecimal v) {
        if (v == null) return "";
        java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance(locale);
        f.setMaximumFractionDigits(3);
        return f.format(v);
    }

    private static String t(Locale locale, String key) { return AppText.msgIn(locale, key); }
    private static String nz(String s) { return s == null ? "" : s; }
    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
}
