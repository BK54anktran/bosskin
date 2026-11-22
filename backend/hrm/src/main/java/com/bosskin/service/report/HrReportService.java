package com.bosskin.service.report;
import com.bosskin.entity.ExcelHistory;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.employee.EmployeeDependent;
import com.bosskin.repository.employee.EmployeeDependentRepository;
import com.bosskin.repository.employee.EmployeeRepository;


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
import com.bosskin.service.ExcelHistoryHelper;

import static com.bosskin.service.report.ReportExcelKit.*;

/** Báo cáo nhân sự: nhân sự theo phòng ban, nhân viên mới, nghỉ việc, người phụ thuộc. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HrReportService {

    private final EmployeeRepository       employeeRepo;
    private final ExcelHistoryHelper       historyHelper;
    private final com.bosskin.repository.employee.EmployeeDependentRepository dependentRepo;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final ExcelI18n excelI18n;
    private String i18n(String key, Locale locale) { return excelI18n.resolve(key, locale); }

    public ResponseEntity<byte[]> reportEmployeeHeadcount(Long companyId, Long userId,
                                                          Long deptId, Locale locale) {
        List<Employee> employees = deptId != null
            ? employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
                .filter(e -> e.getDepartment() != null && e.getDepartment().getId().equals(deptId))
                .collect(Collectors.toList())
            : employeeRepo.findAllByCompanyIdFetchDepartment(companyId);

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetHeadcount", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);

            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.position", locale), i18n("excel.report.gender", locale), i18n("excel.report.joinDate", locale), i18n("excel.report.leaveDate", locale), i18n("excel.report.status", locale)};
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (Employee e : employees) {
                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, e.getPosition() != null ? e.getPosition().getName() : "", data);
                setCell(r, 5, e.getGender() != null ? i18n("excel.enum.gender." + e.getGender().name(), locale) : "", data);
                setCell(r, 6, e.getJoinDate() != null ? e.getJoinDate().format(DATE_FMT) : "", data);
                setCell(r, 7, e.getLeaveDate() != null ? e.getLeaveDate().format(DATE_FMT) : "", data);
                setCell(r, 8, e.getStatus() != null ? i18n("excel.enum.empStatus." + e.getStatus().name(), locale) : "", data);
            }

            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(0, 1);

            // Summary sheet
            XSSFSheet sumSheet = wb.createSheet(i18n("excel.report.sheetSummary", locale));
            Map<String, Long> byDept = employees.stream()
                .collect(Collectors.groupingBy(
                    e -> e.getDepartment() != null ? e.getDepartment().getName() : "N/A",
                    Collectors.counting()));
            Map<String, Long> byStatus = employees.stream()
                .collect(Collectors.groupingBy(
                    e -> e.getStatus() != null ? i18n("excel.enum.empStatus." + e.getStatus().name(), locale) : "?",
                    Collectors.counting()));

            writeHeader(sumSheet, hdr, new String[]{i18n("excel.report.department", locale), i18n("excel.report.count", locale)});
            int sr = 1;
            for (Map.Entry<String, Long> entry : byDept.entrySet()) {
                Row r = sumSheet.createRow(sr++);
                setCell(r, 0, entry.getKey(), data);
                setCell(r, 1, entry.getValue().intValue(), num);
            }
            sr++;
            Row total = sumSheet.createRow(sr++);
            setCell(total, 0, i18n("excel.report.total", locale), hdr);
            setCell(total, 1, employees.size(), hdr);
            sr++;
            writeHeader(sumSheet, hdr, sr, new String[]{i18n("excel.report.status", locale), i18n("excel.report.count", locale)});
            sr++;
            for (Map.Entry<String, Long> entry : byStatus.entrySet()) {
                Row r = sumSheet.createRow(sr++);
                setCell(r, 0, entry.getKey(), data);
                setCell(r, 1, entry.getValue().intValue(), num);
            }
            autoSizeColumns(sumSheet, 2);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "employee_headcount",
                "employee-headcount.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("employee-headcount", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    public ResponseEntity<byte[]> reportNewHires(Long companyId, Long userId,
                                                  LocalDate from, LocalDate to, Long deptId, Locale locale) {
        List<Employee> employees = employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
            .filter(e -> e.getJoinDate() != null
                && !e.getJoinDate().isBefore(from)
                && !e.getJoinDate().isAfter(to))
            .filter(e -> deptId == null
                || (e.getDepartment() != null && e.getDepartment().getId().equals(deptId)))
            .sorted(Comparator.comparing(Employee::getJoinDate))
            .collect(Collectors.toList());

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetNewHires", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);

            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.position", locale), i18n("excel.report.joinDate", locale), i18n("excel.report.gender", locale), i18n("excel.report.email", locale)};
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (Employee e : employees) {
                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, e.getPosition() != null ? e.getPosition().getName() : "", data);
                setCell(r, 5, e.getJoinDate() != null ? e.getJoinDate().format(DATE_FMT) : "", data);
                setCell(r, 6, e.getGender() != null ? i18n("excel.enum.gender." + e.getGender().name(), locale) : "", data);
                setCell(r, 7, e.getEmail(), data);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(0, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "new_hires",
                "new-hires.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("new-hires", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    public ResponseEntity<byte[]> reportResigned(Long companyId, Long userId,
                                                  LocalDate from, LocalDate to, Long deptId, Locale locale) {
        List<Employee> resigned = employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
            .filter(e -> e.getLeaveDate() != null
                && !e.getLeaveDate().isBefore(from)
                && !e.getLeaveDate().isAfter(to))
            .filter(e -> deptId == null
                || (e.getDepartment() != null && e.getDepartment().getId().equals(deptId)))
            .sorted(Comparator.comparing(Employee::getLeaveDate))
            .collect(Collectors.toList());

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetResigned", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);

            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.position", locale), i18n("excel.report.joinDate", locale), i18n("excel.report.leaveDate", locale), i18n("excel.report.tenureDays", locale)};
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (Employee e : resigned) {
                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, e.getPosition() != null ? e.getPosition().getName() : "", data);
                setCell(r, 5, e.getJoinDate() != null ? e.getJoinDate().format(DATE_FMT) : "", data);
                setCell(r, 6, e.getLeaveDate().format(DATE_FMT), data);
                long tenure = e.getJoinDate() != null
                    ? java.time.temporal.ChronoUnit.DAYS.between(e.getJoinDate(), e.getLeaveDate()) : 0;
                setCell(r, 7, (int) tenure, num);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(0, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "resigned",
                "resigned.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("resigned", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /** Người phụ thuộc của nhân viên; MST / CCCD che theo quyền. */
    public ResponseEntity<byte[]> reportDependents(Long companyId, Long userId, Long deptId, Locale locale) {
        List<com.bosskin.entity.employee.EmployeeDependent> rows = dependentRepo.findByCompany(companyId).stream()
            .filter(d -> deptId == null || (d.getEmployee().getDepartment() != null
                && d.getEmployee().getDepartment().getId().equals(deptId)))
            .collect(Collectors.toList());
        java.time.format.DateTimeFormatter monthFmt = java.time.format.DateTimeFormatter.ofPattern("MM/yyyy");
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetDependents", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale),
                i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.dependentName", locale), i18n("excel.report.relationship", locale),
                i18n("excel.report.dateOfBirth", locale), i18n("excel.report.dependentId", locale),
                i18n("excel.report.deductionFrom", locale), i18n("excel.report.deductionTo", locale),
                i18n("excel.report.registrationStatus", locale)};
            writeHeader(sheet, hdr, headers);
            int row = 1;
            for (var d : rows) {
                Employee e = d.getEmployee();
                String id = d.getTaxCode() != null ? d.getTaxCode() : d.getIdentityNo();
                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, d.getFullName(), data);
                setCell(r, 5, i18n("excel.enum.relationship." + d.getRelationship().name(), locale), data);
                setCell(r, 6, d.getDateOfBirth() != null ? d.getDateOfBirth().format(DATE_FMT) : "", data);
                setCell(r, 7, nz(com.bosskin.core.SensitiveData.forViewer(id)), data);
                setCell(r, 8, d.getDeductionFrom().format(monthFmt), data);
                setCell(r, 9, d.getDeductionTo() != null ? d.getDeductionTo().format(monthFmt) : "", data);
                setCell(r, 10, i18n("excel.enum.dependentStatus." + d.getRegistrationStatus().name(), locale), data);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(3, 1);
            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "dependents",
                "dependents.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("dependents", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }
}
