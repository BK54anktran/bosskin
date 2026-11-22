package com.bosskin.it.payroll;

import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.service.payroll.PayrollService;
import com.bosskin.support.IntegrationTest;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tải phiếu lương PDF: quyền, phạm vi (nhân viên chỉ phiếu của mình, không phiếu nháp) và nhiều phiếu một tệp. */
class PayslipPdfTest extends IntegrationTest {

    @Autowired PayrollService payrollService;
    @Autowired EmployeeRepository employeeRepository;

    private Payroll newPayroll(com.bosskin.support.Fixture.Emp e) {
        var emp = employeeRepository.findById(e.id()).orElseThrow();
        emp.setContractSalary(BigDecimal.valueOf(22_000_000));
        employeeRepository.save(emp);
        return payrollService.generatePayrollWithFormula(e.id(), 2026, 11,
            SalaryFormula.builder().name("T").expressionGross("CONTRACT_SALARY").expressionNet("GROSS - TOTAL_INSURANCE").build());
    }

    private static String text(byte[] pdf) throws Exception {
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PDDocument d = PDDocument.load(pdf)) { return new PDFTextStripper().getText(d); }
    }

    @Test
    @DisplayName("HR tải PDF phiếu của nhân viên (có tên + thực lĩnh); không có quyền xem lương → 403; sai công ty → 404")
    void hrDownloadsPayslip() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        Payroll p = newPayroll(e);
        byte[] pdf = api.download(c.adminToken, "/api/v1/payrolls/" + p.getId() + "/pdf", "vi");
        String txt = text(pdf);
        assertThat(txt).contains("PHIẾU LƯƠNG", "THỰC LĨNH").contains(employeeRepository.findById(e.id()).orElseThrow().getFullName());
        assertThat(api.get(c.tokenOf(e), "/api/v1/payrolls/" + p.getId() + "/pdf").status()).isEqualTo(403);
        // link tải từ kho tệp (đệm theo nội dung): cùng nội dung, lần hai trả link tới cùng tệp; tải bằng link không cần token
        var l1 = api.get(c.adminToken, "/api/v1/payrolls/" + p.getId() + "/pdf-link").expectOk();
        var l2 = api.get(c.adminToken, "/api/v1/payrolls/" + p.getId() + "/pdf-link").expectOk();
        assertThat(l1.text("fileName")).endsWith(".pdf");
        assertThat(text(api.download(null, l1.text("url"), "vi"))).contains("PHIẾU LƯƠNG", "THỰC LĨNH");
        assertThat(text(api.download(null, l2.text("url"), "vi"))).contains("PHIẾU LƯƠNG");
        assertThat(api.get(c.tokenOf(e), "/api/v1/payrolls/" + p.getId() + "/pdf-link").status()).isEqualTo(403);
        var other = fixture.newCompany();
        assertThat(api.get(other.adminToken, "/api/v1/payrolls/" + p.getId() + "/pdf").status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Nhân viên tự tải: phiếu nháp 404, sau khi duyệt tải được; phiếu của người khác 404")
    void selfDownloadsOnlyOwnApprovedPayslip() throws Exception {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        var other = c.emp(7);
        Payroll mine = newPayroll(e);
        Payroll theirs = newPayroll(other);
        String t = c.tokenOf(e);

        assertThatThrownBy(() -> api.download(t, "/api/v1/payrolls/self/" + mine.getId() + "/pdf", "vi")).hasMessageContaining("→ 404");
        api.post(c.adminToken, "/api/v1/payrolls/" + mine.getId() + "/approve", java.util.Map.of()).expectOk();
        api.post(c.adminToken, "/api/v1/payrolls/" + theirs.getId() + "/approve", java.util.Map.of()).expectOk();

        String txt = text(api.download(t, "/api/v1/payrolls/self/" + mine.getId() + "/pdf", "vi"));
        assertThat(txt).contains("PHIẾU LƯƠNG").doesNotContain("BH công ty đóng");
        assertThatThrownBy(() -> api.download(t, "/api/v1/payrolls/self/" + theirs.getId() + "/pdf", "vi")).hasMessageContaining("→ 404");
    }

    @Test
    @DisplayName("Nhiều phiếu một tệp: mỗi người một trang, ghi nhật ký PAYROLL_PDF")
    void bulkPdf() throws Exception {
        var c = fixture.standardCompany();
        newPayroll(c.emp(6));
        newPayroll(c.emp(7));
        byte[] pdf = api.download(c.adminToken, "/api/v1/payrolls/payslips-pdf?year=2026&month=11", "vi");
        try (PDDocument d = PDDocument.load(pdf)) { assertThat(d.getNumberOfPages()).isGreaterThanOrEqualTo(2); }
        assertThat(api.get(c.adminToken, "/api/v1/audit-logs?action=PAYROLL_PDF").expectOk().raw()).contains("PAYROLL_PDF");
        assertThat(api.get(c.tokenOf(c.emp(6)), "/api/v1/payrolls/payslips-pdf?year=2026&month=11").status()).isEqualTo(403);
    }
}
