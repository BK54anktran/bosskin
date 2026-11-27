package com.bosskin.service.report;
import com.bosskin.entity.excel.ExcelHistory;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.leave.LeaveGrant;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.leave.LeaveType;
import com.bosskin.entity.location.WorkLocation;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.shift.WorkShift;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.leave.LeaveGrantRepository;
import com.bosskin.repository.leave.LeaveRequestRepository;
import com.bosskin.repository.leave.LeaveTypeRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;


import com.bosskin.entity.*;
import com.bosskin.entity.excel.ExcelHistory.HistoryType;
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
import com.bosskin.service.excel.ExcelHistoryHelper;

import static com.bosskin.service.report.ReportExcelKit.*;

/** Báo cáo chấm công, địa điểm làm việc, tăng ca và nghỉ phép. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AttendanceReportService {

    private final EmployeeRepository       employeeRepo;
    private final AttendanceRepository     attendanceRepo;
    private final LeaveGrantRepository     leaveGrantRepo;
    private final LeaveTypeRepository      leaveTypeRepo;
    private final LeaveRequestRepository   leaveRequestRepo;
    private final ExcelHistoryHelper       historyHelper;
    private final ShiftAssignmentRepository shiftAssignmentRepo;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final ExcelI18n excelI18n;
    private String i18n(String key, Locale locale) { return excelI18n.resolve(key, locale); }

    /**
     * Tên sheet: nguyên tháng giữ dạng cũ " MM-yyyy"; khoảng khác ghi " dd.MM-dd.MM". Excel giới hạn 31 ký tự,
     * không chứa / \\ ? * [ ].
     */
    static String sheetName(String base, LocalDate from, LocalDate to) {
        boolean wholeMonth = from.getDayOfMonth() == 1 && from.getYear() == to.getYear()
            && from.getMonth() == to.getMonth() && to.getDayOfMonth() == from.lengthOfMonth();
        String suffix = wholeMonth
            ? String.format(" %02d-%d", from.getMonthValue(), from.getYear())
            : String.format(" %02d.%02d-%02d.%02d", from.getDayOfMonth(), from.getMonthValue(), to.getDayOfMonth(), to.getMonthValue());
        String name = base + suffix;
        return name.length() <= 31 ? name : base.substring(0, Math.max(0, 31 - suffix.length())) + suffix;
    }

    /** Cả một tháng dương lịch (giữ cho nơi gọi cũ). */
    public ResponseEntity<byte[]> reportAttendanceSummary(Long companyId, Long userId,
                                                           int year, int month, Long deptId, Locale locale) {
        LocalDate from = LocalDate.of(year, month, 1);
        return reportAttendanceSummary(companyId, userId, from, from.withDayOfMonth(from.lengthOfMonth()), deptId, locale);
    }

    /** Tổng hợp chấm công theo khoảng ngày bất kỳ (gồm cả hai đầu). */
    public ResponseEntity<byte[]> reportAttendanceSummary(Long companyId, Long userId,
                                                           LocalDate from, LocalDate to, Long deptId, Locale locale) {

        List<Attendance> records = attendanceRepo.findByCompanyAndDateRange(companyId, from, to);

        Map<Long, List<Attendance>> byEmp = records.stream()
            .collect(Collectors.groupingBy(a -> a.getEmployee().getId()));

        // Bỏ người đã nghỉ trước đầu khoảng / chưa vào làm sau cuối khoảng (trừ khi có công trong khoảng)
        List<Employee> employees = employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
            .filter(e -> deptId == null
                || (e.getDepartment() != null && e.getDepartment().getId().equals(deptId)))
            .filter(e -> byEmp.containsKey(e.getId())
                || ((e.getJoinDate() == null || !e.getJoinDate().isAfter(to))
                    && (e.getLeaveDate() == null || !e.getLeaveDate().isBefore(from))))
            .collect(Collectors.toList());

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(sheetName(i18n("excel.report.sheetAttendance", locale), from, to));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);
            XSSFCellStyle moneyInt = moneyIntStyle(wb);

            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.present", locale), i18n("excel.report.absent", locale), i18n("excel.report.late", locale), i18n("excel.report.halfDay", locale), i18n("excel.report.leave", locale),
                i18n("excel.report.dayHours", locale), i18n("excel.report.nightHours", locale), i18n("excel.report.otDayH", locale), i18n("excel.report.otNightH", locale)};
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (Employee e : employees) {
                List<Attendance> atts = byEmp.getOrDefault(e.getId(), List.of());
                long present  = atts.stream().filter(a -> a.getStatus() == Attendance.Status.PRESENT).count();
                long late     = atts.stream().filter(a -> a.getStatus() == Attendance.Status.LATE).count();
                long halfDay  = atts.stream().filter(a -> a.getStatus() == Attendance.Status.HALF_DAY).count();
                long leave    = atts.stream().filter(a -> a.getStatus() == Attendance.Status.LEAVE).count();
                long absent   = atts.stream().filter(a -> a.getStatus() == Attendance.Status.ABSENT).count();
                double dayHrs = atts.stream().mapToDouble(a -> nvl(a.getSnapDayHours())).sum();
                double ngtHrs = atts.stream().mapToDouble(a -> nvl(a.getSnapNightHours())).sum();
                double otDay  = atts.stream().mapToDouble(a -> nvl(a.getSnapDayOt())).sum();
                double otNgt  = atts.stream().mapToDouble(a -> nvl(a.getSnapNightOt())).sum();

                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, (int) present,  num);
                setCell(r, 5, (int) absent,   num);
                setCell(r, 6, (int) late,     num);
                setCell(r, 7, (int) halfDay,  num);
                setCell(r, 8, (int) leave,    num);
                setCellD(r, 9,  round2(dayHrs), money, moneyInt);
                setCellD(r, 10, round2(ngtHrs), money, moneyInt);
                setCellD(r, 11, round2(otDay),  money, moneyInt);
                setCellD(r, 12, round2(otNgt),  money, moneyInt);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(3, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "attendance_summary",
                "attendance-summary.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("attendance-summary", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /**
     * Phân ca theo địa điểm trong khoảng ngày: sheet tổng hợp theo địa điểm (số nhân viên, số ca, giờ kế hoạch, giờ thực tế
     * đã chấm công) + sheet chi tiết từng ca. Lọc theo phòng ban và / hoặc một địa điểm; phân ca chưa gắn địa điểm gộp thành
     * một dòng riêng để thấy còn thiếu.
     */
    public ResponseEntity<byte[]> reportWorkLocations(Long companyId, Long userId, LocalDate from, LocalDate to,
                                                       Long deptId, Long locationId, Locale locale) {
        List<ShiftAssignment> assignments = shiftAssignmentRepo.findForLocationReport(companyId, from, to).stream()
            .filter(a -> deptId == null || (a.getEmployee().getDepartment() != null
                && a.getEmployee().getDepartment().getId().equals(deptId)))
            .filter(a -> locationId == null
                || (a.getWorkLocation() != null && a.getWorkLocation().getId().equals(locationId)))
            .collect(Collectors.toList());

        Map<Long, Attendance> attendanceByAssignment = new HashMap<>();
        for (Attendance att : attendanceRepo.findByCompanyAndDateRange(companyId, from, to)) {
            if (att.getShiftAssignment() != null) attendanceByAssignment.put(att.getShiftAssignment().getId(), att);
        }

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);
            XSSFCellStyle moneyInt = moneyIntStyle(wb);

            // ── Sheet 1: tổng hợp theo địa điểm
            XSSFSheet sum = wb.createSheet(i18n("excel.report.sheetWorkLocation", locale));
            String[] sumHeaders = {i18n("excel.report.no", locale), i18n("excel.report.locationCode", locale),
                i18n("excel.report.locationName", locale), i18n("excel.report.locationType", locale),
                i18n("excel.report.headcount", locale), i18n("excel.report.shiftCount", locale),
                i18n("excel.report.plannedHours", locale), i18n("excel.report.actualHours", locale)};
            writeHeader(sum, hdr, sumHeaders);

            Map<Long, List<ShiftAssignment>> byLocation = new LinkedHashMap<>();
            for (ShiftAssignment a : assignments) {
                byLocation.computeIfAbsent(a.getWorkLocation() != null ? a.getWorkLocation().getId() : -1L,
                    k -> new ArrayList<>()).add(a);
            }
            List<Long> order = byLocation.keySet().stream()
                .sorted(Comparator.comparing((Long k) -> k == -1L)
                    .thenComparing(k -> k == -1L ? "" : byLocation.get(k).get(0).getWorkLocation().getName()))
                .toList();
            int row = 1;
            for (Long key : order) {
                List<ShiftAssignment> list = byLocation.get(key);
                WorkLocation loc = key == -1L ? null : list.get(0).getWorkLocation();
                long people = list.stream().map(a -> a.getEmployee().getId()).distinct().count();
                double planned = list.stream().mapToDouble(a -> plannedHours(a)).sum();
                double actual = list.stream().mapToDouble(a -> {
                    Attendance att = attendanceByAssignment.get(a.getId());
                    return att != null ? nvl(att.getSnapActualHours()) : 0.0;
                }).sum();
                Row r = sum.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, loc != null ? java.util.Objects.toString(loc.displayCode(), "") : "", data);
                setCell(r, 2, loc != null ? loc.getName() : i18n("excel.report.noLocation", locale), data);
                setCell(r, 3, loc != null ? i18n("excel.enum.locationType." + loc.getType().name(), locale) : "", data);
                setCell(r, 4, (int) people, num);
                setCell(r, 5, list.size(), num);
                setCellD(r, 6, round2(planned), money, moneyInt);
                setCellD(r, 7, round2(actual), money, moneyInt);
            }
            autoSizeColumns(sum, sumHeaders.length);
            sum.createFreezePane(0, 1);

            // ── Sheet 2: chi tiết từng ca
            XSSFSheet det = wb.createSheet(i18n("excel.report.sheetWorkLocationDetail", locale));
            String[] detHeaders = {i18n("excel.report.date", locale), i18n("excel.report.employeeCode", locale),
                i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.locationCode", locale), i18n("excel.report.locationName", locale),
                i18n("excel.report.shift", locale), i18n("excel.report.shiftStart", locale),
                i18n("excel.report.shiftEnd", locale), i18n("excel.report.plannedHours", locale),
                i18n("excel.report.actualHours", locale), i18n("excel.report.status", locale)};
            writeHeader(det, hdr, detHeaders);
            int dr = 1;
            for (ShiftAssignment a : assignments) {
                Attendance att = attendanceByAssignment.get(a.getId());
                WorkShift shift = a.getShift();
                String shiftName = shift != null ? shift.getName() : a.getSnapshotName() != null ? a.getSnapshotName() : "";
                Row r = det.createRow(dr++);
                setCell(r, 0, a.getWorkDate().format(DATE_FMT), data);
                setCell(r, 1, a.getEmployee().getEmployeeCode(), data);
                setCell(r, 2, a.getEmployee().getFullName(), data);
                setCell(r, 3, a.getEmployee().getDepartment() != null ? a.getEmployee().getDepartment().getName() : "", data);
                setCell(r, 4, a.getWorkLocation() != null ? java.util.Objects.toString(a.getWorkLocation().displayCode(), "") : "", data);
                setCell(r, 5, a.getWorkLocation() != null ? a.getWorkLocation().getName() : "", data);
                setCell(r, 6, shiftName, data);
                setCell(r, 7, a.effectiveStartTime() != null ? a.effectiveStartTime().toString() : "", data);
                setCell(r, 8, a.effectiveEndTime() != null ? a.effectiveEndTime().toString() : "", data);
                setCellD(r, 9, round2(plannedHours(a)), money, moneyInt);
                setCellD(r, 10, att != null ? round2(nvl(att.getSnapActualHours())) : 0.0, money, moneyInt);
                setCell(r, 11, att != null ? i18n("excel.enum.attStatus." + att.getStatus().name(), locale) : "", data);
            }
            autoSizeColumns(det, detHeaders.length);
            det.createFreezePane(3, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "work_locations",
                "work-locations.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("work-locations", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    /** Giờ làm theo kế hoạch của một phân ca (ca qua đêm cộng 24 giờ, trừ giờ nghỉ giữa ca; ca linh hoạt = số giờ phải làm). */
    private static double plannedHours(ShiftAssignment a) {
        Integer flexible = a.flexibleRequiredMinutes();
        if (flexible != null) return flexible / 60.0;
        java.time.LocalTime s = a.effectiveStartTime(), e = a.effectiveEndTime();
        if (s == null || e == null) return 0.0;
        int minutes = e.toSecondOfDay() / 60 - s.toSecondOfDay() / 60;
        if (minutes <= 0) minutes += 1440;
        java.time.LocalTime bs = a.effectiveBreakStart(), be = a.effectiveBreakEnd();
        if (bs != null && be != null) {
            int b = be.toSecondOfDay() / 60 - bs.toSecondOfDay() / 60;
            if (b < 0) b += 1440;
            minutes -= b;
        }
        return Math.max(minutes, 0) / 60.0;
    }

    /** Cả một tháng dương lịch (giữ cho nơi gọi cũ). */
    public ResponseEntity<byte[]> reportOvertimeSummary(Long companyId, Long userId,
                                                         int year, int month, Long deptId, Locale locale) {
        LocalDate from = LocalDate.of(year, month, 1);
        return reportOvertimeSummary(companyId, userId, from, from.withDayOfMonth(from.lengthOfMonth()), deptId, locale);
    }

    /** Tổng hợp tăng ca theo khoảng ngày bất kỳ (gồm cả hai đầu). */
    public ResponseEntity<byte[]> reportOvertimeSummary(Long companyId, Long userId,
                                                         LocalDate from, LocalDate to, Long deptId, Locale locale) {

        List<Attendance> records = attendanceRepo.findByCompanyAndDateRange(companyId, from, to)
            .stream()
            .filter(a -> nvl(a.getSnapDayOt()) > 0 || nvl(a.getSnapNightOt()) > 0)
            .collect(Collectors.toList());

        Map<Long, List<Attendance>> byEmp = records.stream()
            .collect(Collectors.groupingBy(a -> a.getEmployee().getId()));

        List<Employee> employees = deptId != null
            ? employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
                .filter(e -> e.getDepartment() != null && e.getDepartment().getId().equals(deptId))
                .collect(Collectors.toList())
            : employeeRepo.findAllByCompanyIdFetchDepartment(companyId);

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(sheetName(i18n("excel.report.sheetOt", locale), from, to));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);
            XSSFCellStyle moneyInt = moneyIntStyle(wb);

            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.otDays", locale), i18n("excel.report.otDayHours", locale), i18n("excel.report.otNightHours", locale), i18n("excel.report.totalOt", locale)};
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (Employee e : employees) {
                List<Attendance> atts = byEmp.getOrDefault(e.getId(), List.of());
                if (atts.isEmpty()) continue;
                double otDay  = atts.stream().mapToDouble(a -> nvl(a.getSnapDayOt())).sum();
                double otNgt  = atts.stream().mapToDouble(a -> nvl(a.getSnapNightOt())).sum();
                long otDays   = atts.stream().filter(a -> nvl(a.getSnapDayOt()) > 0 || nvl(a.getSnapNightOt()) > 0).count();

                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, (int) otDays, num);
                setCellD(r, 5, round2(otDay),          money, moneyInt);
                setCellD(r, 6, round2(otNgt),          money, moneyInt);
                setCellD(r, 7, round2(otDay + otNgt),  money, moneyInt);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(3, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "overtime_summary",
                "overtime-summary.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("overtime-summary", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    public ResponseEntity<byte[]> reportLeaveBalance(Long companyId, Long userId, Long deptId, Locale locale) {
        List<LeaveGrant> grants = leaveGrantRepo.findForCompany(companyId, null, null);
        List<LeaveType> types = leaveTypeRepo.findByCompanyIdAndDeletedFalseOrderByNameAsc(companyId);

        List<Employee> employees = deptId != null
            ? employeeRepo.findAllByCompanyIdFetchDepartment(companyId).stream()
                .filter(e -> e.getDepartment() != null && e.getDepartment().getId().equals(deptId))
                .collect(Collectors.toList())
            : employeeRepo.findAllByCompanyIdFetchDepartment(companyId);

        Map<Long, Map<Long, BigDecimal>> remainingByEmpAndType = new HashMap<>();
        for (LeaveGrant g : grants) {
            if (g.getEmployee() == null || g.getLeaveType() == null) continue;
            Long eid = g.getEmployee().getId();
            Long tid = g.getLeaveType().getId();
            BigDecimal remaining = (g.getGrantDays() != null ? g.getGrantDays() : BigDecimal.ZERO)
                .subtract(g.getUsedDays());
            remainingByEmpAndType.computeIfAbsent(eid, k -> new HashMap<>())
                .merge(tid, remaining, BigDecimal::add);
        }

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetLeaveBalance", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);

            // Header: Emp Code | Name | Dept | [LeaveType1] | [LeaveType2] | ...
            String[] baseHdrs = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale)};
            Row hRow = sheet.createRow(0);
            hRow.setHeight((short) 500);
            for (int i = 0; i < baseHdrs.length; i++) {
                Cell c = hRow.createCell(i);
                c.setCellValue(baseHdrs[i]);
                c.setCellStyle(hdr);
            }
            for (int i = 0; i < types.size(); i++) {
                Cell c = hRow.createCell(baseHdrs.length + i);
                c.setCellValue(types.get(i).getName() + " (days)");
                c.setCellStyle(hdr);
            }

            int row = 1;
            for (Employee e : employees) {
                Row r = sheet.createRow(row++);
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e.getEmployeeCode(), data);
                setCell(r, 2, e.getFullName(), data);
                setCell(r, 3, e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                Map<Long, BigDecimal> empRemaining = remainingByEmpAndType.getOrDefault(e.getId(), Map.of());
                for (int i = 0; i < types.size(); i++) {
                    BigDecimal val = empRemaining.getOrDefault(types.get(i).getId(), BigDecimal.ZERO);
                    setCellBD(r, baseHdrs.length + i, val, money);
                }
            }
            autoSizeColumns(sheet, baseHdrs.length + types.size());
            sheet.createFreezePane(3, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "leave_balance",
                "leave-balance.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("leave-balance", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }

    public ResponseEntity<byte[]> reportLeaveUsage(Long companyId, Long userId,
                                                    LocalDate from, LocalDate to, Long deptId, Locale locale) {
        List<LeaveRequest> requests = leaveRequestRepo
            .findByCompanyAndStatus(companyId, null).stream()
            .filter(lr -> !lr.getFromDate().isAfter(to) && !lr.getToDate().isBefore(from))
            .filter(lr -> deptId == null
                || (lr.getEmployee().getDepartment() != null
                    && lr.getEmployee().getDepartment().getId().equals(deptId)))
            .sorted(Comparator.comparing(LeaveRequest::getFromDate))
            .collect(Collectors.toList());

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet(i18n("excel.report.sheetLeaveUsage", locale));
            XSSFCellStyle hdr = headerStyle(wb);
            XSSFCellStyle data = dataStyle(wb);
            XSSFCellStyle num = numStyle(wb);
            XSSFCellStyle money = moneyStyle(wb);

            String[] headers = {i18n("excel.report.no", locale), i18n("excel.report.employeeCode", locale), i18n("excel.report.fullName", locale), i18n("excel.report.department", locale),
                i18n("excel.report.leaveType", locale), i18n("excel.report.from", locale), i18n("excel.report.to", locale), i18n("excel.report.days", locale), i18n("excel.report.status", locale), i18n("excel.report.reason", locale)};
            writeHeader(sheet, hdr, headers);

            int row = 1;
            for (LeaveRequest lr : requests) {
                Row r = sheet.createRow(row++);
                Employee e = lr.getEmployee();
                setCell(r, 0, row - 1, num);
                setCell(r, 1, e != null ? e.getEmployeeCode() : "", data);
                setCell(r, 2, e != null ? e.getFullName() : "", data);
                setCell(r, 3, e != null && e.getDepartment() != null ? e.getDepartment().getName() : "", data);
                setCell(r, 4, lr.getLeaveType() != null ? lr.getLeaveType().getName() : "", data);
                setCell(r, 5, lr.getFromDate() != null ? lr.getFromDate().format(DATE_FMT) : "", data);
                setCell(r, 6, lr.getToDate() != null ? lr.getToDate().format(DATE_FMT) : "", data);
                setCellBD(r, 7, lr.getRequestedAmount(), money);
                setCell(r, 8, lr.getStatus() != null ? lr.getStatus().name() : "", data);
                setCell(r, 9, lr.getReason() != null ? lr.getReason() : "", data);
            }
            autoSizeColumns(sheet, headers.length);
            sheet.createFreezePane(3, 1);

            byte[] bytes = toBytes(wb);
            historyHelper.save(companyId, userId, HistoryType.REPORT, "leave_usage",
                "leave-usage.xlsx", bytes, null, null, null);
            return ExcelUtils.buildFileResponse("leave-usage", bytes);
        } catch (IOException e) {
            throw new RuntimeException("error.excel.export_failed", e);
        }
    }
}
