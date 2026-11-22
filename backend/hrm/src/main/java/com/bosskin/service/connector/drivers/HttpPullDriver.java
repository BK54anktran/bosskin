package com.bosskin.service.connector.drivers;

import com.bosskin.util.AppJson;
import com.bosskin.dto.timeclock.TimeclockPull;
import com.bosskin.service.timeclock.TimeclockPullService;
import com.bosskin.service.timeclock.TimeclockPunchService.Incoming;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.TimeclockDriver;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Driver HTTP / HTTPS (V61 → V62): server gọi một địa chỉ của máy / phần mềm hãng theo chu kỳ. Phần giao tiếp nằm ở {@link TimeclockPullService#fetch};
 * driver chỉ chuyển cấu hình và kết quả. Cấu hình lưu ở {@code pull_json} + {@code pull_secret} (lược đồ V61, không đổi).
 */
@Component
@RequiredArgsConstructor
public class HttpPullDriver implements TimeclockDriver {

    private static final ObjectMapper OM = AppJson.MAPPER;
    private final TimeclockPullService pull;

    @Override public String type() { return "HTTP_PULL"; }

    @Override public Mode mode() { return Mode.POLLING; }

    @Override public Set<String> secretKeys() { return Set.of("password"); }

    @Override
    public ObjectNode normalize(JsonNode config, Map<String, String> secrets) {
        TimeclockPull p = convert(config);
        return OM.valueToTree(TimeclockPullService.normalize(p));
    }

    @Override public int intervalSeconds(JsonNode config) {
        return config.path("intervalSeconds").asInt(TimeclockPullService.DEFAULT_INTERVAL);
    }

    @Override public int windowMinutes(JsonNode config) {
        return config.path("windowMinutes").asInt(TimeclockPullService.DEFAULT_WINDOW);
    }

    @Override
    public SyncResult poll(SyncContext ctx) {
        if (ctx.mapping() == null) throw new ConnectorException("config");
        var r = pull.fetch(convert(ctx.config()), ctx.mapping(), ctx.secrets().get("password"), ctx.zone(), ctx.from(), ctx.now(), ctx.deadlineNanos());
        return new SyncResult(r.punches(), r.truncated(), r.invalid(), r.lastAt());
    }

    @Override
    public TestResult test(TestContext ctx) {
        if (ctx.mapping() == null) return TestResult.failed("config");
        try {
            LocalDateTime now = LocalDateTime.now(ctx.zone());
            int window = windowMinutes(ctx.config());
            var r = pull.fetch(convert(ctx.config()), ctx.mapping(), ctx.secrets().get("password"), ctx.zone(), now.minusMinutes(window), now, ctx.deadlineNanos());
            List<PreviewRow> rows = r.punches().stream().limit(ctx.maxPreview()).map(i -> new PreviewRow(i.code(), i.at(), null)).toList();
            return new TestResult(true, null, rows, r.punches().size() + r.invalid(), r.truncated() ? "truncated" : null);
        } catch (ConnectorException e) {
            return TestResult.failed(e.code());
        }
    }

    private static TimeclockPull convert(JsonNode config) {
        try {
            return OM.treeToValue(config, TimeclockPull.class);
        } catch (JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.timeclock.pull_invalid|json");
        }
    }
}
