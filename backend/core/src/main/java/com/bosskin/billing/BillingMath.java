package com.bosskin.billing;

import com.bosskin.print.VnMoneyWords;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

/**
 * Tính tiền của phiếu — hàm thuần, MỘT nơi duy nhất (service, in phiếu và test đều dùng).
 * Tiền là số nguyên đồng. Thành tiền dòng = số người × đơn giá × số tháng; thuế tính MỘT lần trên tổng chưa thuế và làm tròn nửa lên đến đồng
 * (không tính từng dòng, tránh lệch vài đồng giữa tổng các dòng và tổng phiếu).
 */
public final class BillingMath {
    private BillingMath() {}

    /** Thuế suất GTGT cho phép ghi trên phiếu. */
    public static final Set<Integer> TAX_PERCENTS = Set.of(0, 5, 8, 10);
    public static final int MAX_SEATS = 100_000;
    public static final int MAX_MONTHS = 120;
    public static final long MAX_UNIT_PRICE = 100_000_000L;
    public static final int MAX_LINES = 30;

    public record Totals(long subtotal, long tax, long total) {}

    public static long lineAmount(int seats, long unitPrice, int months) {
        if (seats < 1 || seats > MAX_SEATS || months < 1 || months > MAX_MONTHS || unitPrice < 0 || unitPrice > MAX_UNIT_PRICE) {
            throw bad("error.billing.line_invalid");
        }
        try {
            return Math.multiplyExact(Math.multiplyExact((long) seats, unitPrice), (long) months);
        } catch (ArithmeticException e) {
            throw bad("error.billing.line_invalid");
        }
    }

    /** Thuế = tổng × % / 100, làm tròn nửa lên (số không âm). */
    public static long tax(long subtotal, int percent) {
        if (!TAX_PERCENTS.contains(percent)) throw bad("error.billing.tax_invalid");
        return (subtotal * percent + 50) / 100;
    }

    public static Totals totals(List<Long> lineAmounts, int taxPercent) {
        long sub = 0;
        for (long a : lineAmounts) sub = Math.addExact(sub, a);
        long tax = tax(sub, taxPercent);
        long total = Math.addExact(sub, tax);
        if (total > VnMoneyWords.MAX) throw bad("error.billing.line_invalid");   // không đọc thành chữ được → coi như dòng vượt giới hạn
        return new Totals(sub, tax, total);
    }

    private static ResponseStatusException bad(String key) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, key);
    }
}
