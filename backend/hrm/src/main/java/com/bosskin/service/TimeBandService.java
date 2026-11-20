package com.bosskin.service;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.TimeBandDTO;
import com.bosskin.entity.Company;
import com.bosskin.entity.SalaryGrade;
import com.bosskin.entity.SalaryGradeBandRate;
import com.bosskin.entity.TimeBand;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.FormulaVariableRepository;
import com.bosskin.repository.SalaryGradeBandRateRepository;
import com.bosskin.repository.SalaryGradeRepository;
import com.bosskin.repository.TimeBandRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Khung giờ tính công (V38, docs/thiet-ke/khung-gio-tinh-cong.md): công ty khai báo số khung tuỳ ý, mỗi khung là một BIẾN
 * công thức ({@code CODE}, {@code CODE_OT}, {@code CODE_RATE}). Khung không xoá, chỉ ngừng dùng; tên biến không đổi sau khi tạo.
 * Tính năng tắt ({@code timeBandActive()}) → API trả 403 {@code error.time_band.disabled}.
 */
@Service
@RequiredArgsConstructor
public class TimeBandService {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,29}");
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    private final TimeBandRepository repo;
    private final CompanyRepository companyRepo;
    private final FormulaVariableRepository formulaVariableRepo;
    private final SalaryGradeRepository gradeRepo;
    private final SalaryGradeBandRateRepository rateRepo;
    private final com.bosskin.repository.SalaryGradeBandRepository gradeBandRepo;
    private final AuditService audit;

    /** Công ty đang bật (công tắc công ty + tính năng do system admin cấp); trả mã công ty của người dùng. */
    public Long requireEnabled(com.bosskin.entity.User user) {
        if (user == null || user.getCompany() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long companyId = user.getCompany().getId();
        boolean enabled = companyRepo.findById(companyId).map(com.bosskin.core.HrmCompany::timeBandActive).orElse(false);
        if (!enabled) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.time_band.disabled");
        return companyId;
    }

    @Transactional(readOnly = true)
    public List<TimeBandDTO.Response> list(Long companyId) {
        return repo.findByCompanyIdOrderBySortOrderAscStartTimeAscIdAsc(companyId).stream().map(TimeBandService::toResponse).toList();
    }

    /** Khung đang dùng (để chia giờ khi duyệt công). */
    @Transactional(readOnly = true)
    public List<TimeBand> activeBands(Long companyId) {
        return repo.findByCompanyIdAndActiveTrueOrderBySortOrderAscStartTimeAscIdAsc(companyId);
    }

    @Transactional(readOnly = true)
    public List<TimeBand> allBands(Long companyId) {
        return repo.findByCompanyIdOrderBySortOrderAscStartTimeAscIdAsc(companyId);
    }

    /** Mọi tên biến do khung sinh ra (kể cả khung ngừng dùng — công thức cũ vẫn phải hợp lệ). */
    @Transactional(readOnly = true)
    public Set<String> variableNames(Long companyId) {
        Set<String> names = new LinkedHashSet<>();
        for (TimeBand b : allBands(companyId)) names.addAll(derivedNames(b.getCode()));
        return names;
    }

    /** Tên biến → ghi chú ngắn (cho danh sách biến hệ thống ở màn lương). */
    @Transactional(readOnly = true)
    public Map<String, String[]> variableInfo(Long companyId, java.util.function.BiFunction<String, Object[], String> text) {
        Map<String, String[]> out = new LinkedHashMap<>();
        for (TimeBand b : allBands(companyId)) {
            String range = b.getStartTime().format(HM) + "–" + b.getEndTime().format(HM);
            out.put(b.getCode(), new String[]{text.apply("var.desc.band.hours", new Object[]{b.getName(), range})});
            out.put(b.getCode() + "_OT", new String[]{text.apply("var.desc.band.ot", new Object[]{b.getName(), range})});
            out.put(b.getCode() + "_RATE", new String[]{text.apply("var.desc.band.rate", new Object[]{b.getName(), range})});
        }
        return out;
    }

    @Transactional
    public TimeBandDTO.Response create(Long companyId, TimeBandDTO.Upsert req) {
        String code = normalizeCode(req.getCode());
        if (repo.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.time_band.code_duplicate|" + code);
        }
        checkNameFree(companyId, code);
        Company company = companyRepo.findById(companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.company.not_found"));
        TimeBand b = TimeBand.builder().company(company).code(code).build();
        apply(b, req);
        b.setActive(req.getActive() == null || req.getActive());
        checkOverlap(companyId, b);
        TimeBand saved = repo.save(b);
        audit.log("TIME_BAND_CREATE").entity("TIME_BAND", saved.getId()).summary(describe(saved)).save();
        return toResponse(saved);
    }

    @Transactional
    public TimeBandDTO.Response update(Long id, Long companyId, TimeBandDTO.Upsert req) {
        TimeBand b = getOrThrow(id, companyId);
        apply(b, req);
        if (req.getActive() != null) b.setActive(req.getActive());
        checkOverlap(companyId, b);
        TimeBand saved = repo.save(b);
        audit.log("TIME_BAND_UPDATE").entity("TIME_BAND", saved.getId()).summary(describe(saved)).save();
        return toResponse(saved);
    }

    // ── Đơn giá theo bậc lương ───────────────────────────────────────────────

    /** Đơn giá của bậc lương: mọi khung của công ty (chưa nhập giá → rate null). */
    @Transactional(readOnly = true)
    public List<TimeBandDTO.GradeRate> gradeRates(Long gradeId, Long companyId) {
        SalaryGrade grade = gradeOf(gradeId, companyId);
        Map<Long, BigDecimal> byBand = new HashMap<>();
        for (SalaryGradeBandRate r : rateRepo.findByGrade(grade.getId())) byBand.put(r.getTimeBand().getId(), r.getRate());
        List<TimeBandDTO.GradeRate> out = new ArrayList<>();
        for (TimeBand b : allBands(companyId)) {
            out.add(TimeBandDTO.GradeRate.builder().bandId(b.getId()).code(b.getCode()).name(b.getName())
                .rate(byBand.get(b.getId())).build());
        }
        return out;
    }

    @Transactional
    public List<TimeBandDTO.GradeRate> saveGradeRates(Long gradeId, Long companyId, TimeBandDTO.GradeRatesRequest req) {
        SalaryGrade grade = gradeOf(gradeId, companyId);
        Map<Long, TimeBand> bands = new HashMap<>();
        for (TimeBand b : allBands(companyId)) bands.put(b.getId(), b);
        Map<Long, BigDecimal> wanted = new LinkedHashMap<>();
        for (TimeBandDTO.GradeRate r : req.getRates() == null ? List.<TimeBandDTO.GradeRate>of() : req.getRates()) {
            if (r.getBandId() == null || !bands.containsKey(r.getBandId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.not_found");
            }
            if (r.getRate() == null) continue;                               // trống = chưa nhập giá
            if (r.getRate().signum() < 0 || r.getRate().compareTo(new BigDecimal("999999999999")) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.rate_invalid");
            }
            wanted.put(r.getBandId(), r.getRate().setScale(2, java.math.RoundingMode.HALF_UP));
        }
        Map<Long, SalaryGradeBandRate> existing = new HashMap<>();
        for (SalaryGradeBandRate r : rateRepo.findByGrade(grade.getId())) existing.put(r.getTimeBand().getId(), r);
        for (var e : existing.entrySet()) {
            if (!wanted.containsKey(e.getKey())) rateRepo.delete(e.getValue());
        }
        for (var e : wanted.entrySet()) {
            SalaryGradeBandRate r = existing.get(e.getKey());
            if (r == null) r = SalaryGradeBandRate.builder().salaryGrade(grade).timeBand(bands.get(e.getKey())).build();
            r.setRate(e.getValue());
            rateRepo.save(r);
        }
        audit.log("TIME_BAND_RATES").entity("SALARY_GRADE", grade.getId())
            .summary(grade.getCode() + " · " + wanted.size()).save();
        return gradeRates(gradeId, companyId);
    }

    // ── Khung giờ tính lương theo bậc lương theo giờ (V96) ─────────────────────

    @Transactional(readOnly = true)
    public List<TimeBandDTO.GradeBand> gradeBands(Long gradeId, Long companyId) {
        SalaryGrade grade = gradeOf(gradeId, companyId);
        List<TimeBandDTO.GradeBand> out = new ArrayList<>();
        for (com.bosskin.entity.SalaryGradeBand b : gradeBandRepo.findByGrade(grade.getId())) {
            out.add(TimeBandDTO.GradeBand.builder().bandId(b.getTimeBand().getId()).code(b.getTimeBand().getCode())
                .name(b.getTimeBand().getName()).startHour(b.getStartHour()).endHour(b.getEndHour()).rate(b.getRate()).build());
        }
        return out;
    }

    /** Thay toàn bộ khung của bậc (rỗng = không tính theo khung). Chỉ bậc lương theo giờ; giờ tròn, không chồng nhau, mỗi mã khung một lần. */
    @Transactional
    public List<TimeBandDTO.GradeBand> saveGradeBands(Long gradeId, Long companyId, TimeBandDTO.GradeBandsRequest req) {
        SalaryGrade grade = gradeOf(gradeId, companyId);
        List<TimeBandDTO.GradeBand> wanted = req == null || req.getBands() == null ? List.of() : req.getBands();
        if (!wanted.isEmpty() && grade.getPayType() != SalaryGrade.PayType.HOURLY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.grade_not_hourly");
        }
        Map<Long, TimeBand> bands = new HashMap<>();
        for (TimeBand b : allBands(companyId)) bands.put(b.getId(), b);
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int i = 0; i < wanted.size(); i++) {
            TimeBandDTO.GradeBand w = wanted.get(i);
            if (w.getBandId() == null || !bands.containsKey(w.getBandId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.not_found");
            }
            if (!seen.add(w.getBandId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.grade_band_duplicate|" + bands.get(w.getBandId()).getCode());
            }
            Integer sh = w.getStartHour(), eh = w.getEndHour();
            if (sh == null || eh == null || sh < 0 || sh > 23 || eh <= sh || eh > sh + 24) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.grade_band_hours_invalid|" + bands.get(w.getBandId()).getCode());
            }
            if (w.getRate() == null || w.getRate().signum() < 0 || w.getRate().compareTo(new BigDecimal("999999999999")) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.rate_invalid");
            }
            for (int j = 0; j < i; j++) {
                TimeBandDTO.GradeBand o = wanted.get(j);
                if (com.bosskin.service.HourSlotBands.overlaps(sh, eh, o.getStartHour(), o.getEndHour())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.grade_band_overlap|"
                        + bands.get(w.getBandId()).getCode() + "|" + bands.get(o.getBandId()).getCode());
                }
            }
        }
        gradeBandRepo.deleteAll(gradeBandRepo.findByGrade(grade.getId()));
        gradeBandRepo.flush();
        for (TimeBandDTO.GradeBand w : wanted) {
            gradeBandRepo.save(com.bosskin.entity.SalaryGradeBand.builder().salaryGrade(grade).timeBand(bands.get(w.getBandId()))
                .startHour(w.getStartHour()).endHour(w.getEndHour()).rate(w.getRate().setScale(2, java.math.RoundingMode.HALF_UP)).build());
        }
        audit.log("TIME_BAND_GRADE_BANDS").entity("SALARY_GRADE", grade.getId()).summary(grade.getCode() + " · " + wanted.size()).save();
        return gradeBands(gradeId, companyId);
    }

    /** Khung giờ tính lương của một bậc (dùng khi tính lương); bậc không có = tính theo cách cũ. */
    @Transactional(readOnly = true)
    public List<com.bosskin.entity.SalaryGradeBand> bandsOfGrade(Long gradeId) {
        return gradeId == null ? List.of() : gradeBandRepo.findByGrade(gradeId);
    }

    /** Đơn giá theo khung của một bậc lương: id khung → đơn giá (dùng khi tính lương). */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> ratesOfGrade(Long gradeId) {
        Map<Long, BigDecimal> m = new HashMap<>();
        if (gradeId == null) return m;
        for (SalaryGradeBandRate r : rateRepo.findByGrade(gradeId)) m.put(r.getTimeBand().getId(), r.getRate());
        return m;
    }

    private SalaryGrade gradeOf(Long gradeId, Long companyId) {
        SalaryGrade g = gradeRepo.findById(gradeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_grade.not_found"));
        if (g.getCompany() == null || !g.getCompany().getId().equals(companyId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_grade.not_found");
        }
        return g;
    }

    // ── Kiểm tra ─────────────────────────────────────────────────────────────

    public TimeBand getOrThrow(Long id, Long companyId) {
        return repo.findByIdAndCompanyId(id, companyId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.time_band.not_found"));
    }

    private static List<String> derivedNames(String code) {
        return List.of(code, code + "_OT", code + "_RATE");
    }

    /** Kiểm mã khung MỚI như lúc tạo (định dạng, trùng khung khác, trùng tên biến / từ khoá) — để xem trước nhập Excel bắt lỗi như nhập thật. */
    // Không @Transactional: ném lỗi qua ranh giới giao dịch tham gia sẽ đánh dấu cả lượt nhập là chỉ-rollback
    public void validateNewCode(Long companyId, String rawCode) {
        String code = normalizeCode(rawCode);
        if (repo.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.time_band.code_duplicate|" + code);
        }
        checkNameFree(companyId, code);
    }

    private static String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.code_invalid");
        }
        return code;
    }

    /** Tên biến (và hai tên dẫn xuất) không được trùng từ khoá, biến hệ thống, biến công ty, phụ cấp hợp đồng, khung khác. */
    private void checkNameFree(Long companyId, String code) {
        Set<String> taken = new HashSet<>(FormulaEngine.RESERVED_KEYWORDS);
        taken.addAll(FormulaEngine.ALLOWED_VARIABLES);
        taken.addAll(FormulaEngine.SYSTEM_VAR_DESCRIPTIONS.keySet());
        formulaVariableRepo.findByCompanyIdOrderByName(companyId).forEach(v -> taken.add(v.getName()));
        taken.addAll(variableNames(companyId));
        for (String n : derivedNames(code)) {
            if (taken.contains(n) || n.startsWith("ALLOWANCE_") || n.startsWith("PIECE_")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.code_reserved|" + n);
            }
        }
    }

    /** Có khung nào đang dùng tên này (hoặc tên dẫn xuất) không — để chặn tạo biến công ty trùng. */
    @Transactional(readOnly = true)
    public boolean isBandVariable(Long companyId, String name) {
        return variableNames(companyId).contains(name);
    }

    private void apply(TimeBand b, TimeBandDTO.Upsert req) {
        b.setName(req.getName().trim());
        LocalTime s = parseTime(req.getStartTime()), e = parseTime(req.getEndTime());
        if (s.equals(e)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.range_invalid");
        b.setStartTime(s);
        b.setEndTime(e);
        if (req.getSortOrder() != null) b.setSortOrder(req.getSortOrder());
    }

    private static LocalTime parseTime(String v) {
        try {
            return LocalTime.parse(com.bosskin.util.TimeText.normalize(v == null ? "" : v.trim()), HM);
        } catch (DateTimeParseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.time_invalid");
        }
    }

    /** Các khung đang dùng không được chồng giờ nhau (kể cả khung qua nửa đêm). */
    private void checkOverlap(Long companyId, TimeBand cand) {
        if (!cand.isActive()) return;
        for (TimeBand o : activeBands(companyId)) {
            if (cand.getId() != null && cand.getId().equals(o.getId())) continue;
            for (int k = -1; k <= 1; k++) {
                int s2 = o.startMinute() + k * 1440, e2 = o.endMinute() + k * 1440;
                if (cand.startMinute() < e2 && s2 < cand.endMinute()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.overlap|" + o.getCode());
                }
            }
        }
    }

    private static String describe(TimeBand b) {
        return b.getCode() + " · " + b.getName() + " · " + b.getStartTime().format(HM) + "–" + b.getEndTime().format(HM);
    }

    private static TimeBandDTO.Response toResponse(TimeBand b) {
        return TimeBandDTO.Response.builder().id(b.getId()).code(b.getCode()).name(b.getName())
            .startTime(b.getStartTime().format(HM)).endTime(b.getEndTime().format(HM))
            .overnight(b.endMinute() > 1440 || b.getEndTime().compareTo(b.getStartTime()) <= 0)
            .sortOrder(b.getSortOrder()).active(b.isActive()).build();
    }
}
