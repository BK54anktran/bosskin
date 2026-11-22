package com.bosskin.service.timeclock;

import com.bosskin.dto.timeclock.TimeclockMapping;
import com.bosskin.service.timeclock.TimeclockMappingParser.Row;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import com.bosskin.service.timeclock.TimeclockGenericService;
import com.bosskin.service.timeclock.TimeclockMappingParser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phần mở rộng của cách đọc dữ liệu (bộ lọc bản ghi, trường mã dự phòng, chuẩn hoá mã) — dùng chung cho máy đẩy / gọi / file; hàm thuần. */
class TimeclockMappingExtrasTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private static TimeclockMapping.Filter filter(String field, String op, String value, String... values) {
        TimeclockMapping.Filter f = new TimeclockMapping.Filter();
        f.setField(field); f.setOp(op); f.setValue(value);
        if (values.length > 0) f.setValues(List.of(values));
        return f;
    }

    private static TimeclockMapping json(java.util.function.Consumer<TimeclockMapping> tweak) {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("JSON"); x.setRecordsPath("data"); x.setCodeField("uid"); x.setTimeField("t"); x.setTimeFormat("ISO");
        tweak.accept(x);
        return TimeclockMappingParser.normalize(x);
    }

    private static List<Row> parse(TimeclockMapping m, String body) {
        return TimeclockMappingParser.parse(m, body, null, VN, 100);
    }

    private static final String BODY = "{\"data\":["
        + "{\"uid\":\"00012\",\"t\":\"2026-11-02T07:58:03+07:00\",\"type\":\"IN\",\"dev\":\"A\"},"
        + "{\"uid\":\"00012\",\"t\":\"2026-11-02T12:00:00+07:00\",\"type\":\"HEARTBEAT\",\"dev\":\"A\"},"
        + "{\"uid\":\"\",\"alt\":\"77\",\"t\":\"2026-11-02T17:05:00+07:00\",\"type\":\"OUT\",\"dev\":\"B\"}]}";

    @Test
    @DisplayName("Không khai báo phần mở rộng: đọc y như trước (mọi bản ghi, mã giữ nguyên)")
    void defaultsUnchanged() {
        List<Row> rows = parse(json(x -> {}), BODY);
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).code()).isEqualTo("00012");
        assertThat(rows.get(2).valid()).as("thiếu mã, không có trường dự phòng").isFalse();
    }

    @Test
    @DisplayName("Bộ lọc IN / NE / EXISTS: bản ghi không thoả bị bỏ qua, KHÔNG tính là dòng lỗi")
    void filtersJson() {
        List<Row> rows = parse(json(x -> x.setFilters(List.of(filter("type", "IN", null, "in", "out")))), BODY);
        assertThat(rows).extracting(Row::code).containsExactly("00012", null);
        assertThat(rows).as("HEARTBEAT bị lọc nên không còn trong danh sách").hasSize(2);

        List<Row> ne = parse(json(x -> x.setFilters(List.of(filter("type", "NE", "heartbeat")))), BODY);
        assertThat(ne).hasSize(2);

        List<Row> both = parse(json(x -> x.setFilters(List.of(filter("dev", "EQ", "a"), filter("type", "EXISTS", null)))), BODY);
        assertThat(both).hasSize(2);
        assertThat(parse(json(x -> x.setFilters(List.of(filter("dev", "NOT_EXISTS", null)))), BODY)).isEmpty();
    }

    @Test
    @DisplayName("Trường mã dự phòng, bỏ số 0 đầu, tiền tố / hậu tố")
    void codeTransforms() {
        TimeclockMapping mp = json(x -> { x.setCodeFallbackFields(List.of("alt")); x.setCodeStripLeadingZeros(true); x.setCodePrefix("NV"); x.setCodeSuffix("x"); });
        List<Row> rows = parse(mp, BODY);
        assertThat(rows.get(0).code()).isEqualTo("NV12x");
        assertThat(rows.get(2).code()).as("dùng trường dự phòng khi mã chính trống").isEqualTo("NV77x");
        assertThat(rows.get(2).valid()).isTrue();
        TimeclockMapping zero = json(x -> x.setCodeStripLeadingZeros(true));
        assertThat(parse(zero, "{\"data\":[{\"uid\":\"000\",\"t\":\"2026-11-02T07:00:00+07:00\"}]}").get(0).code()).as("giữ lại một chữ số").isEqualTo("0");
    }

    @Test
    @DisplayName("CSV có tiêu đề và CSV không tiêu đề (cột số): bộ lọc + mã dự phòng")
    void csv() {
        TimeclockMapping mp = new TimeclockMapping();
        mp.setFormat("CSV"); mp.setCodeField("code"); mp.setTimeField("time"); mp.setTimeFormat("ISO"); mp.setDelimiter(",");
        mp.setFilters(List.of(filter("kind", "EQ", "punch")));
        mp.setCodeFallbackFields(List.of("badge"));
        TimeclockMapping n = TimeclockMappingParser.normalize(mp);
        String csv = "code,badge,time,kind\n1001,,2026-11-02 07:58:03,punch\n,1002,2026-11-02 08:00:00,punch\n1003,,2026-11-02 09:00:00,door\n";
        List<Row> rows = parse(n, csv);
        assertThat(rows).extracting(Row::code).containsExactly("1001", "1002");

        TimeclockMapping idx = new TimeclockMapping();
        idx.setFormat("CSV"); idx.setHasHeader(false); idx.setDelimiter(","); idx.setCodeField("1"); idx.setTimeField("2"); idx.setTimeFormat("ISO");
        idx.setFilters(List.of(filter("3", "NE", "X")));
        List<Row> noHeader = parse(TimeclockMappingParser.normalize(idx), "5,2026-11-02 07:00:00,A\n6,2026-11-02 08:00:00,X\n");
        assertThat(noHeader).extracting(Row::code).containsExactly("5");
    }

    @Test
    @DisplayName("QUERY (máy đẩy qua tham số URL): bộ lọc đọc đúng tham số; không thoả = danh sách rỗng")
    void query() {
        TimeclockMapping mp = new TimeclockMapping();
        mp.setFormat("QUERY"); mp.setCodeField("pin"); mp.setTimeField("ts"); mp.setTimeFormat("ISO");
        mp.setFilters(List.of(filter("event", "EQ", "checkin")));
        TimeclockMapping n = TimeclockMappingParser.normalize(mp);
        assertThat(TimeclockMappingParser.parse(n, null, Map.of("pin", "9", "ts", "2026-11-02T07:00:00", "event", "CheckIn"), VN, 10)).hasSize(1);
        assertThat(TimeclockMappingParser.parse(n, null, Map.of("pin", "9", "ts", "2026-11-02T07:00:00", "event", "door"), VN, 10)).isEmpty();
    }

    @Test
    @DisplayName("Kiểm tra cấu hình: giới hạn số bộ lọc, toán tử lạ, giá trị trống, tiền tố sai, cột số khi CSV không tiêu đề")
    void validation() {
        assertThatThrownBy(() -> json(x -> x.setFilters(List.of(filter("a", "LIKE", "x")))))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("filters.op");
        assertThatThrownBy(() -> json(x -> x.setFilters(List.of(filter("a", "EQ", " ")))))
            .hasMessageContaining("filters.value");
        assertThatThrownBy(() -> json(x -> x.setFilters(List.of(filter("a", "IN", null)))))
            .hasMessageContaining("filters.values");
        List<TimeclockMapping.Filter> six = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) six.add(filter("f" + i, "EXISTS", null));
        assertThatThrownBy(() -> json(x -> x.setFilters(six))).hasMessageContaining("filters");
        assertThatThrownBy(() -> json(x -> x.setCodePrefix("bad prefix!"))).hasMessageContaining("codePrefix");
        assertThatThrownBy(() -> json(x -> x.setCodeFallbackFields(List.of("a", "b", "c", "d")))).hasMessageContaining("codeFallbackFields");

        TimeclockMapping idx = new TimeclockMapping();
        idx.setFormat("CSV"); idx.setHasHeader(false); idx.setCodeField("1"); idx.setTimeField("2");
        idx.setFilters(List.of(filter("kind", "EQ", "x")));
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(idx)).hasMessageContaining("column_index");
    }

    @Test
    @DisplayName("Phần mở rộng được GIỮ khi chuẩn hoá (không rơi mất khi lưu) và ghi đọc lại qua JSON")
    void survivesNormalizeAndSerialization() {
        TimeclockMapping mp = json(x -> { x.setFilters(List.of(filter("type", "IN", null, "IN", "OUT"))); x.setCodeStripLeadingZeros(true); x.setCodePrefix("NV"); });
        TimeclockMapping back = TimeclockGenericService.readMapping(TimeclockGenericService.writeMapping(mp));
        assertThat(back.getFilters()).hasSize(1);
        assertThat(back.getFilters().get(0).getValues()).containsExactly("IN", "OUT");
        assertThat(back.getCodeStripLeadingZeros()).isTrue();
        assertThat(back.getCodePrefix()).isEqualTo("NV");
    }

    // ─── Trường đọc từ header của yêu cầu (máy đẩy lên) ───────────────

    private static List<Row> parseH(TimeclockMapping m, String body, Map<String, String> params, Map<String, String> headers) {
        return TimeclockMappingParser.parse(m, body, params, headers, VN, 100);
    }

    @Test
    @DisplayName("header:Tên — mã / giờ / bộ lọc lấy từ header của yêu cầu (tên header không phân biệt hoa thường); không có header thì trường đó trống")
    void headerFields() {
        TimeclockMapping mp = json(x -> {
            x.setRecordsPath("data");
            x.setCodeField("header:X-Badge");
            x.setTimeField("t");
            x.setFilters(List.of(filter("header:X-Event", "EQ", "punch")));
        });
        String body = "{\"data\":[{\"t\":\"2026-11-02T07:58:03+07:00\"},{\"t\":\"2026-11-02T12:00:00+07:00\"}]}";
        List<Row> rows = parseH(mp, body, null, Map.of("x-badge", "1001", "X-EVENT", "Punch"));
        assertThat(rows).extracting(Row::code).containsExactly("1001", "1001");
        assertThat(parseH(mp, body, null, Map.of("x-badge", "1001", "x-event", "door"))).as("bộ lọc theo header").isEmpty();
        assertThat(parse(mp, body)).as("không có header (file, gọi vào máy): bộ lọc EQ không thoả").isEmpty();
        TimeclockMapping noFilter = json(x -> { x.setRecordsPath("data"); x.setCodeField("header:X-Badge"); x.setTimeField("t"); });
        List<Row> none = parseH(noFilter, body, null, Map.of());
        assertThat(none).hasSize(2);
        assertThat(none.get(0).valid()).as("thiếu mã vì không có header").isFalse();
    }

    @Test
    @DisplayName("header:Tên với CSV (có / không tiêu đề) và QUERY; kiểm tra tên header")
    void headerFieldsCsvQuery() {
        TimeclockMapping csv = new TimeclockMapping();
        csv.setFormat("CSV"); csv.setHasHeader(false); csv.setDelimiter(","); csv.setCodeField("header:X-Badge"); csv.setTimeField("1"); csv.setTimeFormat("ISO");
        List<Row> rows = parseH(TimeclockMappingParser.normalize(csv), "2026-11-02 07:00:00\n2026-11-02 08:00:00\n", null, Map.of("X-Badge", "77"));
        assertThat(rows).extracting(Row::code).containsExactly("77", "77");
        TimeclockMapping csvHead = new TimeclockMapping();
        csvHead.setFormat("CSV"); csvHead.setDelimiter(","); csvHead.setCodeField("header:X-Badge"); csvHead.setTimeField("time"); csvHead.setTimeFormat("ISO");
        assertThat(parseH(TimeclockMappingParser.normalize(csvHead), "time\n2026-11-02 07:00:00\n", null, Map.of("X-Badge", "5"))).hasSize(1);

        TimeclockMapping q = new TimeclockMapping();
        q.setFormat("QUERY"); q.setCodeField("header:X-Badge"); q.setTimeField("ts"); q.setTimeFormat("ISO");
        assertThat(parseH(TimeclockMappingParser.normalize(q), null, Map.of("ts", "2026-11-02T07:00:00"), Map.of("X-Badge", "9"))).extracting(Row::code).containsExactly("9");

        assertThatThrownBy(() -> json(x -> x.setCodeField("header:bad name!"))).hasMessageContaining("codeField");
        assertThatThrownBy(() -> json(x -> x.setCodeField("header:"))).hasMessageContaining("codeField");
    }
}
