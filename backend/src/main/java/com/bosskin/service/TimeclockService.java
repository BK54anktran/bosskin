package com.bosskin.service;

import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.TimeclockDTO;
import com.bosskin.dto.TimeclockMapping;
import com.bosskin.dto.TimeclockPull;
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
import java.time.LocalDateTime;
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
    private final TimeclockPullService pullService;
    private final java.time.Clock clock;
    private final DeptScopeService deptScopeService;
    private final AuditService audit;
    private final PlatformTransactionManager txManager;

    // ── Máy ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TimeclockDTO.DeviceResponse> listDevices(Long companyId, boolean canManage) {
        return deviceRepo.findByCompanyIdOrderByNameAsc(companyId).stream().map(this::toResponse).peek(r -> {
            // Header / thân của cách gọi vào máy có thể chứa khoá API: người chỉ được xem không thấy
            if (!canManage) { r.setPull(null); r.setPullHasSecret(false); }
        }).toList();
    }

    @Transactional
    public TimeclockDTO.DeviceResponse createDevice(Long companyId, TimeclockDTO.DeviceUpsert req) {
        String vendor = req.getVendor() == null || req.getVendor().isBlank() ? TimeclockDevice.VENDOR_ZK_ADMS : req.getVendor().trim().toUpperCase();
        TimeclockMapping mappingIn = req.getMapping();
        TimeclockPull pullIn = req.getPull();
        String serialIn = req.getSerialNo();
        if (req.getTemplate() != null && !req.getTemplate().isBlank()) {
            TimeclockTemplates.Built b = TimeclockTemplates.build(req.getTemplate().trim(), req.getTemplateValues());
            vendor = b.vendor();
            if (mappingIn == null) mappingIn = b.mapping();
            if (pullIn == null) pullIn = b.pull();
            if (b.serial() != null) serialIn = b.serial();
        }
        boolean generic = TimeclockDevice.VENDOR_GENERIC.equals(vendor);
        boolean pull = TimeclockDevice.VENDOR_HTTP_PULL.equals(vendor);
        if (!generic && !pull && !TimeclockDevice.VENDOR_ZK_ADMS.equals(vendor)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.vendor_invalid");
        }
        String serial = null;
        if (!generic && !pull) {
            serial = TimeclockAdmsService.normalizeSerial(serialIn);
            if (!SERIAL.matcher(serial).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.serial_invalid");
            }
            if (deviceRepo.existsBySerialNo(serial)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.serial_duplicate|" + serial);
            }
        }
        if ((generic || pull) && mappingIn == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|missing");
        }
        if (pull && pullIn == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.pull_invalid|missing");
        }
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        TimeclockDevice d = TimeclockDevice.builder()
            .company(company).vendor(vendor).serialNo(serial).name(req.getName().trim())
            .active(req.getActive() == null || req.getActive())
            .acceptFrom(req.getAcceptFrom() != null ? req.getAcceptFrom() : CompanyZone.today())
            .build();
        if (mappingIn != null) {
            d.setMappingJson(TimeclockGenericService.writeMapping(TimeclockMappingParser.normalize(mappingIn)));
        }
        if (pull) {
            requirePullMapping(d.getMappingJson());
            pullService.apply(d, pullIn);
        }
        String token = null;
        if (generic) {
            token = TimeclockGenericService.newToken();
            d.setIngestTokenHash(TimeclockGenericService.hash(token));
        }
        d = deviceRepo.save(d);
        audit.log("TIMECLOCK_DEVICE_CREATE").entity("TIMECLOCK_DEVICE", d.getId()).summary(label(d)).save();
        TimeclockDTO.DeviceResponse res = toResponse(d);
        res.setIngestToken(token);
        return res;
    }

    @Transactional
    public TimeclockDTO.DeviceResponse updateDevice(Long id, Long companyId, TimeclockDTO.DeviceUpsert req) {
        TimeclockDevice d = getDevice(id, companyId);
        d.setName(req.getName().trim());
        if (req.getActive() != null) d.setActive(req.getActive());
        if (req.getAcceptFrom() != null) d.setAcceptFrom(req.getAcceptFrom());
        if (req.getMapping() != null) {
            d.setMappingJson(TimeclockGenericService.writeMapping(TimeclockMappingParser.normalize(req.getMapping())));
        }
        if (TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())) {
            requirePullMapping(d.getMappingJson());
            if (req.getPull() != null) pullService.apply(d, req.getPull());
        }
        d = deviceRepo.save(d);
        audit.log("TIMECLOCK_DEVICE_UPDATE").entity("TIMECLOCK_DEVICE", id).summary(label(d)).save();
        return toResponse(d);
    }

    /** Tạo lại mã bí mật của máy loại chung: mã cũ hết hiệu lực ngay, mã mới chỉ hiện một lần. */
    @Transactional
    public TimeclockDTO.DeviceResponse regenerateToken(Long id, Long companyId) {
        TimeclockDevice d = getDevice(id, companyId);
        if (!TimeclockDevice.VENDOR_GENERIC.equals(d.getVendor())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.not_generic");
        }
        String token = TimeclockGenericService.newToken();
        d.setIngestTokenHash(TimeclockGenericService.hash(token));
        d = deviceRepo.save(d);
        audit.log("TIMECLOCK_DEVICE_TOKEN").entity("TIMECLOCK_DEVICE", id).summary(label(d)).save();
        TimeclockDTO.DeviceResponse res = toResponse(d);
        res.setIngestToken(token);
        return res;
    }

    /** Máy gọi vào phải có cách đọc phản hồi; định dạng QUERY (tham số URL) chỉ hợp với máy tự đẩy lên. */
    private static void requirePullMapping(String mappingJson) {
        TimeclockMapping m = TimeclockGenericService.readMapping(mappingJson);
        if (m == null || TimeclockMapping.QUERY.equals(m.getFormat())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|pull_format");
        }
    }

    private static String label(TimeclockDevice d) {
        return (d.getSerialNo() != null ? d.getSerialNo() : d.getVendor()) + " · " + d.getName();
    }

    @Transactional
    public void deleteDevice(Long id, Long companyId) {
        TimeclockDevice d = getDevice(id, companyId);
        long punches = deviceRepo.countPunches(id);
        if (punches > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.device_in_use|" + punches);
        deviceRepo.delete(d);
        audit.log("TIMECLOCK_DEVICE_DELETE").entity("TIMECLOCK_DEVICE", id).summary(label(d)).save();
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

    /** Máy ZK tự báo "còn sống" mỗi vài chục giây; quá ngần này không thấy là mất kết nối. */
    static final long ADMS_ONLINE_SECONDS = 10 * 60;
    /** Máy loại chung chỉ gửi khi có lượt quẹt nên không thể biết chắc "mất kết nối": quá ngần này không thấy gì thì coi là không hoạt động. */
    static final long GENERIC_ONLINE_SECONDS = 24 * 3600;

    /** Máy streaming: coi là còn sống nếu có tin / pong / xác nhận trong ngần này giây (mặc định; driver có thể đặt riêng ở {@code staleSeconds}). */
    static final long STREAM_ONLINE_SECONDS = 180;

    /**
     * Trạng thái hoạt động. Kiểu thăm dò: ERROR nếu lần gọi gần nhất lỗi (kể cả "lấy chưa hết"), ONLINE nếu đồng bộ thành công trong 2 chu kỳ + 60 giây.
     * Streaming: ONLINE chỉ khi có bằng chứng còn sống (tin, pong, xác nhận) trong cửa sổ — kết nối mở mà im lặng thì không tính. Với MQTT đó là bằng chứng
     * broker còn sống, KHÔNG chứng minh máy chấm công còn sống.
     */
    static String statusOf(TimeclockDevice d, LocalDateTime now) {
        if (!d.isActive()) return "DISABLED";
        if (TimeclockDevice.POLLING_VENDORS.contains(d.getVendor())) {
            if (d.getPullLastAt() == null) return "NEVER";
            if (d.getPullLastError() != null) return "ERROR";
            if (d.getLastSyncOkAt() == null) return "OFFLINE";
            // pull_* / last_sync_ok_at ghi theo giờ cố định của lịch gọi (TimeclockPullService.sysNow), không theo múi giờ công ty
            return java.time.Duration.between(d.getLastSyncOkAt(), TimeclockPullService.sysNow()).getSeconds() <= 2L * intervalOf(d) + 60 ? "ONLINE" : "OFFLINE";
        }
        if (TimeclockDevice.STREAMING_VENDORS.contains(d.getVendor())) {
            if (d.getLastSeenAt() == null) return d.getPullLastError() != null ? "ERROR" : "NEVER";
            if (d.getPullLastError() != null) return "ERROR";
            return java.time.Duration.between(d.getLastSeenAt(), now).getSeconds() <= STREAM_ONLINE_SECONDS ? "ONLINE" : "OFFLINE";
        }
        if (d.getLastSeenAt() == null) return "NEVER";
        long limit = TimeclockDevice.VENDOR_ZK_ADMS.equals(d.getVendor()) ? ADMS_ONLINE_SECONDS : GENERIC_ONLINE_SECONDS;
        return java.time.Duration.between(d.getLastSeenAt(), now).getSeconds() <= limit ? "ONLINE" : "OFFLINE";
    }

    /** Chu kỳ gọi của máy kiểu thăm dò (giây): đọc {@code intervalSeconds} trong cấu hình, mặc định 300. */
    static long intervalOf(TimeclockDevice d) {
        try {
            String json = TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor()) ? d.getPullJson() : d.getDriverJson();
            if (json == null) return TimeclockPullService.DEFAULT_INTERVAL;
            return new com.fasterxml.jackson.databind.ObjectMapper().readTree(json).path("intervalSeconds").asLong(TimeclockPullService.DEFAULT_INTERVAL);
        } catch (java.io.IOException e) {
            return TimeclockPullService.DEFAULT_INTERVAL;
        }
    }

    private TimeclockDTO.DeviceResponse toResponse(TimeclockDevice d) {
        return TimeclockDTO.DeviceResponse.builder().status(statusOf(d, LocalDateTime.now(clock))).id(d.getId()).vendor(d.getVendor()).serialNo(d.getSerialNo())
            .name(d.getName()).active(d.isActive()).acceptFrom(d.getAcceptFrom()).lastSeenAt(d.getLastSeenAt())
            .lastIp(d.getLastIp()).lastPunchAt(d.getLastPunchAt())
            .mapping(TimeclockGenericService.readMapping(d.getMappingJson())).hasToken(d.getIngestTokenHash() != null)
            .pull(TimeclockPullService.readPull(d.getPullJson())).pullHasSecret(d.getPullSecret() != null)
            .pullLastAt(d.getPullLastAt()).pullLastError(d.getPullLastError()).build();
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
