package com.bosskin.service.report;
import com.bosskin.entity.ExcelHistory;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.payroll.Payroll;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.PayrollRepository;


import com.bosskin.entity.*;
import com.bosskin.entity.ExcelHistory.HistoryType;
import com.bosskin.repository.*;
import com.bosskin.util.ExcelI18n;
import com.bosskin.util.ExcelUtils;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.Locale;
import java.util.stream.Collectors;
import com.bosskin.service.contract.ContractService;
import com.bosskin.service.ExcelHistoryHelper;

import static com.bosskin.service.report.ReportExcelKit.*;

/** Báo cáo lương và bảo hiểm. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PayrollReportService {

    private final EmployeeRepository       employeeRepo;
    private final PayrollRepository        payrollRepo;
    private final ExcelHistoryHelper       historyHelper;
    private final ExcelI18n               excelI18n;
    private final ContractService          contractService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private String i18n(String key, Locale locale) { return excelI18n.resolve(key, locale); }

    public ResponseEntity<byte[]> reportPayrollSummary(Long companyId, Long userId,
                                                        int year, int month, Long deptId,
                                                        Locale locale) {
        Pageable all = PageRequest.of(0, Integer.MAX_VALUE);
        List<Payroll> payrolls = payrollRepo
            .findByMonthWithFilters(year, month, companyId, deptId, null, all)
            .getContent();

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetPayroll", locale) + String.format(" %02d-%d", month, year));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);
            XSSFCellStyle moneyInt = moneyIntStyle(wb);
            XSSFCellStyle hrs = hrsStyle(wb);

            // Col order: empCode|empName|dept|grade|payType|baseSalary|presentDays|dayHrs|nightHrs|otDay|otNight|totalAllowance|totalIncome|gross|totalDeduction|net|status
            String[] headers = {
                excelI18n.resolve("excel.col.payroll.empCode",        locale),
                excelI18n.resolve("excel.col.payroll.empName",        locale),
                excelI18n.resolve("excel.col.payroll.department",     locale),
                excelI18n.resolve("excel.col.payroll.salaryGrade",    locale),
                excelI18n.resolve("excel.col.payroll.payType",        locale),
                excelI18n.resolve("excel.col.payroll.baseSalary",     locale),
                excelI18n.resolve("excel.col.payroll.presentDays",    locale),
                excelI18n.resolve("excel.col.payroll.dayHours",       locale),
                excelI18n.resolve("excel.col.payroll.nightHours",     locale),
                excelI18n.resolve("excel.col.payroll.otDay",          locale),
                excelI18n.resolve("excel.col.payroll.otNight",        locale),
                excelI18n.resolve("excel.col.payroll.totalAllowance", locale),
                excelI18n.resolve("excel.col.payroll.totalIncome",    locale),
                excelI18n.resolve("excel.col.payroll.gross",          locale),
                excelI18n.resolve("excel.col.payroll.totalDeduction", locale),
                excelI18n.resolve("excel.col.payroll.net",            locale),
                excelI18n.resolve("excel.col.payroll.employerInsurance", locale),
                excelI18n.resolve("excel.col.payroll.totalCost",      locale),
                excelI18n.resolve("excel.col.payroll.status",         locale),
            };
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (Payroll p : payrolls) {
                BigDecimal totalAllowance = sumPayrollEntries(p.getAllowanceEntries())
                    .add(bdNvl(p.getAllowance())).add(bdNvl(p.getBonus()));
                BigDecimal totalIncome = sumPayrollEntries(p.getIncomeEntries())
                    .add(bdNvl(p.getOvertimePay()));
                BigDecimal totalDeduction = p.totalDeduction();

                Employee e = p.getEmployee();
                Row r = sheet.createRow(row++);
                setCell(r, 0,  e.getEmployeeCode(), data);
                setCell(r, 1,  e.getFullName(), data);
                setCell(r, 2,  p.getDepartmentName() != null ? p.getDepartmentName()
                    : e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 3,  p.getSalaryGradeName() != null ? p.getSalaryGradeName()
                               : (e.getSalaryGrade() != null ? e.getSalaryGrade().getName() : ""), data);
                setCell(r, 4,  p.getPayType() != null ? p.getPayType() : "", data);
                setCellBD(r, 5,  p.getBaseSalary(),  money, moneyInt);
                setCell(r, 6,  p.getPresentDays() != null ? p.getPresentDays() : 0, num);
                setCellBD(r, 7,  p.getDayHours(),   hrs, moneyInt);
                setCellBD(r, 8,  p.getNightHours(), hrs, moneyInt);
                setCellBD(r, 9,  p.getDayOt(),      hrs, moneyInt);
                setCellBD(r, 10, p.getNightOt(),    hrs, moneyInt);
                setCellBD(r, 11, totalAllowance,      money, moneyInt);
                setCellBD(r, 12, totalIncome,          money, moneyInt);
                setCellBD(r, 13, p.getGrossSalary(), money, moneyInt);
                setCellBD(r, 14, totalDeduction,       money, moneyInt);
                setCellBD(r, 15, p.getNetSalary(),   money, moneyInt);
                // Bước M: chi phí công ty = GROSS + BH công ty đóng
                setCellBD(r, 16, p.employerInsuranceTotal(), money, moneyInt);
                setCellBD(r, 17, bdNvl(p.getGrossSalary()).add(p.employerInsuranceTotal()), money, moneyInt);
                setCell(r, 18, p.getStatus() != null ? p.getStatus().name() : "", data);
            }

            // Totals row — chỉ sum cột tổng tiền (11-15), bỏ lương cơ bản và giờ công
            if (!payrolls.isEmpty()) {
                Row totRow = sheet.createRow(row);
                XSSFCellStyle bold = boldStyle(wb);
                for (int i = 0; i < 11; i++) setCell(totRow, i, i == 2 ? i18n("excel.report.total", locale) : "", bold);
                setCellBD(totRow, 11,
                    payrolls.stream().map(p -> sumPayrollEntries(p.getAllowanceEntries())
                        .add(bdNvl(p.getAllowance())).add(bdNvl(p.getBonus())))
                        .reduce(BigDecimal.ZERO, BigDecimal::add), money, moneyInt);
                setCellBD(totRow, 12,
                    payrolls.stream().map(p -> sumPayrollEntries(p.getIncomeEntries())
                        .add(bdNvl(p.getOvertimePay())))
                        .reduce(BigDecimal.ZERO, BigDecimal::add), money, moneyInt);
                setCellBD(totRow, 13, sum(payrolls, Payroll::getGrossSalary), money, moneyInt);
                setCellBD(totRow, 14,
                    payrolls.stream().map(Payroll::totalDeduction)
                        .reduce(BigDecimal.ZERO, BigDecimal::add), money, moneyInt);
                setCellBD(totRow, 15, sum(payrolls, Payroll::getNetSalary), money, moneyInt);
                setCellBD(totRow, 16, sum(payrolls, Payroll::employerInsuranceTotal), money, moneyInt);
                setCellBD(totRow, 17, sum(payrolls, p -> bdNvl(p.getGrossSalary()).add(p.employerInsuranceTotal())), money, moneyInt);
            }

            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(4, 1);

            // Dept summary sheet
            XSSFSheet sumSheet = wb.createSheet(i18n("excel.report.byDept", locale));
            Map<String, List<Payroll>> byDept = payrolls.stream()
                .collect(Collectors.groupingBy(
                    p -> p.getDepartmentName() != null ? p.getDepartmentName()
                        : p.getEmployee().getDepartment() != null
                        ? p.getEmployee().getDepartment().getName() : "N/A"));
            writeHeader(sumSheet, hdr, new String[]{
                excelI18n.resolve("excel.col.payroll.department",  locale),
                excelI18n.resolve("excel.col.report.headcount",    locale),
                excelI18n.resolve("excel.col.payroll.gross",       locale),
                excelI18n.resolve("excel.col.payroll.net",         locale),
                excelI18n.resolve("excel.col.payroll.employerInsurance", locale),
                excelI18n.resolve("excel.col.payroll.totalCost",   locale),
            });
            int sr = 1;
            for (Map.Entry<String, List<Payroll>> entry : byDept.entrySet()) {
                Row r = sumSheet.createRow(sr++);
                setCell(r, 0, entry.getKey(), data);
                setCell(r, 1, entry.getValue().size(), num);
                setCellBD(r, 2, sum(entry.getValue(), Payroll::getGrossSalary), money, moneyInt);
                setCellBD(r, 3, sum(entry.getValue(), Payroll::getNetSalary),   money, moneyInt);
                setCellBD(r, 4, sum(entry.getValue(), Payroll::employerInsuranceTotal), money, moneyInt);
                setCellBD(r, 5, sum(entry.getValue(), p -> bdNvl(p.getGrossSalary()).add(p.employerInsuranceTotal())), money, moneyInt);
            }
            autoSizeColumns(sumSheet, 6);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "payroll_summary",
                "payroll-summary.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("payroll-summary", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /** Nhân viên đang làm có ngày tham gia BH hoặc số sổ BHXH; MST / CCCD / sổ BHXH che theo quyền. */
    public ResponseEntity<byte[]> reportInsuredEmployees(Long companyId, Long userId, Long deptId, Locale locale) {
        List<Employee> employees = employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
            .filter(e -> deptId == null || (e.getDepartment() != null && e.getDepartment().getId().equals(deptId)))
            .filter(e -> e.getStatus() != Employee.Status.INACTIVE)
            .filter(e -> e.getInsuranceJoinDate() != null || (e.getSocialInsuranceNo() != null && !e.getSocialInsuranceNo().isBlank()))
            .sorted(java.util.Comparator.comparing(Employee::getEmployeeCode))
            .collect(Collectors.toList());
        Map<Long, BigDecimal> insuranceSalary = contractService.currentInsuranceSalaries(companyId);
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetInsured", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);
            XSSFCellStyle moneyInt = moneyIntStyle(wb);
            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale),
                i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.identityCard", locale), i18n("excel.report.taxCode", locale),
                i18n("excel.report.socialInsuranceNo", locale), i18n("excel.report.healthInsurancePlace", locale),
                i18n("excel.report.insuranceJoinDate", locale), i18n("excel.report.insuranceSalary", locale)};
            writeHeader(sheet, hdr, headers);
            int row = 1;
            for (Employee e : employees) {
                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, nz(com.bosskin.core.SensitiveData.forViewer(e.getIdentityCard())), data);
                setCell(r, 5, nz(com.bosskin.core.SensitiveData.forViewer(e.getTaxCode())), data);
                setCell(r, 6, nz(com.bosskin.core.SensitiveData.forViewer(e.getSocialInsuranceNo())), data);
                setCell(r, 7, nz(e.getHealthInsurancePlace()), data);
                setCell(r, 8, e.getInsuranceJoinDate() != null ? e.getInsuranceJoinDate().format(DATE_FMT) : "", data);
                BigDecimal salary = insuranceSalary.get(e.getId());
                if (salary == null) salary = e.getContractSalary();
                setCellBD(r, 9, salary, money, moneyInt);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(3, 1);
            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "insured_employees",
                "insured-employees.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("insured-employees", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }
}
