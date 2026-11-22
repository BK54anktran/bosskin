package com.bosskin.service.timeclock;

import com.bosskin.util.AppJson;
import com.bosskin.core.SecretBox;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.dto.timeclock.TimeclockPull;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.repository.timeclock.TimeclockDeviceRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.bosskin.service.connector.ConnectorRuntime;

/**
 * Máy chấm công loại "server gọi vào máy" (V61, vendor {@code HTTP_PULL}): server định kỳ gọi một địa chỉ HTTP(S) của máy / phần mềm hãng,
 * đọc phản hồi bằng {@link TimeclockMapping} của máy rồi giao cho {@link TimeclockGenericService#store} như mọi nguồn khác.
 *
 * <p><b>Rủi ro SSRF</b>: địa chỉ do người quản trị công ty nhập, server là bên gọi. Biện pháp: chỉ http / https, không đi theo chuyển hướng,
 * không gửi tên đăng nhập trong URL, chặn địa chỉ link-local (gồm metadata đám mây 169.254.x), multicast, 0.0.0.0; địa chỉ nội bộ
 * (loopback / mạng riêng) chỉ cho phép khi bật {@code app.timeclock.pull.allow-private} (cần khi server nằm cùng mạng với máy);
 * mọi địa chỉ DNS trả về đều phải hợp lệ, kiểm lại ở mỗi lần gọi. Còn một khe hở nhỏ: giữa lúc kiểm DNS và lúc kết nối, DNS có thể đổi (rebinding).
 * Thân phản hồi tối đa 1 MB, thời gian chờ 20 giây.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimeclockPullService {

    public static final String SECRET_PURPOSE = "timeclock-pull";
    private static final ObjectMapper OM = AppJson.MAPPER;
    private static final Pattern HEADER_NAME = Pattern.compile("^[A-Za-z0-9-]{1,40}$");
    private static final Pattern PARAM_NAME = Pattern.compile("^[A-Za-z0-9_.\\-\\[\\]]{1,40}$");
    private static final Set<String> FORBIDDEN_HEADERS = Set.of("host", "authorization", "content-length", "connection",
        "transfer-encoding", "cookie", "proxy-authorization", "upgrade");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(from|to|fromEpoch|toEpoch|username|password|token|page|offset|pageSize)}");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId SYSTEM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final int DEFAULT_INTERVAL = 300;
    public static final int DEFAULT_WINDOW = 1440;
    /** Hạn một yêu cầu HTTP (giây): 5–120, mặc định 20. */
    public static final int DEFAULT_TIMEOUT = 20;
    /** Số lần thử lại tức thì tối đa trong một lượt gọi. */
    public static final int MAX_RETRIES = 3;

    private final TimeclockDeviceRepository deviceRepo;
    private final NetGuard net;

    @Value("${app.jwt.secret:}")
    private String secret;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER).build();

    // ── Cấu hình ───────────────────────────────────────────────────────

    public static TimeclockPull normalize(TimeclockPull in) {
        if (in == null) throw bad("missing");
        TimeclockPull p = new TimeclockPull();
        String url = in.getUrl() == null ? "" : in.getUrl().trim();
        if (url.isEmpty() || url.length() > 500 || placeholderInAuthority(url)) throw bad("url");
        try {
            URI u = new URI(url.replaceAll("\\{[A-Za-z]+}", "x"));
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) throw bad("url");
            if (u.getHost() == null || u.getUserInfo() != null) throw bad("url");
        } catch (URISyntaxException e) {
            throw bad("url");
        }
        p.setUrl(url);
        String method = in.getMethod() == null || in.getMethod().isBlank() ? "GET" : in.getMethod().trim().toUpperCase(Locale.ROOT);
        if (!method.equals("GET") && !method.equals("POST")) throw bad("method");
        p.setMethod(method);
        String authIn = in.getAuthType() == null || in.getAuthType().isBlank() ? TimeclockPull.NONE : in.getAuthType().trim().toUpperCase(Locale.ROOT);
        if (in.getHeaders() != null) {
            if (in.getHeaders().size() > 10) throw bad("headers");
            for (var e : in.getHeaders().entrySet()) {
                String k = e.getKey() == null ? "" : e.getKey().trim();
                String v = e.getValue() == null ? "" : e.getValue();
                String lk = k.toLowerCase(Locale.ROOT);
                // Authorization do kiểu xác thực có sẵn (Basic / Digest / Bearer) đặt; khi "không xác thực" người dùng tự đặt (vd. Token {token})
                boolean authHeaderOk = lk.equals("authorization") && TimeclockPull.NONE.equals(authIn);
                if (!HEADER_NAME.matcher(k).matches() || (FORBIDDEN_HEADERS.contains(lk) && !authHeaderOk)
                        || v.length() > 300 || v.contains("\n") || v.contains("\r")) throw bad("headers");
            }
            p.setHeaders(Map.copyOf(in.getHeaders()));
        }
        if (in.getQueryParams() != null && !in.getQueryParams().isEmpty()) {
            if (in.getQueryParams().size() > 10) throw bad("queryParams");
            for (var e : in.getQueryParams().entrySet()) {
                String k = e.getKey() == null ? "" : e.getKey().trim();
                String v = e.getValue() == null ? "" : e.getValue();
                if (!PARAM_NAME.matcher(k).matches() || v.length() > 300 || v.contains("\n") || v.contains("\r")) throw bad("queryParams");
            }
            p.setQueryParams(new java.util.TreeMap<>(in.getQueryParams()));
        }
        // Danh sách khoá: không gửi (null) = mặc định theo tên (apply() đã xử lý trường hợp màn hình cũ); luôn lưu dạng đầy đủ, chỉ tên còn tồn tại
        p.setLockedHeaders(p.getHeaders() == null || p.getHeaders().isEmpty() ? null
            : TimeclockConfigIo.lockedList(p.getHeaders().keySet(), in.getLockedHeaders(), true));
        p.setLockedParams(p.getQueryParams() == null || p.getQueryParams().isEmpty() ? null
            : TimeclockConfigIo.lockedList(p.getQueryParams().keySet(), in.getLockedParams(), false));
        if (in.getBody() != null && in.getBody().length() > 2000) throw bad("body");
        p.setBody(in.getBody() == null || in.getBody().isBlank() ? null : in.getBody());
        String auth = in.getAuthType() == null || in.getAuthType().isBlank() ? TimeclockPull.NONE : in.getAuthType().trim().toUpperCase(Locale.ROOT);
        if (!List.of(TimeclockPull.NONE, TimeclockPull.BASIC, TimeclockPull.DIGEST, TimeclockPull.BEARER).contains(auth)) throw bad("authType");
        p.setAuthType(auth);
        String user = in.getUsername() == null ? "" : in.getUsername().trim();
        if ((auth.equals(TimeclockPull.BASIC) || auth.equals(TimeclockPull.DIGEST)) && (user.isEmpty() || user.length() > 100 || user.contains(":"))) throw bad("username");
        p.setUsername(user.isEmpty() ? null : user);
        p.setPassword(in.getPassword());
        int interval = in.getIntervalSeconds() == null ? DEFAULT_INTERVAL : in.getIntervalSeconds();
        if (interval < 30 || interval > 86_400) throw bad("intervalSeconds");
        p.setIntervalSeconds(interval);
        int window = in.getWindowMinutes() == null ? DEFAULT_WINDOW : in.getWindowMinutes();
        if (window < 10 || window > 44_640) throw bad("windowMinutes");
        p.setWindowMinutes(window);
        if (in.getLoginUrl() != null && !in.getLoginUrl().isBlank()) {
            String lu = in.getLoginUrl().trim();
            if (lu.length() > 500 || placeholderInAuthority(lu)) throw bad("loginUrl");
            try {
                URI u = new URI(lu.replaceAll("\\{[A-Za-z]+}", "x"));
                String sc = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
                if ((!sc.equals("http") && !sc.equals("https")) || u.getHost() == null || u.getUserInfo() != null) throw bad("loginUrl");
            } catch (URISyntaxException e) {
                throw bad("loginUrl");
            }
            p.setLoginUrl(lu);
            String lm = in.getLoginMethod() == null || in.getLoginMethod().isBlank() ? "POST" : in.getLoginMethod().trim().toUpperCase(Locale.ROOT);
            if (!lm.equals("GET") && !lm.equals("POST")) throw bad("loginMethod");
            p.setLoginMethod(lm);
            if (in.getLoginBody() != null && in.getLoginBody().length() > 2000) throw bad("loginBody");
            p.setLoginBody(in.getLoginBody() == null || in.getLoginBody().isBlank() ? null : in.getLoginBody());
            String tp = in.getTokenPath() == null ? "" : in.getTokenPath().trim();
            String th = in.getTokenHeader() == null ? "" : in.getTokenHeader().trim();
            if (tp.isEmpty() == th.isEmpty() || tp.length() > 100 || (!th.isEmpty() && !HEADER_NAME.matcher(th).matches())) throw bad("token");
            p.setTokenPath(tp.isEmpty() ? null : tp);
            p.setTokenHeader(th.isEmpty() ? null : th);
        }
        if (in.getPageSize() != null) {
            if (in.getPageSize() < 1 || in.getPageSize() > 1000) throw bad("pageSize");
            int mp = in.getMaxPages() == null ? 10 : in.getMaxPages();
            if (mp < 1 || mp > 100) throw bad("maxPages");
            p.setPageSize(in.getPageSize());
            p.setMaxPages(mp);
        }
        int to = in.getTimeoutSeconds() == null ? DEFAULT_TIMEOUT : in.getTimeoutSeconds();
        if (to < 5 || to > 120) throw bad("timeoutSeconds");
        p.setTimeoutSeconds(to);
        int rt = in.getMaxRetries() == null ? 0 : in.getMaxRetries();
        if (rt < 0 || rt > MAX_RETRIES) throw bad("maxRetries");
        p.setMaxRetries(rt);
        String pf = in.getPlaceholderFormat() == null || in.getPlaceholderFormat().isBlank() ? "yyyy-MM-dd'T'HH:mm:ss" : in.getPlaceholderFormat().trim();
        if (pf.length() > 60) throw bad("placeholderFormat");
        try { DateTimeFormatter.ofPattern(pf, Locale.ROOT); } catch (IllegalArgumentException e) { throw bad("placeholderFormat"); }
        p.setPlaceholderFormat(pf);
        String pz = in.getPlaceholderZone() == null || in.getPlaceholderZone().isBlank() ? "COMPANY" : in.getPlaceholderZone().trim();
        if (!pz.equalsIgnoreCase("COMPANY")) {
            try { ZoneId.of(pz); } catch (java.time.DateTimeException e) { throw bad("placeholderZone"); }
        } else {
            pz = "COMPANY";
        }
        p.setPlaceholderZone(pz);
        return p;
    }

    /**
     * Biến {@code {…}} chỉ được dùng ở đường dẫn và tham số của địa chỉ, KHÔNG ở phần tên máy / cổng / thông tin đăng nhập:
     * nếu không, nội dung phản hồi của máy (vd. {@code {token}}) hay mật khẩu ({@code {password}}) sẽ quyết định server kết nối tới đâu / gửi tên gì ra DNS.
     */
    static boolean placeholderInAuthority(String url) {
        int i = url.indexOf("://");
        if (i < 0) return true;
        int start = i + 3;
        int end = start;
        while (end < url.length() && "/?#".indexOf(url.charAt(end)) < 0) end++;
        String authority = url.substring(start, end);
        return authority.indexOf('{') >= 0 || authority.indexOf('}') >= 0;
    }

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.pull_invalid|" + why);
    }

    public static String writePull(TimeclockPull p) {
        try {
            return OM.writeValueAsString(p);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }

    public static TimeclockPull readPull(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return OM.readValue(json, TimeclockPull.class);
        } catch (JacksonException e) {
            return null;
        }
    }

    /**
     * Màn hình gửi lại {@link TimeclockConfigIo#MARK} cho dòng header / tham số đang được khoá (giá trị không trả ra màn hình): thay bằng giá trị đã lưu
     * cùng tên; không có giá trị cũ để giữ → 400. Màn hình cũ không gửi danh sách khoá: dòng đã có giữ trạng thái đã lưu, dòng mới theo mặc định.
     */
    static void restoreScreenMarks(TimeclockPull in, TimeclockPull old) {
        in.setHeaders(restoreMap(in.getHeaders(), old == null ? null : old.getHeaders(), "headers"));
        in.setQueryParams(restoreMap(in.getQueryParams(), old == null ? null : old.getQueryParams(), "queryParams"));
        if (in.getLockedHeaders() == null && in.getHeaders() != null) {
            in.setLockedHeaders(TimeclockConfigIo.lockedCompat(in.getHeaders().keySet(),
                old == null || old.getHeaders() == null ? null : old.getHeaders().keySet(), old == null ? null : old.getLockedHeaders(), true));
        }
        if (in.getLockedParams() == null && in.getQueryParams() != null) {
            in.setLockedParams(TimeclockConfigIo.lockedCompat(in.getQueryParams().keySet(),
                old == null || old.getQueryParams() == null ? null : old.getQueryParams().keySet(), old == null ? null : old.getLockedParams(), false));
        }
    }

    private static Map<String, String> restoreMap(Map<String, String> in, Map<String, String> old, String what) {
        if (in == null) return null;
        Map<String, String> out = new java.util.LinkedHashMap<>();
        for (var e : in.entrySet()) {
            String v = e.getValue();
            if (TimeclockConfigIo.MARK.equals(v)) {
                String prev = null;
                if (old != null) for (var o : old.entrySet()) if (o.getKey().equalsIgnoreCase(e.getKey() == null ? "" : e.getKey().trim())) prev = o.getValue();
                if (prev == null) throw bad(what);
                v = prev;
            }
            out.put(e.getKey(), v);
        }
        return out;
    }

    /** Nơi gọi / tên đăng nhập có đổi không: đổi thì mật khẩu đã lưu không đi theo ({@link #apply}). */
    public static boolean targetChanged(TimeclockPull old, TimeclockPull now) {
        return !java.util.Objects.equals(
            java.util.List.of(String.valueOf(old.getUrl()), String.valueOf(old.getLoginUrl()), String.valueOf(old.getUsername())),
            java.util.List.of(String.valueOf(now.getUrl()), String.valueOf(now.getLoginUrl()), String.valueOf(now.getUsername())));
    }

    /** Gắn cấu hình đã kiểm tra + mật khẩu đã mã hoá vào máy. Mật khẩu trống khi sửa = giữ mật khẩu cũ. */
    public void apply(TimeclockDevice d, TimeclockPull in) {
        apply(d, in, false);
    }

    /**
     * Như {@link #apply(TimeclockDevice, TimeclockPull)}; {@code allowMissingSecret} = true cho máy tạo / sửa từ gói AI hoặc Excel: kiểu xác thực
     * cần mật khẩu mà chưa có thì vẫn lưu cấu hình (máy tắt, chờ người quản lý nhập mật khẩu ở màn hình; {@link TimeclockService} chặn bật khi còn thiếu).
     */
    public void apply(TimeclockDevice d, TimeclockPull in, boolean allowMissingSecret) {
        TimeclockPull old = readPull(d.getPullJson());
        restoreScreenMarks(in, old);
        TimeclockPull p = normalize(in);
        // Đổi nơi gọi (địa chỉ, địa chỉ đăng nhập, tên đăng nhập) mà không gửi mật khẩu mới thì bỏ mật khẩu cũ: không để mật khẩu đã lưu đi theo địa chỉ mới
        // Màn hình cũ không biết tham số URL tuỳ chỉnh nên không gửi lại: không để lần lưu đó xoá mất (muốn xoá thì gửi đối tượng rỗng)
        if (in.getQueryParams() == null && old != null) {
            p.setQueryParams(old.getQueryParams());
            p.setLockedParams(old.getLockedParams());
        }
        // Màn hình cũ không gửi hạn yêu cầu / số lần thử lại: giữ giá trị đã lưu
        if (old != null && in.getTimeoutSeconds() == null && old.getTimeoutSeconds() != null) p.setTimeoutSeconds(old.getTimeoutSeconds());
        if (old != null && in.getMaxRetries() == null && old.getMaxRetries() != null) p.setMaxRetries(old.getMaxRetries());
        boolean noPassword = p.getPassword() == null || p.getPassword().isEmpty();
        if (old != null && noPassword && targetChanged(old, p)) {
            d.setPullSecret(null);
        }
        if (p.getPassword() != null && !p.getPassword().isEmpty()) {
            if (p.getPassword().length() > 300) throw bad("password");
            d.setPullSecret(SecretBox.encrypt(p.getPassword(), secret, SECRET_PURPOSE));
        }
        if (!allowMissingSecret && !TimeclockPull.NONE.equals(p.getAuthType()) && d.getPullSecret() == null) throw bad("password");
        p.setPassword(null);
        d.setPullJson(writePull(p));
        d.setPullNextAt(sysNow().plusSeconds(p.getIntervalSeconds()));
    }

    // ── Gọi vào máy ────────────────────────────────────────────────────
    // Vòng đời (lịch gọi, chiếm lượt, ghi kết quả, mốc đã lấy tới) do service.connector.ConnectorRuntime quản lý; ở đây chỉ còn việc gọi HTTP.

    /** Hai lần gọi liên tiếp gối nhau chừng này: máy có thể đẩy trễ sự kiện vào danh sách sau khi xảy ra. */
    public static final int OVERLAP_MINUTES = 30;
    /** Tổng thời gian tối đa của một lần gọi (nhiều trang); hết thì dừng và tính là bị cắt. */
    public static final long BUDGET_SECONDS = 60;

    /** Kết quả một lần gọi: lượt quẹt đọc được, có bị cắt không (chạm giới hạn trang / dòng / thời gian mà chưa hết dữ liệu), số dòng không đọc được. */
    public record FetchResult(List<TimeclockPunchService.Incoming> punches, boolean truncated, int invalid, LocalDateTime lastAt) {}

    /** Gọi máy theo cấu hình và đọc phản hồi. Ném {@link ConnectorException} khi lỗi. Không ghi gì vào CSDL. */
    public FetchResult fetch(TimeclockPull cfg, TimeclockMapping mapping, String password, ZoneId zone,
                             LocalDateTime fromLocal, LocalDateTime nowLocal, long deadlineNanos) {
        ZoneId phZone = cfg.getPlaceholderZone() == null || cfg.getPlaceholderZone().equals("COMPANY") ? zone : ZoneId.of(cfg.getPlaceholderZone());
        ZonedDateTime to = nowLocal.atZone(zone).withZoneSameInstant(phZone);
        ZonedDateTime from = fromLocal.atZone(zone).withZoneSameInstant(phZone);
        DateTimeFormatter pf = DateTimeFormatter.ofPattern(cfg.getPlaceholderFormat() == null ? "yyyy-MM-dd'T'HH:mm:ss" : cfg.getPlaceholderFormat(), Locale.ROOT);
        Map<String, String> vars = new java.util.HashMap<>();
        vars.put("from", from.format(pf));
        vars.put("to", to.format(pf));
        vars.put("fromEpoch", String.valueOf(from.toEpochSecond()));
        vars.put("toEpoch", String.valueOf(to.toEpochSecond()));
        if (cfg.getUsername() != null) vars.put("username", cfg.getUsername());
        if (password != null) vars.put("password", password);

        if (cfg.getLoginUrl() != null) {
            vars.put("token", login(cfg, vars, password, deadlineNanos));
        }
        int pageSize = cfg.getPageSize() == null ? 0 : cfg.getPageSize();
        int maxPages = pageSize == 0 ? 1 : (cfg.getMaxPages() == null ? 10 : cfg.getMaxPages());
        List<TimeclockMappingParser.Row> rows = new java.util.ArrayList<>();
        LocalDateTime[] readLastAt = new LocalDateTime[1]; // giờ lớn nhất của MỌI bản ghi đọc được (kể cả bản ghi bị lọc loại)
        boolean truncated = false;
        for (int page = 1; page <= maxPages; page++) {
            vars.put("page", String.valueOf(page));
            vars.put("offset", String.valueOf((page - 1) * Math.max(pageSize, 0)));
            vars.put("pageSize", String.valueOf(pageSize));
            URI uri = toUri(cfg.getUrl(), vars, cfg.getQueryParams());
            net.check(uri);
            String method = cfg.getMethod() == null ? "GET" : cfg.getMethod();
            String body = cfg.getBody() == null ? null : substituteBody(cfg.getBody(), vars);
            String text = sendWithRetry(uri, method, cfg, body, vars, password, deadlineNanos).body();
            List<TimeclockMappingParser.Row> got;
            TimeclockMappingParser.Stats stats = new TimeclockMappingParser.Stats();
            try {
                got = TimeclockMappingParser.parse(mapping, text, null, null, zone, MAX_ROWS_TOTAL, stats);
            } catch (ResponseStatusException e) {
                throw new ConnectorException("body_invalid");
            }
            rows.addAll(got);
            if (stats.lastAt != null && (readLastAt[0] == null || stats.lastAt.isAfter(readLastAt[0]))) readLastAt[0] = stats.lastAt;
            // Trang đầy tính theo số bản ghi ĐỌC ĐƯỢC (trước bộ lọc), không theo số còn lại sau lọc
            if (pageSize == 0 || stats.read < pageSize) {
                truncated = pageSize == 0 && stats.read >= MAX_ROWS_TOTAL;
                break;
            }
            // trang đầy: còn có thể còn dữ liệu — hết số trang / dòng / thời gian thì tính là bị cắt
            if (page == maxPages || rows.size() >= MAX_ROWS_TOTAL || System.nanoTime() > deadlineNanos) { truncated = true; break; }
        }
        List<TimeclockPunchService.Incoming> punches = new java.util.ArrayList<>();
        int invalid = 0;
        LocalDateTime lastAt = readLastAt[0];
        for (TimeclockMappingParser.Row r : rows) {
            if (r.valid()) punches.add(new TimeclockPunchService.Incoming(r.code(), r.at(), r.raw()));
            else invalid++;
        }
        return new FetchResult(punches, truncated, invalid, lastAt);
    }

    private static final int MAX_ROWS_TOTAL = 20_000;

    private static URI toUri(String template, Map<String, String> vars) {
        return toUri(template, vars, null);
    }

    /** Địa chỉ gọi: thay biến rồi nối tham số URL tuỳ chỉnh (tên và giá trị được mã hoá URL). */
    static URI toUri(String template, Map<String, String> vars, Map<String, String> queryParams) {
        try {
            String base = substitute(template, vars, true);
            if (queryParams != null && !queryParams.isEmpty()) {
                int hash = base.indexOf('#');
                String frag = hash >= 0 ? base.substring(hash) : "";
                if (hash >= 0) base = base.substring(0, hash);
                StringBuilder sb = new StringBuilder(base).append(base.contains("?") ? (base.endsWith("?") || base.endsWith("&") ? "" : "&") : "?");
                boolean first = true;
                for (var e : queryParams.entrySet()) {
                    if (!first) sb.append('&');
                    first = false;
                    sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)).append('=').append(encodeParamValue(e.getValue() == null ? "" : e.getValue(), vars));
                }
                base = sb.append(frag).toString();
            }
            return new URI(base);
        } catch (URISyntaxException e) {
            throw new ConnectorException("url");
        }
    }

    /** Giá trị tham số URL: phần chữ viết thẳng VÀ giá trị thay vào từ biến đều được mã hoá URL (một dấu {@code &} hay {@code #} không làm vỡ tham số). */
    private static String encodeParamValue(String template, Map<String, String> vars) {
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        int last = 0;
        while (m.find()) {
            sb.append(URLEncoder.encode(template.substring(last, m.start()), StandardCharsets.UTF_8));
            String v = vars.get(m.group(1));
            sb.append(URLEncoder.encode(v == null ? m.group() : v, StandardCharsets.UTF_8));
            last = m.end();
        }
        sb.append(URLEncoder.encode(template.substring(last), StandardCharsets.UTF_8));
        return sb.toString();
    }

    /** Bước đăng nhập: lấy token từ JSON phản hồi hoặc header phản hồi. */
    private String login(TimeclockPull cfg, Map<String, String> vars, String password, long deadlineNanos) {
        URI uri = toUri(cfg.getLoginUrl(), vars);
        net.check(uri);
        String method = cfg.getLoginMethod() == null ? "POST" : cfg.getLoginMethod();
        String body = cfg.getLoginBody() == null ? null : substituteBody(cfg.getLoginBody(), vars);
        TimeclockPull loginCfg = new TimeclockPull();
        loginCfg.setAuthType(TimeclockPull.NONE);
        loginCfg.setTimeoutSeconds(cfg.getTimeoutSeconds());
        loginCfg.setMaxRetries(cfg.getMaxRetries());
        Http r;
        try {
            r = sendWithRetry(uri, method, loginCfg, body, vars, password, deadlineNanos);
        } catch (ConnectorException f) {
            throw new ConnectorException("login_" + f.code());
        }
        String token = cfg.getTokenHeader() != null
            ? r.headers().firstValue(cfg.getTokenHeader()).orElse(null)
            : TimeclockMappingParser.jsonText(r.body(), cfg.getTokenPath());
        if (token == null || token.isBlank()) throw new ConnectorException("login_token_missing");
        return token.trim();
    }

    private record Http(String body, java.net.http.HttpHeaders headers) {}

    /** Lỗi tạm thời đáng thử lại: không kết nối được, quá hạn, 429 và 5xx. Lỗi xác thực / cấu hình (401, 403, 404, dữ liệu sai) thì không. */
    static boolean transientCode(String code) {
        if ("connect".equals(code) || "timeout".equals(code) || "http_429".equals(code)) return true;
        return code != null && code.startsWith("http_5");
    }

    /** Gọi một lần; lỗi tạm thời thì thử lại tối đa {@code maxRetries} lần, cách nhau 1 s, 2 s, 4 s… và không vượt hạn của cả lượt gọi. */
    private Http sendWithRetry(URI uri, String method, TimeclockPull cfg, String body, Map<String, String> vars, String password, long deadlineNanos) {
        int retries = cfg.getMaxRetries() == null ? 0 : Math.max(0, Math.min(MAX_RETRIES, cfg.getMaxRetries()));
        for (int attempt = 0; ; attempt++) {
            try {
                return send(uri, method, cfg, body, vars, password, null);
            } catch (ConnectorException f) {
                long delayMs = 1000L << attempt;
                if (attempt >= retries || !transientCode(f.code()) || System.nanoTime() + delayMs * 1_000_000L >= deadlineNanos) throw f;
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ConnectorException("interrupted");
                }
            }
        }
    }

    private Http send(URI uri, String method, TimeclockPull cfg, String body, Map<String, String> vars, String password, String digestChallenge) {
        int timeout = cfg.getTimeoutSeconds() == null ? DEFAULT_TIMEOUT : cfg.getTimeoutSeconds();
        HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(timeout));
        if (cfg.getHeaders() != null) cfg.getHeaders().forEach((k, v) -> b.header(k, substitute(v, vars, false)));
        String auth = cfg.getAuthType();
        if (TimeclockPull.BASIC.equals(auth)) {
            b.header("Authorization", "Basic " + Base64.getEncoder().encodeToString((cfg.getUsername() + ":" + password).getBytes(StandardCharsets.UTF_8)));
        } else if (TimeclockPull.BEARER.equals(auth)) {
            b.header("Authorization", "Bearer " + password);
        } else if (TimeclockPull.DIGEST.equals(auth) && digestChallenge != null) {
            String h = digestHeader(method, uri, cfg.getUsername(), password, digestChallenge);
            if (h == null) throw new ConnectorException("digest_unsupported");
            b.header("Authorization", h);
        }
        if (body != null && method.equals("POST")) {
            if (cfg.getHeaders() == null || cfg.getHeaders().keySet().stream().noneMatch(k -> k.equalsIgnoreCase("Content-Type"))) {
                b.header("Content-Type", body.trim().startsWith("{") || body.trim().startsWith("[") ? "application/json" : "text/plain; charset=utf-8");
            }
            b.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        try {
            HttpResponse<InputStream> res = http.send(b.build(), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = res.body()) {
                int status = res.statusCode();
                if (status == 401 && TimeclockPull.DIGEST.equals(auth) && digestChallenge == null) {
                    String challenge = res.headers().firstValue("WWW-Authenticate").orElse(null);
                    if (challenge != null && challenge.regionMatches(true, 0, "Digest", 0, 6)) {
                        return send(uri, method, cfg, body, vars, password, challenge);
                    }
                }
                if (status < 200 || status >= 300) throw new ConnectorException("http_" + status);
                byte[] data = in.readNBytes(TimeclockMappingParser.MAX_BODY_BYTES + 1);
                if (data.length > TimeclockMappingParser.MAX_BODY_BYTES) throw new ConnectorException("too_large");
                return new Http(new String(data, StandardCharsets.UTF_8), res.headers());
            }
        } catch (HttpTimeoutException e) {
            throw new ConnectorException("timeout");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ConnectorException("interrupted");
        } catch (IOException e) {
            throw new ConnectorException("connect");
        }
    }

    // ── Hỗ trợ ─────────────────────────────────────────────────────────

    /** Thay {tên} bằng giá trị trong {@code vars}; tên không có giá trị giữ nguyên. Trong địa chỉ thì mã hoá URL. */
    private static String substitute(String template, Map<String, String> vars, boolean urlEncode) {
        return substitute(template, vars, urlEncode, false);
    }

    /** Thân JSON: giá trị thay vào được thoát ký tự (mật khẩu có dấu " hoặc \\ không làm hỏng JSON). */
    private static String substituteBody(String template, Map<String, String> vars) {
        String t = template.trim();
        return substitute(template, vars, false, t.startsWith("{") || t.startsWith("["));
    }

    private static String substitute(String template, Map<String, String> vars, boolean urlEncode, boolean jsonEscape) {
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v = vars.get(m.group(1));
            if (v == null) { m.appendReplacement(sb, Matcher.quoteReplacement(m.group())); continue; }
            if (jsonEscape) v = jsonEscape(v);
            m.appendReplacement(sb, Matcher.quoteReplacement(urlEncode ? URLEncoder.encode(v, StandardCharsets.UTF_8) : v));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String jsonEscape(String v) {
        StringBuilder sb = new StringBuilder(v.length() + 8);
        for (char c : v.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.toString();
    }

    /** Giờ dùng cho các cột lịch gọi ({@code pull_next_at}, {@code pull_last_at}) — một múi giờ cố định cho mọi công ty. */
    public static LocalDateTime sysNow() {
        return LocalDateTime.now(SYSTEM_ZONE);
    }

    /** Tiêu đề Authorization kiểu Digest (MD5, qop=auth) từ thách thức của máy; null khi thuật toán không hỗ trợ. */
    static String digestHeader(String method, URI uri, String user, String pass, String challenge) {
        Map<String, String> p = new java.util.HashMap<>();
        Matcher m = Pattern.compile("(\\w+)=(?:\"([^\"]*)\"|([^,\\s]*))").matcher(challenge.substring(6));
        while (m.find()) p.put(m.group(1).toLowerCase(Locale.ROOT), m.group(2) != null ? m.group(2) : m.group(3));
        String algo = p.getOrDefault("algorithm", "MD5");
        if (!algo.equalsIgnoreCase("MD5") || p.get("nonce") == null || p.get("realm") == null) return null;
        String qop = p.get("qop");
        boolean useQop = qop != null && java.util.Arrays.stream(qop.split(",")).anyMatch(x -> x.trim().equalsIgnoreCase("auth"));
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
        String ha1 = md5(user + ":" + p.get("realm") + ":" + pass);
        String ha2 = md5(method + ":" + path);
        String nc = "00000001";
        byte[] cn = new byte[8];
        RANDOM.nextBytes(cn);
        String cnonce = HexFormat.of().formatHex(cn);
        String response = useQop ? md5(ha1 + ":" + p.get("nonce") + ":" + nc + ":" + cnonce + ":auth:" + ha2) : md5(ha1 + ":" + p.get("nonce") + ":" + ha2);
        StringBuilder h = new StringBuilder("Digest username=\"").append(user).append("\", realm=\"").append(p.get("realm"))
            .append("\", nonce=\"").append(p.get("nonce")).append("\", uri=\"").append(path).append("\", response=\"").append(response).append('"');
        if (useQop) h.append(", qop=auth, nc=").append(nc).append(", cnonce=\"").append(cnonce).append('"');
        if (p.get("opaque") != null) h.append(", opaque=\"").append(p.get("opaque")).append('"');
        return h.toString();
    }

    private static String md5(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
