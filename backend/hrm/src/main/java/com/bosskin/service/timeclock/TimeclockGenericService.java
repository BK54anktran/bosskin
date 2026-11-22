package com.bosskin.service.timeclock;

import com.bosskin.util.AppJson;
import com.bosskin.audit.AuditService;
import com.bosskin.core.CompanyZone;
import com.bosskin.dto.timeclock.TimeclockDTO;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.entity.timeclock.TimeclockPunch;
import com.bosskin.entity.account.User;
import com.bosskin.repository.employee.EmployeeRepository;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import com.bosskin.repository.timeclock.TimeclockPunchRepository;
import com.bosskin.service.timeclock.TimeclockAdmsService.DeviceRef;
import com.bosskin.service.timeclock.TimeclockMappingParser.Row;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row.MissingCellPolicy;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.bosskin.service.company.DeptScopeService;

/**
 * Máy chấm công loại chung (V60): máy / phần mềm của hãng bất kỳ đẩy dữ liệu qua HTTP, hoặc nhập file xuất của máy; cách đọc do
 * công ty khai báo ({@link TimeclockMapping}). Chỉ đổi dữ liệu thành lượt quẹt chuẩn rồi giao cho
 * {@link TimeclockPunchService#ingest} — phần ghép vào công giống mọi nguồn khác.
 *
 * <p>Địa chỉ nhận dữ liệu có mã bí mật 256 bit (chỉ lưu băm, hiện một lần); thân yêu cầu giới hạn như cổng ADMS.
 */
@Service
@RequiredArgsConstructor
public class TimeclockGenericService {

    public static final int MAX_FILE_BYTES = 5 * 1024 * 1024;
    private static final ObjectMapper OM = AppJson.MAPPER;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TimeclockDeviceRepository deviceRepo;
    private final TimeclockPunchRepository punchRepo;
    private final EmployeeRepository employeeRepo;
    private final TimeclockAdmsService adms;
    private final TimeclockPunchService punchService;
    private final DeptScopeService deptScopeService;
    private final AuditService audit;

    // ── Mã bí mật & cấu hình lưu ───────────────────────────────────────

    public static String newToken() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return "tck_" + Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String writeMapping(TimeclockMapping m) {
        try {
            return OM.writeValueAsString(m);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Cấu hình đã lưu; null khi chưa khai báo hoặc hỏng. */
    public static TimeclockMapping readMapping(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return OM.readValue(json, TimeclockMapping.class);
        } catch (JacksonException e) {
            return null;
        }
    }

    // ── Máy đẩy qua HTTP ───────────────────────────────────────────────

    /** Nhận biết máy theo mã bí mật. Trống = mã sai / máy tắt / công ty không dùng được. */
    public Optional<DeviceRef> authenticateToken(String token, String ip) {
        if (token == null || token.length() < 20 || token.length() > 100) return Optional.empty();
        TimeclockDevice d = deviceRepo.findByIngestTokenHash(hash(token.trim())).orElse(null);
        // máy loại chung, hoặc máy gọi vào có thêm mã đẩy (HYBRID: vừa nhận đẩy vừa gọi vào, dùng chung một cách đọc dữ liệu)
        if (d == null || !d.isActive() || !TimeclockDevice.pushCapable(d.getVendor())) return Optional.empty();
        return adms.refFor(d, ip);
    }

    /** Nhận một lô từ máy. Dữ liệu hỏng → 400; dòng sai bị bỏ (đếm ở {@code invalid}); lỗi hệ thống ném ra để máy gửi lại. */
    public TimeclockDTO.IngestResult push(DeviceRef ref, String body, Map<String, String> params) {
        return push(ref, body, params, null);
    }

    /** Như trên, kèm header của yêu cầu (trường cách đọc dạng {@code header:Tên}). */
    public TimeclockDTO.IngestResult push(DeviceRef ref, String body, Map<String, String> params, Map<String, String> headers) {
        TimeclockDevice d = deviceRepo.findById(ref.id()).orElseThrow();
        TimeclockMapping m = readMapping(d.getMappingJson());
        if (m == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.mapping_missing");
        List<Row> rows = TimeclockMappingParser.parse(m, body, params, headers, ref.zone(), TimeclockMappingParser.MAX_ROWS_PUSH);
        return store(ref.id(), ref.zone(), rows);
    }

    /** Lượt đã đọc → lượt quẹt chuẩn (xếp theo giờ, mỗi lượt một giao dịch riêng). Dùng cho nguồn dạng bản đọc {@link TimeclockMappingParser.Row}. */
    public TimeclockDTO.IngestResult store(Long deviceId, ZoneId zone, List<Row> rows) {
        List<TimeclockPunchService.Incoming> in = new ArrayList<>();
        for (Row r : rows) if (r.valid()) in.add(new TimeclockPunchService.Incoming(r.code(), r.at(), r.raw()));
        return storeIncoming(deviceId, zone, in, rows.size() - in.size());
    }

    /** Lượt quẹt chuẩn hoá từ bất kỳ driver nào → ghép công (xếp theo giờ; nguồn gửi lại thì bỏ qua). {@code invalid}: số dòng nguồn không đọc được. */
    public TimeclockDTO.IngestResult storeIncoming(Long deviceId, ZoneId zone, List<TimeclockPunchService.Incoming> punches, int invalid) {
        List<TimeclockPunchService.Incoming> sorted = new ArrayList<>(punches);
        sorted.sort(Comparator.comparing(TimeclockPunchService.Incoming::at));
        int applied = 0, duplicate = 0, unmapped = 0, rejected = 0, existing = 0;
        ZoneId previous = CompanyZone.current();
        CompanyZone.set(zone);
        try {
            for (TimeclockPunchService.Incoming r : sorted) {
                TimeclockPunch.Status s = punchService.ingest(deviceId, r);
                if (s == null) { existing++; continue; }
                switch (s) {
                    case APPLIED -> applied++;
                    case DUPLICATE -> duplicate++;
                    case UNMAPPED -> unmapped++;
                    case REJECTED -> rejected++;
                }
            }
        } finally {
            CompanyZone.set(previous);
        }
        return TimeclockDTO.IngestResult.builder().received(punches.size() + invalid).applied(applied).duplicate(duplicate).unmapped(unmapped)
            .rejected(rejected).existing(existing).invalid(invalid).build();
    }

    // ── Thử cấu hình ───────────────────────────────────────────────────

    /** Đọc dữ liệu mẫu theo cấu hình, không ghi gì. */
    public TimeclockDTO.MappingTestResponse test(User user, TimeclockDTO.MappingTestRequest req) {
        TimeclockMapping m = TimeclockMappingParser.normalize(req.getMapping());
        Map<String, String> params = TimeclockMapping.QUERY.equals(m.getFormat()) ? parseQuery(req.getSample()) : null;
        List<Row> rows = TimeclockMappingParser.parse(m, req.getSample(), params, req.getHeaders(), zoneOf(user), 200);
        return TimeclockDTO.MappingTestResponse.builder().total(rows.size()).valid((int) rows.stream().filter(Row::valid).count())
            .invalid((int) rows.stream().filter(r -> !r.valid()).count()).rows(rows.stream().map(r -> toRow(r, null)).toList()).build();
    }

    private static Map<String, String> parseQuery(String q) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String kv : q.trim().split("&")) {
            if (kv.isBlank()) continue;
            int i = kv.indexOf('=');
            String k = i < 0 ? kv : kv.substring(0, i);
            String v = i < 0 ? "" : kv.substring(i + 1);
            out.put(java.net.URLDecoder.decode(k, StandardCharsets.UTF_8), java.net.URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return out;
    }

    // ── Nhập file ──────────────────────────────────────────────────────

    public TimeclockDTO.ImportPreview previewImport(User user, Long deviceId, byte[] file, String filename, TimeclockMapping mapping) {
        Source src = load(user, deviceId, file, filename, mapping);
        Map<String, Boolean> mapped = new LinkedHashMap<>();
        Map<String, long[]> unmappedCount = new LinkedHashMap<>();
        List<TimeclockDTO.ParsedRow> shown = new ArrayList<>();
        int invalid = 0, fresh = 0, existing = 0, before = 0, unmapped = 0;
        for (Row r : src.rows()) {
            String status;
            if (!r.valid()) {
                invalid++;
                status = "INVALID";
            } else if (r.at().toLocalDate().isBefore(src.device().getAcceptFrom())) {
                before++;
                status = "BEFORE_ACCEPT";
            } else if (punchRepo.existsByDeviceIdAndCodeAndPunchedAt(deviceId, r.code(), r.at())) {
                existing++;
                status = "EXISTING";
            } else if (!mapped.computeIfAbsent(r.code(),
                    c -> employeeRepo.findByCompanyIdAndTimeclockCode(user.getCompany().getId(), c).isPresent())) {
                unmapped++;
                long[] n = unmappedCount.computeIfAbsent(r.code(), c -> new long[]{0});
                n[0]++;
                status = "UNMAPPED";
            } else {
                fresh++;
                status = "NEW";
            }
            if (shown.size() < 100 || !r.valid() && shown.size() < 200) shown.add(toRow(r, status));
        }
        List<TimeclockDTO.UnmappedResponse> codes = unmappedCount.entrySet().stream()
            .map(e -> TimeclockDTO.UnmappedResponse.builder().code(e.getKey()).punchCount(e.getValue()[0]).build()).toList();
        return TimeclockDTO.ImportPreview.builder().total(src.rows().size()).invalid(invalid).newCount(fresh).existing(existing)
            .beforeAcceptFrom(before).unmapped(unmapped).unmappedCodes(codes).rows(shown).build();
    }

    public TimeclockDTO.IngestResult importFile(User user, Long deviceId, byte[] file, String filename, TimeclockMapping mapping) {
        Source src = load(user, deviceId, file, filename, mapping);
        TimeclockDTO.IngestResult result = store(deviceId, zoneOf(user), src.rows());
        audit.log("TIMECLOCK_IMPORT").entity("TIMECLOCK_DEVICE", deviceId)
            .summary(src.device().getName() + ": " + result.getApplied() + "/" + result.getReceived())
            .detail(AuditService.map("file", filename, "received", result.getReceived(), "applied", result.getApplied(),
                "rejected", result.getRejected(), "unmapped", result.getUnmapped(), "invalid", result.getInvalid())).save();
        return result;
    }

    private record Source(TimeclockDevice device, List<Row> rows) {}

    private Source load(User user, Long deviceId, byte[] file, String filename, TimeclockMapping mapping) {
        if (!deptScopeService.resolvedScopes(user.getId(), "TIMECLOCK_VIEW").isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
        TimeclockDevice d = deviceRepo.findByIdAndCompanyId(deviceId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.timeclock.device_not_found"));
        TimeclockMapping m = mapping != null ? TimeclockMappingParser.normalize(mapping) : readMapping(d.getMappingJson());
        if (m == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.timeclock.mapping_missing");
        if (TimeclockMapping.QUERY.equals(m.getFormat())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|file_format");
        if (file == null || file.length == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.file_empty");
        if (file.length > MAX_FILE_BYTES) throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "error.timeclock.file_too_large");
        ZoneId zone = zoneOf(user);
        int cap = TimeclockMappingParser.MAX_ROWS_FILE;
        boolean xlsx = filename != null && filename.toLowerCase().endsWith(".xlsx");
        List<Row> rows;
        if (xlsx) {
            if (!TimeclockMapping.CSV.equals(m.getFormat())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.mapping_invalid|file_format");
            rows = TimeclockMappingParser.parseRows(m, readSheet(file, cap + 2), zone, cap + 1);
        } else {
            rows = TimeclockMappingParser.parse(m, new String(file, StandardCharsets.UTF_8), null, zone, cap + 1);
        }
        if (rows.size() > cap) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.too_many_rows|" + cap);
        return new Source(d, rows);
    }

    /** Sheet đầu của file Excel: mỗi ô đọc đúng như đang hiển thị (nên mẫu giờ phải khớp cách Excel hiện giờ). */
    private static List<List<String>> readSheet(byte[] file, int maxRows) {
        List<List<String>> table = new ArrayList<>();
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(file))) {
            Sheet sheet = wb.getNumberOfSheets() == 0 ? null : wb.getSheetAt(0);
            if (sheet == null) return table;
            for (org.apache.poi.ss.usermodel.Row row : sheet) {
                if (table.size() >= maxRows) break;
                int last = Math.max(0, row.getLastCellNum());
                List<String> cells = new ArrayList<>(last);
                for (int c = 0; c < last; c++) {
                    Cell cell = row.getCell(c, MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    cells.add(cell == null ? "" : fmt.formatCellValue(cell).trim());
                }
                table.add(cells);
            }
        } catch (IOException | RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.file_invalid");
        }
        return table;
    }

    private static ZoneId zoneOf(User user) {
        return CompanyZone.parseOrDefault(user.companyTimezoneId());
    }

    private static TimeclockDTO.ParsedRow toRow(Row r, String status) {
        return TimeclockDTO.ParsedRow.builder().line(r.line()).code(r.code()).at(r.at()).error(r.error()).status(status).build();
    }
}
