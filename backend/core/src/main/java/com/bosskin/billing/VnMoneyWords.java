package com.bosskin.billing;

import java.util.ArrayList;
import java.util.List;

/** Số tiền bằng chữ tiếng Việt, vd. 253000 → "Hai trăm năm mươi ba nghìn đồng". Hỗ trợ 0 … 999.999.999.999.999. */
public final class VnMoneyWords {
    private VnMoneyWords() {}

    private static final String[] DIGIT = {"không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"};
    public static final long MAX = 999_999_999_999_999L;

    public static String of(long amount) {
        if (amount < 0 || amount > MAX) throw new IllegalArgumentException("amount out of range");
        if (amount == 0) return "Không đồng";
        String s = read(amount);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1) + " đồng";
    }

    private static String read(long n) {
        if (n >= 1_000_000_000L) {
            long billions = n / 1_000_000_000L, rest = n % 1_000_000_000L;
            String head = read(billions) + " tỷ";
            return rest == 0 ? head : head + " " + belowBillion(rest, true);
        }
        return belowBillion(n, false);
    }

    private static String belowBillion(long n, boolean hasHigher) {
        int millions = (int) (n / 1_000_000), thousands = (int) ((n / 1000) % 1000), units = (int) (n % 1000);
        List<String> parts = new ArrayList<>();
        boolean higher = hasHigher;
        if (millions > 0) { parts.add(group(millions, higher) + " triệu"); higher = true; }
        if (thousands > 0) { parts.add(group(thousands, higher) + " nghìn"); higher = true; }
        if (units > 0) parts.add(group(units, higher));
        return String.join(" ", parts);
    }

    /** Đọc nhóm ba chữ số 1…999; {@code higher} = phía trước còn nhóm lớn hơn (nên đọc "không trăm", "lẻ"). */
    private static String group(int n, boolean higher) {
        int h = n / 100, t = (n / 10) % 10, u = n % 10;
        List<String> p = new ArrayList<>();
        if (h > 0 || higher) p.add(DIGIT[h] + " trăm");
        if (t > 1) p.add(DIGIT[t] + " mươi");
        else if (t == 1) p.add("mười");
        else if (u > 0 && (h > 0 || higher)) p.add("lẻ");
        if (u > 0) {
            if (t > 1 && u == 1) p.add("mốt");
            else if (t >= 1 && u == 5) p.add("lăm");
            else if (t > 1 && u == 4) p.add("tư");
            else p.add(DIGIT[u]);
        }
        return String.join(" ", p);
    }
}
