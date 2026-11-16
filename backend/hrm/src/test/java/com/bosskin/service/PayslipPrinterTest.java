package com.bosskin.service;

import com.bosskin.entity.Company;
import com.bosskin.entity.Department;
import com.bosskin.entity.Employee;
import com.bosskin.entity.Payroll;
import com.bosskin.print.PrintPdf;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Phiếu lương PDF: thuần (không CSDL). */
class PayslipPrinterTest {

    private final PayslipPrinter printer = new PayslipPrinter();

    private static Payroll payroll(Payroll.Status status, String currency) {
        Company c = new Company();
        c.setCurrencyCode(currency);
        c.setName("Công ty Hoa Sen");
        Department d = new Department();
        d.setName("Kỹ thuật");
        Employee e = new Employee();
        e.setCompany(c);
        e.setDepartment(d);
        e.setFullName("Nguyễn Văn <An>");
        e.setEmployeeCode("TH00001");
        Map<String, Payroll.DeductionEntry> income = new LinkedHashMap<>();
        income.put("a", new Payroll.DeductionEntry("Thưởng dự án", BigDecimal.valueOf(500_000), 1));
        Map<String, Payroll.DeductionEntry> ded = new LinkedHashMap<>();
        ded.put("b", new Payroll.DeductionEntry("Tạm ứng", BigDecimal.valueOf(300_000), 1));
        return Payroll.builder().employee(e).year(2026).month(11).status(status).payType("MONTHLY")
            .baseSalary(BigDecimal.valueOf(10_000_000)).presentDays(20).standardWorkDays(BigDecimal.valueOf(22))
            .incomeEntries(income).customDeductions(ded)
            .grossSalary(BigDecimal.valueOf(10_500_000)).netSalary(BigDecimal.valueOf(9_000_000))
            .insuranceBase(BigDecimal.valueOf(10_000_000)).familyDeduction(BigDecimal.valueOf(11_000_000)).dependents(2)
            .employerSocialIns(BigDecimal.valueOf(1_750_000)).employerHealthIns(BigDecimal.valueOf(300_000)).employerUnemploymentIns(BigDecimal.valueOf(100_000))
            .build();
    }

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument d = PDDocument.load(pdf)) { return new PDFTextStripper().getText(d); }
    }

    @Test
    void vietnamesePayslipHasAllSections() throws Exception {
        String txt = text(PrintPdf.render(printer.page(payroll(Payroll.Status.PAID, "VND"), Locale.forLanguageTag("vi"), false, LocalDate.of(2026, 11, 16))));
        assertThat(txt).contains("PHIẾU LƯƠNG", "TH00001", "Nguyễn Văn <An>", "Kỹ thuật", "Thưởng dự án", "Tạm ứng", "THỰC LĨNH", "9.000.000 đ",
            "Đã chi trả", "Công ty Hoa Sen", "Tạo bởi BossKin", "Chín triệu đồng", "Giảm trừ gia cảnh", "2 người phụ thuộc", "In ngày 16/11/2026");
        assertThat(txt).contains("Khấu trừ theo công thức");              // 10.500.000 − 9.000.000 − 300.000 = 1.200.000
        assertThat(txt).doesNotContain("BH công ty đóng");                // bản của nhân viên không có chi phí công ty
    }

    @Test
    void hrVersionShowsEmployerInsuranceAndDraftStamp() throws Exception {
        String txt = text(PrintPdf.render(printer.page(payroll(Payroll.Status.DRAFT, "VND"), Locale.forLanguageTag("vi"), true, LocalDate.of(2026, 11, 16))));
        assertThat(txt).contains("BH công ty đóng", "Bản nháp (chưa duyệt)");
    }

    @Test
    void englishAndForeignCurrency() throws Exception {
        String txt = text(PrintPdf.render(printer.page(payroll(Payroll.Status.APPROVED, "USD"), Locale.forLanguageTag("en"), false, LocalDate.of(2026, 11, 16))));
        assertThat(txt).contains("PAYSLIP", "NET PAY", "9,000,000.00 $", "Approved");
        assertThat(txt).doesNotContain("Chín triệu");                      // số chữ chỉ cho tiếng Việt + VND
    }
}
