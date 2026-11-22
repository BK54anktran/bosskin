package com.bosskin.service.descriptor;

import com.bosskin.dto.payroll.SalaryGradeBandDTO;
import com.bosskin.entity.payroll.SalaryGrade;
import com.bosskin.repository.payroll.SalaryGradeRepository;
import com.bosskin.service.payroll.SalaryGradeBandService;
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
 * Excel khung giờ tính lương của bậc lương theo giờ (V97): mỗi dòng = một khung (mã bậc lương, mã khung, từ giờ, đến giờ, đơn giá).
 * Ghi qua {@link SalaryGradeBandService} (dùng chung kiểm tra với màn hình): thêm / sửa đúng khung đó, ô trống ở dòng đã có = giữ nguyên,
 * DELETE = bỏ khung. Nhập sau bậc lương (@Order 31).
 */
@Component
@Order(31)
@RequiredArgsConstructor
public class SalaryGradeBandDescriptor extends CatalogDescriptor<SalaryGradeBandDescriptor.Row, SalaryGradeBandDescriptor.Existing> {

    private final SalaryGradeRepository gradeRepo;
    private final SalaryGradeBandService service;

    @Data
    public static class Row {
        private String gradeCode;
        private String bandCode;
        private String bandName;
        private String startHour;
        private String endHour;
        private String rate;
        private String otRate;
    }

    /** Khung hiện có của một bậc. */
    public record Existing(Long gradeId, String gradeCode, SalaryGradeBandDTO.Band band) {}

    @Override public String sheetKey() { return "excel.sheet.grade_band.list"; }
    @Override public String type()     { return "salary_grade_band"; }

    @Override
    public List<ExcelColumn<Row>> columns() {
        return List.of(
            ExcelColumn.ofI18n("excel.col.gradeBand.gradeCode", r -> r.getGradeCode(), (r, v) -> r.setGradeCode(v)),
            ExcelColumn.ofI18n("excel.col.gradeBand.bandCode",  r -> r.getBandCode(),  (r, v) -> r.setBandCode(v)),
            ExcelColumn.ofI18n("excel.col.gradeBand.bandName",  r -> r.getBandName(),  (r, v) -> r.setBandName(v)),
            ExcelColumn.ofI18n("excel.col.gradeBand.startHour", r -> r.getStartHour(), (r, v) -> r.setStartHour(v)),
            ExcelColumn.ofI18n("excel.col.gradeBand.endHour",   r -> r.getEndHour(),   (r, v) -> r.setEndHour(v)),
            ExcelColumn.ofI18n("excel.col.gradeBand.rate",      r -> r.getRate(),      (r, v) -> r.setRate(v)),
            ExcelColumn.ofI18n("excel.col.gradeBand.otRate",    r -> r.getOtRate(),    (r, v) -> r.setOtRate(v))
        );
    }

    @Override public Row newRow() { return new Row(); }

    @Override
    public List<Row> loadForExport(Long companyId, Long userId, Map<String, String> filters) {
        List<Row> out = new ArrayList<>();
        for (Existing e : existing(companyId).values()) {
            Row r = new Row();
            r.setGradeCode(e.gradeCode());
            r.setBandCode(e.band().getCode());
            r.setBandName(e.band().getName());
            r.setStartHour(String.valueOf(e.band().getStartHour()));
            r.setEndHour(String.valueOf(e.band().getEndHour()));
            r.setRate(e.band().getRate().stripTrailingZeros().toPlainString());
            r.setOtRate(e.band().getOtRate() == null ? "" : e.band().getOtRate().stripTrailingZeros().toPlainString());
            out.add(r);
        }
        return out;
    }

    @Override public String getIdentifier(Row row) { return (code(row.getGradeCode()) + "|" + code(row.getBandCode())).replaceAll("^\\|$", ""); }
    @Override protected String keyOf(Row row) { return code(row.getGradeCode()) + "|" + code(row.getBandCode()); }

    @Override
    protected Map<String, Existing> existing(Long companyId) {
        Map<String, Existing> m = new LinkedHashMap<>();
        for (SalaryGrade g : gradeRepo.findByCompanyId(companyId)) {
            for (SalaryGradeBandDTO.Band b : service.list(g.getId(), companyId)) {
                m.put(code(g.getCode()) + "|" + code(b.getCode()), new Existing(g.getId(), g.getCode(), b));
            }
        }
        return m;
    }

    @Override protected boolean enabled(Long companyId) { return true; }

    @Override
    protected String missingField(Row row) {
        return code(row.getGradeCode()).isEmpty() || code(row.getBandCode()).isEmpty() ? "error.grade_band.key_required" : null;
    }

    @Override
    protected String upsert(Long companyId, Row d, Existing e, boolean dryRun) {
        SalaryGrade grade = gradeRepo.findByCompanyId(companyId).stream()
            .filter(g -> code(g.getCode()).equals(code(d.getGradeCode()))).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade.not_found|" + d.getGradeCode().trim()));
        SalaryGradeBandDTO.Band old = e != null ? e.band() : null;
        SalaryGradeBandDTO.Band cand = SalaryGradeBandDTO.Band.builder()
            .code(code(d.getBandCode()))
            .name(blank(d.getBandName()) ? (old != null ? old.getName() : null) : d.getBandName().trim())
            .startHour(blank(d.getStartHour()) ? (old != null ? old.getStartHour() : null) : hour(d.getStartHour()))
            .endHour(blank(d.getEndHour()) ? (old != null ? old.getEndHour() : null) : hour(d.getEndHour()))
            .rate(blank(d.getRate()) ? (old != null ? old.getRate() : null) : rate(d.getRate()))
            // đơn giá OT: ô trống = giữ, "-" = bỏ (dùng đơn giá thường)
            .otRate(blank(d.getOtRate()) ? (old != null ? old.getOtRate() : null) : "-".equals(d.getOtRate().trim()) ? null : rate(d.getOtRate()))
            .build();
        List<SalaryGradeBandDTO.Band> all = new ArrayList<>();
        for (SalaryGradeBandDTO.Band b : service.list(grade.getId(), companyId)) if (!code(b.getCode()).equals(cand.getCode())) all.add(b);
        all.add(cand);
        List<SalaryGradeBandDTO.Band> checked = service.validate(companyId, grade, all);
        SalaryGradeBandDTO.Band now = checked.stream().filter(b -> b.getCode().equals(cand.getCode())).findFirst().orElse(cand);
        String diff = null;
        if (old != null) {
            List<String> parts = new ArrayList<>();
            if (!old.getName().equals(now.getName())) parts.add("name: " + old.getName() + " → " + now.getName());
            if (old.getStartHour() != now.getStartHour()) parts.add("startHour: " + old.getStartHour() + " → " + now.getStartHour());
            if (old.getEndHour() != now.getEndHour()) parts.add("endHour: " + old.getEndHour() + " → " + now.getEndHour());
            if (!java.util.Objects.equals(old.getOtRate() == null ? null : old.getOtRate().stripTrailingZeros(), now.getOtRate() == null ? null : now.getOtRate().stripTrailingZeros()))
                parts.add("otRate: " + (old.getOtRate() == null ? "-" : old.getOtRate().stripTrailingZeros().toPlainString()) + " → " + (now.getOtRate() == null ? "-" : now.getOtRate().stripTrailingZeros().toPlainString()));
            if (old.getRate().compareTo(now.getRate()) != 0) parts.add("rate: " + old.getRate().stripTrailingZeros().toPlainString() + " → " + now.getRate().stripTrailingZeros().toPlainString());
            if (parts.isEmpty()) return "";
            diff = String.join("; ", parts);
        }
        if (!dryRun) {
            SalaryGradeBandDTO.SaveRequest req = new SalaryGradeBandDTO.SaveRequest();
            req.setBands(checked);
            service.save(grade.getId(), companyId, req);
        }
        return diff;
    }

    @Override
    protected void remove(Long companyId, Existing e) {
        List<SalaryGradeBandDTO.Band> rest = new ArrayList<>();
        for (SalaryGradeBandDTO.Band b : service.list(e.gradeId(), companyId)) if (!b.getCode().equals(e.band().getCode())) rest.add(b);
        SalaryGradeBandDTO.SaveRequest req = new SalaryGradeBandDTO.SaveRequest();
        req.setBands(rest);
        service.save(e.gradeId(), companyId, req);
    }

    private static Integer hour(String v) {
        try { return Integer.parseInt(v.trim()); }
        catch (NumberFormatException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.hours_invalid|" + v.trim()); }
    }

    private static BigDecimal rate(String v) {
        try { return new BigDecimal(v.trim().replace(",", "")); }
        catch (NumberFormatException ex) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.grade_band.rate_invalid"); }
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static String code(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
}
