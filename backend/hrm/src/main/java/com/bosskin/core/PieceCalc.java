package com.bosskin.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Tính lương theo sản phẩm (V68, docs/thiet-ke/luong-san-pham.md) — hàm thuần, không CSDL.
 * Tiền một bản ghi = số lượng × đơn giá hiệu lực tại ngày làm × hệ số bậc lương; cộng theo sản phẩm và theo loại ngày
 * (thường / nghỉ hằng tuần / lễ) rồi làm tròn 2 số lẻ ở tổng.
 */
public final class PieceCalc {

    private PieceCalc() {}

    public static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,19}");

    public static final String PAY = "PIECE_PAY", PAY_OFFDAY = "PIECE_PAY_OFFDAY", PAY_HOLIDAY = "PIECE_PAY_HOLIDAY", COEF = "PIECE_COEF";
    /** Biến cố định (vào ALLOWED_VARIABLES / SYSTEM_VARS). */
    public static final List<String> FIXED_VARIABLES = List.of(PAY, PAY_OFFDAY, PAY_HOLIDAY, COEF);

    public enum DayKind { NORMAL, OFFDAY, HOLIDAY }

    /** Mốc giá của một sản phẩm. */
    public record PricePoint(LocalDate effectiveFrom, BigDecimal price) {}

    /** Một bản ghi sản lượng đã duyệt. */
    public record Line(LocalDate date, String productCode, int quantity) {}

    public record ProductTotal(String code, long quantity, BigDecimal amount) {}

    /** {@code missingPrices}: "MÃ@ngày" của bản ghi chưa có mốc giá nào ≤ ngày làm (bị bỏ qua khỏi tổng). */
    public record Result(Map<String, BigDecimal> vars, List<ProductTotal> products, List<String> missingPrices) {}

    /** Tên mọi biến công thức của công ty: 4 biến cố định + {@code PIECE_<MÃ>_QTY} / {@code PIECE_<MÃ>_PAY} cho từng sản phẩm. */
    public static Set<String> variableNames(Collection<String> productCodes) {
        Set<String> out = new LinkedHashSet<>(FIXED_VARIABLES);
        for (String c : productCodes) {
            out.add("PIECE_" + c + "_QTY");
            out.add("PIECE_" + c + "_PAY");
        }
        return out;
    }

    /** Đơn giá tại ngày {@code date}: mốc có {@code effectiveFrom} lớn nhất ≤ ngày. Không có → rỗng. */
    public static Optional<BigDecimal> priceOn(List<PricePoint> points, LocalDate date) {
        PricePoint best = null;
        for (PricePoint p : points) {
            if (p.effectiveFrom().isAfter(date)) continue;
            if (best == null || p.effectiveFrom().isAfter(best.effectiveFrom())) best = p;
        }
        return Optional.ofNullable(best).map(PricePoint::price);
    }

    /**
     * @param pricesByCode  mốc giá theo mã sản phẩm
     * @param allCodes      mọi mã sản phẩm của công ty (mọi biến luôn có mặt = 0)
     * @param coefficient   hệ số bậc lương (null / ≤ 0 coi như 1)
     * @param dayKind       loại ngày làm (null = thường)
     */
    public static Result compute(List<Line> lines, Map<String, List<PricePoint>> pricesByCode, Collection<String> allCodes,
                                 BigDecimal coefficient, java.util.function.Function<LocalDate, DayKind> dayKind) {
        BigDecimal coef = coefficient == null || coefficient.signum() <= 0 ? BigDecimal.ONE : coefficient;
        Map<String, BigDecimal> vars = new LinkedHashMap<>();
        for (String n : variableNames(allCodes)) vars.put(n, BigDecimal.ZERO);
        vars.put(COEF, coef);
        Map<String, Long> qty = new LinkedHashMap<>();
        Map<String, BigDecimal> amt = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO, off = BigDecimal.ZERO, hol = BigDecimal.ZERO;
        List<String> missing = new ArrayList<>();
        for (Line l : lines) {
            Optional<BigDecimal> price = priceOn(pricesByCode.getOrDefault(l.productCode(), List.of()), l.date());
            if (price.isEmpty()) { missing.add(l.productCode() + "@" + l.date()); continue; }
            BigDecimal money = price.get().multiply(BigDecimal.valueOf(l.quantity())).multiply(coef);
            qty.merge(l.productCode(), (long) l.quantity(), Long::sum);
            amt.merge(l.productCode(), money, BigDecimal::add);
            total = total.add(money);
            DayKind k = dayKind == null ? DayKind.NORMAL : dayKind.apply(l.date());
            if (k == DayKind.OFFDAY) off = off.add(money);
            else if (k == DayKind.HOLIDAY) hol = hol.add(money);
        }
        List<ProductTotal> products = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : amt.entrySet()) {
            BigDecimal a = e.getValue().setScale(2, RoundingMode.HALF_UP);
            long q = qty.get(e.getKey());
            vars.put("PIECE_" + e.getKey() + "_QTY", BigDecimal.valueOf(q));
            vars.put("PIECE_" + e.getKey() + "_PAY", a);
            products.add(new ProductTotal(e.getKey(), q, a));
        }
        vars.put(PAY, total.setScale(2, RoundingMode.HALF_UP));
        vars.put(PAY_OFFDAY, off.setScale(2, RoundingMode.HALF_UP));
        vars.put(PAY_HOLIDAY, hol.setScale(2, RoundingMode.HALF_UP));
        return new Result(vars, products, missing);
    }
}
