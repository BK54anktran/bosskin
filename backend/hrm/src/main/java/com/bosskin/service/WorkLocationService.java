package com.bosskin.service;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.WorkLocationDTO;
import com.bosskin.entity.Company;
import com.bosskin.entity.WorkLocation;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.WorkLocationRepository;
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

    /** Công ty đang bật chức năng (cài đặt công ty + tính năng do system admin cấp); trả mã công ty của người dùng. */
    public Long requireEnabled(com.bosskin.entity.User user) {
        if (user == null || user.getCompany() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long companyId = user.getCompany().getId();
        boolean enabled = companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::workLocationsActive).orElse(false);
        if (!enabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.work_location.disabled");
        return companyId;
    }

    /** Như {@link #requireEnabled} và công ty còn bật "gắn địa điểm vào ca" (gán địa điểm khi xếp ca). */
    public Long requireShiftEnabled(com.bosskin.entity.User user) {
        Long companyId = requireEnabled(user);
        boolean enabled = companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::shiftLocationActive).orElse(false);
        if (!enabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.work_location.disabled");
        return companyId;
    }

    @Transactional(readOnly = true)
    public List<WorkLocationDTO.Response> list(Long companyId, boolean includeInactive) {
        List<WorkLocation> all = includeInactive
            ? repo.findByCompanyIdOrderByNameAsc(companyId)
            : repo.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId);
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
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.work_location.not_found"));
        long used = repo.countAssignments(id);
        if (used > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.work_location.in_use|" + used);
        }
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
        WorkLocation best = null;
        double bestDistance = Double.MAX_VALUE;
        for (WorkLocation l : repo.findByCompanyIdAndActiveTrueOrderByNameAsc(company.getId())) {
            if (l.getLatitude() == null || l.getLongitude() == null) continue;
            double d = com.bosskin.util.Geo.haversineMeters(lat, lng, l.getLatitude(), l.getLongitude());
            if (d <= l.getRadiusMeters() && d < bestDistance) {
                best = l;
                bestDistance = d;
            }
        }
        return best;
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

    public WorkLocation getOrThrow(Long id, Long companyId) {
        return repo.findByIdAndCompanyId(id, companyId)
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
