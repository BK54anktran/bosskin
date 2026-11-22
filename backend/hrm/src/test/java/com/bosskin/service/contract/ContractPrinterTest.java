package com.bosskin.service.contract;

import com.bosskin.dto.contract.ContractDTO;
import com.bosskin.print.PrintPdf;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import com.bosskin.service.contract.ContractPrinter;

import static org.assertj.core.api.Assertions.assertThat;

/** Bản tóm tắt hợp đồng PDF: thuần (không CSDL). */
class ContractPrinterTest {

    private final ContractPrinter printer = new ContractPrinter();

    private static ContractDTO.Response contract(String endNote) {
        return ContractDTO.Response.builder().contractNo("HD-<01>").contractType("FIXED_TERM").status("ACTIVE").displayStatus("ACTIVE")
            .employeeCode("TH00001").employeeName("Lê Thị Hoa").departmentName("Kế toán")
            .signDate(LocalDate.of(2026, 1, 5)).startDate(LocalDate.of(2026, 2, 1)).endDate(LocalDate.of(2027, 1, 31))
            .baseSalary(BigDecimal.valueOf(15_000_000)).currentBaseSalary(BigDecimal.valueOf(16_500_000)).currentInsuranceSalary(BigDecimal.valueOf(16_500_000))
            .positionTitle("Kế toán viên").note(endNote)
            .allowances(List.of(ContractDTO.Allowance.builder().code("AN").name("Ăn trưa").amount(BigDecimal.valueOf(730_000)).insurable(false).taxable(false).build()))
            .appendices(List.of(ContractDTO.AppendixResponse.builder().appendixNo("PL-01").effectiveFrom(LocalDate.of(2026, 9, 1))
                .baseSalary(BigDecimal.valueOf(16_500_000)).note("Tăng lương định kỳ").allowances(List.of()).build()))
            .build();
    }

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument d = PDDocument.load(pdf)) { return new PDFTextStripper().getText(d); }
    }

    @Test
    void vietnameseSummaryHasTermsAllowancesAppendices() throws Exception {
        String txt = text(PrintPdf.render(printer.page(contract("Ghi chú"), Locale.forLanguageTag("vi"), "Công ty ABC", "VND")));
        assertThat(txt).contains("TÓM TẮT HỢP ĐỒNG LAO ĐỘNG", "HD-<01>", "Hiệu lực", "Lê Thị Hoa", "Xác định thời hạn", "05/01/2026", "31/01/2027",
            "16.500.000 đ", "Ăn trưa", "730.000 đ", "PL-01", "Tăng lương định kỳ", "không thay thế bản hợp đồng đã ký", "Công ty ABC", "Tạo bởi BossKin");
    }

    @Test
    void englishAndNoEndDate() throws Exception {
        ContractDTO.Response c = contract(null);
        c.setEndDate(null);
        c.setContractType("INDEFINITE");
        c.setAllowances(List.of());
        c.setAppendices(List.of());
        String txt = text(PrintPdf.render(printer.page(c, Locale.forLanguageTag("en"), "ABC Co", "USD")));
        assertThat(txt).contains("LABOR CONTRACT SUMMARY", "Indefinite term", "No end date", "16,500,000.00 $", "None");
    }
}
