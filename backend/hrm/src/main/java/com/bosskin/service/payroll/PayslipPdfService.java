package com.bosskin.service.payroll;

import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.entity.account.User;
import com.bosskin.print.PrintCacheService;
import com.bosskin.print.PrintFile;
import com.bosskin.print.PrintPage;
import com.bosskin.print.PrintPdf;
import com.bosskin.repository.payroll.PayrollRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import com.bosskin.service.company.DeptScopeService;

/**
 * Tải phiếu lương dạng PDF (khung in chung). Quyền chỉ kiểm ở controller (loại quyền khác nhau); phạm vi dữ liệu kiểm ở đây:
 * HR theo phạm vi phòng ban của {@code PAYROLL_VIEW} (cùng bộ lọc với xuất Excel — {@link PayrollExcelService#scopedPayslips}),
 * nhân viên chỉ phiếu CỦA MÌNH và đã qua duyệt (không có phiếu nháp).
 * Mỗi loại có hai đường: byte PDF trả thẳng, và LINK tải từ kho tệp (PDF được đệm theo mã băm nội dung — {@link PrintCacheService}).
 */
@Service
@RequiredArgsConstructor
public class PayslipPdfService {

    /** Một lần tải nhiều phiếu: tối đa bấy nhiêu người (PDF dựng trong bộ nhớ). */
    public static final int MAX_BULK = 300;
    private static final String TYPE = "payslip";

    private final PayrollRepository payrollRepository;
    private final PayrollExcelService payrollExcelService;
    private final DeptScopeService deptScopeService;
    private final PayslipPrinter printer;
    private final PrintCacheService cache;

    // ── Một phiếu (HR) ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public PrintFile forHr(User user, Long payrollId) {
        Payroll p = hrPayroll(user, payrollId);
        return new PrintFile(PrintPdf.render(printer.page(p, locale(), true)), name(p));
    }

    @Transactional(readOnly = true)
    public StorageLinkDTO linkForHr(User user, Long payrollId) {
        Payroll p = hrPayroll(user, payrollId);
        return cache.pdfLink(user.getCompany().getId(), TYPE, printer.page(p, locale(), true), name(p));
    }

    // ── Nhiều phiếu một tệp (HR) ────────────────────────────────────
    @Transactional(readOnly = true)
    public PrintFile forHrMany(User user, int year, int month, Collection<Long> ids) {
        return new PrintFile(PrintPdf.renderAll(pages(user, year, month, ids)), bulkName(month, year));
    }

    @Transactional(readOnly = true)
    public StorageLinkDTO linkForHrMany(User user, int year, int month, Collection<Long> ids) {
        return cache.pdfLink(user.getCompany().getId(), TYPE, pages(user, year, month, ids), bulkName(month, year));
    }

    // ── Phiếu của chính nhân viên ───────────────────────────────────
    /** Phiếu của chính nhân viên đang đăng nhập; phiếu người khác / phiếu nháp → 404 (không lộ có tồn tại). */
    @Transactional(readOnly = true)
    public PrintFile forSelf(User user, Long payrollId) {
        Payroll p = selfPayroll(user, payrollId);
        return new PrintFile(PrintPdf.render(printer.page(p, locale(), false)), name(p));
    }

    @Transactional(readOnly = true)
    public StorageLinkDTO linkForSelf(User user, Long payrollId) {
        Payroll p = selfPayroll(user, payrollId);
        return cache.pdfLink(user.getCompany().getId(), TYPE, printer.page(p, locale(), false), name(p));
    }

    // ── nội bộ ──────────────────────────────────────────────────────
    private Payroll hrPayroll(User user, Long payrollId) {
        Payroll p = payrollRepository.findByIdAndCompanyId(payrollId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found"));
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "PAYROLL_VIEW");
        Long deptId = p.getEmployee().getDepartment() != null ? p.getEmployee().getDepartment().getId() : null;
        if (!scope.isEmpty() && (deptId == null || !scope.contains(deptId)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.department_scope");
        return p;
    }

    private Payroll selfPayroll(User user, Long payrollId) {
        Payroll p = payrollRepository.findByIdAndCompanyId(payrollId, user.getCompany().getId()).orElse(null);
        if (p == null || !p.getEmployee().getId().equals(user.getEmployeeId()) || p.getStatus() == Payroll.Status.DRAFT)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.payroll.not_found");
        return p;
    }

    private List<PrintPage> pages(User user, int year, int month, Collection<Long> ids) {
        List<Payroll> payrolls = payrollExcelService.scopedPayslips(user.getCompany().getId(), user.getId(), year, month, ids);
        if (payrolls.size() > MAX_BULK) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.payroll.pdf_too_many|" + MAX_BULK);
        Locale locale = locale();
        List<PrintPage> pages = new ArrayList<>();
        for (Payroll p : payrolls) pages.add(printer.page(p, locale, true));
        return pages;
    }

    private static Locale locale() { return LocaleContextHolder.getLocale(); }

    private static String name(Payroll p) {
        String code = p.getEmployee().getEmployeeCode() == null ? "nv" : p.getEmployee().getEmployeeCode();
        return "phieu-luong-" + code + "-" + String.format("%02d-%04d", p.getMonth(), p.getYear());
    }

    private static String bulkName(int month, int year) { return "phieu-luong-" + String.format("%02d-%04d", month, year); }
}
