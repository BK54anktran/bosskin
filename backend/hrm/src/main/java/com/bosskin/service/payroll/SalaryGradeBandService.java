package com.bosskin.service.payroll;

import com.bosskin.audit.AuditService;
import com.bosskin.dto.payroll.SalaryGradeBandDTO;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.entity.payroll.SalaryGradeBand;
import com.bosskin.repository.payroll.FormulaVariableRepository;
import com.bosskin.repository.payroll.SalaryGradeBandRepository;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;
import com.bosskin.service.attendance.HourSlotBands;

/**
 * Khung giờ tính lương khai thẳng trong bậc lương theo giờ (V96, V97). Mỗi khung là một BIẾN công thức ({@code CODE}, {@code CODE_OT},
 * {@code CODE_RATE}); cùng một mã ở hai bậc được phép có giờ khác nhau. MỘT nơi kiểm tên mã và tên biến do khung sinh ra.
 */
@Service
@RequiredArgsConstructor
public class SalaryGradeBandService {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,29}");

    private final SalaryGradeBandRepository repo;
    private final SalaryGradeRepository gradeRepo;
    private final FormulaVariableRepository formulaVariableRepo;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<SalaryGradeBandDTO.Band> list(Long gradeId, Long companyId) {
        SalaryGrade grade = gradeOf(gradeId, companyId);
        return repo.findByGrade(grade.getId()).stream().map(SalaryGradeBandService::toDto).toList();
    }

    /** Thay toàn bộ khung của bậc (rỗng = không tính theo khung). Chỉ bậc theo giờ; giờ tròn, không chồng nhau, mỗi mã một lần. */
    @Transactional
    public List<SalaryGradeBandDTO.Band> save(Long gradeId, Long companyId, SalaryGradeBandDTO.SaveRequest req) {
        SalaryGrade grade = gradeOf(gradeId, companyId);
        List<SalaryGradeBandDTO.Band> wanted = validate(companyId, grade, req == null ? null : req.getBands());
        repo.deleteAll(repo.findByGrade(grade.getId()));
        repo.flush();
        for (SalaryGradeBandDTO.Band w : wanted) {
            repo.save(SalaryGradeBand.builder().salaryGrade(grade).code(w.getCode()).name(w.getName())
                .startHour(w.getStartHour()).endHour(w.getEndHour()).rate(w.getRate().setScale(2, java.math.RoundingMode.HALF_UP))
                .otRate(w.getOtRate() == null ? null : w.getOtRate().setScale(2, java.math.RoundingMode.HALF_UP)).build());
        }
        audit.log("GRADE_BANDS_SAVE").entity("SALARY_GRADE", grade.getId()).summary(grade.getCode() + " · " + wanted.size()).save();
        return list(gradeId, companyId);
    }

    /**
     * Kiểm danh sách khung của một bậc (dùng chung cho lưu và xem trước nhập Excel); trả danh sách đã chuẩn hoá mã / tên.
     * Không @Transactional: ném lỗi qua ranh giới giao dịch tham gia sẽ đánh dấu cả lượt nhập là chỉ-rollback.
     */
    public List<SalaryGradeBandDTO.Band> validate(Long companyId, SalaryGrade grade, List<SalaryGradeBandDTO.Band> in) {
        List<SalaryGradeBandDTO.Band> wanted = in == null ? List.of() : in;
        if (!wanted.isEmpty() && grade.getPayType() != SalaryGrade.PayType.HOURLY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.grade_not_hourly");
        }
        Set<String> taken = reservedNames(companyId);
        List<SalaryGradeBandDTO.Band> out = new ArrayList<>();
        for (SalaryGradeBandDTO.Band w : wanted) {
            String code = w.getCode() == null ? "" : w.getCode().trim().toUpperCase(Locale.ROOT);
            if (!CODE.matcher(code).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.code_invalid");
            for (String n : derivedNames(code)) {
                if (taken.contains(n) || n.startsWith("ALLOWANCE_") || n.startsWith("PIECE_") || n.startsWith("KPI_")) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.code_reserved|" + n);
                }
            }
            for (SalaryGradeBandDTO.Band o : out) {
                if (o.getCode().equals(code)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.code_duplicate|" + code);
            }
            Integer sh = w.getStartHour(), eh = w.getEndHour();
            if (sh != null && eh != null && eh >= 0 && eh <= sh) eh += 24;   // giờ kết thúc nhỏ hơn / bằng giờ bắt đầu = qua nửa đêm (22 → 5 = 22..29)
            if (sh == null || eh == null || sh < 0 || sh > 23 || eh <= sh || eh > sh + 24) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.hours_invalid|" + code);
            }
            if (w.getRate() == null || w.getRate().signum() < 0 || w.getRate().compareTo(new BigDecimal("999999999999")) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.rate_invalid");
            }
            for (SalaryGradeBandDTO.Band o : out) {
                if (HourSlotBands.overlaps(sh, eh, o.getStartHour(), o.getEndHour())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.overlap|" + code + "|" + o.getCode());
                }
            }
            if (w.getOtRate() != null && (w.getOtRate().signum() < 0 || w.getOtRate().compareTo(new BigDecimal("999999999999")) > 0)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.rate_invalid");
            }
            String name = w.getName() == null || w.getName().isBlank() ? code : w.getName().trim();
            if (name.length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.name_invalid");
            out.add(SalaryGradeBandDTO.Band.builder().code(code).name(name).startHour(sh).endHour(eh).rate(w.getRate()).otRate(w.getOtRate()).build());
        }
        return out;
    }

    /** Tên không được dùng cho khung: từ khoá, biến hệ thống, biến công ty (Global). */
    private Set<String> reservedNames(Long companyId) {
        Set<String> taken = new HashSet<>(FormulaEngine.RESERVED_KEYWORDS);
        taken.addAll(FormulaEngine.ALLOWED_VARIABLES);
        taken.addAll(FormulaEngine.SYSTEM_VAR_DESCRIPTIONS.keySet());
        formulaVariableRepo.findByCompanyIdOrderByName(companyId).forEach(v -> taken.add(v.getName()));
        return taken;
    }

    private static List<String> derivedNames(String code) {
        return List.of(code, code + "_OT", code + "_RATE", code + "_OT_RATE");
    }

    // ── Biến công thức do khung sinh ra ──────────────────────────────────────

    /** Mọi mã khung của mọi bậc trong công ty (biến công thức của một nhân viên lấy theo bậc hiệu lực; mã chưa có ở bậc đó = 0). */
    @Transactional(readOnly = true)
    public Set<String> codes(Long companyId) {
        Set<String> codes = new LinkedHashSet<>();
        for (SalaryGradeBand b : repo.findByCompany(companyId)) codes.add(b.getCode());
        return codes;
    }

    /** Mọi tên biến do khung sinh ra (công thức / biến công ty phải coi là tên hợp lệ). */
    @Transactional(readOnly = true)
    public Set<String> variableNames(Long companyId) {
        Set<String> names = new LinkedHashSet<>();
        for (String c : codes(companyId)) names.addAll(derivedNames(c));
        return names;
    }

    /** Tên biến → ghi chú ngắn (cho danh sách biến hệ thống ở màn lương). */
    @Transactional(readOnly = true)
    public Map<String, String[]> variableInfo(Long companyId, java.util.function.BiFunction<String, Object[], String> text) {
        Map<String, String[]> out = new LinkedHashMap<>();
        Map<String, SalaryGradeBand> first = new LinkedHashMap<>();
        for (SalaryGradeBand b : repo.findByCompany(companyId)) first.putIfAbsent(b.getCode(), b);
        for (SalaryGradeBand b : first.values()) {
            out.put(b.getCode(), new String[]{text.apply("var.desc.band.hours", new Object[]{b.getName()})});
            out.put(b.getCode() + "_OT", new String[]{text.apply("var.desc.band.ot", new Object[]{b.getName()})});
            out.put(b.getCode() + "_RATE", new String[]{text.apply("var.desc.band.rate", new Object[]{b.getName()})});
            out.put(b.getCode() + "_OT_RATE", new String[]{text.apply("var.desc.band.otRate", new Object[]{b.getName()})});
        }
        return out;
    }

    /** Có khung nào đang dùng tên này (hoặc tên dẫn xuất) không — để chặn tạo biến công ty trùng. */
    @Transactional(readOnly = true)
    public boolean isBandVariable(Long companyId, String name) {
        return variableNames(companyId).contains(name);
    }

    /** Khung của một bậc lương (dùng khi tính lương). */
    @Transactional(readOnly = true)
    public List<SalaryGradeBand> bandsOfGrade(Long gradeId) {
        return gradeId == null ? List.of() : repo.findByGrade(gradeId);
    }

    private SalaryGrade gradeOf(Long gradeId, Long companyId) {
        SalaryGrade g = gradeRepo.findById(gradeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_grade.not_found"));
        if (g.getCompany() == null || !g.getCompany().getId().equals(companyId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.salary_grade.not_found");
        }
        return g;
    }

    private static SalaryGradeBandDTO.Band toDto(SalaryGradeBand b) {
        return SalaryGradeBandDTO.Band.builder().code(b.getCode()).name(b.getName()).startHour(b.getStartHour())
            .endHour(b.getEndHour()).rate(b.getRate()).otRate(b.getOtRate()).build();
    }
}
