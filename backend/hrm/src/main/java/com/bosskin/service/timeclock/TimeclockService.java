package com.bosskin.service.timeclock;

import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.dto.timeclock.TimeclockPull;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.employee.Employee;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.entity.timeclock.TimeclockPunch;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.repository.timeclock.TimeclockPunchRepository;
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
import com.bosskin.service.company.DeptScopeService;
import com.bosskin.service.employee.EmployeeService;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.ConnectorRuntime;
import com.bosskin.service.connector.DriverRegistry;
import com.bosskin.service.connector.TimeclockDriver;

/**
 * Quản lý máy chấm công và lượt quẹt (V59). Quyền do controller kiểm; ở đây lọc theo phạm vi phòng ban của TIMECLOCK_VIEW.
 * Gán mã / xử lý lại cần xem được cả công ty (lượt chưa gán mã không thuộc phòng ban nào).
 */
@Service
@RequiredArgsConstructor
public class TimeclockService {

    private static final tools.jackson.databind.ObjectMapper JSON = new tools.jackson.databind.ObjectMapper();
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
    private final com.bosskin.service.connector.DriverRegistry registry;
    private final com.bosskin.service.connector.ConnectorRuntime connector;

    // ── Máy ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TimeclockDTO.DeviceResponse> listDevices(Long companyId, boolean canManage) {
        return deviceRepo.findByCompanyIdOrderByNameAsc(companyId).stream().map(this::toResponse).peek(r -> {
            // Header / thân của cách gọi vào máy có thể chứa khoá API: người chỉ được xem không thấy
            if (!canManage) { r.setPull(null); r.setPullHasSecret(false); r.setDriverConfig(null); r.setSecretsSet(List.of()); }
        }).toList();
    }

    @Transactional
    public TimeclockDTO.DeviceResponse createDevice(Long companyId, TimeclockDTO.DeviceUpsert req, Long userId) {
        return doCreate(companyId, req, userId, false);
    }

    /**
     * Tạo máy từ gói AI / Excel: luôn TẮT, không phát mã bí mật nhận dữ liệu (người quản lý bấm "Tạo lại mã" ở màn hình — mã không đi qua AI),
     * và cho phép chưa có mật khẩu gọi vào máy (bật máy bị chặn tới khi đủ, xem {@link #isPendingSecret}).
     */
    @Transactional
    public TimeclockDTO.DeviceResponse createImportedDevice(Long companyId, TimeclockDTO.DeviceUpsert req, Long userId) {
        req.setActive(false);
        return doCreate(companyId, req, userId, true);
    }

    private TimeclockDTO.DeviceResponse doCreate(Long companyId, TimeclockDTO.DeviceUpsert req, Long userId, boolean imported) {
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
        boolean driverType = !pull && !generic && registry.find(vendor).isPresent();
        if (!generic && !pull && !driverType && !TimeclockDevice.VENDOR_ZK_ADMS.equals(vendor)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.vendor_invalid");
        }
        String serial = null;
        if (!generic && !pull && !driverType) {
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
            pullService.apply(d, pullIn, imported);
        }
        if (driverType) {
            if (registry.require(vendor).needsMapping()) requirePullMapping(d.getMappingJson());
            if (req.getDriverConfig() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|missing");
            applyDriver(d, req.getDriverConfig(), req.getSecrets(), imported);
            d.setConfigUpdatedBy(userId);
            d.setPullNextAt(TimeclockPullService.sysNow());
        }
        String token = null;
        if (generic && !imported) {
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
    public TimeclockDTO.DeviceResponse updateDevice(Long id, Long companyId, TimeclockDTO.DeviceUpsert req, Long userId) {
        return doUpdate(id, companyId, req, userId, false);
    }

    /** Sửa máy từ gói AI / Excel: cho phép thiếu mật khẩu gọi vào máy (máy giữ nguyên trạng thái bật / tắt, bật lại phải đủ bí mật). */
    @Transactional
    public TimeclockDTO.DeviceResponse updateImportedDevice(Long id, Long companyId, TimeclockDTO.DeviceUpsert req, Long userId) {
        return doUpdate(id, companyId, req, userId, true);
    }

    private TimeclockDTO.DeviceResponse doUpdate(Long id, Long companyId, TimeclockDTO.DeviceUpsert req, Long userId, boolean imported) {
        TimeclockDevice d = getDevice(id, companyId);
        d.setName(req.getName().trim());
        if (req.getActive() != null) d.setActive(req.getActive());
        if (req.getAcceptFrom() != null) d.setAcceptFrom(req.getAcceptFrom());
        if (req.getMapping() != null) {
            // Màn hình cũ không biết phần mở rộng (bộ lọc, mã dự phòng, chuẩn hoá mã) nên không gửi lại: không để lần lưu đó xoá mất
            // (muốn xoá thì gửi giá trị rỗng: danh sách rỗng, false, chuỗi rỗng)
            TimeclockMapping oldMap = TimeclockGenericService.readMapping(d.getMappingJson());
            TimeclockMapping in = req.getMapping();
            if (oldMap != null) {
                if (in.getFilters() == null) in.setFilters(oldMap.getFilters());
                if (in.getCodeFallbackFields() == null) in.setCodeFallbackFields(oldMap.getCodeFallbackFields());
                if (in.getCodeStripLeadingZeros() == null) in.setCodeStripLeadingZeros(oldMap.getCodeStripLeadingZeros());
                if (in.getCodePrefix() == null) in.setCodePrefix(oldMap.getCodePrefix());
                if (in.getCodeSuffix() == null) in.setCodeSuffix(oldMap.getCodeSuffix());
                if (in.getTextLayout() == null) in.setTextLayout(oldMap.getTextLayout());
            }
            d.setMappingJson(TimeclockGenericService.writeMapping(TimeclockMappingParser.normalize(in)));
        }
        if (TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())) {
            requirePullMapping(d.getMappingJson());
            if (req.getPull() != null) pullService.apply(d, req.getPull(), imported);
        }
        if (registry.find(d.getVendor()).isPresent() && !TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())
            && (req.getDriverConfig() != null || (req.getSecrets() != null && !req.getSecrets().isEmpty()))) {
            applyDriver(d, req.getDriverConfig() != null ? req.getDriverConfig() : readJson(d.getDriverJson()), req.getSecrets(), imported);
            d.setConfigUpdatedBy(userId);
            d.setPullNextAt(TimeclockPullService.sysNow());
        }
        // Bật máy (hoặc đổi nơi gọi làm mất mật khẩu của máy đang bật) mà còn thiếu bí mật thì chặn: máy sẽ gọi ra ngoài mà không đủ thông tin đăng nhập
        if (d.isActive() && isPendingSecret(d)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.secret_missing");
        d = deviceRepo.save(d);
        audit.log("TIMECLOCK_DEVICE_UPDATE").entity("TIMECLOCK_DEVICE", id).summary(label(d)).save();
        return toResponse(d);
    }

    /** Tạo lại mã bí mật nhận lượt quẹt đẩy lên (máy loại chung, hoặc máy gọi vào để thêm đường đẩy = HYBRID): mã cũ hết hiệu lực ngay, mã mới chỉ hiện một lần. */
    @Transactional
    public TimeclockDTO.DeviceResponse regenerateToken(Long id, Long companyId) {
        TimeclockDevice d = getDevice(id, companyId);
        if (!TimeclockDevice.pushCapable(d.getVendor())) {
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

    /**
     * Ghi cấu hình + bí mật của driver. Bí mật chỉ nhận đúng các khoá driver khai báo; thiếu khoá = giữ bản cũ, rỗng = xoá.
     * Không bao giờ ghi bí mật vào audit.
     */
    private void applyDriver(TimeclockDevice d, tools.jackson.databind.JsonNode config, java.util.Map<String, String> secretsIn) {
        applyDriver(d, config, secretsIn, false);
    }

    /**
     * {@code lenient} = true (tạo / sửa từ gói AI, Excel): bí mật driver cần mà chưa có thì KHÔNG báo lỗi — cấu hình vẫn được kiểm bằng bí mật giả
     * (không lưu), máy ở trạng thái "chờ bí mật" ({@link #isPendingSecret}) và bật không được tới khi người quản lý nhập đủ ở màn hình.
     */
    private void applyDriver(TimeclockDevice d, tools.jackson.databind.JsonNode config, java.util.Map<String, String> secretsIn, boolean lenient) {
        var driver = registry.require(d.getVendor());
        if (config == null || !config.isObject()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|json");
        java.util.Map<String, String> stored = new java.util.LinkedHashMap<>();
        try {
            if (d.getSecretsJson() != null && !d.getSecretsJson().isBlank()) {
                stored = JSON.readValue(d.getSecretsJson(), new tools.jackson.core.type.TypeReference<java.util.LinkedHashMap<String, String>>() {});
            }
        } catch (tools.jackson.core.JacksonException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.timeclock.config_invalid|secrets");
        }
        // Đổi nơi kết nối: bí mật cũ không đi theo; khoá nào không gửi lại thì mất (ví dụ cần token mà không gửi → config_invalid|token)
        if (d.getDriverJson() != null && !targetOf(d.getVendor(), readJson(d.getDriverJson())).equals(targetOf(d.getVendor(), config))) {
            stored.clear();
        }
        java.util.Map<String, String> plainEffective = new java.util.LinkedHashMap<>();
        for (var e : stored.entrySet()) {
            String v = connector.decryptSecret(e.getValue());
            if (v != null) plainEffective.put(e.getKey(), v);
        }
        if (secretsIn != null) {
            for (var e : secretsIn.entrySet()) {
                if (!driver.secretKeys().contains(e.getKey())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|secret_key");
                String v = e.getValue();
                if (v == null || v.isBlank()) {
                    plainEffective.remove(e.getKey());
                    stored.remove(e.getKey());
                } else {
                    if (v.length() > 200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|secret_length");
                    plainEffective.put(e.getKey(), v);
                    stored.put(e.getKey(), connector.encryptSecret(v));
                }
            }
        }
        java.util.Map<String, String> forCheck = plainEffective;
        if (lenient) {
            forCheck = new java.util.LinkedHashMap<>(plainEffective);
            for (String k : driver.secretKeys()) forCheck.putIfAbsent(k, "0");
        }
        var normalized = driver.normalize(config, forCheck);
        try {
            d.setDriverJson(JSON.writeValueAsString(normalized));
            d.setSecretsJson(stored.isEmpty() ? null : JSON.writeValueAsString(stored));
        } catch (tools.jackson.core.JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|json");
        }
        d.setConfigVersion(d.getConfigVersion() + 1);
        d.setConfigUpdatedAt(TimeclockPullService.sysNow());
    }

    /**
     * Kiểm tra (không ghi) cấu hình driver mới của một máy đã có: dùng bí mật đã lưu nếu nơi kết nối không đổi — như {@link #applyDriver} nhưng
     * không đổi gì. Cho bước xem trước nhập từ gói AI / Excel. Sai → 400 {@code error.timeclock.config_invalid|…}.
     */
    public tools.jackson.databind.node.ObjectNode checkDriverConfig(TimeclockDevice d, tools.jackson.databind.JsonNode config) {
        var driver = registry.require(d.getVendor());
        if (config == null || !config.isObject()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|json");
        java.util.Map<String, String> plain = new java.util.LinkedHashMap<>();
        boolean sameTarget = d.getDriverJson() == null || targetOf(d.getVendor(), readJson(d.getDriverJson())).equals(targetOf(d.getVendor(), config));
        if (sameTarget && d.getSecretsJson() != null && !d.getSecretsJson().isBlank()) {
            try {
                var enc = JSON.readValue(d.getSecretsJson(), new tools.jackson.core.type.TypeReference<java.util.LinkedHashMap<String, String>>() {});
                for (var e : enc.entrySet()) {
                    String v = connector.decryptSecret(e.getValue());
                    if (v != null) plain.put(e.getKey(), v);
                }
            } catch (tools.jackson.core.JacksonException e) {
                // bí mật hỏng: coi như chưa có
            }
        }
        return driver.normalize(config, plain);
    }

    /** "Nơi" driver kết nối tới: bí mật đã lưu chỉ được dùng lại khi nơi này không đổi (không để bí mật đi theo địa chỉ mới). */
    static String targetOf(String vendor, tools.jackson.databind.JsonNode c) {
        if (c == null) return "";
        String v = vendor == null ? "" : vendor;
        String t = switch (v) {
            case TimeclockDevice.VENDOR_ZK_TCP -> c.path("host").asString("") + "|" + c.path("port").asString("");
            case TimeclockDevice.VENDOR_WEBSOCKET -> c.path("url").asString("");
            case TimeclockDevice.VENDOR_MQTT -> c.path("brokerUrl").asString("") + "|" + c.path("username").asString("");
            case TimeclockDevice.VENDOR_SOCKET -> c.path("host").asString("") + "|" + c.path("port").asString("") + "|" + c.path("protocol").asString("TCP") + "|" + c.path("username").asString("");
            default -> c.toString();
        };
        return t.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static tools.jackson.databind.JsonNode readJson(String json) {
        try {
            return json == null ? null : JSON.readTree(json);
        } catch (tools.jackson.core.JacksonException e) {
            return null;
        }
    }

    /**
     * Thử kết nối với cấu hình đang soạn (chưa lưu). Không ghi lượt quẹt nào. Mã nhân viên trong xem trước đã che.
     * Bí mật không gửi kèm lấy từ máy đã lưu ({@code deviceId}, cùng công ty).
     */
    public TimeclockDTO.ConnectionTestResponse testConnection(Long companyId, TimeclockDTO.ConnectionTestRequest req) {
        var driver = registry.require(req.getVendor().trim().toUpperCase());
        if (TimeclockDevice.VENDOR_HTTP_PULL.equals(driver.type())) return testPull(companyId, req, driver);
        java.util.Map<String, String> secrets = new java.util.LinkedHashMap<>();
        if (req.getDeviceId() != null) {
            TimeclockDevice d = getDevice(req.getDeviceId(), companyId);
            if (!d.getVendor().equals(driver.type())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.vendor_invalid");
            boolean sameTarget = req.getDriverConfig() != null
                && targetOf(d.getVendor(), readJson(d.getDriverJson())).equals(targetOf(d.getVendor(), req.getDriverConfig()));
            try {
                if (sameTarget && d.getSecretsJson() != null && !d.getSecretsJson().isBlank()) {
                    var enc = JSON.readValue(d.getSecretsJson(), new tools.jackson.core.type.TypeReference<java.util.LinkedHashMap<String, String>>() {});
                    for (var e : enc.entrySet()) {
                        String v = connector.decryptSecret(e.getValue());
                        if (v != null) secrets.put(e.getKey(), v);
                    }
                }
            } catch (tools.jackson.core.JacksonException e) {
                // bí mật hỏng: coi như chưa có
            }
        }
        if (req.getSecrets() != null) {
            for (var e : req.getSecrets().entrySet()) {
                if (!driver.secretKeys().contains(e.getKey())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|secret_key");
                if (e.getValue() == null || e.getValue().isBlank()) secrets.remove(e.getKey()); else secrets.put(e.getKey(), e.getValue());
            }
        }
        if (req.getDriverConfig() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|missing");
        var cfg = driver.normalize(req.getDriverConfig(), secrets);
        return runTest(companyId, req.getDeviceId(), driver, cfg, secrets, req.getMapping() == null ? null : TimeclockMappingParser.normalize(req.getMapping()));
    }

    /**
     * Thử gọi vào máy HTTP với cấu hình đang soạn (chưa lưu), KHÔNG ghi gì. Giá trị header / tham số đang khoá gửi lên dạng dấu che được thay bằng giá trị
     * đã lưu (cùng quy tắc với lúc lưu: không bao giờ gửi dấu che ra máy); mật khẩu gửi kèm hoặc lấy từ máy đã lưu khi nơi gọi không đổi.
     */
    private TimeclockDTO.ConnectionTestResponse testPull(Long companyId, TimeclockDTO.ConnectionTestRequest req, com.bosskin.service.connector.TimeclockDriver driver) {
        if (req.getDriverConfig() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|missing");
        TimeclockPull in;
        try {
            in = JSON.treeToValue(req.getDriverConfig(), TimeclockPull.class);
        } catch (tools.jackson.core.JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.pull_invalid|json");
        }
        TimeclockPull old = null;
        TimeclockMapping storedMapping = null;
        String storedPassword = null;
        if (req.getDeviceId() != null) {
            TimeclockDevice d = getDevice(req.getDeviceId(), companyId);
            if (!TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.vendor_invalid");
            old = TimeclockPullService.readPull(d.getPullJson());
            storedMapping = TimeclockGenericService.readMapping(d.getMappingJson());
            try {
                storedPassword = connector.load(d).secrets().get("password");
            } catch (com.bosskin.service.connector.ConnectorException ignored) {
                // bí mật hỏng: coi như chưa có
            }
        }
        String typed = req.getSecrets() == null ? null : req.getSecrets().get("password");
        if (typed != null && !typed.isBlank() && (in.getPassword() == null || in.getPassword().isBlank())) in.setPassword(typed);
        TimeclockPullService.restoreScreenMarks(in, old);
        TimeclockPull p = TimeclockPullService.normalize(in);
        boolean typedPassword = p.getPassword() != null && !p.getPassword().isBlank();
        if (!typedPassword && old != null && storedPassword != null && !TimeclockPullService.targetChanged(old, p)) p.setPassword(storedPassword);
        java.util.Map<String, String> secrets = new java.util.LinkedHashMap<>();
        if (p.getPassword() != null && !p.getPassword().isBlank()) secrets.put("password", p.getPassword());
        TimeclockMapping mapping = req.getMapping() != null ? TimeclockMappingParser.normalize(req.getMapping()) : storedMapping;
        if (mapping == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|missing");
        if (TimeclockMapping.QUERY.equals(mapping.getFormat())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|pull_format");
        return runTest(companyId, req.getDeviceId(), driver, JSON.valueToTree(p), secrets, mapping);
    }

    private TimeclockDTO.ConnectionTestResponse runTest(Long companyId, Long deviceId, com.bosskin.service.connector.TimeclockDriver driver,
                                                        tools.jackson.databind.JsonNode cfg, java.util.Map<String, String> secrets, TimeclockMapping mapping) {
        java.time.ZoneId zone = java.time.ZoneId.of(companyRepo.findById(companyId).map(Company::getTimezone).filter(z -> z != null && !z.isBlank()).orElse("Asia/Ho_Chi_Minh"));
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        var r = driver.test(new com.bosskin.service.connector.TimeclockDriver.TestContext(cfg,
            new com.bosskin.service.connector.TimeclockDriver.Secrets(secrets), mapping, zone, 5, deadline));
        audit.log("TIMECLOCK_DEVICE_TEST").entity("TIMECLOCK_DEVICE", deviceId).summary(driver.type() + (r.ok() ? " OK" : " " + r.error())).save();
        return TimeclockDTO.ConnectionTestResponse.builder().ok(r.ok()).error(r.error()).total(r.total()).note(r.note())
            .rows(r.rows().stream().map(x -> TimeclockDTO.PreviewRow.builder().code(maskCode(x.code())).at(x.at()).build()).toList()).build();
    }

    private static String maskCode(String c) {
        if (c == null || c.length() <= 2) return "**";
        return "*".repeat(c.length() - 2) + c.substring(c.length() - 2);
    }

    /** Máy gọi vào phải có cách đọc phản hồi; định dạng QUERY (tham số URL) chỉ hợp với máy tự đẩy lên. */
    private static void requirePullMapping(String mappingJson) {
        TimeclockMapping m = TimeclockGenericService.readMapping(mappingJson);
        if (m == null || TimeclockMapping.QUERY.equals(m.getFormat())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|pull_format");
        }
    }

    /**
     * Còn thiếu bí mật để máy chạy được (suy ra từ dữ liệu, không có cột riêng): HTTP_PULL có kiểu xác thực khác NONE mà chưa có mật khẩu / token,
     * máy loại chung chưa có mã bí mật nhận dữ liệu, hoặc máy driver (ZK_TCP / WebSocket / MQTT) mà cấu hình cần bí mật chưa lưu (vd. WebSocket
     * {@code BEARER} chưa có token) — driver tự quyết bằng cách kiểm cấu hình đã lưu với bí mật đã lưu.
     */
    public boolean isPendingSecret(TimeclockDevice d) {
        if (TimeclockDevice.VENDOR_GENERIC.equals(d.getVendor())) return d.getIngestTokenHash() == null;
        if (TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())) {
            TimeclockPull p = TimeclockPullService.readPull(d.getPullJson());
            return p != null && p.getAuthType() != null && !TimeclockPull.NONE.equals(p.getAuthType()) && d.getPullSecret() == null;
        }
        var driver = registry.find(d.getVendor());
        if (driver.isPresent() && d.getDriverJson() != null && !driver.get().secretKeys().isEmpty()) {
            try {
                checkDriverConfig(d, readJson(d.getDriverJson()));
            } catch (ResponseStatusException e) {
                return true;
            }
        }
        return false;
    }

    /** Loại này có driver không (ZK_TCP / WebSocket / MQTT) và có cần "cách đọc dữ liệu" (mapping) không. */
    public boolean isDriverVendor(String vendor) { return registry.find(vendor).isPresent() && !TimeclockDevice.VENDOR_HTTP_PULL.equals(vendor); }

    public boolean driverNeedsMapping(String vendor) { return registry.find(vendor).map(com.bosskin.service.connector.TimeclockDriver::needsMapping).orElse(false); }

    /** Kiểm tra (không ghi) cấu hình driver của một máy MỚI, chưa có bí mật: bí mật driver cần được coi là có để chỉ kiểm phần cấu hình. */
    public tools.jackson.databind.node.ObjectNode checkNewDriverConfig(String vendor, tools.jackson.databind.JsonNode config) {
        var driver = registry.require(vendor);
        if (config == null || !config.isObject()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|json");
        java.util.Map<String, String> dummy = new java.util.LinkedHashMap<>();
        for (String k : driver.secretKeys()) dummy.put(k, "0");
        return driver.normalize(config, dummy);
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
    public static String statusOf(TimeclockDevice d, LocalDateTime now) {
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
            // last_seen_at của streaming ghi bằng giờ cố định của lịch (như pull_*), không theo múi giờ công ty
            return java.time.Duration.between(d.getLastSeenAt(), TimeclockPullService.sysNow()).getSeconds() <= STREAM_ONLINE_SECONDS ? "ONLINE" : "OFFLINE";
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
            return new tools.jackson.databind.ObjectMapper().readTree(json).path("intervalSeconds").asLong(TimeclockPullService.DEFAULT_INTERVAL);
        } catch (tools.jackson.core.JacksonException e) {
            return TimeclockPullService.DEFAULT_INTERVAL;
        }
    }

    /** Cho descriptor Excel / gói AI: cùng cách dựng phản hồi với màn hình (không che — người gọi tự kiểm quyền xem cấu hình). */
    public TimeclockDTO.DeviceResponse toDeviceResponse(TimeclockDevice d) { return toResponse(d); }

    /** Cấu hình driver đã lưu (JSON, không chứa bí mật); null khi chưa có. */
    public tools.jackson.databind.JsonNode driverConfigOf(TimeclockDevice d) { return readJson(d.getDriverJson()); }

    private TimeclockDTO.DeviceResponse toResponse(TimeclockDevice d) {
        return TimeclockDTO.DeviceResponse.builder().status(statusOf(d, LocalDateTime.now(clock))).id(d.getId()).vendor(d.getVendor()).serialNo(d.getSerialNo())
            .name(d.getName()).active(d.isActive()).acceptFrom(d.getAcceptFrom()).lastSeenAt(d.getLastSeenAt())
            .lastIp(d.getLastIp()).lastPunchAt(d.getLastPunchAt())
            .mapping(TimeclockGenericService.readMapping(d.getMappingJson())).hasToken(d.getIngestTokenHash() != null)
            .pendingSecret(isPendingSecret(d))
            .pull(TimeclockConfigIo.screenView(TimeclockPullService.readPull(d.getPullJson()))).pullHasSecret(d.getPullSecret() != null)
            .pullLastAt(d.getPullLastAt()).pullLastError(d.getPullLastError()).consecutiveFailures(d.getPullFailCount())
            .driverConfig(readJson(d.getDriverJson())).secretsSet(secretNames(d.getSecretsJson()))
            .configVersion(d.getConfigVersion()).configUpdatedAt(d.getConfigUpdatedAt())
            .lastSyncOkAt(d.getLastSyncOkAt()).lastErrorAt(d.getLastErrorAt()).lastEventAt(d.getLastEventAt()).build();
    }

    private static List<String> secretNames(String json) {
        try {
            if (json == null || json.isBlank()) return List.of();
            List<String> out = new java.util.ArrayList<>();
            out.addAll(JSON.readTree(json).propertyNames());
            return out;
        } catch (tools.jackson.core.JacksonException e) {
            return List.of();
        }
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
