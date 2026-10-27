package com.bosskin.service;

import com.bosskin.core.SecretBox;
import com.bosskin.dto.TimeclockDTO;
import com.bosskin.dto.TimeclockMapping;
import com.bosskin.dto.TimeclockPull;
import com.bosskin.entity.TimeclockDevice;
import com.bosskin.entity.User;
import com.bosskin.repository.TimeclockDeviceRepository;
import com.bosskin.service.TimeclockAdmsService.DeviceRef;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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

    static final String SECRET_PURPOSE = "timeclock-pull";
    private static final ObjectMapper OM = new ObjectMapper();
    private static final Pattern HEADER_NAME = Pattern.compile("^[A-Za-z0-9-]{1,40}$");
    private static final Set<String> FORBIDDEN_HEADERS = Set.of("host", "authorization", "content-length", "connection",
        "transfer-encoding", "cookie", "proxy-authorization", "upgrade");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(from|to|fromEpoch|toEpoch|username|password|token|page|offset|pageSize)}");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId SYSTEM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final int DEFAULT_INTERVAL = 300;
    static final int DEFAULT_WINDOW = 1440;

    private final TimeclockDeviceRepository deviceRepo;
    private final TimeclockAdmsService adms;
    private final TimeclockGenericService generic;

    @Value("${app.jwt.secret:}")
    private String secret;
    @Value("${app.timeclock.pull.allow-private:false}")
    private boolean allowPrivate;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
        .followRedirects(HttpClient.Redirect.NEVER).build();

    // ── Cấu hình ───────────────────────────────────────────────────────

    public static TimeclockPull normalize(TimeclockPull in) {
        if (in == null) throw bad("missing");
        TimeclockPull p = new TimeclockPull();
        String url = in.getUrl() == null ? "" : in.getUrl().trim();
        if (url.isEmpty() || url.length() > 500) throw bad("url");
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
            if (lu.length() > 500) throw bad("loginUrl");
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

    private static ResponseStatusException bad(String why) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.pull_invalid|" + why);
    }

    public static String writePull(TimeclockPull p) {
        try {
            return OM.writeValueAsString(p);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static TimeclockPull readPull(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return OM.readValue(json, TimeclockPull.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    /** Gắn cấu hình đã kiểm tra + mật khẩu đã mã hoá vào máy. Mật khẩu trống khi sửa = giữ mật khẩu cũ. */
    public void apply(TimeclockDevice d, TimeclockPull in) {
        TimeclockPull p = normalize(in);
        if (p.getPassword() != null && !p.getPassword().isEmpty()) {
            if (p.getPassword().length() > 300) throw bad("password");
            d.setPullSecret(SecretBox.encrypt(p.getPassword(), secret, SECRET_PURPOSE));
        }
        if (!TimeclockPull.NONE.equals(p.getAuthType()) && d.getPullSecret() == null) throw bad("password");
        p.setPassword(null);
        d.setPullJson(writePull(p));
        d.setPullNextAt(sysNow().plusSeconds(p.getIntervalSeconds()));
    }

    // ── Gọi vào máy ────────────────────────────────────────────────────

    /** Gọi ngay (nút "Gọi thử"). Lỗi gọi → 502 {@code error.timeclock.pull_failed|<mã>}; kết quả cũng được ghi vào máy. */
    public TimeclockDTO.IngestResult pollNow(User user, Long deviceId) {
        TimeclockDevice d = deviceRepo.findByIdAndCompanyId(deviceId, user.getCompany().getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.timeclock.device_not_found"));
        if (!TimeclockDevice.VENDOR_HTTP_PULL.equals(d.getVendor())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.not_pull");
        }
        try {
            return poll(d);
        } catch (PullFailure f) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "error.timeclock.pull_failed|" + f.code);
        }
    }

    /** Việc nền: gọi các máy tới hạn. Mỗi máy được "chiếm" lượt bằng UPDATE có điều kiện (nhiều instance không gọi trùng). */
    public void pollDue() {
        pollDue(Runnable::run);
    }

    /** Như {@link #pollDue()} nhưng giao việc gọi từng máy cho {@code executor} (việc nền không giữ luồng lập lịch chung). */
    public void pollDue(java.util.concurrent.Executor executor) {
        LocalDateTime now = sysNow();
        for (Long id : deviceRepo.findDuePullIds(now)) {
            TimeclockDevice d = deviceRepo.findById(id).orElse(null);
            if (d == null) continue;
            TimeclockPull cfg = readPull(d.getPullJson());
            int interval = cfg == null || cfg.getIntervalSeconds() == null ? DEFAULT_INTERVAL : cfg.getIntervalSeconds();
            if (deviceRepo.claimPull(id, now, now.plusSeconds(interval)) != 1) continue;
            executor.execute(() -> {
                try {
                    poll(d);
                } catch (PullFailure f) {
                    log.debug("Gọi máy chấm công {} lỗi: {}", id, f.code);
                } catch (RuntimeException e) {
                    log.warn("Gọi máy chấm công {} lỗi bất ngờ", id, e);
                }
            });
        }
    }

    private static final class PullFailure extends RuntimeException {
        final String code;
        PullFailure(String code) { super(code, null, false, false); this.code = code; }
    }

    private TimeclockDTO.IngestResult poll(TimeclockDevice d) {
        LocalDateTime now = sysNow();
        try {
            Outcome o = doPoll(d);
            deviceRepo.recordPull(d.getId(), now, o.truncated() ? "truncated" : null, nextAt(d, now), o.cursor());
            return o.result();
        } catch (PullFailure f) {
            deviceRepo.recordPull(d.getId(), now, f.code, nextAt(d, now), null);
            throw f;
        }
    }

    /** {@code cursor}: mốc đã lấy tới (giờ địa phương công ty). {@code truncated}: chạm giới hạn trang / dòng / thời gian mà chưa hết dữ liệu. */
    private record Outcome(TimeclockDTO.IngestResult result, LocalDateTime cursor, boolean truncated) {}

    /** Hai lần gọi liên tiếp gối nhau chừng này: máy có thể đẩy trễ sự kiện vào danh sách sau khi xảy ra. */
    static final int OVERLAP_MINUTES = 30;
    /** Tổng thời gian tối đa của một lần gọi (nhiều trang); hết thì dừng và tính là bị cắt. */
    static final long BUDGET_SECONDS = 60;

    private static LocalDateTime nextAt(TimeclockDevice d, LocalDateTime now) {
        TimeclockPull cfg = readPull(d.getPullJson());
        return now.plusSeconds(cfg == null || cfg.getIntervalSeconds() == null ? DEFAULT_INTERVAL : cfg.getIntervalSeconds());
    }

    private Outcome doPoll(TimeclockDevice d) {
        DeviceRef ref = adms.refForId(d.getId(), null).orElseThrow(() -> new PullFailure("unavailable"));
        TimeclockPull cfg = readPull(d.getPullJson());
        TimeclockMapping mapping = TimeclockGenericService.readMapping(d.getMappingJson());
        if (cfg == null || mapping == null) throw new PullFailure("config");
        String password = d.getPullSecret() == null ? null : SecretBox.decrypt(d.getPullSecret(), secret, SECRET_PURPOSE);
        if (d.getPullSecret() != null && password == null) throw new PullFailure("secret");

        ZoneId zone = ref.zone();
        ZoneId phZone = cfg.getPlaceholderZone() == null || cfg.getPlaceholderZone().equals("COMPANY") ? zone : ZoneId.of(cfg.getPlaceholderZone());
        ZonedDateTime to = ZonedDateTime.now(phZone);
        // Lấy từ mốc đã lấy tới (gối OVERLAP_MINUTES), nhưng không xa hơn cửa sổ; chưa có mốc thì lấy cả cửa sổ
        int window = cfg.getWindowMinutes() == null ? DEFAULT_WINDOW : cfg.getWindowMinutes();
        LocalDateTime nowLocal = ZonedDateTime.now(zone).toLocalDateTime();
        LocalDateTime fromLocal = nowLocal.minusMinutes(window);
        if (d.getPullCursor() != null && d.getPullCursor().minusMinutes(OVERLAP_MINUTES).isAfter(fromLocal)) {
            fromLocal = d.getPullCursor().minusMinutes(OVERLAP_MINUTES);
        }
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
            vars.put("token", login(cfg, vars, password));
        }
        int pageSize = cfg.getPageSize() == null ? 0 : cfg.getPageSize();
        int maxPages = pageSize == 0 ? 1 : (cfg.getMaxPages() == null ? 10 : cfg.getMaxPages());
        List<TimeclockMappingParser.Row> rows = new java.util.ArrayList<>();
        long deadline = System.nanoTime() + BUDGET_SECONDS * 1_000_000_000L;
        boolean truncated = false;
        for (int page = 1; page <= maxPages; page++) {
            vars.put("page", String.valueOf(page));
            vars.put("offset", String.valueOf((page - 1) * Math.max(pageSize, 0)));
            vars.put("pageSize", String.valueOf(pageSize));
            URI uri = toUri(cfg.getUrl(), vars);
            checkAddress(uri);
            String method = cfg.getMethod() == null ? "GET" : cfg.getMethod();
            String body = cfg.getBody() == null ? null : substituteBody(cfg.getBody(), vars);
            String text = send(uri, method, cfg, body, vars, password, null).body();
            List<TimeclockMappingParser.Row> got;
            try {
                got = TimeclockMappingParser.parse(mapping, text, null, zone, MAX_ROWS_TOTAL);
            } catch (ResponseStatusException e) {
                throw new PullFailure("body_invalid");
            }
            rows.addAll(got);
            if (pageSize == 0 || got.size() < pageSize) {
                truncated = pageSize == 0 && got.size() >= MAX_ROWS_TOTAL;
                break;
            }
            // trang đầy: còn có thể còn dữ liệu — hết số trang / dòng / thời gian thì tính là bị cắt
            if (page == maxPages || rows.size() >= MAX_ROWS_TOTAL || System.nanoTime() > deadline) { truncated = true; break; }
        }
        TimeclockDTO.IngestResult result = generic.store(d.getId(), zone, rows);
        // Bị cắt: mốc chỉ tới lượt quẹt mới nhất đã đọc (lần sau lấy tiếp); không thì tới bây giờ
        LocalDateTime cursor = nowLocal;
        if (truncated) {
            cursor = rows.stream().filter(TimeclockMappingParser.Row::valid).map(TimeclockMappingParser.Row::at)
                .max(java.util.Comparator.naturalOrder()).orElse(fromLocal);
        }
        return new Outcome(result, cursor, truncated);
    }

    private static final int MAX_ROWS_TOTAL = 20_000;

    private static URI toUri(String template, Map<String, String> vars) {
        try {
            return new URI(substitute(template, vars, true));
        } catch (URISyntaxException e) {
            throw new PullFailure("url");
        }
    }

    /** Bước đăng nhập: lấy token từ JSON phản hồi hoặc header phản hồi. */
    private String login(TimeclockPull cfg, Map<String, String> vars, String password) {
        URI uri = toUri(cfg.getLoginUrl(), vars);
        checkAddress(uri);
        String method = cfg.getLoginMethod() == null ? "POST" : cfg.getLoginMethod();
        String body = cfg.getLoginBody() == null ? null : substituteBody(cfg.getLoginBody(), vars);
        TimeclockPull loginCfg = new TimeclockPull();
        loginCfg.setAuthType(TimeclockPull.NONE);
        Http r;
        try {
            r = send(uri, method, loginCfg, body, vars, password, null);
        } catch (PullFailure f) {
            throw new PullFailure("login_" + f.code);
        }
        String token = cfg.getTokenHeader() != null
            ? r.headers().firstValue(cfg.getTokenHeader()).orElse(null)
            : TimeclockMappingParser.jsonText(r.body(), cfg.getTokenPath());
        if (token == null || token.isBlank()) throw new PullFailure("login_token_missing");
        return token.trim();
    }

    private record Http(String body, java.net.http.HttpHeaders headers) {}

    private Http send(URI uri, String method, TimeclockPull cfg, String body, Map<String, String> vars, String password, String digestChallenge) {
        HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20));
        if (cfg.getHeaders() != null) cfg.getHeaders().forEach((k, v) -> b.header(k, substitute(v, vars, false)));
        String auth = cfg.getAuthType();
        if (TimeclockPull.BASIC.equals(auth)) {
            b.header("Authorization", "Basic " + Base64.getEncoder().encodeToString((cfg.getUsername() + ":" + password).getBytes(StandardCharsets.UTF_8)));
        } else if (TimeclockPull.BEARER.equals(auth)) {
            b.header("Authorization", "Bearer " + password);
        } else if (TimeclockPull.DIGEST.equals(auth) && digestChallenge != null) {
            String h = digestHeader(method, uri, cfg.getUsername(), password, digestChallenge);
            if (h == null) throw new PullFailure("digest_unsupported");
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
                if (status < 200 || status >= 300) throw new PullFailure("http_" + status);
                byte[] data = in.readNBytes(TimeclockMappingParser.MAX_BODY_BYTES + 1);
                if (data.length > TimeclockMappingParser.MAX_BODY_BYTES) throw new PullFailure("too_large");
                return new Http(new String(data, StandardCharsets.UTF_8), res.headers());
            }
        } catch (HttpTimeoutException e) {
            throw new PullFailure("timeout");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PullFailure("interrupted");
        } catch (IOException e) {
            throw new PullFailure("connect");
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

    /** Mọi địa chỉ của tên máy phải được phép (xem mô tả lớp). */
    private void checkAddress(URI uri) {
        try {
            for (InetAddress a : InetAddress.getAllByName(uri.getHost())) {
                if (!allowed(a)) throw new PullFailure("blocked_address");
            }
        } catch (UnknownHostException e) {
            throw new PullFailure("dns");
        }
    }

    public boolean allowed(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isMulticastAddress() || a.isLinkLocalAddress()) return false;
        byte[] b = a.getAddress();
        if (b.length == 4 && b[0] == 0) return false;
        boolean internal = a.isLoopbackAddress() || a.isSiteLocalAddress()
            || (b.length == 4 && (b[0] & 0xFF) == 100 && (b[1] & 0xC0) == 64)      // 100.64.0.0/10
            || (b.length == 16 && (b[0] & 0xFE) == 0xFC);                            // fc00::/7
        return !internal || allowPrivate;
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
