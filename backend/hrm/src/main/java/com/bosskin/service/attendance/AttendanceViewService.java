package com.bosskin.service.attendance;

import com.bosskin.core.AttendanceTimes;
import com.bosskin.core.PayrollPeriod;
import com.bosskin.dto.attendance.AttendanceDTO;
import com.bosskin.dto.attendance.AttendanceRequestDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.attendance.AttendanceNoteHandling;
import com.bosskin.entity.attendance.AttendanceRequest;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.leave.LeaveRequest;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.account.User;
import com.bosskin.repository.attendance.AttendanceNoteHandlingRepository;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.bosskin.service.employee.EmployeeService;
import com.bosskin.service.calendar.WorkCalendarService;

/** Đọc / dựng dữ liệu Chấm công: danh sách, bảng công, xem theo ngày, ghi chú lúc chấm, xuất / PDF bảng công. */
@Service
@RequiredArgsConstructor
public class AttendanceViewService {

    private final AttendanceNoteHandlingRepository noteHandlingRepository;
    private final AttendanceRepository attendanceRepository;
    private final AttendanceRequestRepository attendanceRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final LeaveRequestRepository leaveRequestV2Repository;
    private final DeptScopeService deptScopeService;
    private final com.bosskin.service.employee.EmployeeService employeeService;
    private final AttendanceExcelService attendanceExcelService;
    private final AttendanceTimesheetExporter exporter;
    private final AttendanceCalculationService calc;
    private final com.bosskin.service.calendar.WorkCalendarService workCalendarService;
    private final com.bosskin.service.attendance.TimesheetPrinter timesheetPrinter;
    private final com.bosskin.print.PrintCacheService printCache;
    private final AttendanceAccess access;
    private final AttendanceSlots slots;
    public Page<AttendanceDTO.Response> getByMonth(User user, int year, int month, Long employeeId, Long departmentId, int page, int size) {
        var pageable = PageRequest.of(page, size);
        Set<Long> selectedDeptScope = null;
        if (departmentId != null) {
            selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
            if (selectedDeptScope.isEmpty()) {
                return Page.empty();
            }
        }
        Set<Long> scopeIds = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        boolean selfOnly = scopeIds.contains(-1L);
        Long selfEmployeeId = null;
        Employee selfEmployee = null;
        if (selfOnly) {
            selfEmployee = access.getSelfEmployee(user);
            selfEmployeeId = selfEmployee.getId();
            if (employeeId != null && !employeeId.equals(selfEmployeeId)) {
                return Page.empty();
            }
            employeeId = selfEmployeeId;
            if (selectedDeptScope != null) {
                Long selfDeptId = selfEmployee.getDepartment() != null
                    ? selfEmployee.getDepartment().getId()
                    : null;
                if (selfDeptId == null || !selectedDeptScope.contains(selfDeptId)) {
                    return Page.empty();
                }
            }
            scopeIds = Collections.emptySet();
        }
        Page<Attendance> result;
        if (!scopeIds.isEmpty()) {
            Set<Long> deptScope = scopeIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
            if (deptScope.isEmpty()) {
                return Page.empty();
            }
            if (selectedDeptScope != null) {
                Set<Long> intersection = new HashSet<>(deptScope);
                intersection.retainAll(selectedDeptScope);
                if (intersection.isEmpty()) {
                    return Page.empty();
                }
                deptScope = intersection;
            }
            Long companyId = user.getCompany().getId();
            com.bosskin.core.PayrollPeriod period = PayrollPeriod.of(year, month, com.bosskin.core.HrmCompany.of(access.getSelfCompany(user)).getPayrollCutoffDay());
            result = attendanceRepository.findByPeriodWithDeptScope(period.from(), period.to(), companyId, employeeId, deptScope, pageable);
        } else {
            Long companyId = user.getCompany().getId();
            com.bosskin.core.PayrollPeriod period = PayrollPeriod.of(year, month, com.bosskin.core.HrmCompany.of(access.getSelfCompany(user)).getPayrollCutoffDay());
            if (selectedDeptScope != null) {
                result = attendanceRepository.findByPeriodWithDeptScope(period.from(), period.to(), companyId, employeeId, selectedDeptScope, pageable);
            } else {
                result = attendanceRepository.findByPeriodWithFilters(period.from(), period.to(), companyId, employeeId, departmentId, pageable);
            }
        }
        return result.map(AttendanceDTO.Response::from);
    }

    public Page<AttendanceDTO.NoteRow> getPunchNotes(User user, LocalDate from, LocalDate to, String keyword, String status, int page, int size) {
        var company = access.getSelfCompany(user);
        if (!com.bosskin.core.HrmCompany.of(company).isPunchNoteEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.punch_note.disabled");
        }
        if (to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 366) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.date.range_invalid");
        }
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200));
        String kw = keyword == null || keyword.isBlank() ? "" : "%" + keyword.trim().toLowerCase() + "%";
        Long companyId = user.getCompany().getId();
        boolean handling = com.bosskin.core.HrmCompany.punchNoteHandlingActive(company);
        String st = handling && status != null && (status.equalsIgnoreCase("OPEN") || status.equalsIgnoreCase("DONE"))
            ? status.toUpperCase() : "ALL";
        Set<Long> scopeIds = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        Page<Attendance> result;
        if (scopeIds.contains(-1L)) {
            result = attendanceRepository.findPunchNotes(from, to, companyId, access.getSelfEmployee(user).getId(), kw, st, pageable);
        } else if (!scopeIds.isEmpty()) {
            Set<Long> deptScope = scopeIds.stream().filter(id -> id != null && id > 0).collect(Collectors.toSet());
            if (deptScope.isEmpty()) return Page.empty(pageable);
            result = attendanceRepository.findPunchNotesWithDeptScope(from, to, companyId, deptScope, kw, st, pageable);
        } else {
            result = attendanceRepository.findPunchNotes(from, to, companyId, null, kw, st, pageable);
        }
        java.util.Map<Long, java.util.Map<AttendanceNoteHandling.Kind, AttendanceNoteHandling>> handlings = new java.util.HashMap<>();
        if (handling && !result.isEmpty()) {
            noteHandlingRepository.findByAttendanceIdIn(result.getContent().stream().map(Attendance::getId).toList())
                .forEach(h -> handlings.computeIfAbsent(h.getAttendanceId(), k -> new java.util.EnumMap<>(AttendanceNoteHandling.Kind.class)).put(h.getKind(), h));
        }
        List<AttendanceDTO.NoteRow> rows = result.getContent().stream()
            .flatMap(a -> AttendanceDTO.NoteRow.from(a).stream()
                .map(r -> handling
                    ? r.withHandling(handlings.getOrDefault(a.getId(), java.util.Map.of())
                        .get(AttendanceNoteHandling.Kind.valueOf(r.getKind().name())))
                    : r))
            .filter(r -> "ALL".equals(st) || ("DONE".equals(st) == r.isHandled()))
            .toList();
        return new org.springframework.data.domain.PageImpl<>(rows, pageable, result.getTotalElements());
    }

    public List<com.bosskin.dto.employee.EmployeeDTO.Response> getPickerEmployees(User user) {
        return employeeService.findAllForScope(user.getCompany().getId(), user.getId(), "ATTENDANCE_VIEW");
    }

    public List<AttendanceDTO.DayViewRow> getDayView(User user, LocalDate date, Long departmentId) {
        Company company = access.getSelfCompany(user);
        Set<Long> scopeIds = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        Map<Long, List<Attendance>> attMap = attendanceRepository.findByCompanyAndDate(company.getId(), date)
            .stream()
            .collect(Collectors.groupingBy(a -> a.getEmployee().getId()));
        // Chỉ liệt kê người đang làm ở ngày đó (đã vào, chưa nghỉ); người đã nghỉ / chưa vào mà có công ngày đó vẫn giữ để không mất dữ liệu.
        List<Employee> employees = resolveDayViewEmployees(user, company, departmentId, scopeIds).stream()
            .filter(e -> employedOn(e, date) || attMap.containsKey(e.getId()))
            .toList();
        if (employees.isEmpty()) {
            return List.of();
        }

        var dayWin = access.dayWindow(company);
        LocalTime dayStart = dayWin.start(), dayEnd = dayWin.end();

        Map<Long, List<AttendanceRequest>> requestMap = attendanceRequestRepository
            .findByCompanyAndRequestDate(company.getId(), date)
            .stream()
            .collect(Collectors.groupingBy(r -> r.getEmployee().getId()));

        Map<Long, List<ShiftAssignment>> shiftMap = shiftAssignmentRepository
            .findByCompanyAndDate(company.getId(), date)
            .stream()
            .collect(Collectors.groupingBy(sa -> sa.getEmployee().getId()));

        Map<Long, List<LeaveRequest>> leaveMap = leaveRequestV2Repository
            .findApprovedByCompanyAndDate(company.getId(), date)
            .stream()
            .collect(Collectors.groupingBy(lr -> lr.getEmployee().getId()));

        boolean otEnabled = com.bosskin.core.HrmCompany.of(company).isAttendanceOtEnabled();
        List<AttendanceDTO.DayViewRow> rows = employees.stream()
            .flatMap(employee -> {
                List<LeaveRequest> empLeaves = leaveMap.getOrDefault(employee.getId(), List.of());
                return buildDayViewRows(
                    employee,
                    date,
                    attMap.getOrDefault(employee.getId(), List.of()),
                    shiftMap.get(employee.getId()),
                    requestMap.get(employee.getId()),
                    empLeaves,
                    dayStart,
                    dayEnd,
                    otEnabled,
                    calc.resolvePolicy(employee)
                ).stream();
            })
            .toList();
        markCalendarDay(rows, company.getId(), date);
        if (!com.bosskin.core.HrmCompany.of(company).isShowPunchLocation()) rows.forEach(AttendanceViewService::clearPunchLocation);
        if (!com.bosskin.core.HrmCompany.workLocationsActive(company)) rows.forEach(AttendanceViewService::clearSavedLocation);
        return rows;
    }

    /** V45: công ty tắt "hiện vị trí lúc chấm" thì dòng của quản lý không mang toạ độ. */
    public static void clearPunchLocation(AttendanceDTO.TimesheetRow r) {
        r.setCheckInLatitude(null);
        r.setCheckInLongitude(null);
        r.setCheckOutLatitude(null);
        r.setCheckOutLongitude(null);
        r.setCheckInSavedLocationName(null);
        r.setCheckInSavedLocationCode(null);
        r.setCheckOutSavedLocationName(null);
        r.setCheckOutSavedLocationCode(null);
    }

    /** Công ty tắt "Quản lý địa điểm": bỏ tên địa điểm đã đánh dấu (còn toạ độ). */
    public static void clearSavedLocation(AttendanceDTO.TimesheetRow r) {
        r.setCheckInSavedLocationName(null);
        r.setCheckInSavedLocationCode(null);
        r.setCheckOutSavedLocationName(null);
        r.setCheckOutSavedLocationCode(null);
    }

    public static void clearSavedLocation(AttendanceDTO.DayViewRow r) {
        r.setCheckInSavedLocationName(null);
        r.setCheckInSavedLocationCode(null);
        r.setCheckOutSavedLocationName(null);
        r.setCheckOutSavedLocationCode(null);
    }

    public static void clearPunchLocation(AttendanceDTO.DayViewRow r) {
        r.setCheckInLatitude(null);
        r.setCheckInLongitude(null);
        r.setCheckOutLatitude(null);
        r.setCheckOutLongitude(null);
        r.setCheckInSavedLocationName(null);
        r.setCheckInSavedLocationCode(null);
        r.setCheckOutSavedLocationName(null);
        r.setCheckOutSavedLocationCode(null);
    }

    /** Bước J: ngày nghỉ theo lịch tuần của phòng + ngày lễ (thay cho T7/CN cố định). */
    public void markCalendar(List<AttendanceDTO.TimesheetRow> rows, Employee employee, LocalDate from, LocalDate to) {
        var cal = workCalendarService.view(employee.getCompany().getId(), from, to);
        Long deptId = employee.getDepartment() != null ? employee.getDepartment().getId() : null;
        for (AttendanceDTO.TimesheetRow r : rows) {
            r.setWeekend(cal.isOff(deptId, r.getDate()));
            var h = cal.holiday(r.getDate());
            r.setHolidayName(h != null ? h.getName() : null);
        }
    }

    public void markCalendarDay(List<AttendanceDTO.DayViewRow> rows, Long companyId, LocalDate date) {
        var cal = workCalendarService.view(companyId, date, date);
        var h = cal.holiday(date);
        for (AttendanceDTO.DayViewRow r : rows) {
            r.setWeekend(cal.isOff(r.getDepartmentId(), date));
            r.setHolidayName(h != null ? h.getName() : null);
        }
    }

    public List<AttendanceDTO.TimesheetRow> buildTimesheetRows(
        LocalDate date,
        List<Attendance> atts,
        List<ShiftAssignment> assignments,
        List<AttendanceRequest> requests,
        LeaveRequest leave,
        LocalTime dayStart,
        LocalTime dayEnd,
        boolean otEnabled,
        AttendancePolicy policy
    ) {
        List<ShiftAssignment> effectiveAssignments =
            assignments == null || assignments.isEmpty()
                ? Collections.singletonList(null)
                : assignments.stream()
                    .sorted(slots::compareAssignments)
                    .toList();

        Map<Long, Attendance> attByShift = atts.stream()
            .filter(a -> a.getShiftAssignment() != null)
            .collect(Collectors.toMap(a -> a.getShiftAssignment().getId(), a -> a, (a, b) -> a));
        Attendance noShiftAtt = atts.stream()
            .filter(a -> a.getShiftAssignment() == null)
            .findFirst().orElse(null);

        List<AttendanceDTO.TimesheetRow> rows = new ArrayList<>();
        List<Attendance> punches = AttendanceSlots.noShiftPunches(atts);
        if ((assignments == null || assignments.isEmpty()) && punches.size() > 1) {
            // Công không theo ca: mỗi lượt vào / ra một dòng; nghỉ phép chỉ gắn vào dòng đầu
            for (int i = 0; i < punches.size(); i++) {
                rows.add(buildRow(date, punches.get(i), null, 0, requests,
                    i == 0 ? slots.resolveLeaveForSlot(leave, null, 1, 0) : null, dayStart, dayEnd, otEnabled, policy));
            }
            return rows;
        }
        for (int i = 0; i < effectiveAssignments.size(); i++) {
            ShiftAssignment sa = effectiveAssignments.get(i);
            Attendance att = sa != null ? attByShift.getOrDefault(sa.getId(), noShiftAtt) : noShiftAtt;
            LeaveRequest slotLeave = slots.resolveLeaveForSlot(leave, sa, effectiveAssignments.size(), i);
            rows.add(buildRow(date, att, sa, i, requests, slotLeave, dayStart, dayEnd, otEnabled, policy));
        }
        return rows;
    }

    public AttendanceDTO.TimesheetRow buildRow(
        LocalDate date,
        Attendance att,
        ShiftAssignment assignment,
        int slotIndex,
        List<AttendanceRequest> requests,
        LeaveRequest leave,
        LocalTime dayStart,
        LocalTime dayEnd,
        boolean otEnabled,
        AttendancePolicy policy
    ) {
        LocalTime leaveFrom = leave != null && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getFromTime() : null;
        LocalTime leaveTo   = leave != null && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getToTime()   : null;
        AttendanceRowData data = calc.computeRowData(att, assignment, slotIndex, requests, leaveFrom, leaveTo, dayStart, dayEnd, otEnabled, policy);

        var h = calc.computeHours(att, data, policy, dayStart, dayEnd, true);
        double calcActual = h.actualHours(), calcRegDay = h.regularDayHours(),
               calcOtDay = h.otDayHours(), calcRegNight = h.regularNightHours(), calcOtNight = h.otNightHours();

        String dayLabel = switch (date.getDayOfWeek()) {
            case MONDAY    -> "T2";
            case TUESDAY   -> "T3";
            case WEDNESDAY -> "T4";
            case THURSDAY  -> "T5";
            case FRIDAY    -> "T6";
            case SATURDAY  -> "T7";
            case SUNDAY    -> "CN";
        };

        LocalTime roundedCheckIn = calc.roundUp(data.checkIn(), policy.roundingCheckInMinutes());
        LocalTime roundedCheckOut = calc.roundDown(data.checkOut(), policy.roundingCheckOutMinutes());
        return AttendanceDTO.TimesheetRow.builder()
            .date(date)
            .dayLabel(dayLabel)
            .shiftAssignmentId(assignment != null ? assignment.getId() : null)
            .shiftName(data.shiftName())
            .shiftColor(data.shiftColor())
            .workLocationName(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getName() : null)
            .workLocationCode(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().displayCode() : null)
            .workLocationColor(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getColor() : null)
            .workLocationAddress(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getAddress() : null)
            .workLocationLatitude(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getLatitude() : null)
            .workLocationLongitude(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getLongitude() : null)
            .checkInNote(att == null ? null : att.getCheckInNote())
            .checkOutNote(att == null ? null : att.getCheckOutNote())
            .checkInFaceResult(att == null ? null : att.getCheckInFaceResult())
            .checkOutFaceResult(att == null ? null : att.getCheckOutFaceResult())
            .checkInIp(att == null ? null : att.getCheckInIp())
            .checkInIpResult(att == null ? null : att.getCheckInIpResult())
            .checkOutIp(att == null ? null : att.getCheckOutIp())
            .checkOutIpResult(att == null ? null : att.getCheckOutIpResult())
            .checkInHasPhoto(att != null && att.getCheckInPhotoKey() != null)
            .checkOutHasPhoto(att != null && att.getCheckOutPhotoKey() != null)
            .checkInLatitude(att == null ? null : att.getCheckInLatitude())
            .checkInLongitude(att == null ? null : att.getCheckInLongitude())
            .checkOutLatitude(att == null ? null : att.getCheckOutLatitude())
            .checkOutLongitude(att == null ? null : att.getCheckOutLongitude())
            .checkInSavedLocationName(att == null || att.getCheckInLocation() == null ? null : att.getCheckInLocation().getName())
            .checkInSavedLocationCode(att == null || att.getCheckInLocation() == null ? null : att.getCheckInLocation().getCode())
            .checkOutSavedLocationName(att == null || att.getCheckOutLocation() == null ? null : att.getCheckOutLocation().getName())
            .checkOutSavedLocationCode(att == null || att.getCheckOutLocation() == null ? null : att.getCheckOutLocation().getCode())
            .shiftStart(data.shiftStart())
            .shiftEnd(data.shiftEnd())
            .breakMinutes(data.breakMinutes())
            .checkIn(withDay(date, roundedCheckIn, att == null ? null : att.getCheckIn()))
            .checkOut(withDay(date, roundedCheckOut, att == null ? null : att.getCheckOut()))
            .checkInRaw(withDay(date, data.effectiveCheckIn(), att == null ? null : att.getCheckIn()))
            .checkOutRaw(withDay(date, data.effectiveCheckOut(), att == null ? null : att.getCheckOut()))
            .checkInRounded(data.checkIn() != null && !data.checkIn().equals(roundedCheckIn))
            .checkOutRounded(data.checkOut() != null && !data.checkOut().equals(roundedCheckOut))
            .status(data.status())
            .requestedCheckIn(data.requestedCheckIn())
            .requestedCheckInStatus(data.requestedCheckInStatus())
            .requestedCheckOut(data.requestedCheckOut())
            .requestedCheckOutStatus(data.requestedCheckOutStatus())
            .requestedOvertimeMinutes(data.requestedOvertimeMinutes())
            .requestedOvertimeScope(data.requestedOvertimeScope())
            .requestedOvertimePeriod(data.requestedOvertimePeriod())
            .requestedOvertimeStatus(data.requestedOvertimeStatus())
            .requests(requests == null ? List.of() : requests.stream().map(AttendanceRequestDTO.Response::from).toList())
            .actualHours(calcActual)
            .totalHours(calcRegDay + calcRegNight + calcOtDay + calcOtNight)
            .regularDayHours(calcRegDay)
            .otDayHours(calcOtDay)
            .regularNightHours(calcRegNight)
            .otNightHours(calcOtNight)
            .leaveRequestId(leave != null ? leave.getId() : null)
            .leaveCode(leave != null ? leave.getLeaveType().getCode() : null)
            .leaveMode(leave != null ? leave.getMode().name() : null)
            .leaveStatus(leave != null ? leave.getStatus() : null)
            .leaveApplied(leave != null ? leave.isApplied() : null)
            .leaveProcessedByName(leave != null && leave.getProcessedBy() != null
                ? com.bosskin.core.UserEmployees.fullNameOf(leave.getProcessedBy()) : null)
            .leaveProcessedAt(leave != null ? leave.getProcessedAt() : null)
            .leaveCreatedAt(leave != null ? leave.getCreatedAt() : null)
            .leaveAmount(leave != null ? leave.getRequestedAmount() : null)
            .leaveFromTime(leave != null && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getFromTime() : null)
            .leaveToTime(leave != null && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getToTime() : null)
            .attendanceId(att != null ? att.getId() : null)
            .approved(att != null && att.isApproved())
            .manualPresent(att != null && att.isManualPresent())
            .approvedAt(att != null ? att.getApprovedAt() : null)
            .approvedByName(att != null && att.getApprovedBy() != null
                ? com.bosskin.core.UserEmployees.fullNameOf(att.getApprovedBy()) : null)
            .workFlags(calc.resolveWorkFlags(att, data, leave, policy))
            .overrideCheckIn(att != null ? att.getOverrideCheckInAt() : null)
            .overrideCheckOut(att != null ? att.getOverrideCheckOutAt() : null)
            .overrideBreakMinutes(att != null ? att.getOverrideBreakMinutes() : null)
            .overrideOtDayMinutes(att != null ? att.getOverrideOtDayMinutes() : null)
            .overrideOtNightMinutes(att != null ? att.getOverrideOtNightMinutes() : null)
            .overrideNote(att != null ? att.getOverrideNote() : null)
            .build();
    }

    public List<AttendanceDTO.DayViewRow> buildDayViewRows(
        Employee employee,
        LocalDate date,
        List<Attendance> atts,
        List<ShiftAssignment> assignments,
        List<AttendanceRequest> requests,
        List<LeaveRequest> leaves,
        LocalTime dayStart,
        LocalTime dayEnd,
        boolean otEnabled,
        AttendancePolicy policy
    ) {
        List<ShiftAssignment> effectiveAssignments =
            assignments == null || assignments.isEmpty()
                ? Collections.singletonList(null)
                : assignments.stream()
                    .sorted(slots::compareAssignments)
                    .toList();

        Map<Long, Attendance> attByShift = atts.stream()
            .filter(a -> a.getShiftAssignment() != null)
            .collect(Collectors.toMap(a -> a.getShiftAssignment().getId(), a -> a, (a, b) -> a));
        Attendance noShiftAtt = atts.stream()
            .filter(a -> a.getShiftAssignment() == null)
            .findFirst().orElse(null);

        List<AttendanceDTO.DayViewRow> result = new ArrayList<>();
        List<Attendance> punches = AttendanceSlots.noShiftPunches(atts);
        if ((assignments == null || assignments.isEmpty()) && punches.size() > 1) {
            for (int i = 0; i < punches.size(); i++) {
                result.add(buildDayViewRow(employee, date, punches.get(i), null, effectiveAssignments, requests,
                    i == 0 ? slots.resolveLeaveForSlotFromList(leaves, null, 1, 0) : null, leaves, dayStart, dayEnd, otEnabled, policy));
            }
            return result;
        }
        for (int i = 0; i < effectiveAssignments.size(); i++) {
            ShiftAssignment sa = effectiveAssignments.get(i);
            Attendance att = sa != null ? attByShift.getOrDefault(sa.getId(), noShiftAtt) : noShiftAtt;
            LeaveRequest slotLeave = slots.resolveLeaveForSlotFromList(leaves, sa, effectiveAssignments.size(), i);
            result.add(buildDayViewRow(employee, date, att, sa, effectiveAssignments, requests, slotLeave, leaves, dayStart, dayEnd, otEnabled, policy));
        }
        return result;
    }

    public AttendanceDTO.DayViewRow buildDayViewRow(
        Employee employee,
        LocalDate date,
        Attendance att,
        ShiftAssignment assignment,
        List<ShiftAssignment> assignments,
        List<AttendanceRequest> requests,
        LeaveRequest leave,
        List<LeaveRequest> allLeaves,
        LocalTime dayStart,
        LocalTime dayEnd,
        boolean otEnabled,
        AttendancePolicy policy
    ) {
        int slotIndex = assignments != null ? assignments.indexOf(assignment) : 0;
        // Tính giờ công chỉ dùng leave applied HOUR_RANGE
        LocalTime leaveFrom = leave != null && leave.isApplied() && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getFromTime() : null;
        LocalTime leaveTo   = leave != null && leave.isApplied() && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getToTime()   : null;
        AttendanceRowData data = calc.computeRowData(att, assignment, slotIndex, requests, leaveFrom, leaveTo, dayStart, dayEnd, otEnabled, policy);

        var h = calc.computeHours(att, data, policy, dayStart, dayEnd, true);
        double actualHours = h.actualHours(), regularDayHours = h.regularDayHours(),
               otDayHours = h.otDayHours(), regularNightHours = h.regularNightHours(), otNightHours = h.otNightHours();
        boolean approved = att != null && att.isApproved();

        String dayLabel = switch (date.getDayOfWeek()) {
            case MONDAY    -> "T2";
            case TUESDAY   -> "T3";
            case WEDNESDAY -> "T4";
            case THURSDAY  -> "T5";
            case FRIDAY    -> "T6";
            case SATURDAY  -> "T7";
            case SUNDAY    -> "CN";
        };
        var department = employee.getDepartment();
        LocalTime roundedCheckIn = calc.roundUp(data.checkIn(), policy.roundingCheckInMinutes());
        LocalTime roundedCheckOut = calc.roundDown(data.checkOut(), policy.roundingCheckOutMinutes());
        return AttendanceDTO.DayViewRow.builder()
            .employeeId(employee.getId())
            .employeeCode(employee.getEmployeeCode())
            .employeeFullName(employee.getFullName())
            .departmentId(department != null ? department.getId() : null)
            .departmentName(department != null ? department.getName() : null)
            .date(date)
            .dayLabel(dayLabel)
            .shiftAssignmentId(assignment != null ? assignment.getId() : null)
            .shiftName(data.shiftName())
            .shiftColor(data.shiftColor())
            .workLocationName(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getName() : null)
            .workLocationCode(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().displayCode() : null)
            .workLocationColor(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getColor() : null)
            .workLocationAddress(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getAddress() : null)
            .workLocationLatitude(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getLatitude() : null)
            .workLocationLongitude(assignment != null && assignment.getWorkLocation() != null ? assignment.getWorkLocation().getLongitude() : null)
            .checkInNote(att == null ? null : att.getCheckInNote())
            .checkOutNote(att == null ? null : att.getCheckOutNote())
            .checkInFaceResult(att == null ? null : att.getCheckInFaceResult())
            .checkOutFaceResult(att == null ? null : att.getCheckOutFaceResult())
            .checkInIp(att == null ? null : att.getCheckInIp())
            .checkInIpResult(att == null ? null : att.getCheckInIpResult())
            .checkOutIp(att == null ? null : att.getCheckOutIp())
            .checkOutIpResult(att == null ? null : att.getCheckOutIpResult())
            .checkInHasPhoto(att != null && att.getCheckInPhotoKey() != null)
            .checkOutHasPhoto(att != null && att.getCheckOutPhotoKey() != null)
            .checkInLatitude(att == null ? null : att.getCheckInLatitude())
            .checkInLongitude(att == null ? null : att.getCheckInLongitude())
            .checkOutLatitude(att == null ? null : att.getCheckOutLatitude())
            .checkOutLongitude(att == null ? null : att.getCheckOutLongitude())
            .checkInSavedLocationName(att == null || att.getCheckInLocation() == null ? null : att.getCheckInLocation().getName())
            .checkInSavedLocationCode(att == null || att.getCheckInLocation() == null ? null : att.getCheckInLocation().getCode())
            .checkOutSavedLocationName(att == null || att.getCheckOutLocation() == null ? null : att.getCheckOutLocation().getName())
            .checkOutSavedLocationCode(att == null || att.getCheckOutLocation() == null ? null : att.getCheckOutLocation().getCode())
            .shiftStart(data.shiftStart())
            .shiftEnd(data.shiftEnd())
            .breakMinutes(data.breakMinutes())
            .checkIn(withDay(date, roundedCheckIn, att == null ? null : att.getCheckIn()))
            .checkOut(withDay(date, roundedCheckOut, att == null ? null : att.getCheckOut()))
            .checkInRaw(withDay(date, data.effectiveCheckIn(), att == null ? null : att.getCheckIn()))
            .checkOutRaw(withDay(date, data.effectiveCheckOut(), att == null ? null : att.getCheckOut()))
            .checkInRounded(data.checkIn() != null && !data.checkIn().equals(roundedCheckIn))
            .checkOutRounded(data.checkOut() != null && !data.checkOut().equals(roundedCheckOut))
            .status(data.status())
            .requestedCheckIn(data.requestedCheckIn())
            .requestedCheckInStatus(data.requestedCheckInStatus())
            .requestedCheckOut(data.requestedCheckOut())
            .requestedCheckOutStatus(data.requestedCheckOutStatus())
            .requestedOvertimeMinutes(data.requestedOvertimeMinutes())
            .requestedOvertimeScope(data.requestedOvertimeScope())
            .requestedOvertimePeriod(data.requestedOvertimePeriod())
            .requestedOvertimeStatus(data.requestedOvertimeStatus())
            .requests(requests == null ? List.of() : requests.stream().map(AttendanceRequestDTO.Response::from).toList())
            .attendanceId(data.attendanceId())
            .actualHours(actualHours)
            .totalHours(regularDayHours + regularNightHours + otDayHours + otNightHours)
            .regularDayHours(regularDayHours)
            .otDayHours(otDayHours)
            .regularNightHours(regularNightHours)
            .otNightHours(otNightHours)
            .leaveRequestId(leave != null ? leave.getId() : null)
            .leaveCode(leave != null ? leave.getLeaveType().getCode() : null)
            .leaveMode(leave != null ? leave.getMode().name() : null)
            .leaveStatus(leave != null ? leave.getStatus() : null)
            .leaveApplied(leave != null ? leave.isApplied() : null)
            .leaveProcessedByName(leave != null && leave.getProcessedBy() != null
                ? com.bosskin.core.UserEmployees.fullNameOf(leave.getProcessedBy()) : null)
            .leaveProcessedAt(leave != null ? leave.getProcessedAt() : null)
            .leaveCreatedAt(leave != null ? leave.getCreatedAt() : null)
            .leaveAmount(leave != null ? leave.getRequestedAmount() : null)
            .leaveFromTime(leave != null && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getFromTime() : null)
            .leaveToTime(leave != null && leave.getMode() == LeaveRequest.Mode.HOUR_RANGE ? leave.getToTime() : null)
            .overrideCheckIn(att != null ? att.getOverrideCheckInAt() : null)
            .overrideCheckOut(att != null ? att.getOverrideCheckOutAt() : null)
            .overrideBreakMinutes(att != null ? att.getOverrideBreakMinutes() : null)
            .overrideOtDayMinutes(att != null ? att.getOverrideOtDayMinutes() : null)
            .overrideOtNightMinutes(att != null ? att.getOverrideOtNightMinutes() : null)
            .overrideNote(att != null ? att.getOverrideNote() : null)
            .approved(approved)
            .manualPresent(att != null && att.isManualPresent())
            .approvedAt(att != null ? att.getApprovedAt() : null)
            .approvedByName(att != null && att.getApprovedBy() != null
                ? com.bosskin.core.UserEmployees.fullNameOf(att.getApprovedBy()) : null)
            .workFlags(calc.resolveWorkFlags(att, data, leave, policy))
            .leaves(allLeaves == null ? List.of() : allLeaves.stream().map(lr -> AttendanceDTO.DayViewRow.LeaveInfo.builder()
                .leaveRequestId(lr.getId())
                .leaveCode(lr.getLeaveType().getCode())
                .leaveMode(lr.getMode().name())
                .leaveStatus(lr.getStatus())
                .leaveApplied(lr.isApplied())
                .leaveProcessedByName(lr.getProcessedBy() != null
                    ? com.bosskin.core.UserEmployees.fullNameOf(lr.getProcessedBy()) : null)
                .leaveProcessedAt(lr.getProcessedAt())
                .leaveCreatedAt(lr.getCreatedAt())
                .leaveAmount(lr.getRequestedAmount())
                .leaveFromTime(lr.getMode() == LeaveRequest.Mode.HOUR_RANGE ? lr.getFromTime() : null)
                .leaveToTime(lr.getMode() == LeaveRequest.Mode.HOUR_RANGE ? lr.getToTime() : null)
                .build()).toList())
            .build();
    }

    /** Nhân viên có đang làm ở ngày {@code date} không: đã vào làm (hoặc chưa ghi ngày vào) và chưa quá ngày nghỉ. */
    static boolean employedOn(Employee e, LocalDate date) {
        if (e.getJoinDate() != null && e.getJoinDate().isAfter(date)) return false;
        return e.getLeaveDate() == null || !e.getLeaveDate().isBefore(date);
    }

    public List<Employee> resolveDayViewEmployees(User user, Company company, Long departmentId, Set<Long> scopeIds) {
        List<Employee> employees = employeeRepository.findAllByCompanyIdFetchDepartment(company.getId());
        Set<Long> selectedDeptScope = null;
        if (departmentId != null) {
            selectedDeptScope = deptScopeService.expandDepartmentsWithDescendants(Set.of(departmentId));
            if (selectedDeptScope.isEmpty()) {
                return List.of();
            }
        }
        if (scopeIds.contains(-1L)) {
            Employee self = access.getSelfEmployee(user);
            if (selectedDeptScope != null
                && (self.getDepartment() == null || !selectedDeptScope.contains(self.getDepartment().getId()))) {
                return List.of();
            }
            return List.of(self);
        }
        if (!scopeIds.isEmpty()) {
            Set<Long> deptScope = scopeIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
            if (deptScope.isEmpty()) {
                return List.of();
            }
            if (selectedDeptScope != null) {
                Set<Long> intersection = new HashSet<>(deptScope);
                intersection.retainAll(selectedDeptScope);
                if (intersection.isEmpty()) {
                    return List.of();
                }
                deptScope = intersection;
            }
            final Set<Long> finalDeptScope = deptScope;
            return employees.stream()
                .filter(e -> e.getDepartment() != null && finalDeptScope.contains(e.getDepartment().getId()))
                .toList();
        }
        if (selectedDeptScope != null) {
            final Set<Long> finalSelectedDeptScope = selectedDeptScope;
            return employees.stream()
                .filter(e -> e.getDepartment() != null && finalSelectedDeptScope.contains(e.getDepartment().getId()))
                .toList();
        }
        return employees;
    }

    /** Ghép giờ đã làm tròn / hiệu lực với ngày thật của mốc gốc (cùng ngày công hoặc lệch +N); thiếu mốc gốc thì coi là cùng ngày công. */
    public static java.time.LocalDateTime withDay(LocalDate workDate, LocalTime time, java.time.LocalDateTime original) {
        return AttendanceTimes.placeNear(workDate, time, original);
    }

    public com.bosskin.print.PrintPage timesheetPage(Employee employee, LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) > 92)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.pdf_range_invalid|93");
        var company = employee.getCompany();
        List<AttendanceDTO.TimesheetRow> rows = visibleTimesheetRows(employee, from, to);
        return timesheetPrinter.page(company.getName(), employee.getFullName(), employee.getEmployeeCode(),
            employee.getDepartment() != null ? employee.getDepartment().getName() : null, from, to, rows,
            com.bosskin.core.HrmCompany.of(company).isAttendanceDayNightMode(), com.bosskin.core.HrmCompany.of(company).isAttendanceOtEnabled(),
            LocaleContextHolder.getLocale());
    }

    public static String timesheetFileName(Employee employee, LocalDate from, LocalDate to) {
        var f = java.time.format.DateTimeFormatter.ofPattern("ddMMyyyy");
        return "bang-cong-" + employee.getEmployeeCode() + "-" + from.format(f) + "-" + to.format(f);
    }

    public ResponseEntity<byte[]> timesheetPdfResponse(Employee employee, LocalDate from, LocalDate to) {
        return com.bosskin.print.PrintResponse.pdf(com.bosskin.print.PrintPdf.render(timesheetPage(employee, from, to)), timesheetFileName(employee, from, to));
    }

    public com.bosskin.dto.storage.StorageLinkDTO timesheetLink(Employee employee, LocalDate from, LocalDate to) {
        return printCache.pdfLink(employee.getCompany().getId(), "timesheet", timesheetPage(employee, from, to), timesheetFileName(employee, from, to));
    }


    /** Nhân viên cần xem được: cùng công ty và trong phạm vi xem; người chỉ xem được bản thân thì chỉ xem chính mình. */
    private Employee requireViewableEmployee(User user, Long employeeId, String selfOnlyKey) {
        var employee = employeeRepository.findByIdAndCompanyId(employeeId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
        Set<Long> scopeIds = deptScopeService.resolvedScopes(user.getId(), "ATTENDANCE_VIEW");
        if (scopeIds.contains(-1L)) {
            if (!employeeId.equals(access.getSelfEmployee(user).getId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, selfOnlyKey);
        } else {
            access.requireViewScope(user, employee.getDepartment().getId());
        }
        return employee;
    }

    /** Bảng công theo tháng lương của một nhân viên (kỳ theo ngày chốt của công ty). */
    public List<AttendanceDTO.TimesheetRow> getTimesheet(User user, Long employeeId, int year, int month) {
        var employee = requireViewableEmployee(user, employeeId, "error.permission.self_only");
        var period = PayrollPeriod.of(year, month, com.bosskin.core.HrmCompany.of(employee.getCompany()).getPayrollCutoffDay());
        return visibleTimesheetRows(employee, period.from(), period.to());
    }

    /** Bảng công một nhân viên theo khoảng ngày bất kỳ. */
    public List<AttendanceDTO.TimesheetRow> getTimesheetRange(User user, Long employeeId, LocalDate from, LocalDate to) {
        var employee = requireViewableEmployee(user, employeeId, "error.permission.denied");
        return visibleTimesheetRows(employee, from, to);
    }

    /** Dòng bảng công như người quản lý nhìn thấy (công ty tắt "hiện vị trí lúc chấm" thì bỏ toạ độ). */
    private List<AttendanceDTO.TimesheetRow> visibleTimesheetRows(Employee employee, LocalDate from, LocalDate to) {
        List<AttendanceDTO.TimesheetRow> rows = timesheetRowsFor(employee, from, to);
        if (!com.bosskin.core.HrmCompany.of(employee.getCompany()).isShowPunchLocation()) rows.forEach(AttendanceViewService::clearPunchLocation);
        if (!com.bosskin.core.HrmCompany.workLocationsActive(employee.getCompany())) rows.forEach(AttendanceViewService::clearSavedLocation);
        return rows;
    }

    /** Các dòng bảng công của một NV (giống màn hình / file xuất) — dùng khi xuất và khi so sánh lúc nhập lại. */
    public List<AttendanceDTO.TimesheetRow> timesheetRowsFor(Employee employee, LocalDate from, LocalDate to) {
        Long employeeId = employee.getId();
        var company = employee.getCompany();
        var dayWin = access.dayWindow(company);
        LocalTime dayStart = dayWin.start(), dayEnd = dayWin.end();
        Map<LocalDate, List<Attendance>> attMap = attendanceRepository
            .findByEmployeeAndDateRange(employeeId, from, to)
            .stream().collect(Collectors.groupingBy(Attendance::getDate));
        Map<LocalDate, List<AttendanceRequest>> requestMap = attendanceRequestRepository
            .findByEmployeeAndDateRange(employeeId, from, to)
            .stream().collect(Collectors.groupingBy(AttendanceRequest::getRequestDate));
        Map<LocalDate, List<ShiftAssignment>> shiftMap = shiftAssignmentRepository
            .findByEmployeeAndDateRange(employeeId, from, to)
            .stream().collect(Collectors.groupingBy(ShiftAssignment::getWorkDate));
        Map<LocalDate, LeaveRequest> leaveMap = new java.util.HashMap<>();
        for (LeaveRequest lr : leaveRequestV2Repository.findApprovedByEmployeeAndDateRange(employeeId, from, to)) {
            for (LocalDate d = lr.getFromDate(); !d.isAfter(lr.getToDate()); d = d.plusDays(1))
                leaveMap.putIfAbsent(d, lr);
        }
        boolean otEnabled = com.bosskin.core.HrmCompany.of(company).isAttendanceOtEnabled();
        AttendancePolicy policy = calc.resolvePolicy(employee);
        List<AttendanceDTO.TimesheetRow> rows = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1))
            rows.addAll(buildTimesheetRows(d, attMap.getOrDefault(d, List.of()), shiftMap.get(d), requestMap.get(d), leaveMap.get(d), dayStart, dayEnd, otEnabled, policy));
        markCalendar(rows, employee, from, to);
        return rows;
    }

    public ResponseEntity<byte[]> exportTimesheet(User user, Long employeeId, LocalDate from, LocalDate to) {
        var employee = requireViewableEmployee(user, employeeId, "error.permission.denied");
        var company = employee.getCompany();
        List<AttendanceDTO.TimesheetRow> rows = visibleTimesheetRows(employee, from, to);
        return exporter.exportTimesheetRange(
            user.getCompany().getId(), user.getId(),
            employee.getFullName(), employee.getEmployeeCode(), from, to, rows,
            com.bosskin.core.HrmCompany.of(company).isAttendanceDayNightMode(), com.bosskin.core.HrmCompany.of(company).isAttendanceOtEnabled(),
            com.bosskin.core.HrmCompany.of(company).isShowPunchLocation(), LocaleContextHolder.getLocale());
    }

    public ResponseEntity<byte[]> exportDayView(User user, LocalDate date, Long departmentId) {
        Company company = access.getSelfCompany(user);
        List<AttendanceDTO.DayViewRow> rows = getDayView(user, date, departmentId);
        return exporter.exportDayView(user.getCompany().getId(), user.getId(), date, rows,
            com.bosskin.core.HrmCompany.of(company).isAttendanceDayNightMode(), com.bosskin.core.HrmCompany.of(company).isAttendanceOtEnabled(),
            com.bosskin.core.HrmCompany.of(company).isShowPunchLocation(), LocaleContextHolder.getLocale());
    }

    /** Bảng công một nhân viên dạng PDF (quyền xem công + phạm vi phòng ban, như xuất Excel bảng công). */
    public ResponseEntity<byte[]> timesheetPdf(User user, Long employeeId, LocalDate from, LocalDate to) {
        return timesheetPdfResponse(requireViewableEmployee(user, employeeId, "error.permission.denied"), from, to);
    }

    /** Nhân viên tải bảng công CỦA MÌNH dạng PDF. */
    public ResponseEntity<byte[]> selfTimesheetPdf(User user, LocalDate from, LocalDate to) {
        return timesheetPdfResponse(access.getSelfEmployee(user), from, to);
    }

    /** Link tải bảng công PDF từ kho tệp (đệm theo nội dung): quyền + phạm vi như {@link #timesheetPdf}. */
    public com.bosskin.dto.storage.StorageLinkDTO timesheetPdfLink(User user, Long employeeId, LocalDate from, LocalDate to) {
        return timesheetLink(requireViewableEmployee(user, employeeId, "error.permission.denied"), from, to);
    }

    /** Link tải bảng công PDF CỦA MÌNH từ kho tệp. */
    public com.bosskin.dto.storage.StorageLinkDTO selfTimesheetPdfLink(User user, LocalDate from, LocalDate to) {
        return timesheetLink(access.getSelfEmployee(user), from, to);
    }

}
