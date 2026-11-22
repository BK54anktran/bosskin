package com.bosskin.core;

import com.bosskin.dto.kpi.KpiDTO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Phần tính thuần của KPI (không đụng CSDL, dễ test): chọn khoảng ngày theo "tháng tính", gộp giá trị trường theo kỳ,
 * tỷ lệ hoàn thành / điểm tổng / hệ số theo thang. Tiền thưởng KHÔNG tính ở đây — chỉ xuất điểm / hệ số cho công thức lương.
 */
public final class KpiCalc {

    public static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    public static final BigDecimal DEFAULT_CAP = BigDecimal.valueOf(150);
    private static final int SCALE = 4;

    private KpiCalc() {}

    /** Một bản ghi đã đọc: ngày, id (để chọn "mới nhất") và giá trị các trường. */
    public record EntryValues(LocalDate date, long id, Map<String, Object> values) {}

    /**
     * Khoảng ngày KPI khi tính phiếu lương tháng {@code month}: rỗng nếu tháng đó không phải "tháng tính".
     * Từ đầu kỳ lương của tháng sau tháng tính liền trước (cùng năm; chưa có thì từ tháng 1) đến cuối kỳ lương của {@code month}.
     */
    public static Optional<PayrollPeriod> window(Set<Integer> calcMonths, int year, int month, int cutoffDay) {
        if (!calcMonths.contains(month)) return Optional.empty();
        int prev = 0;
        for (int m : calcMonths) if (m < month && m > prev) prev = m;
        PayrollPeriod end = PayrollPeriod.of(year, month, cutoffDay);
        PayrollPeriod start = PayrollPeriod.of(year, prev + 1, cutoffDay);
        return Optional.of(new PayrollPeriod(start.from(), end.to()));
    }

    /** Số từ giá trị đã lưu của một trường: số / tiền / % → số; có-không → 1 / 0; chọn một → giá trị số của lựa chọn; còn lại null. */
    public static BigDecimal numeric(KpiDTO.FieldDef f, Object raw) {
        if (raw == null) return null;
        switch (f.getType()) {
            case "NUMBER", "MONEY", "PERCENT" -> {
                try {
                    String s = raw.toString().trim();
                    return s.isEmpty() ? null : new BigDecimal(s);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            case "BOOL" -> {
                return Boolean.parseBoolean(raw.toString()) ? BigDecimal.ONE : BigDecimal.ZERO;
            }
            case "SELECT" -> {
                if (f.getOptions() == null) return null;
                for (KpiDTO.Option o : f.getOptions()) if (o.getLabel() != null && o.getLabel().equals(raw.toString())) return o.getValue();
                return null;
            }
            default -> {
                return null;
            }
        }
    }

    /** Gộp giá trị của một trường trong kỳ. Không có bản ghi → 0. COUNT = số bản ghi có giá trị (có-không: chỉ tính "có"). */
    public static BigDecimal aggregate(String agg, KpiDTO.FieldDef f, List<EntryValues> entries) {
        List<EntryValues> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparing(EntryValues::date).thenComparingLong(EntryValues::id));
        List<BigDecimal> nums = new ArrayList<>();
        BigDecimal last = null;
        for (EntryValues e : sorted) {
            BigDecimal v = numeric(f, e.values().get(f.getCode()));
            if (v == null) continue;
            nums.add(v);
            last = v;
        }
        if (nums.isEmpty()) return BigDecimal.ZERO;
        return switch (agg == null ? "SUM" : agg) {
            case "COUNT" -> BigDecimal.valueOf("BOOL".equals(f.getType()) ? nums.stream().filter(n -> n.signum() != 0).count() : nums.size());
            case "AVG" -> nums.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(nums.size()), SCALE, RoundingMode.HALF_UP);
            case "MIN" -> nums.stream().min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
            case "MAX" -> nums.stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
            case "LAST" -> last;
            default -> nums.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        };
    }

    /** Tính điểm / hệ số của một người từ các bản ghi trong khoảng ngày và mục tiêu của người đó (mã chỉ tiêu → mục tiêu). */
    public static KpiDTO.Result compute(KpiDTO.Spec spec, Map<String, BigDecimal> targets, List<EntryValues> entries) {
        Map<String, KpiDTO.FieldDef> byCode = new LinkedHashMap<>();
        for (KpiDTO.FieldDef f : spec.getFields()) byCode.put(f.getCode(), f);
        BigDecimal cap = spec.getCapPercent() == null || spec.getCapPercent().signum() <= 0 ? DEFAULT_CAP : spec.getCapPercent();

        Map<String, BigDecimal> fieldValues = new LinkedHashMap<>();
        for (KpiDTO.FieldDef f : spec.getFields()) {
            if (KpiDTO.NUMERIC_TYPES.contains(f.getType()) || "BOOL".equals(f.getType()) || "SELECT".equals(f.getType())) {
                fieldValues.put(f.getCode(), aggregate(f.getAgg(), f, entries));
            }
        }

        List<KpiDTO.IndicatorResult> results = new ArrayList<>();
        BigDecimal score = BigDecimal.ZERO;
        for (KpiDTO.IndicatorDef ind : spec.getIndicators() == null ? List.<KpiDTO.IndicatorDef>of() : spec.getIndicators()) {
            KpiDTO.FieldDef f = byCode.get(ind.getField());
            BigDecimal actual = f == null ? BigDecimal.ZERO : aggregate(ind.getAgg(), f, entries);
            BigDecimal target = targets == null ? null : targets.get(ind.getCode());
            boolean missing = target == null || target.signum() <= 0;
            BigDecimal raw = BigDecimal.ZERO;
            if (!missing) {
                if ("LOWER".equals(ind.getDirection())) {
                    raw = actual.signum() <= 0 ? cap : target.multiply(HUNDRED).divide(actual, SCALE, RoundingMode.HALF_UP);
                } else {
                    raw = actual.multiply(HUNDRED).divide(target, SCALE, RoundingMode.HALF_UP);
                }
                if (raw.signum() < 0) raw = BigDecimal.ZERO;
            }
            BigDecimal capped = raw.min(cap);
            score = score.add(ind.getWeight().multiply(capped).divide(HUNDRED, SCALE, RoundingMode.HALF_UP));
            results.add(KpiDTO.IndicatorResult.builder().code(ind.getCode()).label(ind.getLabel()).actual(actual)
                .target(target).completion(capped).rawCompletion(raw).weight(ind.getWeight()).missingTarget(missing).build());
        }
        score = score.setScale(SCALE, RoundingMode.HALF_UP);

        BigDecimal factor = BigDecimal.ZERO;
        String grade = null;
        BigDecimal bestFrom = null;
        for (KpiDTO.ScaleStep s : spec.getScale() == null ? List.<KpiDTO.ScaleStep>of() : spec.getScale()) {
            if (score.compareTo(s.getFrom()) >= 0 && (bestFrom == null || s.getFrom().compareTo(bestFrom) > 0)) {
                bestFrom = s.getFrom();
                factor = s.getFactor();
                grade = s.getLabel();
            }
        }
        return KpiDTO.Result.builder().inPeriod(true).indicators(results).score(score).factor(factor).grade(grade)
            .fieldValues(fieldValues).build();
    }

    /** Kết quả rỗng cho tháng không phải "tháng tính": mọi giá trị 0. */
    public static KpiDTO.Result empty(KpiDTO.Spec spec) {
        Map<String, BigDecimal> fv = new LinkedHashMap<>();
        for (KpiDTO.FieldDef f : spec.getFields()) {
            if (KpiDTO.NUMERIC_TYPES.contains(f.getType()) || "BOOL".equals(f.getType()) || "SELECT".equals(f.getType())) fv.put(f.getCode(), BigDecimal.ZERO);
        }
        List<KpiDTO.IndicatorResult> res = new ArrayList<>();
        for (KpiDTO.IndicatorDef ind : spec.getIndicators() == null ? List.<KpiDTO.IndicatorDef>of() : spec.getIndicators()) {
            res.add(KpiDTO.IndicatorResult.builder().code(ind.getCode()).label(ind.getLabel()).actual(BigDecimal.ZERO).target(null)
                .completion(BigDecimal.ZERO).rawCompletion(BigDecimal.ZERO).weight(ind.getWeight()).missingTarget(false).build());
        }
        return KpiDTO.Result.builder().inPeriod(false).indicators(res).score(BigDecimal.ZERO).factor(BigDecimal.ZERO).fieldValues(fv).build();
    }

    // ── Tên biến công thức ────────────────────────────────────────────────

    /** Biến sinh cho một bộ KPI (xem docs/thiet-ke/kpi.md): theo trường, theo chỉ tiêu, điểm và hệ số. */
    public static Set<String> variableNames(String setCode, KpiDTO.Spec spec) {
        Set<String> names = new LinkedHashSet<>();
        String p = "KPI_" + setCode + "_";
        for (KpiDTO.FieldDef f : spec.getFields()) {
            if (KpiDTO.NUMERIC_TYPES.contains(f.getType()) || "BOOL".equals(f.getType()) || "SELECT".equals(f.getType())) names.add(p + f.getCode());
        }
        for (KpiDTO.IndicatorDef i : spec.getIndicators() == null ? List.<KpiDTO.IndicatorDef>of() : spec.getIndicators()) {
            names.add(p + "THUCTE_" + i.getCode());
            names.add(p + "MUCTIEU_" + i.getCode());
            names.add(p + "HOANTHANH_" + i.getCode());
        }
        names.add(p + "DIEM");
        names.add(p + "HESO");
        return names;
    }

    /** Giá trị các biến của một kết quả (khớp {@link #variableNames}). */
    public static Map<String, BigDecimal> variableValues(String setCode, KpiDTO.Result r) {
        Map<String, BigDecimal> v = new LinkedHashMap<>();
        String p = "KPI_" + setCode + "_";
        r.getFieldValues().forEach((k, x) -> v.put(p + k, x));
        for (KpiDTO.IndicatorResult i : r.getIndicators()) {
            v.put(p + "THUCTE_" + i.getCode(), i.getActual());
            v.put(p + "MUCTIEU_" + i.getCode(), i.getTarget() == null ? BigDecimal.ZERO : i.getTarget());
            v.put(p + "HOANTHANH_" + i.getCode(), i.getCompletion());
        }
        v.put(p + "DIEM", r.getScore());
        v.put(p + "HESO", r.getFactor());
        return v;
    }
}
