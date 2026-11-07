package com.bosskin.core;

import org.springframework.util.AntPathMatcher;

import java.util.List;

/**
 * Bảng đường dẫn API → tính năng (V26), gộp từ {@link FeatureModule#routes()} của các module. Khớp theo thứ tự, mục cụ thể đứng trước mục chung; API không có trong bảng là phần
 * nền (luôn có) hoặc do nghiệp vụ tự kiểm ({@link CompanyFeatures#require}). {@code FeatureRouteInterceptor} dùng bảng này
 * để trả 403 cho công ty đã tắt tính năng — một chỗ duy nhất, không rải kiểm tra vào từng endpoint.
 */
public final class FeatureRoutes {

    /** Một dòng của bảng: {@code method} null = mọi phương thức; {@code feature} null = chủ ý để trống (không thuộc tính năng nào). */
    public record Route(String method, String pattern, String feature) {}

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /** Tạo dòng áp cho mọi phương thức HTTP (dùng trong {@link FeatureModule#routes()}). */
    public static Route any(String pattern, String feature) { return new Route(null, pattern, feature); }

    /**
     * Gộp bảng của mọi module theo thứ tự module. Nạp LƯỜI (lớp giữ riêng): {@link #any} được gọi từ khối khởi tạo tĩnh của chính các module,
     * nếu gộp ngay lúc khởi tạo {@code FeatureRoutes} sẽ vòng: FeatureModules đang nạp module → module gọi any → FeatureRoutes cần FeatureModules.
     */
    private static final class Table {
        static final List<Route> ROUTES = FeatureModules.all().stream().flatMap(m -> m.routes().stream()).toList();
    }

    private FeatureRoutes() {}

    /** Tính năng của API này; null = không thuộc tính năng nào (phần nền, hoặc mục chủ ý để trống). */
    public static String featureOf(String method, String path) {
        if (path == null) return null;
        for (Route r : Table.ROUTES) {
            if (r.method() != null && !r.method().equalsIgnoreCase(method)) continue;
            if (MATCHER.match(r.pattern(), path)) return r.feature();
        }
        return null;
    }

    /** Dùng cho test: mọi đường dẫn mẫu của bảng, kèm tính năng. */
    static List<String[]> samples() {
        return Table.ROUTES.stream().filter(r -> r.feature() != null)
            .map(r -> new String[]{r.pattern().replace("**", "x").replace("*", "1"), r.feature()}).toList();
    }
}
