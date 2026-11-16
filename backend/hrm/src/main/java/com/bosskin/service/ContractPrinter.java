package com.bosskin.service;

import com.bosskin.dto.ContractDTO;
import com.bosskin.i18n.AppText;
import com.bosskin.print.PrintFormat;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPage.Align;
import com.bosskin.print.PrintPage.BlockStyle;
import com.bosskin.print.PrintPage.Cell;
import com.bosskin.print.PrintPage.Span;
import com.bosskin.print.PrintPage.Width;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.bosskin.print.PrintPage.line;

/**
 * Bản tóm tắt hợp đồng lao động trên khung in chung (nội dung giống hộp chi tiết hợp đồng: thông tin, điều khoản, phụ cấp, phụ lục).
 * Đây là BẢN TÓM TẮT dữ liệu trong hệ thống, không phải mẫu hợp đồng pháp lý — chân trang nói rõ. Dữ liệu vào là {@link ContractDTO.Response}
 * (đã qua kiểm quyền + phạm vi phòng ban ở service).
 */
@Component
public class ContractPrinter {

    public PrintPage page(ContractDTO.Response c, Locale locale, String companyName, String currency, LocalDate printedOn) {
        PrintPage page = PrintPage.create(locale, t(locale, "contract.print.title") + " " + c.getContractNo() + " - " + c.getEmployeeName())
            .title(t(locale, "contract.print.title"))
            .subtitle((companyName == null || companyName.isBlank() ? "" : companyName + " · ") + t(locale, "contract.print.no") + ": " + c.getContractNo())
            .meta(line(t(locale, "contract.print.status") + ": ", Span.b(t(locale, "contract.print.status." + c.getDisplayStatus()))));

        @SuppressWarnings("unchecked")
        List<Span>[] who = new List[] {
            line(Span.b(c.getEmployeeName())),
            line(t(locale, "contract.print.code") + ": " + nz(c.getEmployeeCode())),
            line(t(locale, "contract.print.department") + ": " + nz(c.getDepartmentName()))
        };
        page.section(t(locale, "contract.print.employee")).block(BlockStyle.NORMAL, who);

        PrintPage.Table terms = new PrintPage.Table()
            .col(t(locale, "contract.print.colItem"), Width.AUTO, Align.LEFT)
            .col(t(locale, "contract.print.colValue"), Width.AUTO, Align.LEFT)
            .row(Cell.of(t(locale, "contract.print.type")), Cell.of(t(locale, "contract.print.type." + c.getContractType())))
            .row(Cell.of(t(locale, "contract.print.signDate")), Cell.of(PrintFormat.date(c.getSignDate())))
            .row(Cell.of(t(locale, "contract.print.startDate")), Cell.of(PrintFormat.date(c.getStartDate())))
            .row(Cell.of(t(locale, "contract.print.endDate")), Cell.of(c.getEndDate() == null ? t(locale, "contract.print.noEnd") : PrintFormat.date(c.getEndDate())));
        if (notBlank(c.getPositionTitle())) terms.row(Cell.of(t(locale, "contract.print.positionTitle")), Cell.of(c.getPositionTitle()));
        terms.row(Cell.of(t(locale, "contract.print.baseSalary")), Cell.b(PrintFormat.money(locale, c.getBaseSalary(), currency)))
            .row(Cell.of(t(locale, "contract.print.currentSalary")), Cell.b(PrintFormat.money(locale, c.getCurrentBaseSalary(), currency)))
            .row(Cell.of(t(locale, "contract.print.insuranceSalary")), Cell.of(PrintFormat.money(locale, c.getCurrentInsuranceSalary(), currency)));
        if (c.getTerminationDate() != null) terms.row(Cell.of(t(locale, "contract.print.terminationDate")), Cell.of(PrintFormat.date(c.getTerminationDate())));
        if (notBlank(c.getTerminationReason())) terms.row(Cell.of(t(locale, "contract.print.terminationReason")), Cell.of(c.getTerminationReason()));
        if (notBlank(c.getNote())) terms.row(Cell.of(t(locale, "contract.print.note")), Cell.of(c.getNote()));
        page.section(t(locale, "contract.print.terms")).table(terms);

        page.section(t(locale, "contract.print.allowances"));
        if (c.getAllowances() == null || c.getAllowances().isEmpty()) {
            page.block(BlockStyle.NORMAL, line(t(locale, "contract.print.none")));
        } else {
            PrintPage.Table al = new PrintPage.Table()
                .col(t(locale, "contract.print.colCode"), Width.MEDIUM, Align.LEFT)
                .col(t(locale, "contract.print.colName"), Width.AUTO, Align.LEFT)
                .col(t(locale, "contract.print.colAmount"), Width.WIDE, Align.RIGHT)
                .col(t(locale, "contract.print.colInsurable"), Width.MEDIUM, Align.CENTER)
                .col(t(locale, "contract.print.colTaxable"), Width.MEDIUM, Align.CENTER);
            for (ContractDTO.Allowance a : c.getAllowances()) {
                al.row(Cell.of(a.getCode()), Cell.of(a.getName()), Cell.of(PrintFormat.money(locale, a.getAmount(), currency)),
                    Cell.of(yn(locale, a.isInsurable())), Cell.of(yn(locale, a.isTaxable())));
            }
            page.table(al);
        }

        if (c.getAppendices() != null && !c.getAppendices().isEmpty()) {
            PrintPage.Table ap = new PrintPage.Table()
                .col(t(locale, "contract.print.colAppendix"), Width.WIDE, Align.LEFT)
                .col(t(locale, "contract.print.colEffective"), Width.WIDE, Align.CENTER)
                .col(t(locale, "contract.print.colChange"), Width.AUTO, Align.LEFT);
            for (ContractDTO.AppendixResponse a : c.getAppendices()) {
                List<String> ch = new ArrayList<>();
                if (a.getBaseSalary() != null) ch.add(t(locale, "contract.print.baseSalary") + ": " + PrintFormat.money(locale, a.getBaseSalary(), currency));
                if (a.getInsuranceSalary() != null) ch.add(t(locale, "contract.print.insuranceSalary") + ": " + PrintFormat.money(locale, a.getInsuranceSalary(), currency));
                if (notBlank(a.getPositionTitle())) ch.add(a.getPositionTitle());
                if (a.isOverridesAllowances() && a.getAllowances() != null) {
                    ch.add(t(locale, "contract.print.allowances") + ": " + String.join(", ",
                        a.getAllowances().stream().map(x -> x.getCode() + " " + PrintFormat.money(locale, x.getAmount(), currency)).toList()));
                }
                if (notBlank(a.getNote())) ch.add(a.getNote());
                ap.row(Cell.of(a.getAppendixNo()), Cell.of(PrintFormat.date(a.getEffectiveFrom())), Cell.of(String.join("; ", ch)));
            }
            page.section(t(locale, "contract.print.appendices")).table(ap);
        }
        return page.footer(t(locale, "contract.print.footer", PrintFormat.date(printedOn)) + " " + t(locale, "print.poweredBy"));
    }

    private static String yn(Locale locale, boolean v) { return t(locale, v ? "contract.print.yes" : "contract.print.no.value"); }
    private static String t(Locale locale, String key, Object... args) { return AppText.msgIn(locale, key, args); }
    private static String nz(String s) { return s == null ? "" : s; }
    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }
}
