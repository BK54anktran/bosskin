package com.bosskin.it.timeclock;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Máy chấm công loại chung (V60): đẩy qua HTTP bằng mã bí mật, thử cấu hình, nhập file có xem trước. */
class TimeclockGenericTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final Map<String, Object> JSON_MAPPING = Map.of("format", "JSON", "recordsPath", "events",
        "codeField", "who", "timeField", "at", "timeFormat", "ISO");
    private static final Map<String, Object> CSV_MAPPING = Map.of("format", "CSV", "delimiter", ",", "hasHeader", true,
        "codeField", "Mã", "timeField", "Giờ", "timeFormat", "dd/MM/yyyy HH:mm:ss");

    @Autowired MockMvc mvc;
    @Autowired tools.jackson.databind.ObjectMapper json;
    @Autowired AttendanceRepository attendanceRepository;

    private record Setup(Fixture.TestCompany c, long deviceId, String token, Fixture.Emp emp) {}

    private Setup setup(Map<String, Object> mapping) {
        var c = fixture.standardCompany();
        JsonNode d = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "GENERIC", "name", "Cổng HTTP",
            "acceptFrom", "2026-01-01", "mapping", mapping)).expectOk().body();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(17, 10));
        return new Setup(c, d.get("id").asLong(), d.get("ingestToken").asString(), e);
    }

    private MockHttpServletResponse push(String path, String body, String... header) throws Exception {
        var req = post("/api/v1/public/timeclock/push" + path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (header.length == 2) req.header(header[0], header[1]);
        return mvc.perform(req).andReturn().getResponse();
    }

    private static String events(String... whoAt) {
        StringBuilder sb = new StringBuilder("{\"events\":[");
        for (int i = 0; i < whoAt.length; i += 2) {
            if (i > 0) sb.append(',');
            sb.append("{\"who\":\"").append(whoAt[i]).append("\",\"at\":\"").append(whoAt[i + 1]).append("\"}");
        }
        return sb.append("]}").toString();
    }

    @Test
    @DisplayName("Tạo máy loại chung: cần cấu hình; mã bí mật chỉ trả một lần, danh sách chỉ báo hasToken")
    void createAndToken() {
        var c = fixture.standardCompany();
        assertThat(api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "GENERIC", "name", "X")).status()).isEqualTo(400);
        assertThat(api.post(c.adminToken, "/api/v1/timeclock/devices",
            Map.of("vendor", "GENERIC", "name", "X", "mapping", Map.of("format", "JSON", "codeField", "a"))).raw()).contains("mapping_invalid");
        var created = api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "GENERIC", "name", "Cổng", "mapping", JSON_MAPPING)).expectOk();
        assertThat(created.text("ingestToken")).startsWith("tck_");
        JsonNode listed = api.get(c.adminToken, "/api/v1/timeclock/devices").expectOk().body().get(0);
        assertThat(listed.path("hasToken").asBoolean()).isTrue();
        assertThat(listed.path("ingestToken").isNull()).isTrue();
        assertThat(listed.path("mapping").path("timeFormat").asString()).isEqualTo("ISO");
        assertThat(api.post(c.adminToken, "/api/v1/timeclock/devices", Map.of("vendor", "ABC", "name", "Y")).raw()).contains("vendor_invalid");
    }

    @Test
    @DisplayName("Đẩy qua HTTP bằng mã trong địa chỉ: lượt quẹt vào công như chấm bằng app; gửi lại không tạo trùng")
    void pushAppliesToAttendance() throws Exception {
        var s = setup(JSON_MAPPING);
        String body = events("1001", "2026-11-02T07:58:03+07:00", "1001", "2026-11-02T10:05:00Z", "9999", "2026-11-02T08:00:00+07:00");
        MockHttpServletResponse r = push("/" + s.token(), body);
        assertThat(r.getStatus()).isEqualTo(200);
        JsonNode res = json.readTree(r.getContentAsString(StandardCharsets.UTF_8));
        assertThat(res.path("received").asInt()).isEqualTo(3);
        assertThat(res.path("applied").asInt()).isEqualTo(2);
        assertThat(res.path("unmapped").asInt()).isEqualTo(1);
        List<Attendance> rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCheckIn()).isEqualTo(MON.atTime(7, 58, 3));
        assertThat(rows.get(0).getCheckOut()).isEqualTo(MON.atTime(17, 5));
        JsonNode again = json.readTree(push("/" + s.token(), body).getContentAsString(StandardCharsets.UTF_8));
        assertThat(again.path("existing").asInt()).isEqualTo(3);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
    }

    @Test
    @DisplayName("Mã bí mật: sai → 401; qua header X-Timeclock-Token / Bearer được; tạo lại mã → mã cũ hết hiệu lực; máy tắt → 401")
    void tokenSecurity() throws Exception {
        var s = setup(JSON_MAPPING);
        String body = events("1001", "2026-11-02T07:58:03+07:00");
        assertThat(push("/tck_sai", body).getStatus()).isEqualTo(401);
        assertThat(push("", body).getStatus()).isEqualTo(401);
        assertThat(push("", body, "X-Timeclock-Token", s.token()).getStatus()).isEqualTo(200);
        assertThat(push("", body, "Authorization", "Bearer " + s.token()).getStatus()).isEqualTo(200);

        String fresh = api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/regenerate-token", Map.of())
            .expectOk().text("ingestToken");
        assertThat(fresh).isNotEqualTo(s.token());
        assertThat(push("/" + s.token(), body).getStatus()).isEqualTo(401);
        assertThat(push("/" + fresh, body).getStatus()).isEqualTo(200);

        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Cổng HTTP", "active", false)).expectOk();
        assertThat(push("/" + fresh, body).getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("Thân sai: JSON hỏng → 400; thân quá lớn → 413; máy ZK không dùng được cổng này, máy chung không dùng được /iclock")
    void badBodies() throws Exception {
        var s = setup(JSON_MAPPING);
        assertThat(push("/" + s.token(), "{oops").getStatus()).isEqualTo(400);
        assertThat(push("/" + s.token(), "x".repeat(1_048_577)).getStatus()).isEqualTo(413);
        var zk = api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", "ZKSN" + System.nanoTime(), "name", "ZK")).expectOk();
        assertThat(zk.text("ingestToken")).isNull();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + zk.id() + "/regenerate-token", Map.of()).raw()).contains("not_generic");
    }

    @Test
    @DisplayName("Thử cấu hình trên dữ liệu mẫu: trả từng dòng đọc được / lỗi, không ghi lượt quẹt nào")
    void mappingTestWritesNothing() {
        var s = setup(JSON_MAPPING);
        JsonNode r = api.post(s.c().adminToken, "/api/v1/timeclock/mapping/test", Map.of("mapping", JSON_MAPPING,
            "sample", events("1001", "2026-11-02T07:58:03+07:00", "ab cd", "2026-11-02T08:00:00+07:00"))).expectOk().body();
        assertThat(r.path("total").asInt()).isEqualTo(2);
        assertThat(r.path("valid").asInt()).isEqualTo(1);
        assertThat(r.path("rows").get(0).path("at").asString()).startsWith("2026-11-02T07:58:03");
        assertThat(r.path("rows").get(1).path("error").asString()).isEqualTo("error.timeclock.row_invalid_code");
        assertThat(api.get(s.c().adminToken, "/api/v1/timeclock/punches?from=2026-11-01&to=2026-11-30").expectOk().body().path("content")).isEmpty();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/mapping/test", Map.of("mapping", Map.of("format", "XML"), "sample", "x")).raw())
            .contains("mapping_invalid");
        JsonNode presets = api.get(s.c().adminToken, "/api/v1/timeclock/mapping/presets").expectOk().body();
        assertThat(presets.size()).isGreaterThan(3);
        assertThat(presets.findValuesAsString("verified")).containsOnly("false");
    }

    @Test
    @DisplayName("Nhập file CSV: xem trước đếm mới / chưa gán mã / lỗi → nhập → nhập lại là 'đã có'")
    void importCsv() {
        var s = setup(CSV_MAPPING);
        String csv = "Mã,Tên,Giờ\n1001,A,02/11/2026 07:58:03\n1001,A,02/11/2026 17:05:00\n7777,B,02/11/2026 08:00:00\n1001,A,không phải giờ\n";
        String base = "/api/v1/timeclock/devices/" + s.deviceId();
        JsonNode pv = api.uploadWith(s.c().adminToken, base + "/preview-import", "cong.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8), Map.of())
            .expectOk().body();
        assertThat(pv.path("total").asInt()).isEqualTo(4);
        assertThat(pv.path("newCount").asInt()).isEqualTo(2);
        assertThat(pv.path("unmapped").asInt()).isEqualTo(1);
        assertThat(pv.path("invalid").asInt()).isEqualTo(1);
        assertThat(pv.path("unmappedCodes").get(0).path("code").asString()).isEqualTo("7777");
        assertThat(api.get(s.c().adminToken, "/api/v1/timeclock/punches?from=2026-11-01&to=2026-11-30").expectOk().body().path("content")).isEmpty();

        JsonNode done = api.uploadWith(s.c().adminToken, base + "/import", "cong.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8), Map.of())
            .expectOk().body();
        assertThat(done.path("applied").asInt()).isEqualTo(2);
        assertThat(done.path("unmapped").asInt()).isEqualTo(1);
        assertThat(done.path("invalid").asInt()).isEqualTo(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);

        JsonNode again = api.uploadWith(s.c().adminToken, base + "/preview-import", "cong.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8), Map.of())
            .expectOk().body();
        assertThat(again.path("existing").asInt()).isEqualTo(3);
        assertThat(again.path("newCount").asInt()).isZero();
    }

    @Test
    @DisplayName("Nhập file Excel (.xlsx): đọc sheet đầu như CSV, ô giờ đọc đúng như hiển thị; mapping gửi kèm ghi đè mapping của máy")
    void importXlsx() throws Exception {
        var s = setup(JSON_MAPPING);   // mapping của máy là JSON, file Excel đi kèm mapping CSV riêng
        byte[] xlsx;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sh = wb.createSheet("Data");
            var h = sh.createRow(0);
            h.createCell(0).setCellValue("Mã");
            h.createCell(1).setCellValue("Giờ");
            var r1 = sh.createRow(1);
            r1.createCell(0).setCellValue(1001);
            r1.createCell(1).setCellValue("02/11/2026 07:58:03");
            wb.write(out);
            xlsx = out.toByteArray();
        }
        String mapping = json.writeValueAsString(CSV_MAPPING);
        JsonNode done = api.uploadWith(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/import", "cong.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx, Map.of("mapping", mapping)).expectOk().body();
        assertThat(done.path("applied").asInt()).isEqualTo(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).get(0).getCheckIn()).isEqualTo(MON.atTime(7, 58, 3));
        // Không gửi mapping và máy là JSON: file Excel không dùng được
        assertThat(api.uploadWith(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/import", "cong.xlsx",
            "application/octet-stream", xlsx, Map.of()).status()).isEqualTo(400);
        // File hỏng
        assertThat(api.uploadWith(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/import", "x.xlsx",
            "application/octet-stream", "không phải excel".getBytes(StandardCharsets.UTF_8), Map.of("mapping", mapping)).raw()).contains("file_invalid");
    }

    @Test
    @DisplayName("Lượt trước ngày bắt đầu nhận bị từ chối với lý do; người thiếu quyền quản lý không dùng được các API mới")
    void acceptFromAndPermissions() {
        var s = setup(CSV_MAPPING);
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(),
            Map.of("name", "Cổng HTTP", "acceptFrom", "2026-11-03")).expectOk();
        String csv = "Mã,Giờ\n1001,02/11/2026 07:58:03\n";
        JsonNode pv = api.uploadWith(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/preview-import", "a.csv", "text/csv",
            csv.getBytes(StandardCharsets.UTF_8), Map.of()).expectOk().body();
        assertThat(pv.path("beforeAcceptFrom").asInt()).isEqualTo(1);
        String emp = s.c().tokenOf(s.c().emp(2));
        assertThat(api.get(emp, "/api/v1/timeclock/mapping/presets").status()).isEqualTo(403);
        assertThat(api.post(emp, "/api/v1/timeclock/mapping/test", Map.of("mapping", CSV_MAPPING, "sample", "x")).status()).isEqualTo(403);
        assertThat(api.uploadWith(emp, "/api/v1/timeclock/devices/" + s.deviceId() + "/import", "a.csv", "text/csv",
            csv.getBytes(StandardCharsets.UTF_8), Map.of()).status()).isEqualTo(403);
    }
}
