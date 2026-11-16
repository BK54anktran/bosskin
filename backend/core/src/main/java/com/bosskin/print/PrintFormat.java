package com.bosskin.print;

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
}
