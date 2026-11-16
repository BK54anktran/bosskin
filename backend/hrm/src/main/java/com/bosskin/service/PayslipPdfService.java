package com.bosskin.service;

import com.bosskin.core.CompanyZone;
import com.bosskin.entity.Payroll;
import com.bosskin.entity.User;
import com.bosskin.print.PrintFile;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPdf;
import com.bosskin.repository.PayrollRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Tải phiếu lương dạng PDF (khung in chung). Quyền chỉ kiểm ở controller (loại quyền khác nhau); phạm vi dữ liệu kiểm ở đây:
 * HR theo phạm vi phòng ban của {@code PAYROLL_VIEW} (cùng bộ lọc với xuất Excel — {@link PayrollExcelService#scopedPayslips}),
 * nhân viên chỉ phiếu CỦA MÌNH và đã qua duyệt (không có phiếu nháp).
 */
@Service
@RequiredArgsConstructor
public class PayslipPdfService {

    /** Một lần tải nhiều phiếu: tối đa bấy nhiêu người (PDF dựng trong bộ nhớ). */
    public static final int MAX_BULK = 300;

    private final PayrollRepository payrollRepository;
    private final PayrollExcelService payrollExcelService;
    private final DeptScopeService deptScopeService;
    private final PayslipPrinter printer;

    @Transactional(readOnly = true)
    public PrintFile forHr(User user, Long payrollId) {
        Payroll p = payrollRepository.findByIdAndCompanyId(payrollId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "PAYROLL_VIEW");
        Long deptId = p.getEmployee().getDepartment() != null ? p.getEmployee().getDepartment().getId() : null;
        if (!scope.isEmpty() && (deptId == null || !scope.contains(deptId)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
        return one(p, true);
    }

    /** Nhiều phiếu một tệp: theo danh sách id hoặc cả tháng, chỉ phiếu trong phạm vi của người xem. */
    @Transactional(readOnly = true)
    public PrintFile forHrMany(User user, int year, int month, Collection<Long> ids) {
        List<Payroll> payrolls = payrollExcelService.scopedPayslips(user.getCompany().getId(), user.getId(), year, month, ids);
        if (payrolls.size() > MAX_BULK) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.pdf_too_many|" + MAX_BULK);
        Locale locale = LocaleContextHolder.getLocale();
        LocalDate today = CompanyZone.today();
        List<PrintPage> pages = new ArrayList<>();
        for (Payroll p : payrolls) pages.add(printer.page(p, locale, true, today));
        return new PrintFile(PrintPdf.renderAll(pages), "phieu-luong-" + String.format("%02d-%04d", month, year));
    }

    /** Phiếu của chính nhân viên đang đăng nhập; phiếu người khác / phiếu nháp → 404 (không lộ có tồn tại). */
    @Transactional(readOnly = true)
    public PrintFile forSelf(User user, Long payrollId) {
        Payroll p = payrollRepository.findByIdAndCompanyId(payrollId, user.getCompany().getId()).orElse(null);
        if (p == null || !p.getEmployee().getId().equals(user.getEmployeeId()) || p.getStatus() == Payroll.Status.DRAFT)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found");
        return one(p, false);
    }

    private PrintFile one(Payroll p, boolean forHr) {
        byte[] pdf = PrintPdf.render(printer.page(p, LocaleContextHolder.getLocale(), forHr, CompanyZone.today()));
        String code = p.getEmployee().getEmployeeCode() == null ? "nv" : p.getEmployee().getEmployeeCode();
        return new PrintFile(pdf, "phieu-luong-" + code + "-" + String.format("%02d-%04d", p.getMonth(), p.getYear()));
    }
}
