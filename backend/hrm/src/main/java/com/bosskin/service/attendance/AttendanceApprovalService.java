package com.bosskin.service.attendance;

import com.bosskin.core.WorkFlagCalculator;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.attendance.AttendanceApproveLeave;
import com.bosskin.entity.attendance.AttendanceRequest;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.account.User;
import com.bosskin.repository.attendance.AttendanceApproveLeaveRepository;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.attendance.AttendanceRequestRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.leave.LeaveRequestRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.service.attendance.AttendanceCalculationService.AttendancePolicy;
import com.bosskin.service.attendance.AttendanceCalculationService.AttendanceRowData;
import com.bosskin.service.attendance.AttendanceCalculationService;
import com.bosskin.service.attendance.AttendanceExcelService;
import com.bosskin.service.company.DeptScopeService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

/** Duyệt / bỏ duyệt công (từng dòng, hàng loạt, bù ô giờ, theo file nhập bảng công). */
@Service
@RequiredArgsConstructor
public class AttendanceApprovalService {

    private final AttendanceRepository attendanceRepository;
    private final AttendanceRequestRepository attendanceRequestRepository;
    private final AttendanceApproveLeaveRepository attendanceApproveLeaveRepository;
    private final EmployeeRepository employeeRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final LeaveRequestRepository leaveRequestV2Repository;
    private final DeptScopeService deptScopeService;
    private final AttendanceExcelService attendanceExcelService;
    private final AttendanceTimesheetImporter timesheetImport;
    private final AttendanceCalculationService calc;
    private final java.time.Clock clock;
    private final org.springframework.transaction.PlatformTransactionManager transactionManager;
    private final com.bosskin.service.attendance.PeriodLockService periodLockService;
    private final com.bosskin.audit.AuditService audit;
    private final AttendanceAccess access;
    private final AttendanceSlots slots;
    private final AttendanceAuditLog auditLog;
    private final AttendanceViewService view;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;
    /** Kết quả bù ô giờ cho một công đã duyệt: số dòng ghi / bỏ qua / có phút không rõ giờ. */
    static final class HourBackfill {
        final boolean dryRun;
        int written, skippedHasHours, skippedZero, withUnknown;
        long unknownMinutes;
        HourBackfill(boolean dryRun) { this.dryRun = dryRun; }
    }

    @Transactional
    public void approve(User user, Map<String, Object> body) {
        approveRow(user, body, true);
    }

    public Map<String, Object> approveBulk(User user, Map<String, Object> body) {
        Long companyId = user.getCompany().getId();
        LocalDate from, to;
        try {
            from = LocalDate.parse(String.valueOf(body.get("from")));
            to = LocalDate.parse(String.valueOf(body.get("to")));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        if (to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 62) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        Long departmentId = body.get("departmentId") instanceof Number n ? n.longValue() : null;
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY) && scope.size() == 1) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        // tuỳ chọn: chỉ duyệt các nhân viên này (bộ sinh dữ liệu mẫu chỉ được duyệt công của nhân viên mẫu)
        Set<Long> onlyEmployees = body.get("employeeIds") instanceof List<?> ids
            ? ids.stream().filter(x -> x instanceof Number).map(x -> ((Number) x).longValue()).collect(java.util.stream.Collectors.toSet()) : null;
        Long selfEmpId = user.getEmployeeId();
        java.util.function.Predicate<Employee> inScope = e -> e.getDepartment() != null
            && (departmentId == null || departmentId.equals(e.getDepartment().getId()))
            && (onlyEmployees == null || onlyEmployees.contains(e.getId()))
            && (scope.isEmpty() || scope.contains(e.getDepartment().getId()))
            && (selfEmpId == null || !selfEmpId.equals(e.getId()));

        LocalDate today = LocalDate.now(clock);
        List<Attendance> atts = attendanceRepository.findByCompanyAndDateRangeAndDept(companyId, from, to, departmentId);
        Map<String, Attendance> attByKey = new java.util.HashMap<>();
        for (Attendance a : atts) {
            Long saId = a.getShiftAssignment() != null ? a.getShiftAssignment().getId() : null;
            attByKey.put(a.getEmployee().getId() + "|" + a.getDate() + "|" + saId, a);
        }
        // Dòng cần duyệt: mỗi phân ca, cộng bản ghi công không gắn ca nhưng có dữ liệu (làm ngày nghỉ)
        record Row(Employee emp, LocalDate date, Map<String, Object> body) {}
        List<Row> rows = new ArrayList<>();
        int alreadyApproved = 0, locked = 0, notEnded = 0, incomplete = 0;
        Map<LocalDate, Boolean> lockCache = new java.util.HashMap<>();
        for (ShiftAssignment sa : shiftAssignmentRepository.findByCompanyAndDateRange(companyId, from, to)) {
            Employee e = sa.getEmployee();
            if (!inScope.test(e)) continue;
            Attendance a = attByKey.remove(e.getId() + "|" + sa.getWorkDate() + "|" + sa.getId());
            if (a != null && a.isApproved()) { alreadyApproved++; continue; }
            if (!sa.getWorkDate().isBefore(today)) { notEnded++; continue; }
            if (a != null && isIncompletePunch(a)) { incomplete++; continue; }
            if (lockCache.computeIfAbsent(sa.getWorkDate(), d -> periodLockService.isLocked(companyId, d))) { locked++; continue; }
            Map<String, Object> b = new java.util.HashMap<>();
            if (a != null) b.put("attendanceId", a.getId());
            else { b.put("employeeId", e.getId()); b.put("date", sa.getWorkDate().toString()); b.put("shiftAssignmentId", sa.getId()); }
            rows.add(new Row(e, sa.getWorkDate(), b));
        }
        for (Attendance a : attByKey.values()) {
            if (!inScope.test(a.getEmployee()) || a.isApproved()) continue;
            boolean hasData = a.getCheckIn() != null || a.getCheckOut() != null
                || a.getOverrideCheckIn() != null || a.getOverrideCheckOut() != null;
            if (!hasData) continue;
            if (!a.getDate().isBefore(today)) { notEnded++; continue; }
            if (isIncompletePunch(a)) { incomplete++; continue; }
            if (lockCache.computeIfAbsent(a.getDate(), d -> periodLockService.isLocked(companyId, d))) { locked++; continue; }
            rows.add(new Row(a.getEmployee(), a.getDate(), Map.of("attendanceId", a.getId())));
        }

        var perRow = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        perRow.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        int approved = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        int failed = 0;
        // Phiên JPA mở suốt request (open-in-view): xoá cache sau mỗi dòng, nếu không mỗi lần flush phải
        // dò toàn bộ hàng nghìn bản ghi đã nạp → chậm dần (đo thử 300 NV × 23 ngày: 7 dòng/giây).
        entityManager.clear();
        // Theo lô 50 dòng / transaction cho nhanh; lô nào lỗi thì chạy lại từng dòng của lô đó
        // để biết dòng nào lỗi và không làm hỏng các dòng còn lại.
        final int chunkSize = 50;
        for (int i = 0; i < rows.size(); i += chunkSize) {
            List<Row> chunk = rows.subList(i, Math.min(rows.size(), i + chunkSize));
            try {
                perRow.executeWithoutResult(st -> {
                    for (Row row : chunk) approveRow(user, row.body(), false, true);
                    entityManager.flush();
                    entityManager.clear();
                });
                approved += chunk.size();
                continue;
            } catch (Exception chunkError) {
                entityManager.clear();
            }
            for (Row row : chunk) {
                try {
                    perRow.executeWithoutResult(st -> {
                        approveRow(user, row.body(), false, true);
                        entityManager.flush();
                        entityManager.clear();
                    });
                    approved++;
                } catch (Exception ex) {
                    entityManager.clear();
                    failed++;
                    if (errors.size() < 50) {
                        String reason = ex instanceof ResponseStatusException rse && rse.getReason() != null
                            ? rse.getReason() : "error.internal";
                        errors.add(Map.of("employeeName", row.emp().getFullName(), "date", row.date().toString(), "reason", reason));
                    }
                }
            }
        }
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("total", rows.size() + alreadyApproved + locked + notEnded + incomplete);
        result.put("approved", approved);
        result.put("alreadyApproved", alreadyApproved);
        result.put("locked", locked);
        result.put("notEnded", notEnded);
        result.put("incomplete", incomplete);
        result.put("failed", failed);
        result.put("errors", errors);
        audit.log("ATTENDANCE_BULK_APPROVE").entity("DEPARTMENT", departmentId)
            .summary(from + " → " + to + " · " + approved + "/" + rows.size())
            .detail(com.bosskin.audit.AuditService.map("from", from, "to", to, "departmentId", departmentId,
                "approved", approved, "failed", failed, "alreadyApproved", alreadyApproved, "locked", locked,
                "notEnded", notEnded, "incomplete", incomplete))
            .save();
        return result;
    }

    public Map<String, Object> backfillHourMinutes(User user, Map<String, Object> body) {
        Long companyId = user.getCompany().getId();
        LocalDate from, to;
        try {
            from = LocalDate.parse(String.valueOf(body.get("from")));
            to = LocalDate.parse(String.valueOf(body.get("to")));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        if (to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 365) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        boolean dryRun = Boolean.TRUE.equals(body.get("dryRun"));
        Long departmentId = body.get("departmentId") instanceof Number n ? n.longValue() : null;
        Set<Long> scope = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        if (scope.contains(DeptScopeService.SCOPE_SELF_ONLY) && scope.size() == 1) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        List<Long> ids = new ArrayList<>();
        for (Attendance a : attendanceRepository.findByCompanyAndDateRangeAndDept(companyId, from, to, departmentId)) {
            Employee e = a.getEmployee();
            if (!a.isApproved() || e.getDepartment() == null) continue;
            if (!scope.isEmpty() && !scope.contains(e.getDepartment().getId())) continue;
            ids.add(a.getId());
        }
        HourBackfill hb = new HourBackfill(dryRun);
        var perChunk = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        perChunk.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        entityManager.clear();
        int failed = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        final int chunkSize = 100;
        for (int i = 0; i < ids.size(); i += chunkSize) {
            List<Long> chunk = ids.subList(i, Math.min(ids.size(), i + chunkSize));
            HourBackfill local = new HourBackfill(dryRun);
            try {
                perChunk.executeWithoutResult(st -> {
                    for (Long id : chunk) approveRow(user, Map.of("attendanceId", id), false, true, local);
                    entityManager.flush();
                    entityManager.clear();
                });
                hb.written += local.written; hb.skippedHasHours += local.skippedHasHours; hb.skippedZero += local.skippedZero;
                hb.withUnknown += local.withUnknown; hb.unknownMinutes += local.unknownMinutes;
            } catch (Exception chunkError) {
                entityManager.clear();
                failed += chunk.size();
                if (errors.size() < 20) {
                    String reason = chunkError instanceof ResponseStatusException rse && rse.getReason() != null ? rse.getReason() : "error.internal";
                    errors.add(Map.of("firstId", chunk.get(0), "size", chunk.size(), "reason", reason));
                }
            }
        }
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("dryRun", dryRun);
        result.put("approvedRows", ids.size());
        result.put("written", hb.written);
        result.put("alreadyHasHours", hb.skippedHasHours);
        result.put("noHours", hb.skippedZero);
        result.put("withUnknownMinutes", hb.withUnknown);
        result.put("unknownMinutes", hb.unknownMinutes);
        result.put("failed", failed);
        result.put("errors", errors);
        if (!dryRun) {
            audit.log("ATTENDANCE_HOUR_BACKFILL").entity("DEPARTMENT", departmentId)
                .summary(from + " → " + to + " · " + hb.written + "/" + ids.size())
                .detail(com.bosskin.audit.AuditService.map("from", from, "to", to, "departmentId", departmentId,
                    "written", hb.written, "failed", failed, "withUnknown", hb.withUnknown))
                .save();
        }
        return result;
    }

    @Transactional
    public void unapprove(User user, Map<String, Object> body) {
        Long attendanceId = body.get("attendanceId") instanceof Number n ? n.longValue() : null;
        if (attendanceId == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.missing_fields");

        attendanceRepository.findByIdAndCompanyId(attendanceId, user.getCompany().getId()).ifPresent(att -> {
            access.requireCanApprove(user, att.getEmployee());
            periodLockService.requireOpen(user.getCompany().getId(), att.getDate());
            if (att.isManualPresent())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.manual_present_locked");
            // A5: giữ nguyên trạng thái; lần duyệt sau sẽ tính lại
            clearApproval(att);
            attendanceRepository.save(att);
            auditLog.log("ATTENDANCE_UNAPPROVE", att, null);
        });
    }

    public Map<String, Integer> importTimesheet(MultipartFile file, User user) {
        var imported = timesheetImport.importTimesheet(user.getCompany().getId(), user.getId(), file, view::timesheetRowsFor);
        Map<String, Integer> result = new java.util.HashMap<>(imported.counts());

        // Duyệt các dòng công vừa nhập mà file đánh dấu "đã duyệt".
        // A18: mỗi dòng trong transaction riêng — một dòng lỗi không làm hỏng cả lần import
        // (trước đây lỗi trong cùng transaction → UnexpectedRollbackException)
        var perRow = new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        perRow.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        int approved = 0, approveFailed = 0;
        for (Long attendanceId : imported.approveAttendanceIds()) {
            try {
                Boolean done = perRow.execute(status -> {
                    Attendance att = attendanceRepository.findById(attendanceId).orElse(null);
                    if (att == null) return false;
                    access.requireNotOwnAttendance(user, att.getEmployee());
                    applyApproval(att, att.getShiftAssignment(), user, null);
                    return true;
                });
                if (Boolean.TRUE.equals(done)) approved++;
            } catch (Exception e) {
                approveFailed++;
            }
        }
        if (approved > 0) result.put("approved", approved);
        if (approveFailed > 0) result.put("approveFailed", approveFailed);
        audit.log("ATTENDANCE_IMPORT_TIMESHEET").summary(file.getOriginalFilename()).detail(result).save();
        return result;
    }

    /**
     * Duyệt một dòng công: theo attendanceId, hoặc theo employeeId + date (+ shiftAssignmentId).
     * Dùng chung cho duyệt từng dòng và duyệt hàng loạt ({@link #approveBulk}).
     */
    public void approveRow(User user, Map<String, Object> body, boolean audit) {
        approveRow(user, body, audit, false);
    }

    public void approveRow(User user, Map<String, Object> body, boolean audit, boolean prechecked) {
        approveRow(user, body, audit, prechecked, null);
    }

    /**
     * {@code prechecked}: phạm vi, công của chính mình và khoá kỳ đã kiểm cho cả lô (duyệt hàng loạt).
     * {@code hb != null}: CHỈ bù {@code snap_hour_minutes} cho công đã duyệt (không duyệt lại, không đổi giờ đã chốt / người duyệt).
     */
    public void approveRow(User user, Map<String, Object> body, boolean audit, boolean prechecked, HourBackfill hb) {
        Long attendanceId = body.get("attendanceId") instanceof Number n ? n.longValue() : null;

        Attendance att;
        Long employeeId;
        LocalDate date;
        ShiftAssignment sa;

        if (attendanceId != null) {
            att = attendanceRepository.findByIdAndCompanyId(attendanceId, user.getCompany().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.attendance.not_found"));
            employeeId = att.getEmployee().getId();
            date = att.getDate();
            sa = att.getShiftAssignment();
            if (!prechecked) {
                access.requireCanApprove(user, att.getEmployee());
                periodLockService.requireOpen(user.getCompany().getId(), date);
            }
        } else {
            employeeId = body.get("employeeId") instanceof Number n ? n.longValue() : null;
            String dateStr = body.get("date") instanceof String s ? s : null;
            Long shiftAssignmentId = body.get("shiftAssignmentId") instanceof Number n ? n.longValue() : null;
            if (employeeId == null || dateStr == null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.missing_fields");
            date = LocalDate.parse(dateStr);
            Employee employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
            if (!prechecked) {
                access.requireCanApprove(user, employee);
                periodLockService.requireOpen(user.getCompany().getId(), date);
            }
            // A2: phân ca phải thuộc đúng nhân viên và đúng ngày (chặn gắn phân ca công ty khác)
            final Long empIdForSa = employeeId;
            final LocalDate dateForSa = date;
            sa = shiftAssignmentId != null
                ? shiftAssignmentRepository.findById(shiftAssignmentId)
                    .filter(x -> x.getEmployee() != null && x.getEmployee().getId().equals(empIdForSa)
                        && dateForSa.equals(x.getWorkDate()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.shiftAssignment.not_found"))
                : null;
            final ShiftAssignment finalSa = sa;
            // Hoàn toàn không có dữ liệu (không ca, không bản ghi công, không đơn check-in / check-out / OT ĐÃ DUYỆT):
            // không có gì để duyệt → bỏ qua êm như duyệt cả kỳ (không báo lỗi, không tạo bản ghi "vắng" đã duyệt).
            // Đơn đã duyệt thì được tính vào công của ngày nên vẫn duyệt được; đơn chờ duyệt / từ chối chưa tính.
            if (sa == null
                    && shiftAssignmentRepository.findByEmployeeIdAndWorkDate(employeeId, date).isEmpty()
                    && attendanceRepository.findByEmployeeIdAndDate(employeeId, date).isEmpty()
                    && attendanceRequestRepository.findByEmployeeAndDateRange(employeeId, date, date).stream()
                        .noneMatch(r -> r.getStatus() == AttendanceRequest.Status.APPROVED)) {
                return;
            }
            att = (shiftAssignmentId != null
                ? attendanceRepository.findByEmployeeIdAndDateAndShift(employeeId, date, shiftAssignmentId)
                : attendanceRepository.findByEmployeeIdAndDate(employeeId, date).stream()
                    .filter(a -> a.getShiftAssignment() == null).findFirst()
            ).orElseGet(() -> attendanceRepository.save(Attendance.builder()
                .employee(employee)
                .shiftAssignment(finalSa)
                .date(date)
                .status(Attendance.Status.ABSENT)
                .build()));
        }

        applyApproval(att, sa, user, hb);
        if (hb == null && audit) auditLog.log("ATTENDANCE_APPROVE", att, null);
    }

    /**
     * Tính lại và ghi kết quả duyệt cho một dòng công (giờ chốt, trạng thái, cờ công, đơn nghỉ đã dùng).
     * {@code hb != null}: CHỈ bù ô giờ cho công đã duyệt, không duyệt lại.
     */
    private void applyApproval(Attendance att, ShiftAssignment sa, User user, HourBackfill hb) {
        if (att.isManualPresent()) return;   // V120: dòng đánh dấu có mặt đã chốt, không tính lại từ giờ
        Long employeeId = att.getEmployee().getId();
        LocalDate date = att.getDate();
        Company company = access.getSelfCompany(user);
        var dayWin = access.dayWindow(company);
        LocalTime dayStart = dayWin.start(), dayEnd = dayWin.end();

        List<ShiftAssignment> allAssignments = shiftAssignmentRepository
            .findByEmployeeIdAndWorkDateWithShift(employeeId, date)
            .stream().sorted(slots::compareAssignments).toList();
        int slotIdx = sa != null ? allAssignments.indexOf(sa) : 0;
        if (slotIdx < 0) slotIdx = 0;

        List<AttendanceRequest> requests = attendanceRequestRepository
            .findByEmployeeAndDateRange(employeeId, date, date);
        List<LeaveRequest> allLeaves = leaveRequestV2Repository.findApprovedByEmployeeAndDateRange(employeeId, date, date);
        LeaveRequest slotLeave = slots.resolveLeaveForSlotFromList(allLeaves, sa, Math.max(1, allAssignments.size()), slotIdx);
        LocalTime leaveFrom = slotLeave != null && slotLeave.isApplied() && slotLeave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? slotLeave.getFromTime() : null;
        LocalTime leaveTo   = slotLeave != null && slotLeave.isApplied() && slotLeave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? slotLeave.getToTime()   : null;

        boolean otEnabled = com.bosskin.core.HrmCompany.of(company).isAttendanceOtEnabled();
        AttendancePolicy policy = calc.resolvePolicy(att.getEmployee());
        AttendanceRowData data = calc.computeRowData(att, sa, slotIdx, requests, leaveFrom, leaveTo, dayStart, dayEnd, otEnabled, policy);

        if (hb != null) {
            // Bù ô giờ: tổng phút = các số ĐÃ CHỐT lúc duyệt; chỉ khoảng giờ (chia vào ô) dựng lại từ dữ liệu chấm công.
            if (!att.isApproved() || !att.readHourMinutes().isEmpty()) { hb.skippedHasHours++; return; }
            double sd = att.getSnapDayHours() != null ? att.getSnapDayHours() : 0, so = att.getSnapDayOt() != null ? att.getSnapDayOt() : 0;
            double sn = att.getSnapNightHours() != null ? att.getSnapNightHours() : 0, sno = att.getSnapNightOt() != null ? att.getSnapNightOt() : 0;
            if (sd + so + sn + sno <= 0) { hb.skippedZero++; return; }
            var stored = new AttendanceCalculationService.ComputedHours(
                att.getSnapActualHours() != null ? att.getSnapActualHours() : 0, sd, so, sn, sno);
            var minutes = calc.hourMinutes(att, data, stored, policy, dayStart, dayEnd);
            int[] unknown = minutes.get("x");
            if (unknown != null) { hb.withUnknown++; hb.unknownMinutes += unknown[0] + unknown[1]; }
            if (!hb.dryRun) att.writeHourMinutes(minutes);
            hb.written++;
            return;
        }

        var snap = calc.computeHours(att, data, policy, dayStart, dayEnd, false);

        att.setApproved(true);
        att.setApprovedAt(LocalDateTime.now(clock));
        att.setApprovedBy(com.bosskin.security.SysAdminImpersonateUser.persistedOrNull(user));
        att.setSnapActualHours(snap.actualHours());
        att.setSnapDayHours(snap.regularDayHours());
        att.setSnapDayOt(snap.otDayHours());
        att.setSnapNightHours(snap.regularNightHours());
        att.setSnapNightOt(snap.otNightHours());
        calc.applyHourSnapshot(att, data, snap, policy, dayStart, dayEnd);

        // Recompute status dựa trên giờ công thực tế
        boolean hasActualHours = snap.actualHours() > 0
            || snap.regularDayHours() > 0 || snap.otDayHours() > 0
            || snap.regularNightHours() > 0 || snap.otNightHours() > 0;
        boolean hasCheckInData = data.checkIn() != null || data.checkOut() != null
            || (att.getOverrideCheckIn() != null) || (att.getOverrideCheckOut() != null);
        att.setStatus(approvedStatus(att, hasActualHours, hasCheckInData, slotLeave, data, policy));

        var workFlags = WorkFlagCalculator.calculate(
            data.shiftStart(), data.shiftEnd(),
            data.flagCheckIn(), data.flagCheckOut(),
            data.otDayHours(), data.otNightHours(),
            slotLeave != null,
            policy.checkInToleranceMinutes(),
            policy.checkOutToleranceMinutes()
        );
        att.setWorkFlags(WorkFlagCalculator.serialize(workFlags));
        var flex = calc.flexibleOutcome(data, snap, slotLeave != null, att.getStatus(), policy);
        if (flex != null) { att.setStatus(flex.status()); att.setWorkFlags(flex.workFlags()); }
        attendanceRepository.save(att);

        // Snapshot leave cho slot này
        attendanceApproveLeaveRepository.deleteByAttendanceId(att.getId());
        if (slotLeave != null) {
            double leaveHours;
            if (slotLeave.getMode() == LeaveRequest.Mode.HOUR_RANGE && slotLeave.getFromTime() != null && slotLeave.getToTime() != null) {
                int from = slotLeave.getFromTime().toSecondOfDay() / 60;
                int to   = slotLeave.getToTime().toSecondOfDay() / 60;
                if (to <= from) to += 1440;
                leaveHours = (to - from) / 60.0;
            } else {
                leaveHours = slotLeave.getRequestedAmount() != null
                    ? slotLeave.getRequestedAmount().doubleValue() * com.bosskin.core.HrmCompany.of(company).getLeaveHoursPerDay().doubleValue()
                    : 0;
            }
            attendanceApproveLeaveRepository.save(AttendanceApproveLeave.builder()
                .attendance(att)
                .leaveRequest(slotLeave)
                .leaveTypeName(slotLeave.getLeaveType().getName())
                .paid(slotLeave.getLeaveType().isPaid())
                .leaveHours(leaveHours)
                .build());
        }
    }

    /** Bỏ duyệt: xoá người duyệt, giờ đã chốt và cờ công (giữ nguyên trạng thái). */
    private void clearApproval(Attendance att) {
        att.setApproved(false);
        att.setApprovedAt(null);
        att.setApprovedBy(null);
        att.setSnapActualHours(null);
        att.setSnapDayHours(null);
        att.setSnapDayOt(null);
        att.setSnapNightHours(null);
        att.setSnapNightOt(null);
        att.setWorkFlags(null);
    }

    /** Chấm thiếu một đầu: có giờ vào mà không có giờ ra (quên chấm ra) hoặc ngược lại — không duyệt tự động. */
    public static boolean isIncompletePunch(Attendance a) {
        boolean hasIn = a.getCheckIn() != null || a.getOverrideCheckIn() != null;
        boolean hasOut = a.getCheckOut() != null || a.getOverrideCheckOut() != null;
        return hasIn != hasOut;
    }

    /** Ca đầu tiên đang trong khung check-in mà chưa check-in; null nếu không có. */
    /**
     * Trạng thái công khi duyệt — luôn tính lại, không để rỗng (A5).
     * Không có giờ công/check-in: nghỉ phép đã duyệt → LEAVE (L1), còn lại → ABSENT.
     * Có giờ công: so giờ vào với giờ bắt đầu ca + dung sai → PRESENT / LATE.
     */
    public Attendance.Status approvedStatus(Attendance att, boolean hasHours, boolean hasCheckIn,
                                             LeaveRequest slotLeave, AttendanceRowData data, AttendancePolicy policy) {
        if (!hasHours && !hasCheckIn) {
            return slotLeave != null ? Attendance.Status.LEAVE : Attendance.Status.ABSENT;
        }
        if (att.getStatus() == Attendance.Status.HALF_DAY) return Attendance.Status.HALF_DAY;
        LocalTime in = data.checkIn();
        LocalTime start = data.shiftStart();
        if (in == null || start == null) return Attendance.Status.PRESENT;
        int tolerance = policy.checkInToleranceMinutes() != null ? policy.checkInToleranceMinutes() : 15;
        int diff = (in.toSecondOfDay() / 60 - start.toSecondOfDay() / 60 + 1440) % 1440;
        if (diff > 720) diff -= 1440; // vào trước giờ bắt đầu (kể cả ca qua nửa đêm)
        return diff > tolerance ? Attendance.Status.LATE : Attendance.Status.PRESENT;
    }


}
