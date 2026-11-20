package com.bosskin.service;

import com.bosskin.core.WorkFlagCalculator;
import com.bosskin.entity.Attendance;
import com.bosskin.entity.AttendanceRequest;
import com.bosskin.entity.Company;
import com.bosskin.entity.Department;
import com.bosskin.entity.Employee;
import com.bosskin.entity.LeaveRequest;
import com.bosskin.entity.ShiftAssignment;
import org.springframework.stereotype.Service;

import com.bosskin.core.AttendanceTimes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Shared attendance calculation logic used by both AttendanceController and DashboardService.
 * Single source of truth for: policy resolution, row data computation, hours computation, work flags.
 */
@Service
public class AttendanceCalculationService {

    private static final Set<Integer> ALLOWED_ROUNDING = Set.of(1, 5, 15, 30, 60);

    private final Clock clock;
    private final com.bosskin.repository.HrmDepartmentSettingsRepository deptSettings;

    public AttendanceCalculationService(Clock clock, com.bosskin.repository.HrmDepartmentSettingsRepository deptSettings) {
        this.clock = clock;
        this.deptSettings = deptSettings;
    }

    // ── Public records ────────────────────────────────────────────────────────

    public record AttendancePolicy(
        Integer checkInToleranceMinutes,
        Integer checkOutToleranceMinutes,
        Integer roundingCheckInMinutes,
        Integer roundingCheckOutMinutes,
        Integer roundingWorkMinutes,
        /** V34: tối đa số phút tính công của một lượt chấm không theo ca (null = không giới hạn). */
        Integer noShiftMaxCountedMinutes
    ) {}

    public record ComputedHours(
        double actualHours,
        double regularDayHours,
        double otDayHours,
        double regularNightHours,
        double otNightHours
    ) {}

    public record AttendanceRowData(
        String shiftName,
        String shiftColor,
        LocalTime shiftStart,
        LocalTime shiftEnd,
        int breakMinutes,
        LocalTime checkIn,
        LocalTime checkOut,
        LocalTime effectiveCheckIn,
        LocalTime effectiveCheckOut,
        LocalTime flagCheckIn,
        LocalTime flagCheckOut,
        Attendance.Status status,
        LocalTime requestedCheckIn,
        AttendanceRequest.Status requestedCheckInStatus,
        LocalTime requestedCheckOut,
        AttendanceRequest.Status requestedCheckOutStatus,
        Integer requestedOvertimeMinutes,
        AttendanceRequest.OvertimeScope requestedOvertimeScope,
        AttendanceRequest.OvertimePeriod requestedOvertimePeriod,
        AttendanceRequest.Status requestedOvertimeStatus,
        Long attendanceId,
        double actualHours,
        double regularDayHours,
        double otDayHours,
        double regularNightHours,
        double otNightHours,
        /** Ca linh hoạt: số phút phải làm; null = ca cố định (Mốc 2b). */
        Integer flexRequiredMinutes,
        /** Kết quả tính giờ thô (kèm các khoảng giờ thật) để chia khung giờ công (V38); null khi không có giờ vào / ra. */
        AttendanceCalculator.Result bandCalc,
        /** V49: khoảng giờ OT (phút trong ngày, đến &gt; từ; qua nửa đêm đã cộng 1440) của các đơn OT theo khoảng giờ đã duyệt, còn áp dụng. */
        List<int[]> otRanges
    ) {}

    // ── Policy ────────────────────────────────────────────────────────────────

    public AttendancePolicy resolvePolicy(Employee employee) {
        Integer checkInTolerance = null, checkOutTolerance = null;
        Integer roundingCheckIn = null, roundingCheckOut = null, roundingWork = null;

        Department dept = employee != null ? employee.getDepartment() : null;
        while (dept != null) {
            var st = deptSettings.findById(dept.getId()).orElse(null);
            if (st != null) {
                if (checkInTolerance  == null && st.getCheckInToleranceMinutes()  != null) checkInTolerance  = st.getCheckInToleranceMinutes();
                if (checkOutTolerance == null && st.getCheckOutToleranceMinutes() != null) checkOutTolerance = st.getCheckOutToleranceMinutes();
                if (roundingCheckIn   == null && st.getRoundingCheckInMinutes()   != null) roundingCheckIn   = st.getRoundingCheckInMinutes();
                if (roundingCheckOut  == null && st.getRoundingCheckOutMinutes()  != null) roundingCheckOut  = st.getRoundingCheckOutMinutes();
                if (roundingWork      == null && st.getRoundingWorkMinutes()      != null) roundingWork      = st.getRoundingWorkMinutes();
            }
            dept = dept.getParent();
        }

        Company company = employee != null ? employee.getCompany() : null;
        if (company != null) {
            if (checkInTolerance  == null) checkInTolerance  = com.bosskin.core.HrmCompany.of(company).getCheckInToleranceMinutes();
            if (checkOutTolerance == null) checkOutTolerance = com.bosskin.core.HrmCompany.of(company).getCheckOutToleranceMinutes();
            if (roundingCheckIn   == null) roundingCheckIn   = com.bosskin.core.HrmCompany.of(company).getRoundingCheckInMinutes();
            if (roundingCheckOut  == null) roundingCheckOut  = com.bosskin.core.HrmCompany.of(company).getRoundingCheckOutMinutes();
            if (roundingWork      == null) roundingWork      = com.bosskin.core.HrmCompany.of(company).getRoundingWorkMinutes();
        }

        return new AttendancePolicy(
            normalizeTolerance(checkInTolerance),
            normalizeTolerance(checkOutTolerance),
            normalizeRounding(roundingCheckIn),
            normalizeRounding(roundingCheckOut),
            normalizeRounding(roundingWork),
            company != null && com.bosskin.core.HrmCompany.checkInWithoutShiftActive(company) ? com.bosskin.core.HrmCompany.of(company).getNoShiftMaxCountedMinutes() : null
        );
    }

    // ── Shift times ───────────────────────────────────────────────────────────

    public record ShiftTimes(
        String name, String color,
        LocalTime start, LocalTime end,
        LocalTime breakStart, LocalTime breakEnd,
        int breakMinutes
    ) {}

    /** Lay gio ca tu ShiftAssignment (ke ca custom). */
    public ShiftTimes resolveShiftTimes(ShiftAssignment assignment) {
        if (assignment == null) return new ShiftTimes(null, null, null, null, null, null, 0);
        LocalTime shiftStart, shiftEnd, breakStart = null, breakEnd = null;
        String shiftName, shiftColor = null;
        if (assignment.isCustom()) {
            shiftStart = assignment.getCustomStartTime();
            shiftEnd   = assignment.getCustomEndTime();
            breakStart = assignment.getCustomBreakStart();
            breakEnd   = assignment.getCustomBreakEnd();
            shiftName  = "Tuy chinh";
        } else if (assignment.getShift() != null) {
            var s = assignment.getShift();
            shiftStart = assignment.effectiveStartTime();
            shiftEnd   = assignment.effectiveEndTime();
            breakStart = assignment.effectiveBreakStart();
            breakEnd   = assignment.effectiveBreakEnd();
            shiftName  = s.getName();
            shiftColor = s.getColor();
        } else {
            return new ShiftTimes(null, null, null, null, null, null, 0);
        }
        int breakMinutes = 0;
        if (breakStart != null && breakEnd != null) {
            int bs = breakStart.toSecondOfDay() / 60, be = breakEnd.toSecondOfDay() / 60;
            if (be < bs) be += 1440;
            breakMinutes = be - bs;
        }
        return new ShiftTimes(shiftName, shiftColor, shiftStart, shiftEnd, breakStart, breakEnd, breakMinutes);
    }

    // ── Requests ──────────────────────────────────────────────────────────────

    public record ResolvedRequests(
        AttendanceRequest checkInRequest,
        AttendanceRequest appliedCheckInRequest,
        AttendanceRequest checkOutRequest,
        AttendanceRequest appliedCheckOutRequest,
        List<AttendanceRequest> overtimeRequests,
        List<AttendanceRequest> appliedOvertimeRequests,
        List<AttendanceRequest> appliedExtraRequests
    ) {}

    /** Phan loai va loc AttendanceRequest theo slot/ca. */
    public ResolvedRequests resolveRequests(List<AttendanceRequest> requests,
                                            ShiftAssignment assignment, int slotIndex) {
        AttendanceRequest checkInReq = null, appliedCheckInReq = null;
        AttendanceRequest checkOutReq = null, appliedCheckOutReq = null;
        List<AttendanceRequest> otReqs = new ArrayList<>(), appliedOtReqs = new ArrayList<>(), appliedExtraReqs = new ArrayList<>();
        if (requests != null) {
            for (AttendanceRequest r : requests) {
                if (r.getStatus() != AttendanceRequest.Status.APPROVED) continue;
                Long reqShiftId = r.getShiftAssignment() != null ? r.getShiftAssignment().getId() : null;
                if (assignment != null) {
                    if (reqShiftId != null && !reqShiftId.equals(assignment.getId())) continue;
                    if (reqShiftId == null && slotIndex > 0) continue;
                }
                switch (r.getRequestType()) {
                    case CHECK_IN  -> { checkInReq  = r; if (r.isApplied()) appliedCheckInReq  = r; }
                    case CHECK_OUT -> { checkOutReq = r; if (r.isApplied()) appliedCheckOutReq = r; }
                    case OT        -> { otReqs.add(r);   if (r.isApplied()) appliedOtReqs.add(r); }
                    case EXTRA     -> { otReqs.add(r);   if (r.isApplied()) appliedExtraReqs.add(r); }
                }
            }
        }
        return new ResolvedRequests(checkInReq, appliedCheckInReq, checkOutReq, appliedCheckOutReq,
            otReqs, appliedOtReqs, appliedExtraReqs);
    }

    // ── Effective check-in / check-out ────────────────────────────────────────

    /**
     * Check-in hiệu quả: đơn sửa giờ đã duyệt và áp dụng THAY THẾ giờ thực (A16) — để sửa
     * được cả trường hợp bấm nhầm/giờ thực sai; không có đơn thì dùng giờ thực.
     */
    public LocalTime resolveEffectiveCheckIn(Attendance att, ResolvedRequests req, ShiftTimes shift) {
        LocalTime actualCheckIn    = att != null && att.getCheckIn()  != null ? att.getCheckIn().toLocalTime()  : null;
        LocalTime requestedCheckIn = req.appliedCheckInRequest() != null ? req.appliedCheckInRequest().getRequestedCheckIn() : null;
        return requestedCheckIn != null ? requestedCheckIn : actualCheckIn;
    }

    /** Check-out hiệu quả: đơn đã áp dụng thay thế giờ thực (A16). */
    public LocalTime resolveEffectiveCheckOut(Attendance att, ResolvedRequests req, ShiftTimes shift) {
        LocalTime actualCheckOut    = att != null && att.getCheckOut() != null ? att.getCheckOut().toLocalTime() : null;
        LocalTime requestedCheckOut = req.appliedCheckOutRequest() != null ? req.appliedCheckOutRequest().getRequestedCheckOut() : null;
        return requestedCheckOut != null ? requestedCheckOut : actualCheckOut;
    }

    // ── Work hours ────────────────────────────────────────────────────────────

    /**
     * Tinh gio cong: thuc te, ngay thuong, OT ngay, dem thuong, OT dem.
     * Nhan check-in/out da round va approved OT requests.
     */
    public ComputedHours computeWorkHours(
        ShiftTimes shift,
        Integer checkInMin,
        Integer checkOutMin,
        LocalTime dayStart,
        LocalTime dayEnd,
        LocalTime leaveFrom,
        LocalTime leaveTo,
        ResolvedRequests req,
        boolean otEnabled,
        AttendancePolicy policy
    ) {
        var calc = (checkInMin == null || checkOutMin == null)
            ? AttendanceCalculator.Result.ZERO
            : rawCalc(shift, checkInMin, checkOutMin, dayStart, dayEnd, leaveFrom, leaveTo);

        int actualMin   = hoursToMinutes(calc.actualHours());
        int regDayMin   = hoursToMinutes(calc.regularDayHours());
        int regNightMin = hoursToMinutes(calc.regularNightHours());
        int otDayMin    = hoursToMinutes(calc.otDayHours());
        int otNightMin  = hoursToMinutes(calc.otNightHours());
        // A15: OT ngoài ca không vượt quá thời gian thực sự có mặt ngoài giờ ca
        int outsideBudget = hoursToMinutes(calc.outsideShiftHours());

        for (AttendanceRequest r : req.appliedOvertimeRequests()) {
            if (r.getRequestedOvertimeMinutes() == null || r.getRequestedOvertimeFrom() != null) continue;
            int overtimeMinutes = Math.max(0, r.getRequestedOvertimeMinutes());
            if (r.getRequestedOvertimeScope() == AttendanceRequest.OvertimeScope.IN_SHIFT) {
                if (r.getRequestedOvertimePeriod() == AttendanceRequest.OvertimePeriod.NIGHT) {
                    int moved = Math.min(overtimeMinutes, regNightMin); regNightMin -= moved; otNightMin += moved;
                } else {
                    int moved = Math.min(overtimeMinutes, regDayMin);   regDayMin   -= moved; otDayMin   += moved;
                }
            } else if (r.getRequestedOvertimeScope() == AttendanceRequest.OvertimeScope.OUTSIDE_SHIFT) {
                overtimeMinutes = Math.min(overtimeMinutes, outsideBudget);
                outsideBudget -= overtimeMinutes;
                actualMin += overtimeMinutes;
                if (r.getRequestedOvertimePeriod() == AttendanceRequest.OvertimePeriod.NIGHT) otNightMin += overtimeMinutes;
                else otDayMin += overtimeMinutes;
            }
        }
        // V49: đơn OT theo khoảng giờ — phần có mặt trong ca chuyển từ giờ thường sang OT, phần ngoài ca cộng thêm; ngày / đêm theo khung ban ngày
        List<int[]> ranges = otRanges(req);
        if (!ranges.isEmpty() && calc.regularIntervals() != null) {
            OtParts parts = rangeOvertime(calc.regularIntervals(), calc.outsideIntervals(), ranges);
            int ds = minuteOfDay(dayStart), de = dayEndMinute(dayEnd);
            int inAll = sumMinutes(parts.inShift());
            int inDay = Math.min(inAll, hoursToMinutes(AttendanceCalculator.dayHours(parts.inShift(), ds, de)));
            int movedDay = Math.min(inDay, regDayMin);
            int movedNight = Math.min(inAll - inDay, regNightMin);
            regDayMin -= movedDay;     otDayMin += movedDay;
            regNightMin -= movedNight; otNightMin += movedNight;
            int outAll = sumMinutes(parts.outside());
            int outDay = Math.min(outAll, hoursToMinutes(AttendanceCalculator.dayHours(parts.outside(), ds, de)));
            actualMin += outAll;
            otDayMin += outDay;
            otNightMin += outAll - outDay;
        }
        for (AttendanceRequest r : req.appliedExtraRequests()) {
            if (r.getRequestedOvertimeMinutes() == null) continue;
            int extraMinutes = Math.max(0, r.getRequestedOvertimeMinutes());
            actualMin += extraMinutes;
            if (r.getRequestedOvertimePeriod() == AttendanceRequest.OvertimePeriod.NIGHT) regNightMin += extraMinutes;
            else regDayMin += extraMinutes;
        }
        if (!otEnabled) {
            regDayMin += otDayMin; regNightMin += otNightMin;
            otDayMin = 0; otNightMin = 0;
        }
        if (policy.roundingWorkMinutes() != null) {
            regDayMin   = roundDownMinutes(regDayMin,   policy.roundingWorkMinutes());
            regNightMin = roundDownMinutes(regNightMin, policy.roundingWorkMinutes());
            otDayMin    = roundDownMinutes(otDayMin,    policy.roundingWorkMinutes());
            otNightMin  = roundDownMinutes(otNightMin,  policy.roundingWorkMinutes());
        }
        return new ComputedHours(actualMin / 60.0, regDayMin / 60.0, otDayMin / 60.0, regNightMin / 60.0, otNightMin / 60.0);
    }

    private AttendanceCalculator.Result rawCalc(ShiftTimes shift, int checkInMin, int checkOutMin,
                                                LocalTime dayStart, LocalTime dayEnd, LocalTime leaveFrom, LocalTime leaveTo) {
        ShiftAbs sa = ShiftAbs.of(shift);
        Integer[] leave = sa.leaveAbs(leaveFrom, leaveTo);
        return AttendanceCalculator.calculate(
            sa.start(), sa.end(), sa.breakStart(), sa.breakEnd(),
            checkInMin, checkOutMin, minuteOfDay(dayStart), dayEndMinute(dayEnd), leave[0], leave[1]);
    }

    // ── Display status ────────────────────────────────────────────────────────

    /**
     * Suy ra trang thai hien thi tu du lieu thuc te (khong luu DB).
     * - Approved  -> dung status da luu.
     * - Chua approved:
     *   + Co check-in + co ca + di tre qua tolerance -> LATE
     *   + Co check-in -> PRESENT
     *   + Khong check-in + co ca da ket thuc -> ABSENT
     *   + Khong check-in + ca chua ket thuc (chua toi gio / dang trong ca) -> null (chua tinh vang)
     *   + Khong co ca -> null
     */
    public Attendance.Status deriveDisplayStatus(
        Attendance att,
        ShiftAssignment assignment,
        LocalTime effectiveCheckIn,
        LocalTime flagCheckIn,
        LocalTime flagCheckOut,
        ShiftTimes shift,
        AttendancePolicy policy
    ) {
        if (att == null) return null;
        if (att.isApproved()) return att.getStatus();
        boolean hasCheckIn = effectiveCheckIn != null
            || (att.getOverrideCheckIn() != null)
            || (att.getCheckIn() != null);
        if (!hasCheckIn) {
            return assignment != null && shiftEnded(att.getDate(), shift) ? Attendance.Status.ABSENT : null;
        }
        if (shift.start() != null && shift.end() != null && flagCheckIn != null) {
            var flags = WorkFlagCalculator.calculate(
                shift.start(), shift.end(), flagCheckIn, flagCheckOut,
                0, 0, false,
                policy.checkInToleranceMinutes(), policy.checkOutToleranceMinutes());
            if (flags.contains(WorkFlagCalculator.Flag.LATE_IN)) return Attendance.Status.LATE;
        }
        return Attendance.Status.PRESENT;
    }

    /** Ca đã kết thúc chưa (ca qua đêm kết thúc hôm sau; không rõ giờ kết thúc → hết ngày). */
    public boolean shiftEnded(LocalDate date, ShiftTimes shift) {
        if (date == null) return true;
        LocalDateTime end;
        if (shift.end() == null) {
            end = date.plusDays(1).atStartOfDay();
        } else {
            boolean overnight = shift.start() != null && !shift.end().isAfter(shift.start());
            end = (overnight ? date.plusDays(1) : date).atTime(shift.end());
        }
        return !LocalDateTime.now(clock).isBefore(end);
    }

    // ── Row data (composite — dung cac ham tren, giu nguyen cho controller) ───

    public AttendanceRowData computeRowData(
        Attendance att,
        ShiftAssignment assignment,
        int slotIndex,
        List<AttendanceRequest> requests,
        LocalTime leaveFrom,
        LocalTime leaveTo,
        LocalTime dayStart,
        LocalTime dayEnd,
        boolean otEnabled,
        AttendancePolicy policy
    ) {
        ShiftTimes shift        = resolveShiftTimes(assignment);
        ResolvedRequests req    = resolveRequests(requests, assignment, slotIndex);

        LocalTime actualCheckIn  = att != null && att.getCheckIn()  != null ? att.getCheckIn().toLocalTime()  : null;
        LocalTime actualCheckOut = att != null && att.getCheckOut() != null ? att.getCheckOut().toLocalTime() : null;

        LocalTime effectiveCheckIn  = resolveEffectiveCheckIn(att, req, shift);
        LocalTime effectiveCheckOut = resolveEffectiveCheckOut(att, req, shift);
        // Giờ làm tính trên ngày giờ thật (hiệu số), làm tròn trên số phút tuyệt đối từ 00:00 ngày công
        LocalDateTime[] span = resolveEffectiveSpan(att, req, shift);
        Integer checkInMin  = span[0] == null ? null
            : roundUpMinutes(AttendanceTimes.minutesFrom(att.getDate(), span[0]), policy.roundingCheckInMinutes());
        Integer checkOutMin = span[1] == null ? null
            : roundDownMinutesAbs(AttendanceTimes.minutesFrom(att.getDate(), span[1]), policy.roundingCheckOutMinutes());
        LocalTime flagCheckIn       = roundUp  (req.appliedCheckInRequest()  != null ? req.appliedCheckInRequest().getRequestedCheckIn()   : actualCheckIn,  policy.roundingCheckInMinutes());
        LocalTime flagCheckOut      = roundDown(req.appliedCheckOutRequest() != null ? req.appliedCheckOutRequest().getRequestedCheckOut() : actualCheckOut, policy.roundingCheckOutMinutes());

        ComputedHours workHours = capFlexible(computeWorkHours(shift, checkInMin, checkOutMin,
            dayStart, dayEnd, leaveFrom, leaveTo, req, otEnabled, policy),
            assignment != null ? assignment.flexibleRequiredMinutes() : null);
        if (assignment == null) workHours = capNoShift(workHours, policy.noShiftMaxCountedMinutes());

        List<AttendanceRequest> otRequests = req.overtimeRequests();
        return new AttendanceRowData(
            shift.name(), shift.color(), shift.start(), shift.end(), shift.breakMinutes(),
            actualCheckIn, actualCheckOut, effectiveCheckIn, effectiveCheckOut, flagCheckIn, flagCheckOut,
            att != null ? att.getStatus() : null,
            req.checkInRequest()  != null ? req.checkInRequest().getRequestedCheckIn()   : null,
            req.checkInRequest()  != null ? req.checkInRequest().getStatus()             : null,
            req.checkOutRequest() != null ? req.checkOutRequest().getRequestedCheckOut() : null,
            req.checkOutRequest() != null ? req.checkOutRequest().getStatus()            : null,
            otRequests.isEmpty() ? null : otRequests.stream().mapToInt(r -> r.getRequestedOvertimeMinutes() != null ? r.getRequestedOvertimeMinutes() : 0).sum(),
            otRequests.isEmpty() ? null : otRequests.get(0).getRequestedOvertimeScope(),
            otRequests.isEmpty() ? null : otRequests.get(0).getRequestedOvertimePeriod(),
            otRequests.isEmpty() ? null : otRequests.get(0).getStatus(),
            att != null ? att.getId() : null,
            workHours.actualHours(), workHours.regularDayHours(), workHours.otDayHours(),
            workHours.regularNightHours(), workHours.otNightHours(),
            assignment != null ? assignment.flexibleRequiredMinutes() : null,
            (checkInMin == null || checkOutMin == null) ? null : rawCalc(shift, checkInMin, checkOutMin, dayStart, dayEnd, leaveFrom, leaveTo),
            otRanges(req)
        );
    }

    /** V49: khoảng giờ OT (phút trong ngày; đến ≤ từ thì cộng 1440) của các đơn OT theo khoảng giờ đã duyệt và còn áp dụng. */
    private static List<int[]> otRanges(ResolvedRequests req) {
        List<int[]> out = new ArrayList<>();
        for (AttendanceRequest r : req.appliedOvertimeRequests()) {
            if (r.getRequestedOvertimeFrom() == null || r.getRequestedOvertimeTo() == null) continue;
            int from = minuteOfDay(r.getRequestedOvertimeFrom());
            int to = minuteOfDay(r.getRequestedOvertimeTo());
            if (to <= from) to += 1440;
            out.add(new int[]{from, to});
        }
        return out;
    }

    /** Phần giờ có mặt rơi vào các khoảng OT, tách trong ca / ngoài ca. */
    record OtParts(List<int[]> inShift, List<int[]> outside) {}

    /**
     * V49: đặt từng khoảng OT lên trục tuyệt đối (hôm nay hoặc hôm sau — lấy bên chồng nhiều nhất với giờ có mặt, cho ca qua đêm)
     * rồi lấy phần trùng giờ có mặt, tách trong ca / ngoài ca. Mỗi phút chỉ tính cho một đơn (đơn chồng nhau không cộng đôi).
     */
    static OtParts rangeOvertime(List<int[]> regularIv, List<int[]> outsideIv, List<int[]> ranges) {
        List<int[]> presence = new ArrayList<>(regularIv);
        presence.addAll(outsideIv);
        List<int[]> used = new ArrayList<>(), inShift = new ArrayList<>(), outside = new ArrayList<>();
        for (int[] range : ranges) {
            int bestK = 0;
            long bestOverlap = -1;
            for (int k = 0; k <= 1; k++) {
                long ov = sumMinutes(AttendanceCalculator.intersectAll(presence,
                    List.of(new int[]{range[0] + k * 1440, range[1] + k * 1440})));
                if (ov > bestOverlap) { bestOverlap = ov; bestK = k; }
            }
            List<int[]> iv = AttendanceCalculator.subtractAll(
                List.of(new int[]{range[0] + bestK * 1440, range[1] + bestK * 1440}), used);
            inShift.addAll(AttendanceCalculator.intersectAll(regularIv, iv));
            outside.addAll(AttendanceCalculator.intersectAll(outsideIv, iv));
            used.addAll(iv);
        }
        return new OtParts(inShift, outside);
    }

    static int sumMinutes(List<int[]> iv) {
        int t = 0;
        for (int[] x : iv) t += x[1] - x[0];
        return t;
    }

    // ── Hours ─────────────────────────────────────────────────────────────────

    public ComputedHours computeHours(
        Attendance att,
        AttendanceRowData data,
        AttendancePolicy policy,
        LocalTime dayStart,
        LocalTime dayEnd,
        boolean useSnapshot
    ) {
        if (useSnapshot && att != null && att.isApproved()) {
            return new ComputedHours(
                att.getSnapActualHours()  != null ? att.getSnapActualHours()  : data.actualHours(),
                att.getSnapDayHours()     != null ? att.getSnapDayHours()     : data.regularDayHours(),
                att.getSnapDayOt()        != null ? att.getSnapDayOt()        : data.otDayHours(),
                att.getSnapNightHours()   != null ? att.getSnapNightHours()   : data.regularNightHours(),
                att.getSnapNightOt()      != null ? att.getSnapNightOt()      : data.otNightHours()
            );
        }
        boolean hasOverride = hasOverride(att);
        if (hasOverride) {
            double actual = 0, regDay = 0, regNight = 0;
            var c = overrideCalc(att, data, policy, dayStart, dayEnd);
            if (c != null) { actual = c.actualHours(); regDay = c.regularDayHours(); regNight = c.regularNightHours(); }
            double otDay   = att.getOverrideOtDayMinutes()   != null ? att.getOverrideOtDayMinutes()   / 60.0 : data.otDayHours();
            double otNight = att.getOverrideOtNightMinutes() != null ? att.getOverrideOtNightMinutes() / 60.0 : data.otNightHours();
            if (policy.roundingWorkMinutes() != null) {
                regDay   = roundDownHours(regDay,   policy.roundingWorkMinutes());
                regNight = roundDownHours(regNight, policy.roundingWorkMinutes());
                otDay    = roundDownHours(otDay,    policy.roundingWorkMinutes());
                otNight  = roundDownHours(otNight,  policy.roundingWorkMinutes());
            }
            var capped = capFlexible(new ComputedHours(actual, regDay, otDay, regNight, otNight), data.flexRequiredMinutes());
            return data.shiftStart() == null && data.flexRequiredMinutes() == null
                ? capNoShift(capped, policy.noShiftMaxCountedMinutes()) : capped;
        }
        return new ComputedHours(data.actualHours(), data.regularDayHours(), data.otDayHours(), data.regularNightHours(), data.otNightHours());
    }

    private static boolean hasOverride(Attendance att) {
        return att != null && (att.getOverrideCheckIn() != null || att.getOverrideCheckOut() != null
            || att.getOverrideOtDayMinutes() != null || att.getOverrideOtNightMinutes() != null);
    }

    /** Tính giờ theo giờ sửa tay (giờ nghỉ đặt giữa khoảng làm); null nếu thiếu giờ vào hoặc ra. */
    private AttendanceCalculator.Result overrideCalc(Attendance att, AttendanceRowData data, AttendancePolicy policy,
                                                     LocalTime dayStart, LocalTime dayEnd) {
        // Giờ sửa tay là ngày giờ đầy đủ; đầu không sửa lấy giờ thật. Hiệu số thật, không đoán qua đêm.
        LocalDateTime ovInAt  = att.getOverrideCheckInAt()  != null ? att.getOverrideCheckInAt()  : att.getCheckIn();
        LocalDateTime ovOutAt = att.getOverrideCheckOutAt() != null ? att.getOverrideCheckOutAt() : att.getCheckOut();
        if (ovInAt == null || ovOutAt == null) return null;
        int ovBreakMin = att.getOverrideBreakMinutes() != null ? att.getOverrideBreakMinutes() : data.breakMinutes();
        int ovCI = roundUpMinutes(AttendanceTimes.minutesFrom(att.getDate(), ovInAt), policy.roundingCheckInMinutes());
        int ovCO = roundDownMinutesAbs(AttendanceTimes.minutesFrom(att.getDate(), ovOutAt), policy.roundingCheckOutMinutes());
        int brkStart = ovCI + (Math.max(0, ovCO - ovCI) - ovBreakMin) / 2;
        ShiftAbs sa = ShiftAbs.of(data.shiftStart(), data.shiftEnd(), null, null);
        return AttendanceCalculator.calculate(sa.start(), sa.end(),
            ovBreakMin > 0 ? brkStart : null, ovBreakMin > 0 ? brkStart + ovBreakMin : null,
            ovCI, ovCO, minuteOfDay(dayStart), dayEndMinute(dayEnd), null, null);
    }

    // ── Khung giờ công (V38) ──────────────────────────────────────────────────

    /**
     * Ghi snapshot giờ theo khung vào công vừa duyệt: tính năng tắt / chưa có khung → xoá. Giờ thường và giờ tăng ca lấy từ
     * snapshot cuối cùng ({@code snap}, đã qua làm tròn, giới hạn, sửa tay); khoảng giờ thật dùng làm tỉ trọng chia khung.
     */
    public void applyBandSnapshot(Attendance att, AttendanceRowData data, ComputedHours snap, AttendancePolicy policy,
                                  LocalTime dayStart, LocalTime dayEnd, Company company,
                                  List<com.bosskin.entity.TimeBand> bands) {
        AttendanceCalculator.Result raw = hasOverride(att) ? overrideCalc(att, data, policy, dayStart, dayEnd) : data.bandCalc();
        // V95: ô giờ luôn được ghi (không phụ thuộc tính năng / cấu hình khung giờ)
        att.writeHourMinutes(splitByHour(raw, data, snap));
        if (company == null || !com.bosskin.core.HrmCompany.timeBandActive(company) || bands == null || bands.isEmpty()) {
            att.writeBandMinutes(null);
            return;
        }
        List<TimeBandSplitter.Band> defs = bands.stream()
            .map(b -> new TimeBandSplitter.Band(b.getCode(), b.startMinute(), b.endMinute())).toList();
        att.writeBandMinutes(splitMinutes(defs, true, raw, data, snap));
    }

    /**
     * Phút theo ô giờ của một công ĐÃ DUYỆT dựng lại từ dữ liệu chấm công, tổng phút lấy đúng từ {@code snap} (các số đã chốt lúc duyệt)
     * — dùng để bù {@code snap_hour_minutes} cho công duyệt trước V95; không đổi bất kỳ số giờ nào đã chốt.
     */
    public java.util.Map<String, int[]> hourMinutes(Attendance att, AttendanceRowData data, ComputedHours snap, AttendancePolicy policy,
                                                    LocalTime dayStart, LocalTime dayEnd) {
        AttendanceCalculator.Result raw = hasOverride(att) ? overrideCalc(att, data, policy, dayStart, dayEnd) : data.bandCalc();
        return splitByHour(raw, data, snap);
    }

    /**
     * V95: chia phút theo từng ô 1 giờ của trục phút tuyệt đối (ô h = [h×60, h×60+60) kể từ 00:00 ngày công). Tổng phút thường /
     * tăng ca của các ô luôn bằng đúng tổng của {@code snap}; phần không biết thuộc giờ nào (nhóm có tổng mà không có khoảng giờ)
     * ghi vào ô "x".
     */
    java.util.Map<String, int[]> splitByHour(AttendanceCalculator.Result raw, AttendanceRowData data, ComputedHours snap) {
        List<int[]> regular = raw != null && raw.regularIntervals() != null ? raw.regularIntervals() : List.of();
        List<int[]> outside = raw != null && raw.outsideIntervals() != null ? raw.outsideIntervals() : List.of();
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (List<int[]> ivs : List.of(regular, outside))
            for (int[] iv : ivs) { lo = Math.min(lo, iv[0]); hi = Math.max(hi, iv[1]); }
        int regularTotal = hoursToMinutes(snap.regularDayHours() + snap.regularNightHours());
        int otTotal = hoursToMinutes(snap.otDayHours() + snap.otNightHours());
        java.util.Map<String, int[]> out = new java.util.LinkedHashMap<>();
        if (lo != Integer.MAX_VALUE) {
            List<TimeBandSplitter.Band> slots = new ArrayList<>();
            for (int h = Math.floorDiv(lo, 60); h * 60 < hi; h++)
                slots.add(new TimeBandSplitter.Band(Integer.toString(h), h * 60, h * 60 + 60));
            out.putAll(splitMinutes(slots, false, raw, data, snap));
        }
        int regLeft = regularTotal, otLeft = otTotal;
        for (int[] m : out.values()) { regLeft -= m[0]; otLeft -= m[1]; }
        if (regLeft > 0 || otLeft > 0) out.put("x", new int[]{Math.max(0, regLeft), Math.max(0, otLeft)});
        return out;
    }

    /** Phần chia dùng chung cho khung giờ công ty và ô giờ: chỉ khác danh sách khung và có lặp theo ngày hay không. */
    private java.util.Map<String, int[]> splitMinutes(List<TimeBandSplitter.Band> defs, boolean wrap,
                                                      AttendanceCalculator.Result raw, AttendanceRowData data, ComputedHours snap) {
        List<int[]> regular = raw != null && raw.regularIntervals() != null ? raw.regularIntervals() : List.of();
        List<int[]> outside = raw != null && raw.outsideIntervals() != null ? raw.outsideIntervals() : List.of();
        int regularTotal = hoursToMinutes(snap.regularDayHours() + snap.regularNightHours());
        int otTotal = hoursToMinutes(snap.otDayHours() + snap.otNightHours());
        // V49: đơn OT theo khoảng giờ → phút OT chia theo khung đúng từng phút của khoảng giờ (phần ngoài mọi khung không dồn sang khung nào);
        // phần OT còn lại (đơn cũ số phút, giờ ngoài đơn) chia theo giờ có mặt như trước trên phần giờ chưa bị đơn khoảng giờ chiếm.
        List<int[]> otIv = new ArrayList<>();
        List<int[]> ranges = data.otRanges() != null ? data.otRanges() : List.of();
        if (!ranges.isEmpty()) {
            OtParts parts = rangeOvertime(regular, outside, ranges);
            otIv.addAll(parts.inShift());
            otIv.addAll(parts.outside());
        }
        int explicitTotal = Math.min(otTotal, sumMinutes(otIv));
        int[] explicit = explicitTotal > 0 ? TimeBandSplitter.distribute(defs, otIv, explicitTotal, wrap) : new int[defs.size()];
        var split = TimeBandSplitter.split(defs,
            otIv.isEmpty() ? regular : AttendanceCalculator.subtractAll(regular, otIv),
            otIv.isEmpty() ? outside : AttendanceCalculator.subtractAll(outside, otIv),
            regularTotal, otTotal - explicitTotal, wrap);
        java.util.Map<String, Integer> explicitByCode = new java.util.HashMap<>();
        for (int i = 0; i < defs.size(); i++) explicitByCode.put(defs.get(i).code(), explicit[i]);
        java.util.Map<String, int[]> stored = new java.util.LinkedHashMap<>();
        split.forEach((code, m) -> {
            int ot = m.ot() + explicitByCode.getOrDefault(code, 0);
            if (m.regular() > 0 || ot > 0) stored.put(code, new int[]{m.regular(), ot});
        });
        return stored;
    }

    // ── Ca linh hoạt (Mốc 2b) ───────────────────────────────────────────────

    /**
     * Ca linh hoạt: giờ công thường không vượt quá số phút phải làm (phần dư trong khung không
     * tự thành tăng ca — tăng ca vẫn cần đơn). Chia lại tỉ lệ ngày/đêm theo phần được tính.
     */
    public static ComputedHours capFlexible(ComputedHours h, Integer requiredMinutes) {
        if (requiredMinutes == null || requiredMinutes <= 0) return h;
        double regular = h.regularDayHours() + h.regularNightHours();
        double cap = requiredMinutes / 60.0;
        if (regular <= cap || regular <= 0) return h;
        double f = cap / regular;
        return new ComputedHours(h.actualHours(), h.regularDayHours() * f, h.otDayHours(),
            h.regularNightHours() * f, h.otNightHours());
    }

    /**
     * V34: công không theo ca — tổng giờ tính công (thường + tăng ca) không vượt {@code maxMinutes};
     * phần dư bị bỏ, các thành phần chia lại theo tỉ lệ.
     */
    public static ComputedHours capNoShift(ComputedHours h, Integer maxMinutes) {
        if (maxMinutes == null || maxMinutes <= 0) return h;
        double cap = maxMinutes / 60.0;
        double total = h.regularDayHours() + h.regularNightHours() + h.otDayHours() + h.otNightHours();
        double actual = Math.min(h.actualHours(), cap);
        if (total <= cap || total <= 0) return new ComputedHours(actual, h.regularDayHours(), h.otDayHours(),
            h.regularNightHours(), h.otNightHours());
        double f = cap / total;
        return new ComputedHours(actual, h.regularDayHours() * f, h.otDayHours() * f,
            h.regularNightHours() * f, h.otNightHours() * f);
    }

    /** Ca linh hoạt thiếu giờ quá dung sai vào ca → coi là đi muộn (thiếu giờ). */
    public static boolean flexibleShort(double regularHours, Integer requiredMinutes, Integer toleranceMinutes) {
        if (requiredMinutes == null) return false;
        int tol = toleranceMinutes != null ? toleranceMinutes : 15;
        return regularHours * 60 < requiredMinutes - tol - 0.5;
    }

    /**
     * Trạng thái + cờ khi duyệt cho ca linh hoạt: không so giờ vào với giờ bắt đầu khung,
     * chỉ xét đủ số phút. Trả null nếu không phải ca linh hoạt (giữ cách tính ca cố định).
     */
    public FlexOutcome flexibleOutcome(AttendanceRowData data, ComputedHours snap, boolean onLeave,
                                       Attendance.Status computedStatus, AttendancePolicy policy) {
        if (data.flexRequiredMinutes() == null) return null;
        double regular = snap.regularDayHours() + snap.regularNightHours();
        boolean shortHours = flexibleShort(regular, data.flexRequiredMinutes(), policy.checkInToleranceMinutes());
        java.util.Set<WorkFlagCalculator.Flag> flags = java.util.EnumSet.noneOf(WorkFlagCalculator.Flag.class);
        if (snap.otDayHours() + snap.otNightHours() > 0) flags.add(WorkFlagCalculator.Flag.OVERTIME);
        Attendance.Status status = computedStatus;
        if (computedStatus == Attendance.Status.PRESENT || computedStatus == Attendance.Status.LATE) {
            status = shortHours && !onLeave ? Attendance.Status.LATE : Attendance.Status.PRESENT;
            flags.add(status == Attendance.Status.LATE ? WorkFlagCalculator.Flag.LATE_IN : WorkFlagCalculator.Flag.ON_TIME);
        }
        return new FlexOutcome(status, WorkFlagCalculator.serialize(flags));
    }

    public record FlexOutcome(Attendance.Status status, String workFlags) {}

    // ── Work flags ────────────────────────────────────────────────────────────

    public String resolveWorkFlags(Attendance att, AttendanceRowData data, LeaveRequest leave, AttendancePolicy policy) {
        if (att != null && att.isApproved() && att.getWorkFlags() != null) {
            return att.getWorkFlags();
        }
        LocalTime flagCheckIn;
        if (att != null && att.getOverrideCheckIn() != null) flagCheckIn = att.getOverrideCheckIn();
        else if (data.flagCheckIn() != null) flagCheckIn = data.flagCheckIn();
        else flagCheckIn = data.effectiveCheckIn() != null ? roundUp(data.effectiveCheckIn(), policy.roundingCheckInMinutes()) : null;

        LocalTime flagCheckOut;
        if (att != null && att.getOverrideCheckOut() != null) flagCheckOut = att.getOverrideCheckOut();
        else if (data.flagCheckOut() != null) flagCheckOut = data.flagCheckOut();
        else flagCheckOut = data.effectiveCheckOut() != null ? roundDown(data.effectiveCheckOut(), policy.roundingCheckOutMinutes()) : null;

        if (flagCheckIn == null || flagCheckOut == null) {
            double otDay   = att != null && att.getOverrideOtDayMinutes()   != null ? att.getOverrideOtDayMinutes()   / 60.0 : data.otDayHours();
            double otNight = att != null && att.getOverrideOtNightMinutes() != null ? att.getOverrideOtNightMinutes() / 60.0 : data.otNightHours();
            return (otDay > 0 || otNight > 0) ? "OVERTIME" : null;
        }
        double otDay   = att != null && att.getOverrideOtDayMinutes()   != null ? att.getOverrideOtDayMinutes()   / 60.0 : data.otDayHours();
        double otNight = att != null && att.getOverrideOtNightMinutes() != null ? att.getOverrideOtNightMinutes() / 60.0 : data.otNightHours();
        if (data.flexRequiredMinutes() != null) {
            var h = new ComputedHours(data.actualHours(), data.regularDayHours(), otDay, data.regularNightHours(), otNight);
            return flexibleOutcome(data, h, leave != null, Attendance.Status.PRESENT, policy).workFlags();
        }
        var flags = WorkFlagCalculator.calculate(
            data.shiftStart(), data.shiftEnd(), flagCheckIn, flagCheckOut,
            otDay, otNight, leave != null, policy.checkInToleranceMinutes(), policy.checkOutToleranceMinutes());
        return WorkFlagCalculator.serialize(flags);
    }

    // ── Status helpers ────────────────────────────────────────────────────────

    /**
     * Có mặt thực sự:
     * - Đã approved → dùng snapshot
     * - Chưa approved → có checkIn hoặc overrideCheckIn
     */
    public boolean isActuallyPresent(Attendance a) {
        if (a.isApproved()) {
            if (a.getStatus() == Attendance.Status.ABSENT || a.getStatus() == Attendance.Status.LEAVE) return false;
            double snap = (a.getSnapActualHours()  != null ? a.getSnapActualHours()  : 0)
                        + (a.getSnapDayHours()     != null ? a.getSnapDayHours()     : 0)
                        + (a.getSnapDayOt()        != null ? a.getSnapDayOt()        : 0)
                        + (a.getSnapNightHours()   != null ? a.getSnapNightHours()   : 0)
                        + (a.getSnapNightOt()      != null ? a.getSnapNightOt()      : 0);
            return snap > 0 || a.getStatus() == Attendance.Status.PRESENT || a.getStatus() == Attendance.Status.LATE;
        }
        return a.getCheckIn() != null || a.getOverrideCheckIn() != null;
    }

    /**
     * Đi muộn:
     * - Đã approved → đọc workFlags (LATE_IN)
     * - Chưa approved → không thể biết chắc (workFlags chưa được tính)
     */
    public boolean isLate(Attendance a) {
        if (a.isApproved() && a.getWorkFlags() != null) {
            return WorkFlagCalculator.deserialize(a.getWorkFlags()).contains(WorkFlagCalculator.Flag.LATE_IN);
        }
        return false;
    }

    /**
     * Vang mat:
     * - Da approved -> status == ABSENT
     * - Chua approved -> co ca (hasShift=true) ma khong co check-in/override
     */
    public boolean isAbsent(Attendance a, boolean hasShift) {
        if (a.isApproved()) return Attendance.Status.ABSENT == a.getStatus();
        return hasShift && a.getCheckIn() == null && a.getOverrideCheckIn() == null;
    }

    // ── Trục thời gian tuyệt đối ──────────────────────────────────────────────

    /** Giờ vào / ra hiệu quả bằng ngày giờ thật: đơn đã duyệt thay giờ thật (A16); giờ trong đơn chỉ có HH:mm nên ghép ngày theo ca / giờ vào. */
    LocalDateTime[] resolveEffectiveSpan(Attendance att, ResolvedRequests req, ShiftTimes shift) {
        if (att == null || att.getDate() == null) return new LocalDateTime[]{null, null};
        LocalDateTime in = att.getCheckIn();
        LocalTime reqIn = req.appliedCheckInRequest() != null ? req.appliedCheckInRequest().getRequestedCheckIn() : null;
        if (reqIn != null) in = AttendanceTimes.resolveIn(att.getDate(), reqIn, shift.start());
        LocalDateTime out = att.getCheckOut();
        LocalTime reqOut = req.appliedCheckOutRequest() != null ? req.appliedCheckOutRequest().getRequestedCheckOut() : null;
        if (reqOut != null) out = AttendanceTimes.resolveOut(att.getDate(), reqOut, in, shift.start(), shift.end());
        return new LocalDateTime[]{in, out};
    }

    private static int minuteOfDay(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    /** Giờ kết thúc "ban ngày": 23:59 nghĩa là hết ngày (24:00) — nếu không, phút 23:59–00:00 bị tính nhầm là giờ đêm (ca 22:00–06:00 ra 7h59 giờ ngày). */
    private static int dayEndMinute(LocalTime t) {
        return t.getHour() == 23 && t.getMinute() == 59 ? 24 * 60 : minuteOfDay(t);
    }

    /** Ca + giờ nghỉ + giờ nghỉ phép quy về số phút tuyệt đối từ 00:00 ngày công (ca qua đêm: kết thúc &gt; 1440). */
    private record ShiftAbs(Integer start, Integer end, Integer breakStart, Integer breakEnd) {
        static ShiftAbs of(ShiftTimes s) {
            return of(s.start(), s.end(), s.breakStart(), s.breakEnd());
        }

        static ShiftAbs of(LocalTime start, LocalTime end, LocalTime bs, LocalTime be) {
            if (start == null || end == null) return new ShiftAbs(null, null, null, null);
            int ss = minuteOfDay(start), se = minuteOfDay(end);
            if (se <= ss) se += AttendanceTimes.DAY_MINUTES;
            Integer b1 = null, b2 = null;
            if (bs != null && be != null) {
                int x = minuteOfDay(bs);
                int dur = (minuteOfDay(be) - x + AttendanceTimes.DAY_MINUTES) % AttendanceTimes.DAY_MINUTES;
                if (x < ss) x += AttendanceTimes.DAY_MINUTES; // nghỉ sau nửa đêm của ca qua đêm
                if (dur > 0) { b1 = x; b2 = x + dur; }
            }
            return new ShiftAbs(ss, se, b1, b2);
        }

        Integer[] leaveAbs(LocalTime from, LocalTime to) {
            if (from == null || to == null) return new Integer[]{null, null};
            int lf = minuteOfDay(from);
            int dur = (minuteOfDay(to) - lf + AttendanceTimes.DAY_MINUTES) % AttendanceTimes.DAY_MINUTES;
            if (dur == 0) return new Integer[]{null, null};
            if (start != null && end != null && end > AttendanceTimes.DAY_MINUTES && lf < start) lf += AttendanceTimes.DAY_MINUTES;
            return new Integer[]{lf, lf + dur};
        }
    }

    /** Làm tròn LÊN theo bước phút trên số phút tuyệt đối (không quấn qua nửa đêm như LocalTime). */
    static int roundUpMinutes(int minutes, Integer step) {
        if (step == null || step <= 1) return minutes;
        return Math.floorDiv(minutes + step - 1, step) * step;
    }

    /** Làm tròn XUỐNG theo bước phút trên số phút tuyệt đối. */
    static int roundDownMinutesAbs(int minutes, Integer step) {
        if (step == null || step <= 1) return minutes;
        return Math.floorDiv(minutes, step) * step;
    }

    // ── Time helpers ──────────────────────────────────────────────────────────

    public LocalTime roundUp(LocalTime value, Integer stepMinutes) {
        if (value == null || stepMinutes == null || stepMinutes <= 1) return value;
        int total = value.getHour() * 60 + value.getMinute();
        int rounded = ((total + stepMinutes - 1) / stepMinutes) * stepMinutes;
        rounded = rounded % (24 * 60);
        return LocalTime.of(rounded / 60, rounded % 60);
    }

    public LocalTime roundDown(LocalTime value, Integer stepMinutes) {
        if (value == null || stepMinutes == null || stepMinutes <= 1) return value;
        int total = value.getHour() * 60 + value.getMinute();
        int rounded = (total / stepMinutes) * stepMinutes;
        rounded = rounded % (24 * 60);
        return LocalTime.of(rounded / 60, rounded % 60);
    }

    public int roundDownMinutes(int minutes, Integer stepMinutes) {
        if (stepMinutes == null || stepMinutes <= 1) return Math.max(0, minutes);
        return Math.max(0, (minutes / stepMinutes) * stepMinutes);
    }

    public double roundDownHours(double hours, Integer stepMinutes) {
        if (stepMinutes == null || stepMinutes <= 1) return hours;
        int mins = (int) Math.floor(hours * 60.0 + 1e-9);
        return roundDownMinutes(mins, stepMinutes) / 60.0;
    }

    public int hoursToMinutes(double hours) {
        return (int) Math.round(hours * 60.0);
    }

    public LocalTime chooseEarlier(LocalTime actual, LocalTime requested, LocalTime shiftStart, LocalTime shiftEnd) {
        if (actual == null) return requested;
        if (requested == null) return actual;
        return compareTimeline(actual, requested, shiftStart, shiftEnd) <= 0 ? actual : requested;
    }

    public LocalTime chooseLater(LocalTime actual, LocalTime requested, LocalTime shiftStart, LocalTime shiftEnd) {
        if (actual == null) return requested;
        if (requested == null) return actual;
        return compareTimeline(actual, requested, shiftStart, shiftEnd) >= 0 ? actual : requested;
    }

    // ── Internals ─────────────────────────────────────────────────────────────

    private int compareTimeline(LocalTime a, LocalTime b, LocalTime shiftStart, LocalTime shiftEnd) {
        return Integer.compare(toTimelineMinutes(a, shiftStart, shiftEnd), toTimelineMinutes(b, shiftStart, shiftEnd));
    }

    private int toTimelineMinutes(LocalTime time, LocalTime shiftStart, LocalTime shiftEnd) {
        int minutes = time.toSecondOfDay() / 60;
        boolean overnight = shiftStart != null && shiftEnd != null && !shiftEnd.isAfter(shiftStart);
        if (overnight && time.isBefore(shiftStart)) minutes += 1440;
        return minutes;
    }

    private Integer normalizeTolerance(Integer minutes) {
        return (minutes == null || minutes < 0) ? null : minutes;
    }

    private Integer normalizeRounding(Integer minutes) {
        return (minutes != null && ALLOWED_ROUNDING.contains(minutes)) ? minutes : null;
    }
}
