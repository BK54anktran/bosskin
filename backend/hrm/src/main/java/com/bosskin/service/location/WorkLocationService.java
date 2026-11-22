package com.bosskin.service.location;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.location.WorkLocationDTO;
import com.bosskin.entity.company.Company;
import com.bosskin.entity.location.WorkLocation;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.location.WorkLocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Danh mục địa điểm làm việc (V35). Địa điểm đã dùng trong phân ca không xoá được (chỉ ngừng dùng) để báo cáo cũ luôn có tên.
 * Công ty tắt chức năng ({@code workLocationsActive()}) → mọi API trả 403 {@code error.work_location.disabled}.
 */
@Service
@RequiredArgsConstructor
public class WorkLocationService {

    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9_.-]{1,20}$");

    private final WorkLocationRepository repo;
    private final CompanyRepository companyRepo;
    private final AuditService audit;
    private final com.bosskin.repository.attendance.AttendanceRepository attendanceRepo;

    /** Số ngày tối đa mỗi lần bù địa điểm cho lượt chấm cũ. */
    public static final int MAX_BACKFILL_DAYS = 62;

    /** Công ty đang bật chức năng (cài đặt công ty + tính năng do system admin cấp); trả mã công ty của người dùng. */
    public Long requireEnabled(com.bosskin.entity.account.User user) {
        if (user == null || user.getCompany() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long companyId = user.getCompany().getId();
        boolean enabled = companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::workLocationsActive).orElse(false);
        if (!enabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.work_location.disabled");
        return companyId;
    }

    /** Công ty còn bật "gắn địa điểm vào ca" (gán địa điểm khi xếp ca) — không cần bật quản lý địa điểm. */
    public Long requireShiftEnabled(com.bosskin.entity.account.User user) {
        if (user == null || user.getCompany() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long companyId = user.getCompany().getId();
        boolean enabled = companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::shiftLocationActive).orElse(false);
        if (!enabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.work_location.disabled");
        return companyId;
    }

    @Transactional(readOnly = true)
    public List<WorkLocationDTO.Response> list(Long companyId, boolean includeInactive) {
        List<WorkLocation> all = includeInactive
            ? repo.findByCompanyIdAndDirectEntryFalseOrderByNameAsc(companyId)
            : repo.findByCompanyIdAndActiveTrueAndDirectEntryFalseOrderByNameAsc(companyId);
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Object[] row : repo.countAssignmentsByLocation(companyId)) counts.put((Long) row[0], (Long) row[1]);
        return all.stream().map(l -> toResponse(l, counts.getOrDefault(l.getId(), 0L))).toList();
    }

    @Transactional
    public WorkLocationDTO.Response create(Long companyId, WorkLocationDTO.Upsert req) {
        String code = normalizeCode(req.getCode());
        if (repo.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.work_location.code_duplicate|" + code);
        }
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        WorkLocation l = WorkLocation.builder().company(company).code(code).build();
        apply(l, req);
        l.setActive(req.getActive() == null || req.getActive());
        WorkLocation saved = saveUnique(l, code);
        audit.log("WORK_LOCATION_CREATE").entity("WORK_LOCATION", saved.getId())
            .summary(saved.getCode() + " · " + saved.getName()).save();
        return toResponse(saved, 0);
    }

    @Transactional
    public WorkLocationDTO.Response update(Long id, Long companyId, WorkLocationDTO.Upsert req) {
        WorkLocation l = getOrThrow(id, companyId);
        String code = normalizeCode(req.getCode());
        if (repo.existsByCompanyIdAndCodeIgnoreCaseAndIdNot(companyId, code, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.work_location.code_duplicate|" + code);
        }
        l.setCode(code);
        apply(l, req);
        if (req.getActive() != null) l.setActive(req.getActive());
        WorkLocation saved = saveUnique(l, code);
        audit.log("WORK_LOCATION_UPDATE").entity("WORK_LOCATION", saved.getId())
            .summary(saved.getCode() + " · " + saved.getName()).save();
        return toResponse(saved, repo.countAssignments(id));
    }

    /** Hai yêu cầu cùng mã cùng lúc cùng lọt qua bước kiểm trùng: khoá duy nhất ở CSDL chặn bên sau → trả 409 như kiểm trùng thường. */
    private WorkLocation saveUnique(WorkLocation l, String code) {
        try {
            return repo.saveAndFlush(l);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.work_location.code_duplicate|" + code);
        }
    }

    @Transactional
    public void delete(Long id, Long companyId) {
        WorkLocation l = repo.findByIdAndCompanyIdForUpdate(id, companyId)
            .filter(x -> !x.isDirectEntry())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.work_location.not_found"));
        long used = repo.countAssignments(id);
        if (used > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.work_location.in_use|" + used);
        }
        // Lượt chấm đã đánh dấu địa điểm này coi như chưa gán địa điểm (hiện lại toạ độ); để nguyên thì lịch sử chấm công báo 500 vì địa điểm đã xoá mềm.
        attendanceRepo.clearCheckInLocation(id);
        attendanceRepo.clearCheckOutLocation(id);
        repo.delete(l);
        audit.log("WORK_LOCATION_DELETE").entity("WORK_LOCATION", id)
            .summary(l.getCode() + " · " + l.getName()).save();
    }

    /**
     * "Địa điểm đã lưu" mà một vị trí chấm công rơi vào (V81): chỉ khi công ty đang bật chức năng địa điểm; xét địa điểm đang dùng có toạ độ,
     * vị trí phải nằm trong bán kính của địa điểm, nhiều địa điểm cùng khớp thì lấy địa điểm có tâm gần nhất. Không khớp / thiếu toạ độ → null.
     */
    @Transactional(readOnly = true)
    public WorkLocation matchSaved(Company company, Double lat, Double lng) {
        if (company == null || lat == null || lng == null || !com.bosskin.core.HrmCompany.workLocationsActive(company)) return null;
        return nearest(repo.findByCompanyIdAndActiveTrueAndDirectEntryFalseOrderByNameAsc(company.getId()), lat, lng);
    }

    private static WorkLocation nearest(List<WorkLocation> locations, double lat, double lng) {
        WorkLocation best = null;
        double bestDistance = Double.MAX_VALUE;
        for (WorkLocation l : locations) {
            if (l.getLatitude() == null || l.getLongitude() == null) continue;
            double d = com.bosskin.util.Geo.haversineMeters(lat, lng, l.getLatitude(), l.getLongitude());
            if (d <= l.getRadiusMeters() && d < bestDistance) {
                best = l;
                bestDistance = d;
            }
        }
        return best;
    }

    /**
     * Bù "địa điểm đã lưu" cho lượt chấm cũ (địa điểm thêm sau lúc chấm): chỉ điền ô đang trống, cùng quy tắc {@link #matchSaved},
     * không ghi đè ô đã có, không đụng giờ / công / lương. Trả số lượt vào và ra đã đánh dấu.
     */
    @Transactional
    public WorkLocationDTO.BackfillResult backfillSaved(Long companyId, java.time.LocalDate from, java.time.LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1 > MAX_BACKFILL_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.backfill_range_invalid|" + MAX_BACKFILL_DAYS);
        }
        List<WorkLocation> locations = repo.findByCompanyIdAndActiveTrueAndDirectEntryFalseOrderByNameAsc(companyId);
        int in = markAll(locations, attendanceRepo.findUnmarkedCheckIns(companyId, from, to), true);
        int out = markAll(locations, attendanceRepo.findUnmarkedCheckOuts(companyId, from, to), false);
        audit.log("WORK_LOCATION_BACKFILL").summary(from + " → " + to + " · " + in + " / " + out)
            .detail(Map.of("from", from.toString(), "to", to.toString(), "checkIn", in, "checkOut", out)).save();
        return new WorkLocationDTO.BackfillResult(in, out);
    }

    private int markAll(List<WorkLocation> locations, List<Object[]> rows, boolean checkIn) {
        Map<WorkLocation, List<Long>> byLocation = new LinkedHashMap<>();
        for (Object[] r : rows) {
            WorkLocation l = nearest(locations, (Double) r[1], (Double) r[2]);
            if (l != null) byLocation.computeIfAbsent(l, k -> new java.util.ArrayList<>()).add((Long) r[0]);
        }
        int total = 0;
        for (var e : byLocation.entrySet()) {
            List<Long> ids = e.getValue();
            for (int i = 0; i < ids.size(); i += 500) {
                List<Long> chunk = ids.subList(i, Math.min(ids.size(), i + 500));
                total += checkIn ? attendanceRepo.markCheckInLocation(e.getKey().getId(), chunk) : attendanceRepo.markCheckOutLocation(e.getKey().getId(), chunk);
            }
        }
        return total;
    }

    /** Địa điểm đang dùng được (cùng công ty, chưa ngừng dùng) để gắn vào phân ca. */
    @Transactional
    public WorkLocation requireAssignable(Long id, Long companyId) {
        // Khoá chia sẻ tới hết giao dịch của người gọi: xoá địa điểm phải chờ, không xoá chen giữa lúc gán ca.
        WorkLocation l = repo.findByIdAndCompanyIdForShare(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.work_location.not_found"));
        if (!l.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.inactive|" + l.getCode());
        }
        return l;
    }

    /**
     * V83: địa điểm nhập trực tiếp tại ca — tìm lại dòng cùng tên + vị trí + bán kính của công ty, chưa có thì tạo dòng ẩn
     * (không vào danh mục). Trả id để gắn vào phân ca như địa điểm thường; trả null khi không gửi gì.
     */
    @Transactional
    public Long resolveDirect(Long companyId, WorkLocationDTO.DirectLocation d) {
        if (d == null) return null;
        String name = d.getName() == null ? "" : d.getName().trim();
        if (name.isEmpty() || name.length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.name_required");
        Double lat = d.getLatitude(), lng = d.getLongitude();
        if ((lat == null) != (lng == null) || (lat != null && (lat < -90 || lat > 90 || lng < -180 || lng > 180))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.coordinates_invalid");
        }
        int radius = d.getRadiusMeters() == null ? 100 : d.getRadiusMeters();
        if (radius < 10 || radius > 5000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.radius_invalid");
        String code = directCode(name, lat, lng, radius);
        var existing = repo.findByCompanyIdAndCodeIgnoreCase(companyId, code);
        if (existing.isPresent()) {
            // mã nội bộ trùng mã của một địa điểm danh mục (cực hiếm): không gắn nhầm địa điểm danh mục
            if (!existing.get().isDirectEntry()) throw new ResponseStatusException(HttpStatus.CONFLICT, "error.work_location.code_duplicate|" + code);
            return existing.get().getId();
        }
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        WorkLocation l = WorkLocation.builder().company(company).code(code).name(name).type(WorkLocation.Type.OTHER)
            .latitude(lat).longitude(lng).radiusMeters(radius).directEntry(true).build();
        try {
            return repo.saveAndFlush(l).getId();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // hai yêu cầu cùng giá trị cùng lúc: dòng của bên kia đã có
            return repo.findByCompanyIdAndCodeIgnoreCase(companyId, code).map(WorkLocation::getId).orElseThrow(() -> e);
        }
    }

    /** Như {@link #resolveDirect} nhưng trả đủ thông tin địa điểm (không có mã) cho màn hình. */
    @Transactional
    public WorkLocationDTO.Response resolveDirectResponse(Long companyId, WorkLocationDTO.DirectLocation d) {
        Long id = resolveDirect(companyId, d);
        if (id == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.name_required");
        WorkLocation l = repo.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.work_location.not_found"));
        return WorkLocationDTO.Response.builder()
            .id(l.getId()).code(l.displayCode()).name(l.getName()).type(l.getType().name())
            .latitude(l.getLatitude()).longitude(l.getLongitude()).radiusMeters(l.getRadiusMeters())
            .active(true).assignmentCount(0).build();
    }

    /** Mã nội bộ của địa điểm nhập trực tiếp: "D" + băm (tên không phân biệt hoa thường, vị trí, bán kính) — chỉ để gộp trùng. */
    static String directCode(String name, Double lat, Double lng, int radius) {
        String key = name.toLowerCase(Locale.ROOT) + "|" + (lat == null ? "" : String.format(Locale.ROOT, "%.6f", lat))
            + "|" + (lng == null ? "" : String.format(Locale.ROOT, "%.6f", lng)) + "|" + radius;
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("D");
            for (int i = 0; i < 8; i++) sb.append(String.format("%02X", h[i]));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public WorkLocation getOrThrow(Long id, Long companyId) {
        return repo.findByIdAndCompanyId(id, companyId)
            .filter(l -> !l.isDirectEntry())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.work_location.not_found"));
    }

    private static String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.code_invalid");
        }
        return code;
    }

    private void apply(WorkLocation l, WorkLocationDTO.Upsert req) {
        l.setName(req.getName().trim());
        l.setType(parseType(req.getType()));
        l.setAddress(blankToNull(req.getAddress()));
        Double lat = req.getLatitude(), lng = req.getLongitude();
        if ((lat == null) != (lng == null) || (lat != null && (lat < -90 || lat > 90 || lng < -180 || lng > 180))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.coordinates_invalid");
        }
        l.setLatitude(lat);
        l.setLongitude(lng);
        if (req.getRadiusMeters() != null) {
            if (req.getRadiusMeters() < 10 || req.getRadiusMeters() > 5000) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.radius_invalid");
            }
            l.setRadiusMeters(req.getRadiusMeters());
        }
        l.setColor(req.getColor() == null || req.getColor().isBlank() ? null : req.getColor().toUpperCase(Locale.ROOT));
        l.setNote(blankToNull(req.getNote()));
    }

    private static WorkLocation.Type parseType(String raw) {
        if (raw == null || raw.isBlank()) return WorkLocation.Type.OTHER;
        try {
            return WorkLocation.Type.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.work_location.type_invalid");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private WorkLocationDTO.Response toResponse(WorkLocation l, long assignmentCount) {
        return WorkLocationDTO.Response.builder()
            .id(l.getId()).code(l.getCode()).name(l.getName()).type(l.getType().name())
            .address(l.getAddress()).latitude(l.getLatitude()).longitude(l.getLongitude()).radiusMeters(l.getRadiusMeters())
            .color(l.getColor()).note(l.getNote()).active(l.isActive())
            .assignmentCount(assignmentCount).build();
    }
}
