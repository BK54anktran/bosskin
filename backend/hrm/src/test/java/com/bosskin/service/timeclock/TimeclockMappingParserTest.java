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
import com.bosskin.service.timeclock.TimeclockMappingParser;
import com.bosskin.service.timeclock.TimeclockPresets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Đọc dữ liệu máy chấm công loại chung theo cấu hình (V60) — hàm thuần, không cần CSDL. */
class TimeclockMappingParserTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private static TimeclockMapping m(String format, String code, String time, String tf) {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat(format); x.setCodeField(code); x.setTimeField(time); x.setTimeFormat(tf);
        return TimeclockMappingParser.normalize(x);
    }

    private static List<Row> parse(TimeclockMapping mp, String body) {
        return TimeclockMappingParser.parse(mp, body, null, VN, 100);
    }

    @Test
    @DisplayName("Mẫu có sẵn ZK ATTLOG: tab / khoảng trắng, ngày và giờ hai cột")
    void zkAttlogPreset() {
        TimeclockMapping mp = TimeclockPresets.all().stream().filter(p -> p.getId().equals("ZK_ATTLOG")).findFirst().orElseThrow().getMapping();
        List<Row> rows = parse(mp, "1001\t2026-11-02 07:58:03\t0\t1\t0\n1002 2026-11-02 08:01:00 0 1\n\n");
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).code()).isEqualTo("1001");
        assertThat(rows.get(0).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 7, 58, 3));
        assertThat(rows.get(1).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 8, 1));
    }

    @Test
    @DisplayName("CSV có tiêu đề, dấu ngoặc kép, BOM; mẫu giờ dd/MM/yyyy")
    void csvWithHeader() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("CSV"); x.setCodeField("Mã"); x.setTimeField("Thời gian"); x.setTimeFormat("dd/MM/yyyy HH:mm:ss");
        TimeclockMapping mp = TimeclockMappingParser.normalize(x);
        List<Row> rows = parse(mp, "﻿Mã,\"Tên, đệm\",Thời gian\n1001,\"A, B\",02/11/2026 07:58:03\nX 1,C,02/11/2026 08:00:00\n1003,D,31/02/2026 08:00:00\n");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).valid()).isTrue();
        assertThat(rows.get(0).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 7, 58, 3));
        assertThat(rows.get(1).error()).isEqualTo("error.timeclock.row_invalid_code");
        assertThat(rows.get(2).error()).isEqualTo("error.timeclock.row_invalid_time");
    }

    @Test
    @DisplayName("CSV: thiếu cột trong tiêu đề → 400")
    void csvColumnMissing() {
        TimeclockMapping mp = m("CSV", "nope", "time", "ISO");
        assertThatThrownBy(() -> parse(mp, "code,time\n1,2026-11-02 08:00:00\n"))
            .isInstanceOf(ResponseStatusException.class).hasMessageContaining("error.timeclock.column_not_found");
    }

    @Test
    @DisplayName("JSON: đường dẫn tới mảng, mã là số, giờ ISO có múi giờ UTC → đổi về giờ công ty")
    void jsonHikvisionLike() {
        TimeclockMapping mp = TimeclockPresets.all().stream().filter(p -> p.getId().equals("HIKVISION_EVENT")).findFirst().orElseThrow().getMapping();
        String body = "{\"AcsEvent\":{\"InfoList\":[{\"employeeNoString\":\"1001\",\"time\":\"2026-11-02T07:58:03+07:00\"},"
            + "{\"employeeNoString\":\"1002\",\"time\":\"2026-11-02T01:00:00Z\"},{\"time\":\"2026-11-02T01:00:00Z\"}]}}";
        List<Row> rows = parse(mp, body);
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 7, 58, 3));
        assertThat(rows.get(1).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 8, 0));
        assertThat(rows.get(2).error()).isEqualTo("error.timeclock.row_missing_field");
    }

    @Test
    @DisplayName("JSON: gốc là mảng hoặc một bản ghi; mã dạng số; JSON sai cú pháp → 400")
    void jsonRootShapes() {
        TimeclockMapping mp = m("JSON", "uid", "ts", "EPOCH_S");
        assertThat(parse(mp, "[{\"uid\":1001,\"ts\":1793581083},{\"uid\":1002,\"ts\":\"1793581100\"}]")).allMatch(Row::valid);
        assertThat(parse(mp, "{\"uid\":7,\"ts\":1793581083}")).singleElement().satisfies(r -> {
            assertThat(r.valid()).isTrue();
            assertThat(r.at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 7, 58, 3));
        });
        assertThatThrownBy(() -> parse(mp, "{oops")).isInstanceOf(ResponseStatusException.class).hasMessageContaining("error.timeclock.body_invalid");
    }

    @Test
    @DisplayName("Giờ không mang múi giờ + timeZone UTC → đổi sang giờ công ty (+7)")
    void sourceZoneConverted() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("JSON"); x.setCodeField("c"); x.setTimeField("t"); x.setTimeFormat("ISO"); x.setTimeZone("UTC");
        TimeclockMapping mp = TimeclockMappingParser.normalize(x);
        assertThat(parse(mp, "{\"c\":\"5\",\"t\":\"2026-11-02 01:00:00\"}").get(0).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 8, 0));
    }

    @Test
    @DisplayName("QUERY: tham số URL; không có tham số → dòng lỗi thiếu trường")
    void queryParams() {
        TimeclockMapping mp = m("QUERY", "code", "time", "ISO");
        List<Row> rows = TimeclockMappingParser.parse(mp, "", Map.of("code", "1001", "TIME", "2026-11-02T07:58:00"), VN, 10);
        assertThat(rows).singleElement().satisfies(r -> assertThat(r.at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 7, 58)));
        assertThat(TimeclockMappingParser.parse(mp, "", Map.of(), VN, 10).get(0).error()).isEqualTo("error.timeclock.row_missing_field");
    }

    @Test
    @DisplayName("Mọi mẫu có sẵn đều hợp lệ và ghi rõ chưa kiểm chứng")
    void presetsAreValid() {
        assertThat(TimeclockPresets.all()).isNotEmpty().allSatisfy(p -> {
            assertThat(p.isVerified()).isFalse();
            TimeclockMappingParser.normalize(p.getMapping());
        });
    }

    @Test
    @DisplayName("Cấu hình sai bị từ chối: định dạng lạ, mẫu giờ hỏng, múi giờ lạ, cột không phải số khi không có tiêu đề")
    void invalidMappings() {
        TimeclockMapping bad = new TimeclockMapping();
        bad.setFormat("YAML"); bad.setCodeField("a"); bad.setTimeField("b");
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(bad)).hasMessageContaining("mapping_invalid|format");
        assertThatThrownBy(() -> m("JSON", "a", "b", "yyyy-QQQQQQ-zz-bogus{")).hasMessageContaining("mapping_invalid|timeFormat");
        TimeclockMapping tz = new TimeclockMapping();
        tz.setFormat("JSON"); tz.setCodeField("a"); tz.setTimeField("b"); tz.setTimeZone("Mars/Base");
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(tz)).hasMessageContaining("mapping_invalid|timeZone");
        TimeclockMapping idx = new TimeclockMapping();
        idx.setFormat("CSV"); idx.setHasHeader(false); idx.setCodeField("ma"); idx.setTimeField("2");
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(idx)).hasMessageContaining("mapping_invalid|column_index");
    }

    @Test
    @DisplayName("Giới hạn số dòng; năm ngoài 2000–2100 là lỗi (đồng hồ máy hỏng)")
    void limits() {
        TimeclockMapping mp = m("CSV", "1", "2", "ISO");
        TimeclockMapping noHeader = new TimeclockMapping();
        noHeader.setFormat("CSV"); noHeader.setHasHeader(false); noHeader.setCodeField("1"); noHeader.setTimeField("2");
        TimeclockMapping nh = TimeclockMappingParser.normalize(noHeader);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 50; i++) sb.append("1001,2026-11-02T07:58:00\n");
        assertThat(TimeclockMappingParser.parse(nh, sb.toString(), null, VN, 10)).hasSize(10);
        assertThat(TimeclockMappingParser.parse(nh, "1001,1970-01-01T00:00:00\n", null, VN, 10).get(0).error())
            .isEqualTo("error.timeclock.row_invalid_time");
        assertThat(mp.getHasHeader()).isTrue();
    }

    // ── XML ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("XML: phần tử lặp, thuộc tính @tên, phần tử con lồng nhau, bỏ qua chú thích; bộ lọc và ghép ngày + giờ dùng chung với JSON")
    void xmlRecords() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("XML"); x.setRecordsPath("Events.Event"); x.setCodeField("@pin"); x.setTimeField("Time"); x.setTimeFormat("yyyy-MM-dd HH:mm:ss");
        TimeclockMapping.Filter f = new TimeclockMapping.Filter(); f.setField("Type"); f.setOp("EQ"); f.setValue("IN"); x.setFilters(List.of(f));
        TimeclockMapping mp = TimeclockMappingParser.normalize(x);
        String xml = "<?xml version=\"1.0\"?><!-- chú thích --><Events><Event pin=\"1001\"><Time>2026-11-02 07:58:03</Time><Type>IN</Type></Event>"
            + "<Event pin=\"1002\"><Time>2026-11-02 08:01:00</Time><Type>OUT</Type></Event><Event pin=\"1003\"><Time>2026-11-02 08:05:09</Time><Type>IN</Type></Event></Events>";
        List<Row> rows = parse(mp, xml);
        assertThat(rows).extracting(Row::code).containsExactly("1001", "1003");
        assertThat(rows.get(0).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 7, 58, 3));

        // một bản ghi duy nhất (không lặp) vẫn đọc được; phần tử vừa có thuộc tính vừa có chữ → #text
        TimeclockMapping one = new TimeclockMapping();
        one.setFormat("XML"); one.setRecordsPath("Punch"); one.setCodeField("User.@id"); one.setTimeField("At.#text"); one.setTimeFormat("ISO");
        List<Row> r1 = parse(TimeclockMappingParser.normalize(one), "<Punch><User id=\"77\"/><At zone=\"x\">2026-11-02T09:00:00</At></Punch>");
        assertThat(r1).hasSize(1);
        assertThat(r1.get(0).code()).isEqualTo("77");
        assertThat(r1.get(0).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 9, 0));

        // thiếu đường dẫn bản ghi → báo lỗi dòng, không ném
        TimeclockMapping miss = new TimeclockMapping();
        miss.setFormat("XML"); miss.setRecordsPath("Nope.Event"); miss.setCodeField("a"); miss.setTimeField("b");
        assertThat(parse(TimeclockMappingParser.normalize(miss), xml).get(0).error()).contains("records_not_found");
    }

    @Test
    @DisplayName("XML an toàn: DOCTYPE / thực thể (XXE, billion laughs), XML sai cú pháp, quá sâu bị từ chối; nội dung file hệ thống không lọt ra")
    void xmlIsSafe() {
        TimeclockMapping mp = TimeclockMappingParser.normalize(xmlMapping());
        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE r [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><Events><Event pin=\"&e;\"><Time>2026-11-02 07:58:03</Time></Event></Events>";
        assertThatThrownBy(() -> parse(mp, xxe)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("body_invalid").satisfies(e -> assertThat(e.getMessage()).doesNotContain("root:"));
        String laughs = "<?xml version=\"1.0\"?><!DOCTYPE l [<!ENTITY a \"aaaaaaaaaa\"><!ENTITY b \"&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;\">]><Events><Event pin=\"&b;\"/></Events>";
        assertThatThrownBy(() -> parse(mp, laughs)).hasMessageContaining("body_invalid");
        assertThatThrownBy(() -> parse(mp, "<Events><Event>")).hasMessageContaining("body_invalid");
        assertThatThrownBy(() -> parse(mp, "")).hasMessageContaining("body_invalid");
        StringBuilder deep = new StringBuilder();
        for (int i = 0; i < 60; i++) deep.append("<a>");
        assertThatThrownBy(() -> parse(mp, deep.toString())).hasMessageContaining("body_invalid");
    }

    @Test
    @DisplayName("XML: thực thể có sẵn (&amp; &lt; &#38;) trong thuộc tính và nội dung vẫn đọc được; thực thể tự khai báo vẫn bị từ chối")
    void xmlStandardEntities() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("XML"); x.setRecordsPath("Events.Event"); x.setCodeField("@pin"); x.setTimeField("Time"); x.setTimeFormat("yyyy-MM-dd HH:mm:ss");
        TimeclockMapping.Filter f = new TimeclockMapping.Filter(); f.setField("Name"); f.setOp("EQ"); f.setValue("A & B <ok>"); x.setFilters(List.of(f));
        List<Row> rows = parse(TimeclockMappingParser.normalize(x),
            "<Events><Event pin=\"1&amp;2\"><Time>2026-11-02 07:58:03</Time><Name>A &amp; B &lt;ok&gt;</Name></Event>"
            + "<Event pin=\"3&#38;4\"><Time>2026-11-02 08:00:00</Time><Name>Khác</Name></Event></Events>");
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).raw()).isNotNull();
    }

    @Test
    @DisplayName("Giờ ISO đúng như ví dụ trong tài liệu Suprema (hai chữ số lẻ giây, hậu tố Z = UTC) đổi đúng về giờ công ty; `server_datetime` không dùng")
    void supremaDatetimeFormat() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("JSON"); x.setRecordsPath("EventCollection.rows"); x.setCodeField("user_id.user_id"); x.setTimeField("datetime"); x.setTimeFormat("ISO");
        List<Row> rows = parse(TimeclockMappingParser.normalize(x), "{\"EventCollection\":{\"rows\":[{\"id\":\"133\",\"server_datetime\":\"2021-08-02T13:08:27.00Z\","
            + "\"datetime\":\"2021-08-02T04:08:30.00Z\",\"user_id\":{\"user_id\":\"1001\",\"name\":\"A\"}},"
            + "{\"id\":\"134\",\"datetime\":\"2021-08-02T04:09:00.000Z\",\"user_id\":{\"photo_exists\":\"false\"}}]}}");
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).valid()).isTrue();
        assertThat(rows.get(0).at()).as("04:08:30 UTC = 11:08:30 giờ Việt Nam").isEqualTo(LocalDateTime.of(2021, 8, 2, 11, 8, 30));
        assertThat(rows.get(1).valid()).as("sự kiện không gắn người dùng").isFalse();
        assertThat(rows.get(1).at()).as("vẫn mang giờ để mốc đồng bộ nhích theo").isEqualTo(LocalDateTime.of(2021, 8, 2, 11, 9, 0));
    }

    private static TimeclockMapping xmlMapping() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("XML"); x.setRecordsPath("Events.Event"); x.setCodeField("@pin"); x.setTimeField("Time"); x.setTimeFormat("yyyy-MM-dd HH:mm:ss");
        return x;
    }

    // ── TEXT ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("TEXT cột cố định: khoảng ký tự a-b (từ 1); dòng ngắn thiếu cột báo lỗi dòng; khoảng sai bị từ chối")
    void textFixedWidth() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("TEXT"); x.setTextLayout("FIXED"); x.setCodeField("1-6"); x.setTimeField("8-26"); x.setTimeFormat("yyyy-MM-dd HH:mm:ss");
        TimeclockMapping mp = TimeclockMappingParser.normalize(x);
        List<Row> rows = parse(mp, "001001 2026-11-02 07:58:03 IN\n001002 2026-11-02 08:01:00 OUT\n\n0010\n");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).code()).isEqualTo("001001");
        assertThat(rows.get(1).at()).isEqualTo(LocalDateTime.of(2026, 11, 2, 8, 1));
        assertThat(rows.get(2).error()).contains("row_missing_field");
        x.setCodeField("0-3");
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(x)).hasMessageContaining("char_range");
        x.setCodeField("6-1");
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(x)).hasMessageContaining("char_range");
        x.setCodeField("abc");
        assertThatThrownBy(() -> TimeclockMappingParser.normalize(x)).hasMessageContaining("char_range");
    }

    @Test
    @DisplayName("TEXT khoá=giá trị: cặp ngăn bởi dấu / khoảng trắng, khoá không phân biệt hoa thường, cặp thiếu dấu = bị bỏ; bộ lọc và tiền tố mã dùng chung")
    void textKeyValue() {
        TimeclockMapping x = new TimeclockMapping();
        x.setFormat("TEXT"); x.setDelimiter(";"); x.setCodeField("PIN"); x.setTimeField("time"); x.setTimeFormat("EPOCH_S"); x.setCodePrefix("NV");
        TimeclockMapping.Filter f = new TimeclockMapping.Filter(); f.setField("state"); f.setOp("NE"); f.setValue("9"); x.setFilters(List.of(f));
        TimeclockMapping mp = TimeclockMappingParser.normalize(x);
        assertThat(mp.getTextLayout()).isEqualTo("KEYVALUE");
        List<Row> rows = parse(mp, "pin=1001;Time=1793581083;state=1;junk\nPIN=1002;time=1793581200;state=9\nPIN=1003;time=1793581300;state=0\n");
        assertThat(rows).extracting(Row::code).containsExactly("NV1001", "NV1003");

        TimeclockMapping ws = new TimeclockMapping();
        ws.setFormat("TEXT"); ws.setCodeField("uid"); ws.setTimeField("t"); ws.setTimeFormat("ISO");
        List<Row> w = parse(TimeclockMappingParser.normalize(ws), "uid=5  t=2026-11-02T07:00:00\tx=1\n");
        assertThat(w).hasSize(1);
        assertThat(w.get(0).code()).isEqualTo("5");
    }

}
