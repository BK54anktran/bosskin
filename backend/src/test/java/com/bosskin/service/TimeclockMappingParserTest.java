package com.bosskin.service;

import com.bosskin.dto.TimeclockMapping;
import com.bosskin.service.TimeclockMappingParser.Row;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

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
        bad.setFormat("XML"); bad.setCodeField("a"); bad.setTimeField("b");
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
}
