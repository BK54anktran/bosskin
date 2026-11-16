package com.bosskin.print;

import com.bosskin.core.CompanyCurrency;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Định dạng số và ngày trên phiếu in (một nơi, để mọi phiếu cùng kiểu: số nhóm theo ngôn ngữ, ngày dd/MM/yyyy). */
public final class PrintFormat {
    private PrintFormat() {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Số nguyên có dấu phân cách nhóm theo ngôn ngữ (vi: 1.234.567; en: 1,234,567). */
    public static String integer(Locale locale, long value) {
        return NumberFormat.getIntegerInstance(locale).format(value);
    }

    /** dd/MM/yyyy; null → chuỗi rỗng. */
    public static String date(LocalDate d) { return d == null ? "" : DATE.format(d); }

    /** Số có đúng số lẻ của tiền tệ + ký hiệu (VND: "1.234.567 đ", USD: "1,234.50 $"); null → "0". Khớp {@code company_currency_utils.dart}. */
    public static String money(Locale locale, BigDecimal value, String currencyCode) {
        CompanyCurrency.Info c = CompanyCurrency.catalog().getOrDefault(currencyCode == null ? CompanyCurrency.DEFAULT : currencyCode,
            CompanyCurrency.catalog().get(CompanyCurrency.DEFAULT));
        NumberFormat f = NumberFormat.getNumberInstance(locale);
        f.setMinimumFractionDigits(c.decimals());
        f.setMaximumFractionDigits(c.decimals());
        String suffix = "VND".equals(c.code()) ? "đ" : c.symbol();
        return f.format(value == null ? BigDecimal.ZERO : value) + " " + suffix;
    }
}
