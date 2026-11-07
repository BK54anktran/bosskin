package com.bosskin.service.descriptor;

import com.bosskin.dto.TimeBandDTO;
import com.bosskin.entity.SalaryGrade;
import com.bosskin.repository.CompanyRepository;
import com.bosskin.repository.SalaryGradeRepository;
import com.bosskin.service.TimeBandService;
import com.bosskin.util.ExcelColumn;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Excel đơn giá theo khung giờ của bậc lương (V38): mỗi dòng = một cặp (mã bậc lương, mã khung giờ) và đơn giá. Ghi qua
 * {@link TimeBandService#saveGradeRates} (dùng chung kiểm tra); ô giá trống ở dòng đã có = giữ nguyên, DELETE = bỏ giá của cặp đó.
 * Khung giờ phải có trước (@Order 49 sau khung giờ 48); khi xem trước chấp nhận khung do sheet Khung giờ cùng file tạo.
 */
@Component
@Order(49)
@RequiredArgsConstructor
public class SalaryGradeBandRateDescriptor extends CatalogDescriptor<SalaryGradeBandRateDescriptor.Row, SalaryGradeBandRateDescriptor.Rate> {

    private final SalaryGradeRepository gradeRepo;
    private final TimeBandService service;
    private final CompanyRepository companyRepo;

    @Data
    public static class Row {
        private String gradeCode;
        private String bandCode;
        private String rate;
    }

    /** Giá hiện có của một cặp bậc × khung. */
    public record Rate(Long gradeId, Long bandId, BigDecimal rate) {}

    @Override public String sheetKey() { return "excel.sheet.band_rate.list"; }
    @Override public String type()     { return "salary_grade_band_rate"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.bandRate.gradeCode", r -> r.getGradeCode(), (r, v) -> r.setGradeCode(v)),
            ExcelColumn.ofI18n("excel.col.bandRate.bandCode",  r -> r.getBandCode(),  (r, v) -> r.setBandCode(v)),
            ExcelColumn.ofI18n("excel.col.bandRate.rate",      r -> r.getRate(),      (r, v) -> r.setRate(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        if (!enabled(companyId)) return List.of();
        List<Row> out = new ArrayList<>();
        for (SalaryGrade g : gradeRepo.findByCompanyId(companyId)) {
            for (TimeBandDTO.GradeRate r : service.gradeRates(g.getId(), companyId)) {
                if (r.getRate() == null) continue;
                Row row = new Row();
                row.setGradeCode(g.getCode());
                row.setBandCode(r.getCode());
                row.setRate(r.getRate().stripTrailingZeros().toPlainString());
                out.add(row);
            }
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return (code(row.getGradeCode()) + "|" + code(row.getBandCode())).replaceAll("^\\|$", ""); }
    @Override protected String keyOf(Row row) { return code(row.getGradeCode()) + "|" + code(row.getBandCode()); }

    @Override
    protected Map<String, Rate> existing(Long companyId) {
        Map<String, Rate> m = new LinkedHashMap<>();
        for (SalaryGrade g : gradeRepo.findByCompanyId(companyId)) {
            for (TimeBandDTO.GradeRate r : service.gradeRates(g.getId(), companyId)) {
                if (r.getRate() != null) m.put(code(g.getCode()) + "|" + code(r.getCode()), new Rate(g.getId(), r.getBandId(), r.getRate()));
            }
        }
        return m;
    }

    @Override
    protected boolean enabled(Long companyId) {
        return companyRepo.findById(companyId).map(c -> com.bosskin.core.HrmCompany.timeBandActive(c)).orElse(false);
    }

    @Override
    protected String missingField(Row row) {
        return code(row.getGradeCode()).isEmpty() || code(row.getBandCode()).isEmpty() ? "error.time_band.rate_key_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, Rate e, boolean dryRun) {
        BigDecimal rate = null;
        if (d.getRate() != null && !d.getRate().isBlank()) {
            try { rate = new BigDecimal(d.getRate().trim().replace(",", "")); }
            catch (NumberFormatException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.rate_invalid"); }
        } else if (e != null) {
            return ""; // trống ở dòng đã có = giữ nguyên
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.rate_invalid");
        }
        SalaryGrade grade = gradeRepo.findByCompanyId(companyId).stream()
            .filter(g -> code(g.getCode()).equals(code(d.getGradeCode()))).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade.not_found|" + d.getGradeCode().trim()));
        List<TimeBandDTO.GradeRate> all = service.gradeRates(grade.getId(), companyId);
        TimeBandDTO.GradeRate target = all.stream().filter(r -> code(r.getCode()).equals(code(d.getBandCode()))).findFirst().orElse(null);
        if (target == null) {
            if (dryRun && com.bosskin.util.ImportContext.pending("excel.sheet.time_band.list").contains(code(d.getBandCode()))) return e == null ? null : "rate";
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.code_not_found|" + d.getBandCode().trim());
        }
        if (rate.signum() < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.time_band.rate_invalid");
        String diff = null;
        if (e != null) {
            if (e.rate().compareTo(rate) == 0) return "";
            diff = "rate: " + e.rate().stripTrailingZeros().toPlainString() + " → " + rate.stripTrailingZeros().toPlainString();
        }
        if (!dryRun) {
            target.setRate(rate);
            TimeBandDTO.GradeRatesRequest req = new TimeBandDTO.GradeRatesRequest();
            req.setRates(all);
            service.saveGradeRates(grade.getId(), companyId, req);
        }
        return diff;
    }

    @Override
    protected void remove(Long companyId, Rate e) {
        List<TimeBandDTO.GradeRate> all = service.gradeRates(e.gradeId(), companyId);
        for (TimeBandDTO.GradeRate r : all) if (r.getBandId().equals(e.bandId())) r.setRate(null);
        TimeBandDTO.GradeRatesRequest req = new TimeBandDTO.GradeRatesRequest();
        req.setRates(all);
        service.saveGradeRates(e.gradeId(), companyId, req);
    }

    private static String code(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
}
