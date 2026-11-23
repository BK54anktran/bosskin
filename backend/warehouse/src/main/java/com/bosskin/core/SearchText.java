package com.bosskin.core;

import java.text.Normalizer;
import java.util.Locale;

/** Chuẩn hoá chuỗi để tìm không phân biệt hoa thường và dấu tiếng Việt (cột search_text của wh_items / wh_item_codes). */
public final class SearchText {

    private SearchText() {}

    /** "Ốc vít 4cm" → "oc vit 4cm". null → "". */
    public static String normalize(String s) {
        if (s == null) return "";
        String d = Normalizer.normalize(s.trim(), Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "")
            .replace('đ', 'd').replace('Đ', 'D');
        return d.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /** Ghép nhiều phần rồi chuẩn hoá, cắt theo độ dài cột. */
    public static String of(int maxLen, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isBlank()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(p);
        }
        String n = normalize(sb.toString());
        return n.length() > maxLen ? n.substring(0, maxLen) : n;
    }
}
