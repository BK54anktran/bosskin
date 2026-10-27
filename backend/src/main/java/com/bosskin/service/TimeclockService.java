package com.bosskin.service;

import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.TimeclockDTO;
import com.bosskin.entity.Company;
import com.bosskin.entity.Employee;
import com.bosskin.entity.TimeclockDevice;
import com.bosskin.entity.TimeclockPunch;
import com.bosskin.entity.User;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.EmployeeRepository;
import com.bosskin.repository.TimeclockDeviceRepository;
import com.bosskin.repository.TimeclockPunchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Quản lý máy chấm công và lượt quẹt (V59). Quyền do controller kiểm; ở đây lọc theo phạm vi phòng ban của TIMECLOCK_VIEW.
 * Gán mã / xử lý lại cần xem được cả công ty (lượt chưa gán mã không thuộc phòng ban nào).
 */
@Service
@RequiredArgsConstructor
public class TimeclockService {

    private static final Pattern SERIAL = Pattern.compile("^[A-Z0-9._-]{4,40}$");
    static final int MAX_RANGE_DAYS = 62;

    private final TimeclockDeviceRepository deviceRepo;
    private final TimeclockPunchRepository punchRepo;
    private final EmployeeRepository employeeRepo;
    private final CompanyRepository companyRepo;
    private final EmployeeService employeeService;
    private final TimeclockPunchService punchService;
    private final DeptScopeService deptScopeService;
    private final AuditService audit;
    private final PlatformTransactionManager txManager;

    // ── Máy ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TimeclockDTO.DeviceResponse> listDevices(Long companyId) {
        return deviceRepo.findByCompanyIdOrderByNameAsc(companyId).stream().map(TimeclockService::toResponse).toList();
    }

    @Transactional
    public TimeclockDTO.DeviceResponse createDevice(Long companyId, TimeclockDTO.DeviceUpsert req) {
        String serial = TimeclockAdmsService.normalizeSerial(req.getSerialNo());
        if (!SERIAL.matcher(serial).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.serial_invalid");
        }
        if (deviceRepo.existsBySerialNo(serial)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.serial_duplicate|" + serial);
        }
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        TimeclockDevice d = TimeclockDevice.builder()
            .company(company).vendor(TimeclockDevice.VENDOR_ZK_ADMS).serialNo(serial).name(req.getName().trim())
            .active(req.getActive() == null || req.getActive())
            .acceptFrom(req.getAcceptFrom() != null ? req.getAcceptFrom() : CompanyZone.today())
            .build();
        d = deviceRepo.save(d);
        audit.log("TIMECLOCK_DEVICE_CREATE").entity("TIMECLOCK_DEVICE", d.getId()).summary(d.getSerialNo() + " · " + d.getName()).save();
        return toResponse(d);
    }

    @Transactional
    public TimeclockDTO.DeviceResponse updateDevice(Long id, Long companyId, TimeclockDTO.DeviceUpsert req) {
        TimeclockDevice d = getDevice(id, companyId);
        d.setName(req.getName().trim());
        if (req.getActive() != null) d.setActive(req.getActive());
        if (req.getAcceptFrom() != null) d.setAcceptFrom(req.getAcceptFrom());
        d = deviceRepo.save(d);
        audit.log("TIMECLOCK_DEVICE_UPDATE").entity("TIMECLOCK_DEVICE", id).summary(d.getSerialNo() + " · " + d.getName()).save();
        return toResponse(d);
    }

    @Transactional
    public void deleteDevice(Long id, Long companyId) {
        TimeclockDevice d = getDevice(id, companyId);
        long punches = deviceRepo.countPunches(id);
        if (punches > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.device_in_use|" + punches);
        deviceRepo.delete(d);
        audit.log("TIMECLOCK_DEVICE_DELETE").entity("TIMECLOCK_DEVICE", id).summary(d.getSerialNo() + " · " + d.getName()).save();
    }

    private TimeclockDevice getDevice(Long id, Long companyId) {
        return deviceRepo.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.timeclock.device_not_found"));
    }

    // ── Lượt quẹt ──────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Page<TimeclockDTO.PunchResponse> listPunches(User user, LocalDate from, LocalDate to, TimeclockPunch.Status status,
                                                        Long deviceId, Long employeeId, int page, int size) {
        LocalDate end = to != null ? to : CompanyZone.today();
        LocalDate start = from != null ? from : end.minusDays(6);
        requireRange(start, end);
        Set<Long> scope = viewScope(user);
        boolean all = scope.isEmpty();
        Collection<Long> deptIds = all ? List.of(-1L) : scope;
        return punchRepo.search(user.getCompany().getId(), start.atStartOfDay(), end.plusDays(1).atStartOfDay(), status,
                deviceId, employeeId, all, deptIds, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200)))
            .map(TimeclockService::toResponse);
    }

    @Transactional(readOnly = true)
    public List<TimeclockDTO.UnmappedResponse> unmapped(User user) {
        requireCompanyWide(user);
        return punchRepo.unmappedSummary(user.getCompany().getId()).stream()
            .map(r -> TimeclockDTO.UnmappedResponse.builder().code((String) r[0]).punchCount((Long) r[1])
                .lastPunchAt((java.time.LocalDateTime) r[2]).build())
            .toList();
    }

    /**
     * Gán mã chưa ánh xạ cho nhân viên rồi xử lý lại mọi lượt của mã đó theo thứ tự thời gian. Không để trong một giao dịch:
     * việc gán phải xong (commit) trước thì các giao dịch xử lý lại từng lượt mới thấy mã mới.
     */
    public TimeclockDTO.ReprocessResult assign(User user, String code, Long employeeId) {
        requireCompanyWide(user);
        Long companyId = user.getCompany().getId();
        String normalized = code == null ? "" : code.trim();
        new TransactionTemplate(txManager).executeWithoutResult(tx -> {
            Employee e = employeeRepo.findByIdAndCompanyId(employeeId, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.employee.not_found"));
            String old = e.getTimeclockCode();
            e.setTimeclockCode(employeeService.normalizeTimeclockCode(companyId, normalized, e.getId()));
            employeeRepo.save(e);
            audit.log("TIMECLOCK_ASSIGN").entity("EMPLOYEE", e.getId())
                .summary(e.getEmployeeCode() + " · " + normalized)
                .detail(AuditService.map("code", normalized, "oldCode", old)).save();
        });
        TimeclockDTO.ReprocessResult result = run(punchRepo.findUnmappedIdsByCode(companyId, normalized));
        audit.log("TIMECLOCK_REPROCESS").entity("EMPLOYEE", employeeId)
            .summary(normalized + " → " + result.getApplied() + "/" + result.getRejected()).save();
        return result;
    }

    /** Xử lý lại các lượt bị từ chối / chưa gán trong khoảng ngày (sau khi mở khoá kỳ, bổ sung ca…). */
    public TimeclockDTO.ReprocessResult reprocess(User user, LocalDate from, LocalDate to) {
        requireCompanyWide(user);
        requireRange(from, to);
        TimeclockDTO.ReprocessResult result = run(punchRepo.findRetryableIds(user.getCompany().getId(),
            from.atStartOfDay(), to.plusDays(1).atStartOfDay()));
        audit.log("TIMECLOCK_REPROCESS").summary(from + " → " + to + ": " + result.getApplied() + " ghi / " + result.getRejected() + " từ chối").save();
        return result;
    }

    private TimeclockDTO.ReprocessResult run(List<Long> ids) {
        int applied = 0, duplicate = 0, unmapped = 0, rejected = 0;
        for (Long id : ids) {
            TimeclockPunch.Status s = punchService.reprocess(id);
            if (s == null) continue;
            switch (s) {
                case APPLIED -> applied++;
                case DUPLICATE -> duplicate++;
                case UNMAPPED -> unmapped++;
                case REJECTED -> rejected++;
            }
        }
        return TimeclockDTO.ReprocessResult.builder().applied(applied).duplicate(duplicate).unmapped(unmapped).rejected(rejected).build();
    }

    // ── Phạm vi ────────────────────────────────────────────────────────

    private Set<Long> viewScope(User user) {
        return deptScopeService.resolvedScopes(user.getId(), "TIMECLOCK_VIEW");
    }

    private void requireCompanyWide(User user) {
        if (!viewScope(user).isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    private static void requireRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.range_invalid");
        }
    }

    // ── Đổi sang DTO ───────────────────────────────────────────────────

    private static TimeclockDTO.DeviceResponse toResponse(TimeclockDevice d) {
        return TimeclockDTO.DeviceResponse.builder().id(d.getId()).vendor(d.getVendor()).serialNo(d.getSerialNo())
            .name(d.getName()).active(d.isActive()).acceptFrom(d.getAcceptFrom()).lastSeenAt(d.getLastSeenAt())
            .lastIp(d.getLastIp()).lastPunchAt(d.getLastPunchAt()).build();
    }

    private static TimeclockDTO.PunchResponse toResponse(TimeclockPunch p) {
        Employee e = p.getEmployee();
        return TimeclockDTO.PunchResponse.builder().id(p.getId()).deviceId(p.getDevice().getId()).deviceName(p.getDevice().getName())
            .code(p.getCode()).punchedAt(p.getPunchedAt())
            .employeeId(e != null ? e.getId() : null).employeeCode(e != null ? e.getEmployeeCode() : null)
            .employeeName(e != null ? e.getFullName() : null)
            .status(p.getStatus().name()).reason(p.getReason()).attendanceId(p.getAttendanceId()).receivedAt(p.getCreatedAt()).build();
    }
}
