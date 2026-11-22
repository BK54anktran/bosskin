package com.bosskin.core;

import com.bosskin.dto.kpi.KpiDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/** Tính KPI thuần: khoảng ngày theo "tháng tính", gộp theo kỳ, điểm / hệ số, các ca biên (docs/thiet-ke/kpi.md). */
class KpiCalcTest {

    private static BigDecimal d(String s) { return new BigDecimal(s); }

    private static KpiDTO.FieldDef field(String code, String type, String agg) {
        return KpiDTO.FieldDef.builder().code(code).label(code).type(type).agg(agg).build();
    }

    private static KpiDTO.IndicatorDef ind(String code, String field, String agg, String weight, String dir) {
        return KpiDTO.IndicatorDef.builder().code(code).label(code).field(field).agg(agg).weight(d(weight)).direction(dir).build();
    }

    private static KpiDTO.ScaleStep step(String from, String factor, String label) {
        return KpiDTO.ScaleStep.builder().from(d(from)).factor(d(factor)).label(label).build();
    }

    private static KpiCalc.EntryValues e(String date, long id, Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return new KpiCalc.EntryValues(LocalDate.parse(date), id, m);
    }

    private KpiDTO.Spec sales() {
        return KpiDTO.Spec.builder()
            .fields(List.of(field("DOANHSO", "MONEY", "SUM"), field("HOPDONG", "NUMBER", "COUNT")))
            .indicators(List.of(ind("DS", "DOANHSO", "SUM", "70", "HIGHER"), ind("HD", "HOPDONG", "COUNT", "30", "HIGHER")))
            .scale(List.of(step("100", "1.0", "A"), step("90", "0.8", "B"), step("70", "0.5", "C")))
            .capPercent(d("150")).build();
    }

    @Test
    @DisplayName("Khoảng ngày: tháng / quý / năm, kỳ lương lệch ngày chốt; tháng ngoài 'tháng tính' → rỗng")
    void window() {
        // theo tháng: đúng kỳ lương
        var m = KpiCalc.window(Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12), 2026, 5, 1).orElseThrow();
        assertThat(m.from()).isEqualTo(LocalDate.of(2026, 5, 1));
        assertThat(m.to()).isEqualTo(LocalDate.of(2026, 5, 31));
        // theo quý (3, 6, 9, 12): tháng 3 từ đầu năm, tháng 6 từ đầu kỳ tháng 4
        Set<Integer> q = Set.of(3, 6, 9, 12);
        var q1 = KpiCalc.window(q, 2026, 3, 1).orElseThrow();
        assertThat(q1.from()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(q1.to()).isEqualTo(LocalDate.of(2026, 3, 31));
        var q2 = KpiCalc.window(q, 2026, 6, 1).orElseThrow();
        assertThat(q2.from()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(q2.to()).isEqualTo(LocalDate.of(2026, 6, 30));
        assertThat(KpiCalc.window(q, 2026, 2, 1)).isEmpty();
        assertThat(KpiCalc.window(q, 2026, 5, 1)).isEmpty();
        // theo năm
        var y = KpiCalc.window(Set.of(12), 2026, 12, 1).orElseThrow();
        assertThat(y.from()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(y.to()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(KpiCalc.window(Set.of(12), 2026, 11, 1)).isEmpty();
        // ngày chốt 25: kỳ tháng 3 = 25/2 .. 24/3; quý 1 bắt đầu 25/12 năm trước? không — từ đầu kỳ tháng 1 của CÙNG năm = 25/12/2025
        var c = KpiCalc.window(q, 2026, 3, 25).orElseThrow();
        assertThat(c.from()).isEqualTo(LocalDate.of(2025, 12, 25));
        assertThat(c.to()).isEqualTo(LocalDate.of(2026, 3, 24));
        var c2 = KpiCalc.window(q, 2026, 6, 25).orElseThrow();
        assertThat(c2.from()).isEqualTo(LocalDate.of(2026, 3, 25));
        assertThat(c2.to()).isEqualTo(LocalDate.of(2026, 6, 24));
        // năm nhuận, ngày chốt 1: tháng 2 → 29 ngày
        var leap = KpiCalc.window(Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12), 2028, 2, 1).orElseThrow();
        assertThat(leap.to()).isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    @DisplayName("Ví dụ A: doanh số 270/300 = 90%, hợp đồng 12/10 = 120% → điểm 99%, xếp B, hệ số 0,8")
    void workedExample() {
        List<KpiCalc.EntryValues> entries = new ArrayList<>();
        entries.add(e("2026-01-15", 1, "DOANHSO", "100000000", "HOPDONG", 1));
        entries.add(e("2026-02-20", 2, "DOANHSO", "90000000", "HOPDONG", 1));
        entries.add(e("2026-03-10", 3, "DOANHSO", "80000000", "HOPDONG", 1));
        for (int i = 0; i < 9; i++) entries.add(e("2026-03-1" + (i % 9), 10 + i, "HOPDONG", 1));
        var r = KpiCalc.compute(sales(), Map.of("DS", d("300000000"), "HD", d("10")), entries);
        assertThat(r.getIndicators().get(0).getActual()).isEqualByComparingTo("270000000");
        assertThat(r.getIndicators().get(0).getCompletion()).isEqualByComparingTo("90");
        assertThat(r.getIndicators().get(1).getActual()).isEqualByComparingTo("12");
        assertThat(r.getIndicators().get(1).getCompletion()).isEqualByComparingTo("120");
        assertThat(r.getScore()).isEqualByComparingTo("99");
        assertThat(r.getFactor()).isEqualByComparingTo("0.8");
        assertThat(r.getGrade()).isEqualTo("B");
        var vars = KpiCalc.variableValues("KD", r);
        assertThat(vars.get("KPI_KD_DIEM")).isEqualByComparingTo("99");
        assertThat(vars.get("KPI_KD_HESO")).isEqualByComparingTo("0.8");
        assertThat(vars.get("KPI_KD_THUCTE_DS")).isEqualByComparingTo("270000000");
        assertThat(vars.get("KPI_KD_MUCTIEU_DS")).isEqualByComparingTo("300000000");
        assertThat(vars.get("KPI_KD_HOANTHANH_HD")).isEqualByComparingTo("120");
        assertThat(vars.get("KPI_KD_DOANHSO")).isEqualByComparingTo("270000000");
        assertThat(vars.keySet()).containsExactlyInAnyOrderElementsOf(KpiCalc.variableNames("KD", sales()));
    }

    @Test
    @DisplayName("Ca biên: thiếu / bằng 0 mục tiêu, không có bản ghi, vượt trần, càng thấp càng tốt, điểm dưới mọi bậc")
    void edgeCases() {
        // mục tiêu trống hoặc 0 → tỷ lệ 0, đánh dấu thiếu (không chia cho 0)
        var noTarget = KpiCalc.compute(sales(), Map.of("DS", BigDecimal.ZERO), List.of(e("2026-01-02", 1, "DOANHSO", "5", "HOPDONG", 1)));
        assertThat(noTarget.getIndicators()).allMatch(KpiDTO.IndicatorResult::isMissingTarget);
        assertThat(noTarget.getScore()).isEqualByComparingTo("0");
        assertThat(noTarget.getFactor()).isEqualByComparingTo("0");
        assertThat(noTarget.getGrade()).isNull();
        // không có bản ghi → thực tế 0, tỷ lệ 0, không lỗi
        var none = KpiCalc.compute(sales(), Map.of("DS", d("10"), "HD", d("2")), List.of());
        assertThat(none.getIndicators().get(0).getActual()).isEqualByComparingTo("0");
        assertThat(none.getScore()).isEqualByComparingTo("0");
        assertThat(none.getIndicators()).noneMatch(KpiDTO.IndicatorResult::isMissingTarget);
        // vượt trần 150%: giữ cả tỷ lệ chưa cắt
        var over = KpiCalc.compute(sales(), Map.of("DS", d("100"), "HD", d("1")),
            List.of(e("2026-01-02", 1, "DOANHSO", "1000", "HOPDONG", 1)));
        assertThat(over.getIndicators().get(0).getRawCompletion()).isEqualByComparingTo("1000");
        assertThat(over.getIndicators().get(0).getCompletion()).isEqualByComparingTo("150");
        assertThat(over.getScore()).as("70% × 150 + 30% × 100").isEqualByComparingTo("135");
        assertThat(over.getGrade()).isEqualTo("A");
        // càng thấp càng tốt: mục tiêu 10 lỗi, thực tế 5 → 200% → cắt 150; thực tế 0 → trần
        KpiDTO.Spec low = KpiDTO.Spec.builder().fields(List.of(field("LOI", "NUMBER", "SUM")))
            .indicators(List.of(ind("L", "LOI", "SUM", "100", "LOWER"))).scale(List.of(step("100", "1", "A"))).build();
        assertThat(KpiCalc.compute(low, Map.of("L", d("10")), List.of(e("2026-01-02", 1, "LOI", "5"))).getScore()).isEqualByComparingTo("150");
        assertThat(KpiCalc.compute(low, Map.of("L", d("10")), List.of(e("2026-01-02", 1, "LOI", "20"))).getScore()).isEqualByComparingTo("50");
        assertThat(KpiCalc.compute(low, Map.of("L", d("10")), List.of()).getScore()).isEqualByComparingTo("150");
        // điểm dưới mọi bậc → hệ số 0
        var below = KpiCalc.compute(sales(), Map.of("DS", d("100"), "HD", d("100")),
            List.of(e("2026-01-02", 1, "DOANHSO", "10", "HOPDONG", 1)));
        assertThat(below.getScore().compareTo(d("70"))).isLessThan(0);
        assertThat(below.getFactor()).isEqualByComparingTo("0");
        // tháng không phải tháng tính → mọi biến 0
        var empty = KpiCalc.empty(sales());
        assertThat(empty.isInPeriod()).isFalse();
        assertThat(KpiCalc.variableValues("KD", empty).values()).allMatch(v -> v.signum() == 0);
        assertThat(KpiCalc.variableValues("KD", empty).keySet()).containsExactlyInAnyOrderElementsOf(KpiCalc.variableNames("KD", sales()));
    }

    @Test
    @DisplayName("Gộp theo kỳ: SUM, AVG, COUNT, MIN, MAX, LAST (mới nhất theo ngày rồi id); có-không và chọn một ra số")
    void aggregates() {
        var f = field("X", "NUMBER", "SUM");
        List<KpiCalc.EntryValues> en = List.of(e("2026-01-05", 1, "X", "10"), e("2026-01-20", 3, "X", "30"),
            e("2026-01-20", 2, "X", "20"), e("2026-01-02", 4, "Y", "99"));
        assertThat(KpiCalc.aggregate("SUM", f, en)).isEqualByComparingTo("60");
        assertThat(KpiCalc.aggregate("AVG", f, en)).isEqualByComparingTo("20");
        assertThat(KpiCalc.aggregate("COUNT", f, en)).isEqualByComparingTo("3");
        assertThat(KpiCalc.aggregate("MIN", f, en)).isEqualByComparingTo("10");
        assertThat(KpiCalc.aggregate("MAX", f, en)).isEqualByComparingTo("30");
        assertThat(KpiCalc.aggregate("LAST", f, en)).isEqualByComparingTo("30");
        assertThat(KpiCalc.aggregate("SUM", f, List.of())).isEqualByComparingTo("0");
        var b = field("B", "BOOL", "COUNT");
        assertThat(KpiCalc.aggregate("COUNT", b, List.of(e("2026-01-01", 1, "B", true), e("2026-01-02", 2, "B", false), e("2026-01-03", 3, "B", true))))
            .isEqualByComparingTo("2");
        var sel = KpiDTO.FieldDef.builder().code("S").label("S").type("SELECT").agg("SUM")
            .options(List.of(KpiDTO.Option.builder().label("Tốt").value(d("3")).build(), KpiDTO.Option.builder().label("Kém").value(d("1")).build())).build();
        assertThat(KpiCalc.aggregate("SUM", sel, List.of(e("2026-01-01", 1, "S", "Tốt"), e("2026-01-02", 2, "S", "Kém"), e("2026-01-03", 3, "S", "Lạ"))))
            .isEqualByComparingTo("4");
    }
}
