package com.bosskin.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.List;

/**
 * MỘT nơi duy nhất lấy IP máy gọi (giới hạn tần suất, nhật ký, xác thực máy chấm công…). Đừng gọi {@code getRemoteAddr()}
 * hay đọc {@code X-Forwarded-For} trực tiếp ở chỗ khác.
 *
 * <p>Sau bộ cân bằng tải, {@code getRemoteAddr()} là IP của proxy. {@code X-Forwarded-For} thì client giả được, nên chỉ
 * đọc khi cấu hình bật ({@code app.client-ip.trust-forwarded-for}, biến {@code TRUST_FORWARDED_FOR}); lúc đó lấy phần tử
 * thứ {@code trusted-hops} tính TỪ PHẢI (proxy của mình luôn nối IP nó thấy vào cuối danh sách, phần bên trái là do client
 * hoặc proxy ngoài khai nên không tin). Một lớp proxy (mặc định) = phần tử cuối. Tắt (mặc định) = {@code getRemoteAddr()}.
 * Khi {@code server.forward-headers-strategy} là {@code native}, máy chủ web đã tự thay
 * {@code getRemoteAddr()} bằng IP thật và để lại trong header phần client tự khai — lúc đó KHÔNG đọc header nữa
 * ({@code ClientIpConfig} tắt việc tự đọc dù {@code TRUST_FORWARDED_FOR} bật). Chỉ một trong hai nơi xử lý header. {@code framework} lấy phần tử đầu (giả được), không dùng ở prod.
 */
public final class ClientIp {

    private static volatile boolean trustForwardedFor = false;
    private static volatile int trustedHops = 1;

    private ClientIp() {}

    /** Nạp từ cấu hình lúc khởi động ({@code ClientIpConfig}) và từ test. */
    public static void configure(boolean trust, int hops) {
        trustForwardedFor = trust;
        trustedHops = Math.max(1, hops);
    }

    public static String of(HttpServletRequest req) {
        return resolve(req.getRemoteAddr(), req.getHeader("X-Forwarded-For"), trustForwardedFor, trustedHops);
    }

    /** IP máy gọi của request hiện tại, tối đa 64 ký tự; null khi không ở trong request (việc nền). */
    public static String current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) return null;
        String ip = of(attrs.getRequest());
        return ip != null && ip.length() > 64 ? ip.substring(0, 64) : ip;
    }

    /** Hàm thuần (test được không cần cấu hình toàn cục). */
    static String resolve(String remoteAddr, String forwardedFor, boolean trust, int hops) {
        if (!trust || forwardedFor == null || forwardedFor.isBlank()) return remoteAddr;
        List<String> parts = new ArrayList<>();
        for (String p : forwardedFor.split(",")) {
            String t = p.trim();
            if (!t.isEmpty()) parts.add(t);
        }
        if (parts.isEmpty()) return remoteAddr;
        String ip = parts.get(Math.max(0, parts.size() - Math.max(1, hops)));
        return looksLikeIp(ip) ? ip : remoteAddr;
    }

    /** Chỉ nhận chuỗi có dạng địa chỉ IP (chặn rác / chuỗi dài do client gửi lọt vào log và khoá giới hạn tần suất). */
    private static boolean looksLikeIp(String s) {
        if (s.length() < 2 || s.length() > 45) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F') || c == '.' || c == ':' || c == '%')) return false;
        }
        return true;
    }
}
