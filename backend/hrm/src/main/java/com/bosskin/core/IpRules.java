package com.bosskin.core;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Danh sách IP được phép (hàm thuần, không CSDL): mỗi mục là một địa chỉ IPv4 / IPv6 hoặc một dải CIDR (vd. {@code 203.0.113.0/24}).
 * Nhập cách nhau bằng xuống dòng, dấu phẩy hoặc chấm phẩy. Chỉ nhận địa chỉ dạng số — KHÔNG tra DNS.
 * Lưu dạng chuẩn hoá: mỗi mục một dòng, đã bỏ trùng.
 */
public final class IpRules {

    public static final int MAX_ENTRIES = 50;

    private IpRules() {}

    /** Mã lỗi (ném {@link IllegalArgumentException} với thông điệp này): {@code error.ip.invalid|mục} hoặc {@code error.ip.too_many|50}. */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) return null;
        List<String> out = new ArrayList<>();
        for (String tok : raw.trim().split("[\\s,;]+")) {
            if (tok.isEmpty()) continue;
            Rule r = parseOne(tok);
            String canon = r.text;
            if (!out.contains(canon)) out.add(canon);
        }
        if (out.isEmpty()) return null;
        if (out.size() > MAX_ENTRIES) throw new IllegalArgumentException("error.ip.too_many|" + MAX_ENTRIES);
        return String.join("\n", out);
    }

    /** True nếu {@code clientIp} nằm trong một mục của danh sách. IP không đọc được hoặc danh sách trống → false. */
    public static boolean matches(String clientIp, String rawList) {
        byte[] ip = addressBytes(clientIp);
        if (ip == null || rawList == null || rawList.isBlank()) return false;
        for (String tok : rawList.split("[\\s,;]+")) {
            if (tok.isEmpty()) continue;
            Rule r;
            try { r = parseOne(tok); } catch (IllegalArgumentException e) { continue; }
            if (r.contains(ip)) return true;
        }
        return false;
    }

    /** True nếu chuỗi là một địa chỉ IP số hợp lệ (dùng để quyết có ghi IP của lượt chấm không). */
    public static boolean isAddress(String s) { return addressBytes(s) != null; }

    private record Rule(byte[] net, int prefix, String text) {
        boolean contains(byte[] ip) {
            if (ip.length != net.length) return false;
            int full = prefix / 8, rest = prefix % 8;
            for (int i = 0; i < full; i++) if (ip[i] != net[i]) return false;
            if (rest == 0) return true;
            int mask = (0xFF << (8 - rest)) & 0xFF;
            return (ip[full] & mask) == (net[full] & mask);
        }
    }

    private static Rule parseOne(String tok) {
        String t = tok.trim();
        String addr = t;
        Integer prefix = null;
        int slash = t.indexOf('/');
        if (slash >= 0) {
            addr = t.substring(0, slash);
            try { prefix = Integer.parseInt(t.substring(slash + 1)); }
            catch (NumberFormatException e) { throw new IllegalArgumentException("error.ip.invalid|" + clip(t)); }
        }
        byte[] b = addressBytes(addr);
        if (b == null) throw new IllegalArgumentException("error.ip.invalid|" + clip(t));
        int bits = b.length * 8;
        if (prefix == null) prefix = bits;
        if (prefix < 0 || prefix > bits) throw new IllegalArgumentException("error.ip.invalid|" + clip(t));
        String text = prefix == bits ? addr.toLowerCase(Locale.ROOT) : addr.toLowerCase(Locale.ROOT) + "/" + prefix;
        return new Rule(b, prefix, text);
    }

    private static String clip(String s) { return s.length() > 60 ? s.substring(0, 60) : s; }

    /** Địa chỉ số → mảng byte (IPv4 = 4, IPv6 = 16; IPv4 nhúng trong IPv6 được đưa về 4 byte). Không tra DNS. */
    private static byte[] addressBytes(String s) {
        if (s == null) return null;
        String v = s.trim();
        if (v.isEmpty() || v.length() > 45) return null;
        if (v.indexOf(':') < 0) {   // IPv4
            String[] p = v.split("\\.", -1);
            if (p.length != 4) return null;
            byte[] b = new byte[4];
            for (int i = 0; i < 4; i++) {
                if (p[i].isEmpty() || p[i].length() > 3 || !p[i].chars().allMatch(Character::isDigit)) return null;
                int n = Integer.parseInt(p[i]);
                if (n > 255) return null;
                b[i] = (byte) n;
            }
            return b;
        }
        if (!v.chars().allMatch(c -> Character.digit(c, 16) >= 0 || c == ':' || c == '.')) return null;
        try {
            byte[] b = InetAddress.getByName(v).getAddress();   // có ':' nên là địa chỉ IPv6 dạng chữ, không tra DNS
            if (b.length == 16) {
                boolean mapped = true;
                for (int i = 0; i < 10; i++) if (b[i] != 0) mapped = false;
                if (mapped && b[10] == (byte) 0xFF && b[11] == (byte) 0xFF) return new byte[]{b[12], b[13], b[14], b[15]};
            }
            return b;
        } catch (Exception e) {
            return null;
        }
    }
}
