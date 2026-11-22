package com.bosskin.demo;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.company.Position;
import com.bosskin.entity.account.User;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.employee.EmployeeDependent;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.leave.LeaveType;
import com.bosskin.entity.payroll.SalaryFormula;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.company.PositionRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.payroll.SalaryFormulaRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;


import com.bosskin.core.DemoDataProvider;
import com.bosskin.core.DemoSeedContext;
import com.bosskin.core.PasswordPolicy;
import com.bosskin.dto.contract.ContractDTO;
import com.bosskin.dto.employee.DependentDTO;
import com.bosskin.dto.company.DepartmentDTO;
import com.bosskin.dto.employee.EmployeeDTO;
import com.bosskin.dto.leave.LeaveDTO;
import com.bosskin.dto.shift.ShiftDTO;
import com.bosskin.entity.*;
import com.bosskin.service.contract.ContractService;
import com.bosskin.service.employee.DependentService;
import com.bosskin.service.company.DepartmentService;
import com.bosskin.service.employee.EmployeeService;
import com.bosskin.service.employee.JobHistoryService;
import com.bosskin.service.leave.LeaveService;
import com.bosskin.service.leave.LeaveTypeService;
import com.bosskin.service.payroll.PayrollService;
import com.bosskin.service.shift.WorkShiftService;
import com.bosskin.service.attendance.AttendanceApprovalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Dữ liệu mẫu của nhân sự (giai đoạn 1): phòng ban, chức vụ, bậc lương, ca làm, loại phép (danh mục) + nhân viên và phân ca (dòng gốc).
 * Mọi mã danh mục có tiền tố {@code M_} để không trùng mã khách tự tạo; nhân viên mẫu có mã {@code <MÃ CÔNG TY>M001…}
 * (không lấy từ bộ đếm) và tài khoản BỊ KHOÁ với mật khẩu ngẫu nhiên — không ai đăng nhập được bằng tài khoản mẫu.
 */
@Component
@org.springframework.core.annotation.Order(10)
@RequiredArgsConstructor
@Slf4j
public class HrmDemoDataProvider implements DemoDataProvider {
    private static final String PREFIX = "M_";

    private final PlatformTransactionManager txm;
    private final JdbcTemplate jdbc;
    private final DepartmentService departmentService;
    private final PositionRepository positionRepository;
    private final SalaryGradeRepository salaryGradeRepository;
    private final CompanyRepository companyRepository;
    private final WorkShiftService workShiftService;
    private final EmployeeService employeeService;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final JobHistoryService jobHistoryService;
    private final LeaveService leaveService;
    private final LeaveTypeService types;
    private final ContractService contractService;
    private final DependentService dependentService;
    private final PayrollService payrollService;
    private final SalaryFormulaRepository salaryFormulaRepository;
    private final AttendanceRepository attendanceRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final AttendanceApprovalService attendanceApproval;

    @Override public String module() { return "HRM"; }

    /** Danh mục còn được dữ liệu khác dùng qua cột số KHÔNG có khoá ngoại: phạm vi phòng ban của vai trò / tài khoản, ca trong mẫu xoay ca. */
    @Override
    public boolean inUse(String table, long id) {
        if ("departments".equals(table)) {
            Integer n = jdbc.queryForObject("SELECT (SELECT COUNT(*) FROM role_permission_dept_scopes WHERE department_id = ?) + (SELECT COUNT(*) FROM user_permission_dept_scopes WHERE department_id = ?)", Integer.class, id, id);
            return n != null && n > 0;
        }
        if ("work_shifts".equals(table)) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM shift_rotations WHERE pattern REGEXP ?", Integer.class, "(^|[,+])" + id + "($|[,+])");
            return n != null && n > 0;
        }
        return false;
    }

    @Override
    public void seed(DemoSeedContext ctx) {
        boolean vi = !"en".equals(ctx.locale().getLanguage());
        Set<String> off = companyRepository.findById(ctx.companyId()).orElseThrow().disabledFeatureSet();
        TransactionTemplate tx = new TransactionTemplate(txm);

        Map<String, Long> dept = new LinkedHashMap<>();
        Map<String, Long> pos = new LinkedHashMap<>();
        Map<String, Long> grade = new LinkedHashMap<>();
        Map<String, Long> shift = new LinkedHashMap<>();
        List<Long> employeeIds = new ArrayList<>();
        Set<Long> created = new HashSet<>(); // id các dòng danh mục THỰC SỰ tạo lần này (mục đã có thì dùng lại, không tính)

        // 1. danh mục nền: phòng ban, chức vụ, bậc lương
        section(ctx, "base", () -> tx.executeWithoutResult(st -> {
            String[][] d = vi
                ? new String[][]{{"KD", "Kinh doanh"}, {"KT", "Kế toán"}, {"SX", "Sản xuất"}}
                : new String[][]{{"KD", "Sales"}, {"KT", "Accounting"}, {"SX", "Production"}};
            for (String[] x : d) {
                Long had = idByCode("departments", ctx, PREFIX + x[0]);
                if (had != null) { dept.put(x[0], had); ctx.skip("departments " + PREFIX + x[0], "exists"); continue; }
                DepartmentDTO.CreateRequest r = new DepartmentDTO.CreateRequest();
                r.setCode(PREFIX + x[0]);
                r.setName(x[1]);
                Long id = departmentService.create(ctx.companyId(), r).getId();
                dept.put(x[0], id);
                created.add(id);
                ctx.mark("departments", id, DemoSeedContext.CATALOG);
            }
            Company company = companyRepository.getReferenceById(ctx.companyId());
            String[][] p = vi
                ? new String[][]{{"TP", "Trưởng phòng"}, {"NV", "Nhân viên"}}
                : new String[][]{{"TP", "Manager"}, {"NV", "Staff"}};
            for (String[] x : p) {
                Long had = idByCode("positions", ctx, PREFIX + x[0]);
                if (had != null) { pos.put(x[0], had); ctx.skip("positions " + PREFIX + x[0], "exists"); continue; }
                Position e = positionRepository.save(Position.builder().company(company).code(PREFIX + x[0]).name(x[1]).build());
                pos.put(x[0], e.getId());
                created.add(e.getId());
                ctx.mark("positions", e.getId(), DemoSeedContext.CATALOG);
            }
            Object[][] g = vi
                ? new Object[][]{{"NGAY", "Lương ngày", SalaryGrade.PayType.DAILY, 300_000}, {"THANG", "Lương tháng", SalaryGrade.PayType.MONTHLY, 9_000_000}, {"SP", "Lương sản phẩm", SalaryGrade.PayType.PIECE, 0}}
                : new Object[][]{{"NGAY", "Daily wage", SalaryGrade.PayType.DAILY, 300_000}, {"THANG", "Monthly salary", SalaryGrade.PayType.MONTHLY, 9_000_000}, {"SP", "Piece rate", SalaryGrade.PayType.PIECE, 0}};
            for (Object[] x : g) {
                Long had = idByCode("salary_grades", ctx, PREFIX + x[0]);
                if (had != null) { grade.put((String) x[0], had); ctx.skip("salary_grades " + PREFIX + x[0], "exists"); continue; }
                SalaryGrade e = salaryGradeRepository.save(SalaryGrade.builder().company(company).code(PREFIX + x[0]).name((String) x[1])
                    .payType((SalaryGrade.PayType) x[2]).baseRate(BigDecimal.valueOf(((Number) x[3]).longValue())).build());
                grade.put((String) x[0], e.getId());
                created.add(e.getId());
                ctx.mark("salary_grades", e.getId(), DemoSeedContext.CATALOG);
            }
            ctx.count("departments", (int) dept.values().stream().filter(created::contains).count());
            ctx.count("positions", (int) pos.values().stream().filter(created::contains).count());
            ctx.count("salaryGrades", (int) grade.values().stream().filter(created::contains).count());
        }));
        if (dept.isEmpty()) { ctx.skip("HRM", "base_failed"); return; }

        // 2. ca làm (không gắn phòng ban: dùng được ở mọi phòng ban, nên xoá được mà không phải gỡ liên kết)
        if (off.contains("SHIFT_BASIC")) ctx.skip("shifts", "feature_off");
        else section(ctx, "shifts", () -> tx.executeWithoutResult(st -> {
            Object[][] s = vi
                ? new Object[][]{{"HC", "Ca hành chính", "08:00", "17:00", "12:00", "13:00", "#1976D2"},
                                 {"SANG", "Ca sáng", "06:00", "14:00", "10:00", "10:30", "#43A047"},
                                 {"CHIEU", "Ca chiều", "14:00", "22:00", "18:00", "18:30", "#F57C00"}}
                : new Object[][]{{"HC", "Office hours", "08:00", "17:00", "12:00", "13:00", "#1976D2"},
                                 {"SANG", "Morning shift", "06:00", "14:00", "10:00", "10:30", "#43A047"},
                                 {"CHIEU", "Afternoon shift", "14:00", "22:00", "18:00", "18:30", "#F57C00"}};
            for (Object[] x : s) {
                Long had = idByCode("work_shifts", ctx, PREFIX + x[0]);
                if (had != null) { shift.put((String) x[0], had); ctx.skip("work_shifts " + PREFIX + x[0], "exists"); continue; }
                ShiftDTO.ShiftRequest r = new ShiftDTO.ShiftRequest();
                r.setCode(PREFIX + x[0]);
                r.setName((String) x[1]);
                r.setStartTime(LocalTime.parse((String) x[2]));
                r.setEndTime(LocalTime.parse((String) x[3]));
                r.setBreakStart(LocalTime.parse((String) x[4]));
                r.setBreakEnd(LocalTime.parse((String) x[5]));
                r.setColor((String) x[6]);
                Long id = workShiftService.createShift(ctx.companyId(), r).getId();
                shift.put((String) x[0], id);
                created.add(id);
                ctx.mark("work_shifts", id, DemoSeedContext.CATALOG);
            }
            ctx.count("shifts", (int) shift.values().stream().filter(created::contains).count());
        }));

        // 3. loại phép
        if (off.contains("LEAVE_BASIC")) ctx.skip("leaveTypes", "feature_off");
        else section(ctx, "leaveTypes", () -> tx.executeWithoutResult(st -> {
            Object[][] t = vi
                ? new Object[][]{{"PN", "Phép năm", true}, {"KL", "Nghỉ không lương", false}}
                : new Object[][]{{"PN", "Annual leave", true}, {"KL", "Unpaid leave", false}};
            for (Object[] x : t) {
                if (idByCode("leave_types", ctx, PREFIX + x[0]) != null) { ctx.skip("leave_types " + PREFIX + x[0], "exists"); continue; }
                LeaveDTO.LeaveTypeUpsert r = new LeaveDTO.LeaveTypeUpsert();
                r.setCode(PREFIX + x[0]);
                r.setName((String) x[1]);
                r.setUnit(LeaveType.Unit.DAY);
                r.setDeductPerDay(BigDecimal.ONE);
                r.setPaid((Boolean) x[2]);
                r.setActive(true);
                Long id = types.createType(ctx.companyId(), r).getId();
                ctx.mark("leave_types", id, DemoSeedContext.CATALOG);
            }
            ctx.count("leaveTypes", t.length);
        }));

        // 4. nhân viên mẫu (dòng gốc OWNER) — tài khoản đi kèm bị khoá, mã không lấy từ bộ đếm
        section(ctx, "employees", () -> {
            Integer before = jdbc.query("SELECT last_seq FROM employee_code_counters WHERE company_id = ?",
                rs -> rs.next() ? rs.getInt(1) : null, ctx.companyId());
            try {
                tx.executeWithoutResult(st -> createEmployees(ctx, vi, dept, pos, grade, employeeIds));
            } finally {
                if (before != null) jdbc.update("UPDATE employee_code_counters SET last_seq = ? WHERE company_id = ?", before, ctx.companyId());
                else jdbc.update("DELETE FROM employee_code_counters WHERE company_id = ?", ctx.companyId());
            }
        });

        // 5. phân ca: từ đầu tháng trước tới 7 ngày tới, ngày làm việc (T2–T6), luân phiên ca theo nhân viên
        if (employeeIds.isEmpty() || shift.isEmpty()) { ctx.skip("shiftAssignments", "no_employees_or_shifts"); return; }
        section(ctx, "shiftAssignments", () -> {
            List<Long> shiftIds = new ArrayList<>(shift.values());
            int made = 0;
            for (int i = 0; i < employeeIds.size(); i++) {
                for (LocalDate d = startOf(ctx); !d.isAfter(ctx.today().plusDays(7)); d = d.plusDays(1)) {
                    if (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
                    ShiftDTO.AssignRequest r = new ShiftDTO.AssignRequest();
                    r.setEmployeeId(employeeIds.get(i));
                    r.setShiftId(i % 4 == 3 ? shiftIds.get(1 + (i / 4) % 2) : shiftIds.get(0));
                    r.setWorkDate(d);
                    try {
                        tx.executeWithoutResult(st -> workShiftService.assign(ctx.companyId(), r, ctx.adminUserId()));
                        made++;
                    } catch (ResponseStatusException e) {
                        // ngày lễ, kỳ khoá…: bỏ ngày đó
                    }
                }
            }
            ctx.count("shiftAssignments", made);
        });

        // 6. công thô (như nhân viên tự chấm) cho các ca đã qua; công cũ hơn 7 ngày được duyệt bằng đúng hàm duyệt hàng loạt của chấm công
        if (off.contains("ATT_SHEET")) { ctx.skip("attendance", "feature_off"); }
        else {
            section(ctx, "attendance", () -> tx.executeWithoutResult(st -> createAttendance(ctx, employeeIds)));
            section(ctx, "attendanceApprove", () -> {
                User admin = userRepository.findById(ctx.adminUserId()).orElseThrow();
                Map<String, Object> body = new HashMap<>();
                body.put("from", startOf(ctx).toString());
                body.put("to", ctx.today().minusDays(8).toString());
                body.put("employeeIds", employeeIds);
                Object res = tx.execute(st -> attendanceApproval.approveBulk(admin, body));
                ctx.count("attendanceApproved", res instanceof Map<?, ?> m && m.get("approved") instanceof Number n ? n.intValue() : 0);
            });
        }

        // 6b. hợp đồng lao động (có phụ cấp; một hợp đồng sắp hết hạn để hiện cảnh báo, một hợp đồng thử việc ở dạng nháp) + người phụ thuộc
        if (employeeIds.isEmpty()) { /* không có nhân viên */ }
        else {
            User adminUser = userRepository.findById(ctx.adminUserId()).orElseThrow();
            if (off.contains("HR_CONTRACT")) ctx.skip("contracts", "feature_off");
            else {
                int made = 0;
                for (int i = 0; i < employeeIds.size(); i++) {
                    final int idx = i;
                    ContractDTO.Upsert r = new ContractDTO.Upsert();
                    r.setEmployeeId(employeeIds.get(i));
                    r.setContractNo(PREFIX + "HD-" + String.format("%03d", i + 1));
                    boolean expiring = i == 1, probation = i == 7;
                    r.setContractType(expiring ? "FIXED_TERM" : probation ? "PROBATION" : "INDEFINITE");
                    r.setStatus(probation ? "DRAFT" : "ACTIVE");
                    r.setSignDate(ctx.today().minusDays(210L + i * 10L));
                    r.setStartDate(ctx.today().minusDays(200L + (i + 1) * 10L));
                    if (expiring) r.setEndDate(ctx.today().plusDays(20));
                    if (probation) r.setEndDate(ctx.today().plusDays(45));
                    r.setBaseSalary(BigDecimal.valueOf(i >= 6 ? 7_800_000 : 9_000_000));
                    r.setPositionTitle(i % 3 == 0 ? (vi ? "Trưởng phòng" : "Manager") : (vi ? "Nhân viên" : "Staff"));
                    ContractDTO.Allowance al = new ContractDTO.Allowance();
                    al.setCode("AN_TRUA");
                    al.setName(vi ? "Phụ cấp ăn trưa" : "Lunch allowance");
                    al.setAmount(BigDecimal.valueOf(730_000));
                    al.setInsurable(false);
                    al.setTaxable(false);
                    r.setAllowances(List.of(al));
                    try {
                        tx.executeWithoutResult(st -> contractService.create(ctx.companyId(), adminUser, r));
                        made++;
                    } catch (RuntimeException e) {
                        log.warn("Dữ liệu mẫu: hợp đồng {} lỗi: {}", idx, e.getClass().getSimpleName() + (e instanceof ResponseStatusException rs ? " " + rs.getReason() : ""));
                        ctx.skip("contract", "error");
                    }
                }
                ctx.count("contracts", made);
            }
            // người phụ thuộc: hai con của nhân viên đầu tiên, mẹ của nhân viên thứ tư
            int deps = 0;
            Object[][] dp = {
                {employeeIds.get(0), vi ? "Nguyễn Gia Bảo" : "Leo Nguyen", EmployeeDependent.Relationship.CHILD, 2018},
                {employeeIds.get(0), vi ? "Nguyễn Bảo Châu" : "Mia Nguyen", EmployeeDependent.Relationship.CHILD, 2021},
                {employeeIds.size() > 3 ? employeeIds.get(3) : employeeIds.get(0), vi ? "Phạm Thị Lan" : "Lan Pham", EmployeeDependent.Relationship.PARENT, 1958}};
            for (Object[] x : dp) {
                DependentDTO.Upsert r = new DependentDTO.Upsert();
                r.setEmployeeId((Long) x[0]);
                r.setFullName((String) x[1]);
                r.setRelationship((EmployeeDependent.Relationship) x[2]);
                r.setDateOfBirth(LocalDate.of((Integer) x[3], 5, 12));
                r.setDeductionFrom(ctx.today().minusMonths(6).withDayOfMonth(1));
                r.setRegistrationStatus(EmployeeDependent.RegistrationStatus.REGISTERED);
                try {
                    tx.executeWithoutResult(st -> dependentService.create(ctx.companyId(), ctx.adminUserId(), r));
                    deps++;
                } catch (RuntimeException e) {
                    log.warn("Dữ liệu mẫu: người phụ thuộc lỗi {}", e.getClass().getSimpleName() + (e instanceof ResponseStatusException rs ? " " + rs.getReason() : ""));
                    ctx.skip("dependent", "error");
                }
            }
            ctx.count("dependents", deps);
        }

        // 6c. công thức lương cho hai bậc mẫu + phiếu lương NHÁP của tháng trước (tính từ công đã duyệt + hợp đồng)
        if (off.contains("PAY_BASIC") || off.contains("PAY_FORMULA") || grade.isEmpty() || employeeIds.isEmpty()) ctx.skip("payroll", "feature_off_or_missing");
        else section(ctx, "payroll", () -> {
            tx.executeWithoutResult(st -> {
                for (Map.Entry<String, Long> g : grade.entrySet()) {
                    if (!created.contains(g.getValue())) continue; // bậc đã có của khách: không gắn công thức
                    boolean monthly = "THANG".equals(g.getKey()), piece = "SP".equals(g.getKey());
                    SalaryFormula f = salaryFormulaRepository.save(SalaryFormula.builder()
                        .salaryGrade(salaryGradeRepository.getReferenceById(g.getValue()))
                        .name(monthly ? (vi ? "Lương tháng (mẫu)" : "Monthly salary (sample)") : piece ? (vi ? "Lương sản phẩm (mẫu)" : "Piece rate (sample)") : (vi ? "Lương ngày (mẫu)" : "Daily wage (sample)"))
                        .effectiveDate(ctx.today().minusDays(300))
                        .expressionGross(monthly ? "ROUND(CONTRACT_SALARY / STANDARD_WORK_DAYS * (PRESENT_DAYS + PAID_LEAVE_DAYS))"
                                                 : piece ? "ROUND(PIECE_PAY)" : "ROUND(BASE_RATE * (PRESENT_DAYS + PAID_LEAVE_DAYS))")
                        .expressionNet("GROSS - TOTAL_INSURANCE - PIT")
                        .build());
                    ctx.mark("salary_formulas", f.getId(), DemoSeedContext.CATALOG);
                }
            });
            int made = 0;
            for (Long emp : employeeIds.subList(0, Math.max(0, employeeIds.size() - 1))) { // nhân viên cuối là lương sản phẩm: phiếu của họ do công thức sản phẩm tạo sau
                try {
                    tx.executeWithoutResult(st -> payrollService.generatePayroll(emp, startOf(ctx).getYear(), startOf(ctx).getMonthValue()));
                    made++;
                } catch (RuntimeException e) {
                    log.warn("Dữ liệu mẫu: phiếu lương lỗi {}", e.getClass().getSimpleName() + (e instanceof ResponseStatusException rs ? " " + rs.getReason() : ""));
                    ctx.skip("payroll", "error");
                    break;
                }
            }
            ctx.count("payrolls", made);
        });

        // 7. số dư phép + đơn nghỉ (đã duyệt, chờ duyệt, bị từ chối)
        Long annual = idByCode("leave_types", ctx, PREFIX + "PN");
        if (off.contains("LEAVE_BASIC") || annual == null || employeeIds.size() < 4) { ctx.skip("leave", "feature_off_or_missing"); return; }
        User admin = userRepository.findById(ctx.adminUserId()).orElseThrow();
        int grants = 0;
        for (Long emp : employeeIds) {
            LeaveDTO.ManualGrantRequest g = new LeaveDTO.ManualGrantRequest();
            g.setEmployeeId(emp);
            g.setLeaveTypeId(annual);
            g.setGrantDays(BigDecimal.valueOf(12));
            g.setGrantedAt(ctx.today().minusDays(180));
            g.setNote(vi ? "Phép năm (dữ liệu mẫu)" : "Annual leave (sample data)");
            try { tx.executeWithoutResult(st -> leaveService.createManualGrant(admin, g)); grants++; }
            catch (RuntimeException e) { ctx.skip("leaveGrant", "error"); break; }
        }
        ctx.count("leaveGrants", grants);
        int requests = 0;
        Object[][] plan = {
            {employeeIds.get(1), weekday(ctx.today(), -3), "approve", vi ? "Việc gia đình" : "Family matter"},
            {employeeIds.get(2), weekday(ctx.today(), 5), "pending", vi ? "Đi khám sức khoẻ" : "Medical check-up"},
            {employeeIds.get(4), weekday(ctx.today(), -2), "reject", vi ? "Nghỉ cá nhân" : "Personal leave"},
            {employeeIds.get(6), weekday(ctx.today(), 6), "pending", vi ? "Du lịch" : "Travel"}};
        for (Object[] x : plan) {
            // ngày rơi vào ngày lễ / ngoài lịch ca bị từ chối: thử lùi từng ngày (tối đa 6 lần)
            LocalDate day = (LocalDate) x[1];
            boolean done = false;
            for (int attempt = 0; attempt < 6 && !done; attempt++, day = weekday(day, -1)) {
                LeaveDTO.CreateLeaveRequest r = new LeaveDTO.CreateLeaveRequest();
                r.setEmployeeId((Long) x[0]);
                r.setLeaveTypeId(annual);
                r.setMode(LeaveRequest.Mode.DAY_RANGE);
                r.setFromDate(day);
                r.setToDate(day);
                r.setReason((String) x[3]);
                try {
                    Long id = tx.execute(st -> leaveService.createRequest(admin, r).getId());
                    LeaveDTO.ProcessLeaveRequest note = new LeaveDTO.ProcessLeaveRequest();
                    if ("approve".equals(x[2])) tx.executeWithoutResult(st -> leaveService.approveRequest(id, admin, note));
                    else if ("reject".equals(x[2])) {
                        note.setAdminNote(vi ? "Trùng lịch cao điểm" : "Peak period");
                        tx.executeWithoutResult(st -> leaveService.rejectRequest(id, admin, note));
                    }
                    requests++;
                    done = true;
                } catch (RuntimeException e) {
                    log.debug("Dữ liệu mẫu: đơn nghỉ ngày {} lỗi {}", day, e.getClass().getSimpleName() + (e instanceof ResponseStatusException rs ? " " + rs.getReason() : ""));
                }
            }
            if (!done) ctx.skip("leaveRequest", "no_valid_day");
        }
        ctx.count("leaveRequests", requests);
    }

    /** Đầu tháng trước: dữ liệu mẫu phủ cả tháng trước (công đã duyệt, phiếu lương nháp) lẫn tháng này. */
    private static LocalDate startOf(DemoSeedContext ctx) {
        return ctx.today().withDayOfMonth(1).minusMonths(1);
    }

    /** Ngày làm việc (T2–T6) gần {@code from + offset} nhất, đi lùi nếu rơi vào cuối tuần. */
    private static LocalDate weekday(LocalDate from, int offset) {
        LocalDate d = from.plusDays(offset);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.minusDays(1);
        return d;
    }

    /** Công thô cho mọi ca đã qua (chưa duyệt): vào đúng giờ hoặc muộn vài phút, ra đúng giờ hoặc sớm / muộn; một vài ngày không có công (vắng). */
    private void createAttendance(DemoSeedContext ctx, List<Long> employeeIds) {
        int made = 0;
        Set<Long> mine = new HashSet<>(employeeIds);
        for (ShiftAssignment sa : shiftAssignmentRepository.findByCompanyAndDateRange(ctx.companyId(), startOf(ctx), ctx.today().minusDays(1))) {
            if (sa.getEmployee() == null || !mine.contains(sa.getEmployee().getId())) continue;
            Employee emp = sa.getEmployee();
            Long empId = emp.getId();
            {
                if (sa.getShift() == null || sa.getShift().getStartTime() == null || sa.getShift().getEndTime() == null) continue;
                int h = (int) ((empId * 31 + sa.getWorkDate().toEpochDay() * 17) % 100);
                if (h < 6) continue; // vắng
                LocalDate d = sa.getWorkDate();
                LocalDateTime in = d.atTime(sa.getShift().getStartTime()).plusMinutes(h % 12 - 3);
                LocalDateTime start = d.atTime(sa.getShift().getStartTime());
                LocalDateTime end = d.atTime(sa.getShift().getEndTime());
                if (!end.isAfter(start)) end = end.plusDays(1);
                LocalDateTime out = end.plusMinutes((h * 7) % 40 - 10);
                attendanceRepository.save(Attendance.builder().employee(emp).shiftAssignment(sa).date(d)
                    .checkIn(in).checkOut(out).status(h % 12 > 6 ? Attendance.Status.LATE : Attendance.Status.PRESENT).build());
                made++;
            }
        }
        ctx.count("attendance", made);
    }

    private void createEmployees(DemoSeedContext ctx, boolean vi, Map<String, Long> dept, Map<String, Long> pos, Map<String, Long> grade, List<Long> out) {
        String domain = companyRepository.findById(ctx.companyId()).orElseThrow().getDomain();
        String[][] people = vi
            ? new String[][]{
                {"Nguyễn Văn An", "KD", "TP", "THANG"}, {"Trần Thị Bình", "KD", "NV", "THANG"}, {"Lê Hoàng Cường", "KD", "NV", "THANG"},
                {"Phạm Thu Dung", "KT", "TP", "THANG"}, {"Võ Minh Em", "KT", "NV", "THANG"},
                {"Đặng Quốc Phong", "SX", "TP", "THANG"}, {"Bùi Văn Giang", "SX", "NV", "NGAY"}, {"Hoàng Thị Hà", "SX", "NV", "SP"}}
            : new String[][]{
                {"Alex Nguyen", "KD", "TP", "THANG"}, {"Binh Tran", "KD", "NV", "THANG"}, {"Chris Le", "KD", "NV", "THANG"},
                {"Dana Pham", "KT", "TP", "THANG"}, {"Emma Vo", "KT", "NV", "THANG"},
                {"Frank Dang", "SX", "TP", "THANG"}, {"Grace Bui", "SX", "NV", "NGAY"}, {"Helen Hoang", "SX", "NV", "SP"}};
        int n = 0;
        for (String[] p : people) {
            n++;
            String email = "demo.nv" + String.format("%02d", n) + "@" + domain;
            EmployeeDTO.CreateRequest r = new EmployeeDTO.CreateRequest();
            r.setFullName(p[0]);
            r.setEmail(email);
            r.setPassword(PasswordPolicy.generate(16));
            r.setGender(n % 2 == 0 ? Employee.Gender.FEMALE : Employee.Gender.MALE);
            r.setJoinDate(ctx.today().minusDays(200L + n * 10L));
            r.setDepartmentId(dept.get(p[1]));
            r.setPositionId(pos.get(p[2]));
            Long id = employeeService.create(r, ctx.companyId(), ctx.adminUserId()).getId();
            Employee e = employeeRepository.findById(id).orElseThrow();
            e.setEmployeeCode(ctx.companyCode() + "M" + String.format("%03d", n));
            JobHistoryService.Snapshot before = JobHistoryService.Snapshot.of(e);
            e.setSalaryGrade(salaryGradeRepository.getReferenceById(grade.get(p[3])));
            employeeRepository.save(e);
            jobHistoryService.recordIfChanged(e, before, ctx.adminUserId());
            userRepository.findByEmail(email).ifPresent(u -> { u.setEnabled(false); userRepository.save(u); ctx.mark("users", u.getId(), DemoSeedContext.OWNER); });
            ctx.mark("employees", id, DemoSeedContext.OWNER);
            out.add(id);
        }
        // quản lý trực tiếp (hiện ở sơ đồ tổ chức): nhân viên → trưởng phòng của phòng đó
        int[][] boss = {{1, 0}, {2, 0}, {4, 3}, {6, 5}, {7, 5}};
        for (int[] b : boss) {
            if (b[0] >= out.size() || b[1] >= out.size()) continue;
            Employee e = employeeRepository.findById(out.get(b[0])).orElseThrow();
            JobHistoryService.Snapshot before = JobHistoryService.Snapshot.of(e);
            e.setManager(jobHistoryService.resolveManager(e, out.get(b[1]), ctx.companyId()));
            employeeRepository.save(e);
            jobHistoryService.recordIfChanged(e, before, ctx.adminUserId());
        }
        ctx.count("employees", n);
    }

    /** Mã đã có (khách tự tạo hoặc dòng mẫu đã được giữ lại lần xoá trước): dùng lại dòng đó, không tạo trùng, không đánh dấu. */
    private Long idByCode(String table, DemoSeedContext ctx, String code) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM `" + table + "` WHERE company_id = ? AND UPPER(code) = ? AND " + ("work_shifts".equals(table) ? "active = 1" : "deleted = 0") + " ORDER BY id DESC LIMIT 1",
            Long.class, ctx.companyId(), code.toUpperCase());
        return ids.isEmpty() ? null : ids.get(0);
    }

    private void section(DemoSeedContext ctx, String name, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException e) {
            log.warn("Dữ liệu mẫu nhân sự: phần {} lỗi: {}", name, e.getClass().getSimpleName() + (e instanceof ResponseStatusException r ? " " + r.getReason() : ""));
            ctx.skip(name, "error");
        }
    }
}
