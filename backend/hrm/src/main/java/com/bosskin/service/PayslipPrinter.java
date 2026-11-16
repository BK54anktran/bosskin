package com.bosskin.service;

import com.bosskin.entity.Employee;
import com.bosskin.entity.Payroll;
import com.bosskin.i18n.AppText;
import com.bosskin.print.PrintFormat;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPage.Align;
import com.bosskin.print.PrintPage.BlockStyle;
import com.bosskin.print.PrintPage.Cell;
import com.bosskin.print.PrintPage.Span;
import com.bosskin.print.PrintPage.Total;
import com.bosskin.print.PrintPage.Width;
import com.bosskin.print.VnMoneyWords;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.bosskin.print.PrintPage.line;

/**
 * Phiếu lương cá nhân trên khung in chung ({@link PrintPage}): cùng các mục với màn phiếu lương (thông tin kỳ, lương cơ bản, thu nhập,
 * trợ cấp, khấu trừ, thực lĩnh, thuế &amp; BH). {@code forHr} = bản của người có quyền xem lương: thêm dòng BH công ty đóng
 * (nhân viên tự tải thì không có, như màn hình). Chữ theo {@code locale}; số tiền theo tiền tệ của công ty.
 */
@Component
public class PayslipPrinter {

    public PrintPage page(Payroll p, Locale locale, boolean forHr, LocalDate printedOn) {
        Employee emp = p.getEmployee();
        String cur = emp.getCompany() != null ? emp.getCompany().getCurrencyCode() : null;
        PrintPage page = PrintPage.create(locale, t(locale, "payslip.print.title") + " " + p.getMonth() + "/" + p.getYear() + " - " + emp.getFullName())
            .title(t(locale, "payslip.print.title"))
            .subtitle(companyLine(emp) + period(p, locale))
            .meta(line(t(locale, "payslip.print.code") + ": ", Span.b(nz(emp.getEmployeeCode()))))
            .meta(line(t(locale, "payslip.print.status." + p.getStatus().name())));
        if (p.getStatus() == Payroll.Status.DRAFT) page.stamp(t(locale, "payslip.print.status.DRAFT"));

        // Người nhận
        String dept = p.getDepartmentName() != null ? p.getDepartmentName() : emp.getDepartment() != null ? emp.getDepartment().getName() : null;
        String grade = p.getSalaryGradeCode() != null ? p.getSalaryGradeCode() + (nz(p.getSalaryGradeName()).isBlank() ? "" : " - " + p.getSalaryGradeName())
            : emp.getSalaryGrade() != null ? emp.getSalaryGrade().getCode() + " - " + emp.getSalaryGrade().getName() : null;
        @SuppressWarnings("unchecked")
        List<Span>[] who = new List[] {
            line(Span.b(emp.getFullName())),
            line(t(locale, "payslip.print.department") + ": " + nz(dept)),
            line(t(locale, "payslip.print.position") + ": " + nz(emp.getPosition() != null ? emp.getPosition().getName() : null)),
            line(t(locale, "payslip.print.grade") + ": " + nz(grade))
        };
        page.block(BlockStyle.NORMAL, who);

        // Thông tin kỳ lương: khối do công ty khai nếu có, không thì 6 dòng mặc định
        PrintPage.Table info = new PrintPage.Table()
            .col(t(locale, "payslip.print.colItem"), Width.AUTO, Align.LEFT)
            .col(t(locale, "payslip.print.colValue"), Width.WIDE, Align.RIGHT);
        if (p.getDisplayEntries() != null && !p.getDisplayEntries().isEmpty()) {
            for (Payroll.DeductionEntry e : sorted(p.getDisplayEntries())) info.row(Cell.of(e.getLabel()), Cell.of(plain(e.getAmount())));
        } else {
            info.row(Cell.of(t(locale, "payslip.print.presentDays")), Cell.of(nz(p.getPresentDays()) + " / " + days(p.getStandardWorkDays())))
                .row(Cell.of(t(locale, "payslip.print.dayHours")), Cell.of(one(p.getDayHours())))
                .row(Cell.of(t(locale, "payslip.print.nightHours")), Cell.of(one(p.getNightHours())))
                .row(Cell.of(t(locale, "payslip.print.otDay")), Cell.of(one(p.getDayOt())))
                .row(Cell.of(t(locale, "payslip.print.otNight")), Cell.of(one(p.getNightOt())))
                .row(Cell.of(t(locale, "payslip.print.otTotal")), Cell.of(one(p.getTotalOvertimeHours())));
        }
        page.section(t(locale, "payslip.print.general")).table(info);

        // Thu nhập
        PrintPage.Table income = amountTable(locale);
        if ("HOURLY".equals(p.getPayType())) {
            income.row(Cell.of(t(locale, "payslip.print.baseHourly")), Cell.of(PrintFormat.money(locale, p.getBaseSalary(), cur)));
        } else {
            income.row(Cell.of(t(locale, "payslip.print.baseMonthly")), Cell.of(PrintFormat.money(locale, p.getBaseSalary(), cur)))
                .row(Cell.of(t(locale, "payslip.print.workDays")), Cell.of(nz(p.getPresentDays()) + " / " + days(p.getStandardWorkDays())));
        }
        for (Payroll.DeductionEntry e : sorted(p.getIncomeEntries())) income.row(Cell.of(e.getLabel()), Cell.of(PrintFormat.money(locale, e.getAmount(), cur)));
        for (Payroll.DeductionEntry e : sorted(p.getAllowanceEntries())) income.row(Cell.of(e.getLabel()), Cell.of(PrintFormat.money(locale, e.getAmount(), cur)));
        if (pos(p.getAllowance())) income.row(Cell.of(t(locale, "payslip.print.allowance")), Cell.of(PrintFormat.money(locale, p.getAllowance(), cur)));
        if (pos(p.getBonus())) income.row(Cell.of(t(locale, "payslip.print.bonus")), Cell.of(PrintFormat.money(locale, p.getBonus(), cur)));
        page.section(t(locale, "payslip.print.income")).table(income);

        // Khấu trừ
        PrintPage.Table ded = amountTable(locale);
        BigDecimal customSum = BigDecimal.ZERO;
        if (p.getCustomDeductions() != null) {
            for (Payroll.DeductionEntry d : p.getCustomDeductions().values()) {
                ded.row(Cell.of(d.getLabel()), Cell.of("-" + PrintFormat.money(locale, d.getAmount(), cur)));
                customSum = customSum.add(nz0(d.getAmount()));
            }
        }
        if (pos(p.getOtherDeductions())) ded.row(Cell.of(t(locale, "payslip.print.otherDeductions")), Cell.of("-" + PrintFormat.money(locale, p.getOtherDeductions(), cur)));
        BigDecimal totalDed = p.totalDeduction();
        BigDecimal rest = totalDed.subtract(customSum).subtract(nz0(p.getOtherDeductions()));
        if (rest.abs().compareTo(BigDecimal.ONE) >= 0) ded.row(Cell.of(t(locale, "payslip.print.formulaRest")), Cell.of("-" + PrintFormat.money(locale, rest, cur)));
        page.section(t(locale, "payslip.print.deductions")).table(ded);

        page.totals(List.of(
            Total.of(t(locale, "payslip.print.gross"), PrintFormat.money(locale, p.getGrossSalary(), cur)),
            Total.of(t(locale, "payslip.print.totalDeductions"), "-" + PrintFormat.money(locale, totalDed, cur)),
            Total.grand(t(locale, "payslip.print.net"), PrintFormat.money(locale, p.getNetSalary(), cur))));
        BigDecimal net = nz0(p.getNetSalary());
        if ("vi".equals(locale.getLanguage()) && (cur == null || "VND".equals(cur)) && net.signum() >= 0
            && net.compareTo(BigDecimal.valueOf(VnMoneyWords.MAX)) <= 0) {
            page.words(t(locale, "payslip.print.words"), VnMoneyWords.of(net.setScale(0, RoundingMode.HALF_UP).longValueExact()));
        }

        // Thuế & BH (tham khảo)
        if (p.getInsuranceBase() != null || p.getFamilyDeduction() != null) {
            List<List<Span>> ref = new java.util.ArrayList<>();
            if (p.getInsuranceBase() != null) ref.add(line(t(locale, "payslip.print.insuranceBase") + ": " + PrintFormat.money(locale, p.getInsuranceBase(), cur)));
            if (p.getFamilyDeduction() != null) {
                int deps = p.getDependents() == null ? 0 : p.getDependents();
                ref.add(line(t(locale, "payslip.print.familyDeduction") + ": " + PrintFormat.money(locale, p.getFamilyDeduction(), cur)
                    + (deps > 0 ? " (" + t(locale, "payslip.print.dependents", deps) + ")" : "")));
            }
            if (forHr && p.getEmployerSocialIns() != null) {
                BigDecimal total = nz0(p.getEmployerSocialIns()).add(nz0(p.getEmployerHealthIns())).add(nz0(p.getEmployerUnemploymentIns()));
                ref.add(line(t(locale, "payslip.print.employerIns") + ": " + PrintFormat.money(locale, total, cur) + " ("
                    + PrintFormat.money(locale, p.getEmployerSocialIns(), cur) + " / " + PrintFormat.money(locale, p.getEmployerHealthIns(), cur)
                    + " / " + PrintFormat.money(locale, p.getEmployerUnemploymentIns(), cur) + ")"));
            }
            @SuppressWarnings("unchecked")
            List<Span>[] arr = ref.toArray(new List[0]);
            page.block(BlockStyle.NORMAL, arr);
        }
        return page.footer(t(locale, "payslip.print.footer", PrintFormat.date(printedOn)) + " " + AppText.msgIn(locale, "print.poweredBy"));
    }

    /** Phiếu thuộc về công ty: đầu phiếu ghi tên công ty (không logo / thông tin BossKin — chỉ một dòng ngắn ở chân trang). */
    private static String companyLine(Employee emp) {
        return emp.getCompany() != null && emp.getCompany().getName() != null ? emp.getCompany().getName() + " · " : "";
    }

    private PrintPage.Table amountTable(Locale locale) {
        return new PrintPage.Table()
            .col(t(locale, "payslip.print.colItem"), Width.AUTO, Align.LEFT)
            .col(t(locale, "payslip.print.colAmount"), Width.WIDE, Align.RIGHT);
    }

    private static List<Payroll.DeductionEntry> sorted(Map<String, Payroll.DeductionEntry> m) {
        if (m == null || m.isEmpty()) return List.of();
        return m.values().stream().sorted(Comparator.comparingInt(Payroll.DeductionEntry::getSortOrder)).toList();
    }

    private static String period(Payroll p, Locale locale) {
        if (p.getPeriodFrom() != null && p.getPeriodTo() != null) {
            return t(locale, "payslip.print.period") + ": " + PrintFormat.date(p.getPeriodFrom()) + " – " + PrintFormat.date(p.getPeriodTo());
        }
        return t(locale, "payslip.print.period") + ": " + String.format("%02d/%d", p.getMonth(), p.getYear());
    }

    private static String t(Locale locale, String key, Object... args) { return AppText.msgIn(locale, key, args); }
    private static String nz(String s) { return s == null ? "" : s; }
    private static String nz(Integer v) { return v == null ? "-" : v.toString(); }
    private static BigDecimal nz0(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
    private static boolean pos(BigDecimal v) { return v != null && v.signum() > 0; }
    private static String plain(BigDecimal v) { return v == null ? "" : v.stripTrailingZeros().toPlainString(); }
    private static String one(BigDecimal v) { return (v == null ? BigDecimal.ZERO : v).setScale(1, RoundingMode.HALF_UP).toPlainString(); }
    private static String days(BigDecimal v) { return v == null ? "22" : v.stripTrailingZeros().toPlainString(); }
}
