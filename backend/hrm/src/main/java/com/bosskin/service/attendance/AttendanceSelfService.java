package com.bosskin.service.attendance;

import com.bosskin.core.PayrollPeriod;
import com.bosskin.dto.attendance.AttendanceDTO;
import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.company.Department;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.location.EmployeeLocation;
import com.bosskin.entity.shift.ShiftAssignment;
import com.bosskin.entity.account.User;
import com.bosskin.entity.location.WorkLocation;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.location.EmployeeLocationRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.shift.ShiftAssignmentRepository;
import com.bosskin.service.attendance.AttendanceCalculationService;
import com.bosskin.service.attendance.AttendancePunchService.ShiftTarget;
import com.bosskin.service.attendance.AttendancePunchService.ShiftWindow;
import com.bosskin.service.attendance.AttendancePunchService.Slot;
import com.bosskin.service.attendance.AttendancePunchService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.bosskin.service.attendance.FaceService;
import com.bosskin.service.location.IpCheckService;
import com.bosskin.service.timeclock.PunchPhotoService;
import com.bosskin.service.location.WorkLocationService;

/** Nhân viên tự chấm công: trạng thái hôm nay, chấm vào / ra (GPS, IP, thiết bị, khuôn mặt), lịch sử. */
@Service
@RequiredArgsConstructor
public class AttendanceSelfService {

    private final AttendanceRepository attendanceRepository;
    private final CompanyRepository companyRepository;
    private final EmployeeRepository employeeRepository;
    private final ShiftAssignmentRepository shiftAssignmentRepository;
    private final EmployeeLocationRepository employeeLocationRepository;
    private final AttendanceCalculationService calc;
    private final com.bosskin.service.location.WorkLocationService workLocationService;
    private final com.bosskin.service.attendance.FaceService faceService;
    private final com.bosskin.service.location.IpCheckService ipCheckService;
    private final com.bosskin.service.timeclock.PunchPhotoService punchPhotoService;
    private final java.time.Clock clock;
    private final com.bosskin.service.attendance.PeriodLockService periodLockService;
    private final com.bosskin.service.attendance.AttendanceAlertService alertService;
    private final AttendancePunchService punch;
    private final com.bosskin.repository.setting.HrmDepartmentSettingsRepository deptSettings;
    private final AttendanceAccess access;
    private final AttendanceSlots slots;
    public AttendanceDTO.SelfTodayResponse getSelfToday(User user, Locale locale, LocalDate date) {
        return buildSelfToday(user, date, locale);
    }

    public Map<String, Object> selfPlace(User user, double latitude, double longitude) {
        // Chỉ để hiển thị: tài khoản chưa gắn nhân viên (vd. admin công ty) vẫn xem được mình đang đứng ở địa điểm nào
        WorkLocation l = workLocationService.matchSaved(access.getSelfCompany(user), latitude, longitude);
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("name", l != null ? l.getName() : null);
        out.put("code", l != null ? l.getCode() : null);
        return out;
    }

    public List<AttendanceDTO.Response> getSelfHistory(User user, int year, int month) {
        var employee = access.getSelfEmployee(user);
        var period = PayrollPeriod.of(year, month, com.bosskin.core.HrmCompany.of(employee.getCompany()).getPayrollCutoffDay());
        List<AttendanceDTO.Response> history = attendanceRepository
            .findByEmployeeAndDateRange(employee.getId(), period.from(), period.to())
            .stream()
            .sorted(Comparator.comparing(Attendance::getDate).thenComparing(Attendance::getId).reversed())
            .map(AttendanceDTO.Response::fromSelf)
            .toList();
        if (!com.bosskin.core.HrmCompany.workLocationsActive(employee.getCompany())) history.forEach(AttendanceDTO.Response::clearSavedLocation);
        return history;
    }

    public AttendanceDTO.SelfTodayResponse updateSelfAttendanceSetting(User user, Locale locale, Map<String, Boolean> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        Company company = access.getSelfCompany(user);
        com.bosskin.core.HrmCompany.update(company, s -> s.setSelfAttendanceEnabled(enabled));
        companyRepository.save(company);
        return buildSelfToday(user, null, locale);
    }

    @Transactional
    public AttendanceDTO.SelfTodayResponse selfCheckIn(User user, Map<String, Object> body, String deviceId, Locale locale) {
        var employee = access.getSelfEmployee(user);
        validateSelfAttendanceEnabled(user);
        LocalDateTime now = LocalDateTime.now(clock);
        ShiftTarget target = punch.requireCheckInTarget(employee, access.getSelfCompany(user), now);
        periodLockService.requireOpen(user.getCompany().getId(), target.attendance().getDate());
        Attendance.Status status = punch.checkInStatus(employee, target, now);
        Double lat = numberOrNull(body, "latitude");
        Double lng = numberOrNull(body, "longitude");
        validateGpsSignal(employee, target.shiftAssignment(), body);
        requireBoundDevice(employee, deviceId);
        validateCheckInLocation(employee, target.shiftAssignment(), lat, lng);
        var faceIn = faceService.check(employee, embeddingOrNull(body), stringOrNull(body, "faceModelVersion"));
        if (faceIn != null) {
            target.attendance().setCheckInFaceResult(faceIn.result().name());
            target.attendance().setCheckInFaceDistance(faceIn.distance() == null ? null : java.math.BigDecimal.valueOf(faceIn.distance()));
        }
        var ipIn = ipCheckService.check(employee, com.bosskin.util.ClientIp.current());
        ipCheckService.enforce(employee, ipIn);
        if (ipIn != null) {
            target.attendance().setCheckInIp(ipIn.ip());
            target.attendance().setCheckInIpResult(ipIn.result());
        }
        target.attendance().setCheckInPhotoKey(punchPhotoService.save(employee, user, stringOrNull(body, "facePhoto"), true));
        target.attendance().setCheckIn(now);
        target.attendance().setStatus(status);
        target.attendance().setCheckInLatitude(lat);
        target.attendance().setCheckInLongitude(lng);
        target.attendance().setCheckInLocation(workLocationService.matchSaved(employee.getCompany(), lat, lng));
        target.attendance().setCheckInNote(punchNote(user, body));
        attendanceRepository.save(target.attendance());
        boolean lateAlerted = status == Attendance.Status.LATE && target.shiftStart() != null
            && alertService.lateCheckIn(employee, target.attendance(), now, target.shiftStart());
        if (!lateAlerted) alertService.checkIn(employee, target.attendance(), now);
        return buildSelfToday(user, null, locale);
    }

    @Transactional
    public AttendanceDTO.SelfTodayResponse selfCheckOut(User user, Map<String, Object> body, String deviceId, Locale locale) {
        var employee = access.getSelfEmployee(user);
        validateSelfAttendanceEnabled(user);
        LocalDateTime checkOut = LocalDateTime.now(clock);
        ShiftTarget target = punch.requireCheckOutTarget(employee, access.getSelfCompany(user), checkOut);
        periodLockService.requireOpen(user.getCompany().getId(), target.attendance().getDate());
        Double lat = numberOrNull(body, "latitude");
        Double lng = numberOrNull(body, "longitude");
        validateGpsSignal(employee, target.shiftAssignment(), body);
        requireBoundDevice(employee, deviceId);
        validateCheckInLocation(employee, target.shiftAssignment(), lat, lng);
        var faceOut = faceService.check(employee, embeddingOrNull(body), stringOrNull(body, "faceModelVersion"));
        if (faceOut != null) {
            target.attendance().setCheckOutFaceResult(faceOut.result().name());
            target.attendance().setCheckOutFaceDistance(faceOut.distance() == null ? null : java.math.BigDecimal.valueOf(faceOut.distance()));
        }
        var ipOut = ipCheckService.check(employee, com.bosskin.util.ClientIp.current());
        ipCheckService.enforce(employee, ipOut);
        if (ipOut != null) {
            target.attendance().setCheckOutIp(ipOut.ip());
            target.attendance().setCheckOutIpResult(ipOut.result());
        }
        target.attendance().setCheckOutPhotoKey(punchPhotoService.save(employee, user, stringOrNull(body, "facePhoto"), false));
        target.attendance().setCheckOut(checkOut);
        target.attendance().setCheckOutLatitude(lat);
        target.attendance().setCheckOutLongitude(lng);
        target.attendance().setCheckOutLocation(workLocationService.matchSaved(employee.getCompany(), lat, lng));
        target.attendance().setCheckOutNote(punchNote(user, body));
        attendanceRepository.save(target.attendance());
        if (!notifyIfEarlyLeave(employee, target, checkOut)) alertService.checkOut(employee, target.attendance(), checkOut);
        return buildSelfToday(user, null, locale);
    }

    public AttendanceDTO.SelfTodayResponse buildSelfToday(User user) {
        return buildSelfToday(user, null, Locale.getDefault());
    }

    public AttendanceDTO.SelfTodayResponse buildSelfToday(User user, LocalDate targetDate) {
        return buildSelfToday(user, targetDate, Locale.getDefault());
    }

    public AttendanceDTO.SelfTodayResponse buildSelfToday(User user, LocalDate targetDate, Locale locale) {
        Company company = user != null ? access.getSelfCompany(user) : null;
        if (user == null || user.getEmployeeId() == null) {
            return AttendanceDTO.SelfTodayResponse.builder()
                .enabled(company != null && com.bosskin.core.HrmCompany.of(company).isSelfAttendanceEnabled())
                .message("attendanceAccountNotLinked")
                .build();
        }

        var employee = access.getSelfEmployee(user);
        LocalDate today = LocalDate.now(clock);
        LocalDate date = targetDate != null ? targetDate : today;
        boolean enabled = com.bosskin.core.HrmCompany.of(company).isSelfAttendanceEnabled();
        LocalTime now = LocalTime.now(clock);
        boolean isToday = date.equals(today);

        // Load shifts của ngày hiện tại
        List<ShiftWindow> shifts = getShiftWindows(employee.getId(), date, company);
        List<ShiftAssignment> assignments = shiftAssignmentRepository
            .findByEmployeeIdAndWorkDateWithShift(employee.getId(), date)
            .stream().sorted(slots::compareAssignments).toList();
        List<Attendance> attendances = attendanceRepository.findByEmployeeIdAndDate(employee.getId(), date);
        Map<Long, Attendance> attByShift = attendances.stream()
            .filter(a -> a.getShiftAssignment() != null)
            .collect(Collectors.toMap(a -> a.getShiftAssignment().getId(), a -> a, (a, b) -> a));
        Attendance noShiftAtt = attendances.stream().filter(a -> a.getShiftAssignment() == null).findFirst().orElse(null);
        Attendance attendance = attendances.isEmpty() ? null : attendances.get(0);
        if (assignments.isEmpty()) {
            // Không có ca: hiện lượt đang mở (chưa chấm ra), không thì lượt gần nhất
            List<Attendance> punches = AttendanceSlots.noShiftPunches(attendances);
            attendance = punches.stream().filter(a -> a.getCheckIn() != null && a.getCheckOut() == null).findFirst()
                .orElse(punches.isEmpty() ? null : punches.get(punches.size() - 1));
        }

        // Hôm nay: ca qua đêm của hôm qua còn trong khung giờ thì hiển thị ca đó (A3/A4).
        // Nút check-in/out tính theo thời gian tuyệt đối của từng ca, giống endpoint check-in/out.
        ShiftWindow shift = shifts.isEmpty() ? null : shifts.get(0);
        // V35: phân ca đang xét (để lấy địa điểm làm việc): ca hiển thị → ca đang được chấm vào / ra
        final Long firstShiftId = shift == null ? null : shift.id();
        ShiftAssignment currentSa = firstShiftId == null ? null : assignments.stream()
            .filter(a -> a.getId().equals(firstShiftId)).findFirst().orElse(null);
        boolean canCheckIn = false;
        boolean canCheckOut = false;
        if (isToday) {
            LocalDateTime nowDt = LocalDateTime.now(clock);
            Slot activeOvernight = punch.candidateSlots(employee, company, today).stream()
                .filter(sl -> sl.workDate().isBefore(today))
                .filter(sl -> !nowDt.isBefore(sl.checkInFrom()) && !nowDt.isAfter(sl.checkOutTo()))
                .findFirst().orElse(null);
            if (activeOvernight != null) {
                shifts = List.of(activeOvernight.sw());
                shift = activeOvernight.sw();
                currentSa = activeOvernight.sa();
                date = activeOvernight.workDate();
                attendance = punch.findExistingAttendance(employee, date, activeOvernight.sa());
            }
            ShiftTarget inTarget = punch.findCheckInTarget(employee, company, nowDt);
            ShiftTarget outTarget = punch.findCheckOutTarget(employee, company, nowDt);
            canCheckIn = inTarget != null;
            canCheckOut = outTarget != null;
            if (inTarget != null) currentSa = inTarget.shiftAssignment();
            else if (outTarget != null) currentSa = outTarget.shiftAssignment();
        }

        String message = null;
        if (!enabled) {
            message = localizedCheckInOutDisabledMessage(locale);
        } else if (shift == null) {
            // V25: không có ca nhưng công ty cho chấm không cần ca → báo công tính theo giờ thực tế
            message = isToday && com.bosskin.core.HrmCompany.checkInWithoutShiftActive(company)
                ? "attendanceNoShiftFreeCheckIn" : localizedNoShiftMessage(locale, isToday);
        }

        // V35: ca gắn địa điểm có toạ độ → vòng tròn của địa điểm là vùng chấm công của ca đó
        WorkLocation fence = geofenceOf(employee, currentSa);
        List<AttendanceDTO.AllowedLocation> allowedLocations = fence != null
            ? List.of(AttendanceDTO.AllowedLocation.builder()
                .latitude(fence.getLatitude()).longitude(fence.getLongitude())
                .radiusMeters(fence.getRadiusMeters()).source("workLocation").name(fence.getName()).build())
            : (isLocationFree(employee, currentSa) ? null : resolveAllowedLocations(employee));
        Map<Long, WorkLocation> locationByAssignment = new java.util.HashMap<>();
        if (com.bosskin.core.HrmCompany.shiftLocationActive(company)) {
            for (ShiftAssignment a : assignments) {
                if (a.getWorkLocation() != null) locationByAssignment.put(a.getId(), a.getWorkLocation());
            }
            if (currentSa != null && currentSa.getWorkLocation() != null) {
                locationByAssignment.put(currentSa.getId(), currentSa.getWorkLocation());
            }
        }
        WorkLocation currentLocation = currentSa != null ? locationByAssignment.get(currentSa.getId()) : null;

        return AttendanceDTO.SelfTodayResponse.builder()
            .enabled(enabled)
            .message(message)
            .employeeId(employee.getId())
            .employeeName(employee.getFullName())
            .date(date)
            .shift(shift != null ? shiftInfo(shift, locationByAssignment) : null)
            .shifts(shifts.stream().map(sw -> shiftInfo(sw, locationByAssignment)).toList())
            .attendance(attendance != null ? AttendanceDTO.Response.from(attendance) : null)
            .canCheckIn(isToday && enabled && canCheckIn)
            .canCheckOut(isToday && enabled && canCheckOut)
            .allowedLocations(allowedLocations)
            .workLocation(currentLocation == null ? null : AttendanceDTO.WorkLocationInfo.builder()
                .id(currentLocation.getId()).name(currentLocation.getName()).code(currentLocation.displayCode())
                .address(currentLocation.getAddress()).color(currentLocation.getColor())
                .latitude(currentLocation.getLatitude()).longitude(currentLocation.getLongitude())
                .radiusMeters(currentLocation.getRadiusMeters()).geofenced(fence != null).build())
            .build();
    }

    /** Thông tin ca kèm địa điểm làm việc (V35) — {@code ShiftWindow.id} chính là id phân ca. */
    public AttendanceDTO.ShiftInfo shiftInfo(ShiftWindow sw, Map<Long, WorkLocation> locations) {
        AttendanceDTO.ShiftInfo info = sw.toDto();
        WorkLocation l = locations.get(sw.id());
        if (l != null) {
            info.setWorkLocationName(l.getName());
            info.setWorkLocationCode(l.displayCode());
            info.setWorkLocationAddress(l.getAddress());
            info.setWorkLocationLatitude(l.getLatitude());
            info.setWorkLocationLongitude(l.getLongitude());
        }
        return info;
    }

    public String localizedCheckInOutDisabledMessage(Locale locale) {
        return "attendanceCheckInOutDisabled";
    }

    public String localizedNoShiftMessage(Locale locale, boolean isToday) {
        return isToday ? "attendanceNoShiftsToday" : "attendanceNoShiftsOnDate";
    }

    public boolean isEnglish(Locale locale) {
        return locale != null && "en".equalsIgnoreCase(locale.getLanguage());
    }

    public void validateSelfAttendanceEnabled(User user) {
        if (!com.bosskin.core.HrmCompany.of(access.getSelfCompany(user)).isSelfAttendanceEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.self_check_disabled");
        }
    }

    public ShiftWindow getShiftWindowOrThrow(Long employeeId, LocalDate date) {
        ShiftWindow shift = getShiftWindow(employeeId, date);
        if (shift == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.no_shift_today");
        }
        return shift;
    }

    public ShiftWindow getShiftWindow(Long employeeId, LocalDate date) {
        List<ShiftWindow> windows = getShiftWindows(employeeId, date);
        return windows.isEmpty() ? null : windows.get(0);
    }

    public Comparator<ShiftAssignment> saComparator() {
        return (a, b) -> slots.compareAssignments(a, b);
    }

    public List<ShiftWindow> getShiftWindows(Long employeeId, LocalDate date) {
        Company company = employeeRepository.findById(employeeId)
            .map(e -> companyRepository.findById(e.getCompany().getId()).orElse(null))
            .orElse(null);
        return getShiftWindows(employeeId, date, company);
    }

    public List<ShiftWindow> getShiftWindows(Long employeeId, LocalDate date, Company company) {
        return shiftAssignmentRepository.findByEmployeeIdAndWorkDateWithShift(employeeId, date)
            .stream()
            .map(sa -> punch.toShiftWindow(sa, company))
            .filter(java.util.Objects::nonNull)
            .sorted(Comparator.comparing(ShiftWindow::startTime).thenComparing(ShiftWindow::endTime))
            .toList();
    }

    public static Double numberOrNull(Map<String, Object> body, String key) {
        Object v = body != null ? body.get(key) : null;
        return v instanceof Number n ? n.doubleValue() : null;
    }

    /**
     * Gắn thiết bị (V6): công ty bật thì chỉ chấm được trên thiết bị đã gắn. Lần đầu (chưa gắn)
     * tự gắn thiết bị đang dùng; khác thiết bị → 403, quản lý gỡ gắn khi nhân viên đổi máy.
     */
    public void requireBoundDevice(Employee employee, String deviceId) {
        if (!com.bosskin.core.HrmCompany.deviceBindingActive(employee.getCompany())) return;
        if (deviceId == null || deviceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.device_missing");
        }
        if (employee.getBoundDeviceId() == null) {
            employee.setBoundDeviceId(deviceId.trim());
            employee.setBoundDeviceAt(LocalDateTime.now(clock));
            employeeRepository.save(employee);
            return;
        }
        if (!employee.getBoundDeviceId().equals(deviceId.trim())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.device_not_bound");
        }
    }

    /**
     * Chống gian lận vị trí (A19): từ chối toạ độ giả lập (app báo isMocked) và toạ độ
     * quá thiếu chính xác khi công ty bật kiểm vị trí.
     */
    public void validateGpsSignal(Employee employee, ShiftAssignment sa, Map<String, Object> body) {
        if (body != null && Boolean.TRUE.equals(body.get("isMocked"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.mock_location");
        }
        Double accuracy = numberOrNull(body, "accuracy");
        if (accuracy != null && accuracy > MAX_GPS_ACCURACY_METERS
            && (geofenceOf(employee, sa) != null
                || (com.bosskin.core.HrmCompany.locationCheckActive(employee.getCompany()) && !isLocationFree(employee, sa)))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.attendance.gps_inaccurate");
        }
    }

    /** Check-out sớm hơn giờ kết thúc ca (trừ dung sai về sớm) → báo quản lý trực tiếp nếu họ bật. Ca linh hoạt / không ca: bỏ qua. */
    public boolean notifyIfEarlyLeave(Employee employee, ShiftTarget target, LocalDateTime checkOut) {
        if (target.shiftStart() == null || target.shift() == null || target.shift().endTime() == null) return false;
        if (target.shiftAssignment() != null && target.shiftAssignment().flexibleRequiredMinutes() != null) return false;
        LocalDateTime end = target.shiftStart().toLocalDate().atTime(target.shift().endTime());
        if (!end.isAfter(target.shiftStart())) end = end.plusDays(1);
        Integer tol = calc.resolvePolicy(employee).checkOutToleranceMinutes();
        if (checkOut.isBefore(end.minusMinutes(tol != null ? tol : 0))) {
            return alertService.earlyCheckOut(employee, target.attendance(), checkOut, end);
        }
        return false;
    }

    public void requireWithinWindow(LocalTime now, LocalTime from, LocalTime to, String message) {
        if (!isWithinWindow(now, from, to)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }

    public boolean isWithinWindow(LocalTime now, LocalTime from, LocalTime to) {
        if (from == null || to == null) {
            return false;
        }
        if (from.equals(to)) {
            return true;
        }
        if (from.isBefore(to) || from.equals(to)) {
            return !now.isBefore(from) && !now.isAfter(to);
        }
        return !now.isBefore(from) || !now.isAfter(to);
    }

    /** Trả về danh sách vị trí cho phép theo thứ tự ưu tiên. null = tự do (không cấu hình hoặc tắt). */
    public List<AttendanceDTO.AllowedLocation> resolveAllowedLocations(Employee employee) {
        if (!com.bosskin.core.HrmCompany.locationCheckActive(employee.getCompany())) return null;
        // 1. Employee locations
        List<EmployeeLocation> empLocs = employeeLocationRepository.findByEmployeeId(employee.getId());
        if (!empLocs.isEmpty()) {
            return empLocs.stream().map(loc -> AttendanceDTO.AllowedLocation.builder()
                    .latitude(loc.getLatitude())
                    .longitude(loc.getLongitude())
                    .radiusMeters(loc.getRadiusMeters())
                    .source("employee")
                    .build()).toList();
        }
        // 2. Department tree
        Department dept = employee.getDepartment();
        while (dept != null) {
            var st = deptSettings.findById(dept.getId()).orElse(null);
            if (st != null && st.getCheckInLatitude() != null) {
                return List.of(AttendanceDTO.AllowedLocation.builder()
                        .latitude(st.getCheckInLatitude())
                        .longitude(st.getCheckInLongitude())
                        .radiusMeters(st.getCheckInRadiusMeters())
                        .source("department")
                        .build());
            }
            dept = dept.getParent();
        }
        // 3. Company
        Company company = employee.getCompany();
        if (com.bosskin.core.HrmCompany.of(company).getCheckInLatitude() != null) {
            return List.of(AttendanceDTO.AllowedLocation.builder()
                    .latitude(com.bosskin.core.HrmCompany.of(company).getCheckInLatitude())
                    .longitude(com.bosskin.core.HrmCompany.of(company).getCheckInLongitude())
                    .radiusMeters(com.bosskin.core.HrmCompany.of(company).getCheckInRadiusMeters())
                    .source("company")
                    .build());
        }
        return null; // tự do
    }

    /**
     * V35: địa điểm làm việc của ca là vùng chấm công khi công ty bật chức năng địa điểm và địa điểm có toạ độ — thay vị trí
     * nhân viên / phòng ban / công ty cho ca đó (và áp cả khi công ty không bật "kiểm tra vị trí"). Không có toạ độ → null (theo quy tắc cũ).
     */
    public WorkLocation geofenceOf(Employee employee, ShiftAssignment sa) {
        if (sa == null || sa.getWorkLocation() == null || !com.bosskin.core.HrmCompany.shiftLocationActive(employee.getCompany())) return null;
        WorkLocation l = sa.getWorkLocation();
        return l.getLatitude() != null && l.getLongitude() != null ? l : null;
    }

    /** Ca gắn địa điểm nhưng địa điểm không có toạ độ = làm ở đâu cũng được: không kiểm vị trí, không rơi về phòng ban / công ty. */
    public boolean isLocationFree(Employee employee, ShiftAssignment sa) {
        if (sa == null || sa.getWorkLocation() == null || !com.bosskin.core.HrmCompany.shiftLocationActive(employee.getCompany())) return false;
        WorkLocation l = sa.getWorkLocation();
        return l.getLatitude() == null || l.getLongitude() == null;
    }

    public void validateCheckInLocation(Employee employee, ShiftAssignment sa, Double lat, Double lng) {
        WorkLocation fence = geofenceOf(employee, sa);
        if (fence != null) {
            if (lat == null || lng == null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.location_required");
            if (haversineMeters(lat, lng, fence.getLatitude(), fence.getLongitude()) > fence.getRadiusMeters()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "error.attendance.out_of_work_location|" + fence.getName());
            }
            return;
        }
        if (isLocationFree(employee, sa)) return;
        if (!com.bosskin.core.HrmCompany.locationCheckActive(employee.getCompany())) return; // cài đặt tắt hoặc tính năng GPS của công ty tắt → không cần GPS
        if (lat == null || lng == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.location_required");

        // 1. Employee locations (ưu tiên cao nhất)
        List<EmployeeLocation> empLocs = employeeLocationRepository.findByEmployeeId(employee.getId());
        if (!empLocs.isEmpty()) {
            boolean ok = empLocs.stream().anyMatch(loc ->
                    haversineMeters(lat, lng, loc.getLatitude(), loc.getLongitude()) <= loc.getRadiusMeters());
            if (!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "error.attendance.out_of_range");
            return;
        }

        // 2. Walk up department tree
        Department dept = employee.getDepartment();
        while (dept != null) {
            var st = deptSettings.findById(dept.getId()).orElse(null);
            if (st != null && st.getCheckInLatitude() != null) {
                if (haversineMeters(lat, lng, st.getCheckInLatitude(), st.getCheckInLongitude())
                        > st.getCheckInRadiusMeters()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "error.attendance.out_of_department_range|" + dept.getName());
                }
                return;
            }
            dept = dept.getParent();
        }

        // 3. Company
        Company company = employee.getCompany();
        if (com.bosskin.core.HrmCompany.of(company).getCheckInLatitude() != null) {
            if (haversineMeters(lat, lng, com.bosskin.core.HrmCompany.of(company).getCheckInLatitude(), com.bosskin.core.HrmCompany.of(company).getCheckInLongitude())
                    > com.bosskin.core.HrmCompany.of(company).getCheckInRadiusMeters()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "error.attendance.out_of_company_range");
            }
        }
        // else: không có cấu hình → tự do
    }

    /** Haversine formula — trả về khoảng cách mét giữa 2 điểm GPS. */
    public static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        return com.bosskin.util.Geo.haversineMeters(lat1, lon1, lat2, lon2);
    }

    /** Ghi chú lúc chấm (tuỳ chọn, ≤ 255 ký tự); rỗng → null. Công ty tắt ghi chú (V50) thì bỏ qua ghi chú app gửi lên. */
    public String punchNote(User user, Map<String, Object> body) {
        if (!com.bosskin.core.HrmCompany.of(access.getSelfCompany(user)).isPunchNoteEnabled()) return null;
        Object v = body == null ? null : body.get("note");
        if (v == null) return null;
        String t = v.toString().trim();
        if (t.isEmpty()) return null;
        if (t.length() > 255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.attendance.note_too_long");
        return t;
    }

    /** Vector khuôn mặt trình duyệt gửi kèm (V89); null khi không có hoặc không phải mảng số. Độ dài / giá trị do FaceMatcher kiểm. */
    public static double[] embeddingOrNull(Map<String, Object> body) {
        Object v = body == null ? null : body.get("faceEmbedding");
        if (!(v instanceof java.util.List<?> l)) return null;
        double[] out = new double[l.size()];
        for (int i = 0; i < out.length; i++) {
            if (!(l.get(i) instanceof Number n)) return new double[0];
            out[i] = n.doubleValue();
        }
        return out;
    }

    public static String stringOrNull(Map<String, Object> body, String key) {
        Object v = body == null ? null : body.get(key);
        return v == null ? null : v.toString();
    }

    private static final double MAX_GPS_ACCURACY_METERS = 150;

}
