package com.bosskin.service.descriptor;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.dto.timeclock.TimeclockPull;
import com.bosskin.entity.account.User;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.repository.account.UserRepository;
import com.bosskin.service.timeclock.TimeclockConfigIo;
import com.bosskin.service.timeclock.TimeclockGenericService;
import com.bosskin.service.timeclock.TimeclockMappingParser;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockService;
import com.bosskin.util.ExcelColumn;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Excel / gói AI máy chấm công. Mỗi dòng = một máy; ngoài phần mô tả (hãng, serial, tên, bật / tắt, nhận từ ngày) còn có ba ô JSON cho máy tuỳ chỉnh
 * ("CUSTOM" = loại chung GENERIC (máy đẩy lên) hoặc HTTP_PULL (server gọi vào máy) với cách đọc dữ liệu / cách gọi do công ty khai báo):
 * {@code mapping} (cách đọc), {@code pull} (cách gọi: địa chỉ, method, header, xác thực, chu kỳ…), {@code driverConfig} (ZK_TCP / WebSocket / MQTT, chỉ SỬA).
 *
 * <ul>
 *   <li><b>Bí mật không bao giờ ra / vào qua đây</b>: mật khẩu, token, mã nhận dữ liệu không có trong file xuất; giá trị header / tham số URL / thân yêu cầu có dạng bí mật
 *       viết thẳng bị che bằng {@link TimeclockConfigIo#MARK} (nhập lại dấu đó = giữ giá trị cũ); nhập JSON có khoá bí mật hoặc giá trị bí mật viết thẳng bị từ chối
 *       ({@link TimeclockConfigIo}). Mật khẩu / token nhập tay ở màn Máy chấm công; máy chưa đủ bí mật hiện "chờ bí mật" và không bật được.</li>
 *   <li><b>Cấu hình xuất chỉ cho người có TIMECLOCK_MANAGE</b> (header có thể chứa khoá API); người chỉ xem thấy phần mô tả.</li>
 *   <li><b>Tạo mới</b>: ZK_ADMS (cần serial), GENERIC, HTTP_PULL, hoặc {@code CUSTOM} + {@code mode} PUSH | PULL. Luôn TẮT; máy loại chung không có mã nhận dữ liệu
 *       (người quản lý bấm "Tạo lại mã" — mã không đi qua AI). ZK_TCP / WebSocket / MQTT chưa tạo được bằng file (chỉ sửa cấu hình).</li>
 *   <li><b>Sửa = gộp từng phần</b>: khoá không gửi = giữ nguyên (cả cấu hình lẫn bí mật đã lưu); {@code null} = bỏ khoá; header gộp theo tên. Đổi nơi gọi (địa chỉ,
 *       địa chỉ đăng nhập, tên đăng nhập) thì mật khẩu đã lưu không đi theo (như màn hình) nên máy cần nhập lại mật khẩu trước khi bật.</li>
 *   <li>Máy đã có lượt quẹt không xoá (chỉ tắt). Nhập lại nguyên file vừa xuất là "không đổi".</li>
 * </ul>
 */
@Component
@Order(95)
@RequiredArgsConstructor
public class TimeclockDeviceDescriptor extends CatalogDescriptor<TimeclockDeviceDescriptor.Row, TimeclockDevice> {

    private final TimeclockDeviceRepository repo;
    private final TimeclockService service;
    private final CompanyRepository companyRepo;
    private final UserRepository userRepo;
    private final ObjectMapper mapper;

    /** Loại máy tạo được bằng file / gói AI (còn lại chỉ sửa cấu hình). */
    private static final java.util.Set<String> CREATABLE = java.util.Set.of(TimeclockDevice.VENDOR_ZK_ADMS, TimeclockDevice.VENDOR_GENERIC, TimeclockDevice.VENDOR_HTTP_PULL,
        TimeclockDevice.VENDOR_ZK_TCP, TimeclockDevice.VENDOR_WEBSOCKET, TimeclockDevice.VENDOR_MQTT, TimeclockDevice.VENDOR_SOCKET);

    /** Khoá cấu hình cho phép của từng driver (khoá lạ báo lỗi thay vì bị driver bỏ lặng lẽ; khớp những gì driver.normalize đọc / ghi — test đối chiếu). */
    static final Map<String, java.util.Set<String>> DRIVER_KEYS = Map.of(
        TimeclockDevice.VENDOR_ZK_TCP, java.util.Set.of("host", "port", "intervalSeconds", "windowMinutes", "timeoutSeconds"),
        TimeclockDevice.VENDOR_WEBSOCKET, java.util.Set.of("url", "authType", "pingSeconds", "subscribeMessage", "headers"),
        TimeclockDevice.VENDOR_MQTT, java.util.Set.of("brokerUrl", "topic", "qos", "keepAliveSeconds", "username"),
        TimeclockDevice.VENDOR_SOCKET, java.util.Set.of("host", "port", "protocol", "request", "requestFormat", "readUntil", "maxBytes", "timeoutSeconds",
            "intervalSeconds", "windowMinutes", "placeholderFormat", "placeholderZone", "username"));
    private static final java.util.Set<String> DRIVER_TYPES = java.util.Set.of(TimeclockDevice.VENDOR_ZK_TCP, TimeclockDevice.VENDOR_WEBSOCKET, TimeclockDevice.VENDOR_MQTT,
        TimeclockDevice.VENDOR_SOCKET);

    @Data
    public static class Row {
        private String id;
        private String vendor;
        private String mode;
        private String serialNo;
        private String name;
        private String active;
        private String acceptFrom;
        private String mapping;
        private String pull;
        private String driverConfig;
        private String secretStatus;
        private String status;
    }

    @Override public String sheetKey() { return "excel.sheet.timeclock_device.list"; }
    @Override public String type()     { return "timeclock_device"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.tcDevice.id",           r -> r.getId(),           (r, v) -> r.setId(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.vendor",       r -> r.getVendor(),       (r, v) -> r.setVendor(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.mode",         r -> r.getMode(),         (r, v) -> r.setMode(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.serialNo",     r -> r.getSerialNo(),     (r, v) -> r.setSerialNo(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.name",         r -> r.getName(),         (r, v) -> r.setName(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.active",       r -> r.getActive(),       (r, v) -> r.setActive(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.acceptFrom",   r -> r.getAcceptFrom(),   (r, v) -> r.setAcceptFrom(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.mapping",      r -> r.getMapping(),      (r, v) -> r.setMapping(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.pull",         r -> r.getPull(),         (r, v) -> r.setPull(v)),
            ExcelColumn.ofI18n("excel.col.tcDevice.driverConfig", r -> r.getDriverConfig(), (r, v) -> r.setDriverConfig(v)),
            ExcelColumn.readOnlyI18n("excel.col.tcDevice.secretStatus", r -> r.getSecretStatus()),
            ExcelColumn.readOnlyI18n("excel.col.tcDevice.status", r -> r.getStatus())
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        // Cấu hình (header có thể chứa khoá API) chỉ cho người quản lý máy, như màn hình (listDevices canManage)
        User user = userId == null ? null : userRepo.findById(userId).orElse(null);
        boolean manage = user != null && user.hasPermission("TIMECLOCK_MANAGE");
        List<Row> out = new ArrayList<>();
        for (TimeclockDevice e : repo.findByCompanyIdOrderByNameAsc(companyId)) {
            TimeclockDTO.DeviceResponse d = service.toDeviceResponse(e);
            Row r = new Row();
            r.setId(String.valueOf(e.getId()));
            r.setVendor(d.getVendor());
            r.setMode(TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor()) && d.isHasToken() ? "HYBRID" : modeOf(d.getVendor()));
            r.setSerialNo(d.getSerialNo() == null ? "" : d.getSerialNo());
            r.setName(d.getName());
            r.setActive(String.valueOf(d.isActive()));
            r.setAcceptFrom(d.getAcceptFrom() == null ? "" : d.getAcceptFrom().toString());
            r.setStatus(d.getStatus());
            r.setSecretStatus(d.isPendingSecret() ? "PENDING_SECRET" : "OK");
            if (manage) {
                r.setMapping(cell(TimeclockConfigIo.exportMapping(TimeclockGenericService.readMapping(e.getMappingJson()))));
                r.setPull(cell(TimeclockConfigIo.exportPull(TimeclockPullService.readPull(e.getPullJson()))));
                r.setDriverConfig(cell(TimeclockConfigIo.exportDriver(d.getDriverConfig())));
            } else {
                r.setMapping(""); r.setPull(""); r.setDriverConfig("");
            }
            out.add(r);
        }
        return out;
    }

    private String cell(JsonNode n) {
        if (n == null || n.isEmpty()) return "";
        try { return mapper.writeValueAsString(n); } catch (Exception e) { return ""; }
    }

    private static String modeOf(String vendor) {
        if (TimeclockDevice.VENDOR_GENERIC.equals(vendor) || TimeclockDevice.VENDOR_ZK_ADMS.equals(vendor)) return "PUSH";
        if (TimeclockDevice.VENDOR_HTTP_PULL.equals(vendor) || TimeclockDevice.VENDOR_ZK_TCP.equals(vendor) || TimeclockDevice.VENDOR_SOCKET.equals(vendor)) return "PULL";
        return "STREAM";
    }

    @Override
    public String getIdentifier(Row row) {
        String s = serial(row);
        if (!s.isEmpty()) return s;
        String name = row.getName() == null ? "" : row.getName().trim();
        return name.isEmpty() && !blank(row.getId()) ? "#" + row.getId().trim() : name;
    }

    /** Khoá tìm máy: mã máy (id) nếu có — đổi tên không tạo máy trùng; không thì serial (máy ZK_ADMS / chưa chọn loại), còn lại theo tên. */
    @Override
    protected String keyOf(Row row) {
        if (!blank(row.getId())) return "i:" + row.getId().trim();
        String v = row.getVendor() == null ? "" : row.getVendor().trim().toUpperCase(Locale.ROOT);
        boolean serialFirst = v.isEmpty() || TimeclockDevice.VENDOR_ZK_ADMS.equals(v);
        return keyFor(serialFirst ? serial(row) : "", row.getName());
    }

    @Override
    protected Map<String, TimeclockDevice> existing(Long companyId) {
        Map<String, TimeclockDevice> m = new LinkedHashMap<>();
        for (TimeclockDevice d : repo.findByCompanyIdOrderByNameAsc(companyId)) {
            m.put("i:" + d.getId(), d);
            if (d.getSerialNo() != null && !d.getSerialNo().isBlank()) m.putIfAbsent(keyFor(d.getSerialNo().toUpperCase(Locale.ROOT), null), d);
            m.putIfAbsent(keyFor("", d.getName()), d);
        }
        return m;
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> c.hasFeature(CompanyFeatures.TIMECLOCK)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        boolean noName = row.getName() == null || row.getName().isBlank();
        return noName && serial(row).isEmpty() && blank(row.getId()) ? "error.timeclock.import_identity_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, TimeclockDevice e, boolean dryRun) {
        LocalDate accept = null;
        if (d.getAcceptFrom() != null && !d.getAcceptFrom().isBlank()) {
            try { accept = LocalDate.parse(d.getAcceptFrom().trim()); }
            catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.accept_from_invalid"); }
        }
        // Đọc + kiểm khoá của các ô JSON TRƯỚC khi chạm service giao dịch (lỗi ném từ service tham gia giao dịch làm cả lượt nhập rollback-only)
        ObjectNode mapPatch = TimeclockConfigIo.parseCell(d.getMapping(), "mapping");
        ObjectNode pullPatch = TimeclockConfigIo.parseCell(d.getPull(), "pull");
        ObjectNode drvPatch = TimeclockConfigIo.parseCell(d.getDriverConfig(), "driverConfig");
        if (mapPatch != null) TimeclockConfigIo.checkKeys(mapPatch, "mapping", TimeclockConfigIo.MAPPING_KEYS);
        if (pullPatch != null) {
            TimeclockConfigIo.checkKeys(pullPatch, "pull", TimeclockConfigIo.PULL_KEYS);
            TimeclockPull curStored = e == null ? null : TimeclockPullService.readPull(e.getPullJson());
            TimeclockConfigIo.checkPullLiterals(pullPatch, curStored == null ? null : prunedRaw(curStored));
        }
        if (drvPatch != null) { TimeclockConfigIo.checkKeys(drvPatch, "driverConfig", null); TimeclockConfigIo.checkDriverLiterals(drvPatch); } // khoá bí mật bị từ chối ngay; khoá lạ kiểm sau khi biết loại máy

        if (e == null) {
            if (!blank(d.getId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.timeclock.device_not_found");
            return create(companyId, d, accept, mapPatch, pullPatch, drvPatch, dryRun);
        }
        return update(companyId, d, e, accept, mapPatch, pullPatch, drvPatch, dryRun);
    }

    // ── Tạo mới ────────────────────────────────────────────────────────

    private String create(Long companyId, Row d, LocalDate accept, ObjectNode mapPatch, ObjectNode pullPatch, ObjectNode drvPatch, boolean dryRun) {
        String vendor = resolveVendor(d, mapPatch != null, pullPatch != null);
        if (!CREATABLE.contains(vendor)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_vendor_unsupported|" + vendor);
        boolean adms = TimeclockDevice.VENDOR_ZK_ADMS.equals(vendor);
        boolean pullType = TimeclockDevice.VENDOR_HTTP_PULL.equals(vendor);
        boolean driverType = DRIVER_TYPES.contains(vendor);
        boolean needsMap = driverType && service.driverNeedsMapping(vendor);
        if ((adms && (mapPatch != null || pullPatch != null)) || (!pullType && pullPatch != null) || (!driverType && drvPatch != null)
            || (driverType && !needsMap && mapPatch != null)) {
            String what = !driverType && drvPatch != null ? "driverConfig" : pullPatch != null && !pullType ? "pull" : "mapping";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_config_not_for_vendor|" + what + "|" + vendor);
        }
        if (driverType && drvPatch != null) TimeclockConfigIo.checkKeys(drvPatch, "driverConfig", DRIVER_KEYS.get(vendor));
        if (d.getName() == null || d.getName().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_identity_required");
        String serial = serial(d);
        if (adms) {
            if (serial.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.serial_invalid");
            if (repo.existsBySerialNo(serial)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.serial_duplicate|" + serial);
        }
        TimeclockMapping mapping = null;
        TimeclockPull pull = null;
        tools.jackson.databind.node.ObjectNode driverCfg = null;
        if (driverType) {
            if (drvPatch == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.config_invalid|missing");
            TimeclockConfigIo.resolveDriverMarks(drvPatch.deepCopy(), null); // dấu che mà chưa có giá trị cũ để giữ → lỗi
            driverCfg = service.checkNewDriverConfig(vendor, drvPatch); // kiểm cấu hình (không ghi); bí mật nhập tay sau
        }
        if (!adms && (!driverType || needsMap)) {
            if (mapPatch == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|missing");
            mapping = TimeclockMappingParser.normalize(read(mapPatch, TimeclockMapping.class, "mapping"));
            if (pullType && TimeclockMapping.QUERY.equals(mapping.getFormat())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|pull_format");
            }
        }
        if (pullType) {
            if (pullPatch == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.pull_invalid|missing");
            ObjectNode fresh = pullPatch.deepCopy();
            TimeclockConfigIo.resolveMarks(fresh, null); // dấu che mà chưa có giá trị cũ để giữ → lỗi
            TimeclockConfigIo.settleLocks(fresh, pullPatch, null);
            pull = TimeclockPullService.normalize(read(fresh, TimeclockPull.class, "pull"));
        }
        if (!dryRun) {
            TimeclockDTO.DeviceUpsert u = new TimeclockDTO.DeviceUpsert();
            u.setVendor(vendor);
            u.setSerialNo(adms ? serial : null);
            u.setName(d.getName().trim());
            u.setAcceptFrom(accept);
            u.setMapping(mapping);
            u.setPull(pull);
            u.setDriverConfig(driverCfg);
            service.createImportedDevice(companyId, u, currentUserId());
        }
        List<String> info = new ArrayList<>();
        info.add(vendor);
        info.add(d.getName().trim().replace('|', '/').replace(',', ';'));
        if (pull != null) info.add(pull.getMethod() + " " + TimeclockConfigIo.exportPull(pull).path("url").asString("").replace('|', '/').replace(',', ';'));
        if (mapping != null) info.add(mapping.getFormat() + " " + mapping.getCodeField() + "/" + mapping.getTimeField());
        if (driverCfg != null) info.add(driverCfg.path("url").asString(driverCfg.path("brokerUrl").asString(driverCfg.path("host").asString(""))).replace('|', '/').replace(',', ';'));
        return "preview.create:" + String.join("|", info);
    }

    private String resolveVendor(Row d, boolean hasMapping, boolean hasPull) {
        String vendorIn = d.getVendor() == null ? "" : d.getVendor().trim().toUpperCase(Locale.ROOT);
        String mode = d.getMode() == null ? "" : d.getMode().trim().toUpperCase(Locale.ROOT);
        if (!mode.isEmpty() && !mode.equals("PUSH") && !mode.equals("PULL") && !mode.equals("STREAM") && !mode.equals("HYBRID")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_mode_invalid|" + mode);
        }
        String vendor;
        if (vendorIn.isEmpty()) vendor = hasPull ? TimeclockDevice.VENDOR_HTTP_PULL : hasMapping ? TimeclockDevice.VENDOR_GENERIC : TimeclockDevice.VENDOR_ZK_ADMS;
        else if (vendorIn.equals("CUSTOM")) {
            vendor = mode.equals("PULL") || mode.equals("HYBRID") ? TimeclockDevice.VENDOR_HTTP_PULL : mode.equals("PUSH") ? TimeclockDevice.VENDOR_GENERIC
                : hasPull ? TimeclockDevice.VENDOR_HTTP_PULL : TimeclockDevice.VENDOR_GENERIC;
        } else vendor = vendorIn;
        boolean hybridOk = mode.equals("HYBRID") && TimeclockDevice.VENDOR_HTTP_PULL.equals(vendor); // HYBRID = máy gọi vào + mã đẩy (mã do người quản lý tạo ở màn hình)
        if (!mode.isEmpty() && !hybridOk && !modeOf(vendor).equals(mode) && !vendorIn.isEmpty() && !vendorIn.equals("CUSTOM")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_mode_invalid|" + mode);
        }
        return vendor;
    }

    // ── Sửa ────────────────────────────────────────────────────────────

    private String update(Long companyId, Row d, TimeclockDevice e, LocalDate accept, ObjectNode mapPatch, ObjectNode pullPatch, ObjectNode drvPatch, boolean dryRun) {
        String vendorIn = d.getVendor() == null ? "" : d.getVendor().trim().toUpperCase(Locale.ROOT);
        if (!vendorIn.isEmpty() && !vendorIn.equals("CUSTOM") && !vendorIn.equals(e.getVendor())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_vendor_change|" + e.getVendor() + "|" + vendorIn);
        }
        String vendor = e.getVendor();
        boolean pullType = TimeclockDevice.VENDOR_HTTP_PULL.equals(vendor);
        boolean generic = TimeclockDevice.VENDOR_GENERIC.equals(vendor);
        boolean driver = DRIVER_TYPES.contains(vendor);
        boolean mapOk = generic || pullType || TimeclockDevice.VENDOR_WEBSOCKET.equals(vendor) || TimeclockDevice.VENDOR_MQTT.equals(vendor) || TimeclockDevice.VENDOR_SOCKET.equals(vendor);
        if (mapPatch != null && !mapOk) throw notFor("mapping", vendor);
        if (pullPatch != null && !pullType) throw notFor("pull", vendor);
        if (drvPatch != null && !driver) throw notFor("driverConfig", vendor);
        if (drvPatch != null) TimeclockConfigIo.checkKeys(drvPatch, "driverConfig", DRIVER_KEYS.get(vendor));

        String name = d.getName() == null || d.getName().isBlank() ? e.getName() : d.getName().trim();
        Boolean active = d.getActive() == null || d.getActive().isBlank() ? null : bool(d.getActive());
        List<String> parts = new ArrayList<>();
        if (!e.getName().equals(name)) parts.add("name:" + e.getName().replace(',', ';') + "→" + name.replace(',', ';'));
        if (active != null && e.isActive() != active) parts.add("active:" + e.isActive() + "→" + active);
        if (accept != null && !Objects.equals(e.getAcceptFrom(), accept)) parts.add("acceptFrom:" + e.getAcceptFrom() + "→" + accept);

        TimeclockDTO.DeviceUpsert u = new TimeclockDTO.DeviceUpsert();
        u.setName(name);
        u.setActive(active);
        u.setAcceptFrom(accept);

        // Cách đọc: gộp lên bản đang lưu rồi chuẩn hoá; chỉ ghi khi khác bản đang lưu (đỡ tăng phiên bản cấu hình khi nhập lại cùng nội dung)
        if (mapPatch != null) {
            TimeclockMapping curM = TimeclockGenericService.readMapping(e.getMappingJson());
            ObjectNode cur = curM == null ? null : TimeclockConfigIo.exportMapping(curM);
            ObjectNode mergedMap = TimeclockConfigIo.merge(cur, mapPatch);
            // Khoá bị bỏ (null) phải ghi rõ giá trị rỗng, nếu không TimeclockService coi là "không gửi" và giữ bản cũ (bảo vệ màn hình cũ)
            clearRemoved(cur, mergedMap, "filters", "codeFallbackFields");
            if (cur != null && cur.has("codeStripLeadingZeros") && !mergedMap.has("codeStripLeadingZeros")) mergedMap.put("codeStripLeadingZeros", false);
            for (String k : new String[]{"codePrefix", "codeSuffix"}) if (cur != null && cur.has(k) && !mergedMap.has(k)) mergedMap.put(k, "");
            TimeclockMapping now = TimeclockMappingParser.normalize(read(mergedMap, TimeclockMapping.class, "mapping"));
            if (pullType && TimeclockMapping.QUERY.equals(now.getFormat())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|pull_format");
            }
            List<String> diff = TimeclockConfigIo.diff("mapping", cur == null ? null : safeNormalizedMapping(curM), TimeclockConfigIo.exportMapping(now));
            if (!diff.isEmpty()) {
                parts.addAll(diff);
                // Gói AI gửi TRẠNG THÁI ĐẦY ĐỦ: phần mở rộng trống phải là giá trị rỗng tường minh (null = "không gửi" = giữ bản cũ theo quy tắc của màn hình cũ)
                if (now.getFilters() == null) now.setFilters(new ArrayList<>());
                if (now.getCodeFallbackFields() == null) now.setCodeFallbackFields(new ArrayList<>());
                if (now.getCodeStripLeadingZeros() == null) now.setCodeStripLeadingZeros(false);
                if (now.getCodePrefix() == null) now.setCodePrefix("");
                if (now.getCodeSuffix() == null) now.setCodeSuffix("");
                u.setMapping(now);
            }
        }
        boolean secretLost = false;
        boolean driverChanged = false;
        if (pullPatch != null) {
            TimeclockPull curP = TimeclockPullService.readPull(e.getPullJson());
            ObjectNode curRaw = curP == null ? null : prunedRaw(curP);
            ObjectNode merged = TimeclockConfigIo.merge(curRaw, pullPatch);
            TimeclockConfigIo.keepProtected(merged, curRaw);
            TimeclockConfigIo.settleLocks(merged, pullPatch, curRaw);
            TimeclockConfigIo.resolveMarks(merged, curRaw);
            clearRemoved(curRaw, merged, "queryParams");
            TimeclockPull now = TimeclockPullService.normalize(read(merged, TimeclockPull.class, "pull"));
            List<String> diff = TimeclockConfigIo.diff("pull", curP == null ? null : safeNormalizedPull(curP), TimeclockConfigIo.exportPull(now));
            if (!diff.isEmpty()) {
                parts.addAll(diff);
                if (now.getQueryParams() == null) now.setQueryParams(new java.util.TreeMap<>());
                u.setPull(now);
                secretLost = curP != null && TimeclockPullService.targetChanged(curP, now);
            }
        }
        if (drvPatch != null) {
            JsonNode rawNode = service.driverConfigOf(e);
            ObjectNode rawCfg = rawNode != null && rawNode.isObject() ? (ObjectNode) rawNode : null;
            ObjectNode cur = TimeclockConfigIo.exportDriver(rawCfg);
            ObjectNode merged = TimeclockConfigIo.merge(rawCfg == null ? null : rawCfg.deepCopy(), drvPatch); // gộp lên bản THẬT đang lưu: không lưu dấu che xuống CSDL
            TimeclockConfigIo.resolveDriverMarks(merged, rawCfg);
            // Kiểm dạng cấu hình bằng bí mật giả: máy đang TẮT được giữ cấu hình chưa đủ bí mật (chờ nhập tay); kiểm nghiêm khi bật (bên dưới)
            ObjectNode now = service.checkNewDriverConfig(vendor, merged);
            List<String> diff = TimeclockConfigIo.diff("driverConfig", cur, TimeclockConfigIo.exportDriver(now));
            if (!diff.isEmpty()) { parts.addAll(diff); u.setDriverConfig(now); driverChanged = true; }
        }
        if (parts.isEmpty()) return "";

        // Bật máy còn thiếu bí mật thì chặn ngay ở bước xem trước (cùng quy tắc với TimeclockService)
        boolean activeAfter = active != null ? active : e.isActive();
        if (activeAfter && driverChanged) service.checkDriverConfig(e, u.getDriverConfig()); // máy bật: cấu hình mới phải đủ bí mật đã lưu (đổi nơi kết nối thì bí mật cũ không đi theo)
        if (activeAfter && pendingAfter(e, u, secretLost)) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.secret_missing");
        if (!dryRun) service.updateImportedDevice(e.getId(), companyId, u, currentUserId());
        return String.join(",", parts);
    }

    /** Khoá mảng / đối tượng có ở bản đang lưu mà bản gộp bỏ mất → ghi rỗng tường minh (xoá thật, không bị hiểu là "không gửi"). */
    private void clearRemoved(ObjectNode cur, ObjectNode merged, String... keys) {
        for (String k : keys) {
            if (cur == null || !cur.has(k) || merged.has(k)) continue;
            merged.set(k, cur.get(k).isArray() ? mapper.createArrayNode() : mapper.createObjectNode());
        }
    }

    private boolean pendingAfter(TimeclockDevice e, TimeclockDTO.DeviceUpsert u, boolean secretLost) {
        if (DRIVER_TYPES.contains(e.getVendor())) return service.isPendingSecret(e); // cấu hình mới (nếu có) đã được kiểm với bí mật đã lưu ở bước trên
        if (TimeclockDevice.VENDOR_GENERIC.equals(e.getVendor())) return e.getIngestTokenHash() == null;
        if (TimeclockDevice.VENDOR_HTTP_PULL.equals(e.getVendor())) {
            TimeclockPull p = u.getPull() != null ? u.getPull() : TimeclockPullService.readPull(e.getPullJson());
            boolean hasSecret = e.getPullSecret() != null && !secretLost;
            return p != null && p.getAuthType() != null && !TimeclockPull.NONE.equals(p.getAuthType()) && !hasSecret;
        }
        return false;
    }

    private JsonNode safeNormalizedMapping(TimeclockMapping cur) {
        try { return TimeclockConfigIo.exportMapping(TimeclockMappingParser.normalize(cur)); }
        catch (RuntimeException ex) { return TimeclockConfigIo.exportMapping(cur); }
    }

    private JsonNode safeNormalizedPull(TimeclockPull cur) {
        try { return TimeclockConfigIo.exportPull(TimeclockPullService.normalize(cur)); }
        catch (RuntimeException ex) { return TimeclockConfigIo.exportPull(cur); }
    }

    /** Cấu hình gọi vào máy đang lưu dạng JSON GỐC (chưa che; không có mật khẩu) — dùng để khôi phục giá trị khi nhập lại dấu che. */
    private ObjectNode prunedRaw(TimeclockPull p) {
        ObjectNode n = mapper.valueToTree(p);
        n.remove("password");
        TimeclockConfigIo.prune(n);
        // danh sách khoá đã lưu giữ nguyên kể cả rỗng ("không khoá dòng nào" khác "chưa từng đặt")
        if (p.getLockedHeaders() != null && p.getHeaders() != null && !p.getHeaders().isEmpty()) n.set("lockedHeaders", mapper.valueToTree(p.getLockedHeaders()));
        if (p.getLockedParams() != null && p.getQueryParams() != null && !p.getQueryParams().isEmpty()) n.set("lockedParams", mapper.valueToTree(p.getLockedParams()));
        return n;
    }

    private <T> T read(ObjectNode n, Class<T> type, String field) {
        try { return mapper.treeToValue(n, type); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_config_invalid|" + field); }
    }

    private static ResponseStatusException notFor(String what, String vendor) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.import_config_not_for_vendor|" + what + "|" + vendor);
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    @Override
    protected void checkRemove(Long companyId, TimeclockDevice e) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.cannot_delete");
    }

    @Override protected void remove(Long companyId, TimeclockDevice e) { checkRemove(companyId, e); }

    private static String serial(Row r) { return r.getSerialNo() == null ? "" : r.getSerialNo().trim().toUpperCase(Locale.ROOT); }

    private static String keyFor(String serial, String name) {
        return serial != null && !serial.isEmpty() ? "s:" + serial : "n:" + (name == null ? "" : name.trim().toLowerCase(Locale.ROOT));
    }

    private static boolean bool(String v) {
        String s = v.trim().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("x") || s.equals("yes") || s.equals("có") || s.equals("co");
    }
}
