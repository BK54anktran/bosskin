package com.bosskin.it.timeclock;

import com.bosskin.entity.attendance.Attendance;
import com.bosskin.entity.company.Company;
import com.bosskin.repository.attendance.AttendanceRepository;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Máy chấm công họ ZKTeco (ADMS, V59). Máy được giả lập bằng cách gọi {@code /iclock/cdata} đúng định dạng dòng ATTLOG
 * (mã, giờ, trạng thái, kiểu xác thực, cách nhau bằng tab) — kiểm tra phần ghép lượt quẹt vào công; chưa kiểm chứng giao thức
 * trên máy thật.
 */
class TimeclockAdmsTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired MockMvc mvc;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired CompanyRepository companyRepository;

    /** Công ty chuẩn + một máy đã khai báo (nhận lượt quẹt từ đầu năm) + nhân viên 6 có mã 1001. Trả serial của máy. */
    private record Setup(Fixture.TestCompany c, String serial, Fixture.Emp emp) {}

    private Setup setup() {
        var c = fixture.standardCompany();
        String serial = "SN" + System.nanoTime() + SEQ.incrementAndGet();
        api.post(c.adminToken, "/api/v1/timeclock/devices",
            Map.of("serialNo", serial, "name", "Máy cổng", "acceptFrom", "2026-01-01")).expectOk();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        return new Setup(c, serial, e);
    }

    private static String line(String code, LocalDateTime at) {
        return code + "\t" + at.toLocalDate() + " " + String.format("%02d:%02d:%02d", at.getHour(), at.getMinute(), at.getSecond()) + "\t0\t1\t0\t0\t0\t0\t0\t0";
    }

    /** Máy đẩy một lô ATTLOG; trả nội dung phản hồi. */
    private String push(String serial, String table, String... lines) {
        try {
            return mvc.perform(post("/iclock/cdata?SN=" + serial + "&table=" + table + "&Stamp=1")
                    .contentType(MediaType.TEXT_PLAIN).content(String.join("\n", lines) + "\n"))
                .andReturn().getResponse().getContentAsString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private JsonNode punches(Fixture.TestCompany c) {
        return api.get(c.adminToken, "/api/v1/timeclock/punches?from=2026-11-01&to=2026-11-30&size=100").expectOk().body().path("content");
    }

    private static List<String> statuses(JsonNode content) {
        return content.findValuesAsString("status");
    }

    @Test
    @DisplayName("Ca hành chính: quẹt vào 07:58 và ra 17:05 → một dòng công đủ giờ vào / ra, hai lượt APPLIED")
    void dayShift_inAndOut() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(17, 10));

        String reply = push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 58)), line("1001", MON.atTime(17, 5)));

        assertThat(reply).isEqualTo("OK: 2");
        List<Attendance> rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCheckIn()).isEqualTo(MON.atTime(7, 58));
        assertThat(rows.get(0).getCheckOut()).isEqualTo(MON.atTime(17, 5));
        assertThat(rows.get(0).getStatus()).isEqualTo(Attendance.Status.PRESENT);
        assertThat(statuses(punches(s.c()))).containsOnly("APPLIED").hasSize(2);
    }

    @Test
    @DisplayName("Đến muộn: quẹt vào 08:25 (quá dung sai 15 phút, còn trong khung chấm vào) → trạng thái LATE như chấm bằng app")
    void late_status() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(8, 30));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(8, 25)));
        var rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStatus()).isEqualTo(Attendance.Status.LATE);
    }

    @Test
    @DisplayName("Máy gửi lại cùng lô: không tạo lượt / dòng công thứ hai")
    void resend_isIdempotent() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(17, 10));
        String[] lines = {line("1001", MON.atTime(7, 58)), line("1001", MON.atTime(17, 5))};
        push(s.serial(), "ATTLOG", lines);
        push(s.serial(), "ATTLOG", lines);
        assertThat(punches(s.c())).hasSize(2);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
    }

    @Test
    @DisplayName("Quẹt lặp trong vòng 2 phút: lượt sau là DUPLICATE, không biến thành chấm ra")
    void debounce_secondPunchIsDuplicate() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(8, 30));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 58)), line("1001", MON.atTime(7, 59)));
        var rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCheckIn()).isEqualTo(MON.atTime(7, 58));
        assertThat(rows.get(0).getCheckOut()).isNull();
        assertThat(statuses(punches(s.c()))).containsExactlyInAnyOrder("APPLIED", "DUPLICATE");
    }

    @Test
    @DisplayName("Ca đêm qua nửa đêm: vào 21:55 thứ Hai, ra 06:03 thứ Ba → một dòng công ngày thứ Hai")
    void nightShift_acrossMidnight() {
        var s = setup();
        s.c().assign(s.emp(), "DEM", MON);
        clock.set(MON.plusDays(1).atTime(6, 10));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(21, 55)), line("1001", MON.plusDays(1).atTime(6, 3)));
        var rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCheckIn()).isEqualTo(MON.atTime(21, 55));
        assertThat(rows.get(0).getCheckOut()).isEqualTo(MON.plusDays(1).atTime(6, 3));
    }

    @Test
    @DisplayName("Ca gãy (sáng + chiều): bốn lượt quẹt → hai dòng công, mỗi ca đủ vào / ra")
    void splitShift_fourPunches() {
        var s = setup();
        s.c().assign(s.emp(), "SANG", MON);
        s.c().assign(s.emp(), "CHIEU", MON);
        clock.set(MON.atTime(17, 10));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(5, 58)), line("1001", MON.atTime(10, 2)),
            line("1001", MON.atTime(12, 58)), line("1001", MON.atTime(17, 1)));
        var rows = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON);
        assertThat(rows).hasSize(2);
        assertThat(rows).allSatisfy(a -> {
            assertThat(a.getCheckIn()).isNotNull();
            assertThat(a.getCheckOut()).isNotNull();
        });
    }

    @Test
    @DisplayName("Máy chưa khai báo: bị bỏ qua (phản hồi OK), không lưu gì")
    void unknownSerial_ignored() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(8, 30));
        String reply = push("LAX" + System.nanoTime(), "ATTLOG", line("1001", MON.atTime(7, 58)));
        assertThat(reply).isEqualTo("OK");
        assertThat(punches(s.c())).isEmpty();
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();
    }

    @Test
    @DisplayName("Mã chưa gán: lưu UNMAPPED; gán cho nhân viên rồi các lượt cũ được ghi vào công theo thứ tự")
    void unmapped_thenAssign() {
        var s = setup();
        var other = s.c().emp(7);
        s.c().assign(other, "HC", MON);
        clock.set(MON.atTime(17, 10));
        push(s.serial(), "ATTLOG", line("2002", MON.atTime(7, 55)), line("2002", MON.atTime(17, 3)));
        assertThat(statuses(punches(s.c()))).containsOnly("UNMAPPED").hasSize(2);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(other.id(), MON)).isEmpty();

        var list = api.get(s.c().adminToken, "/api/v1/timeclock/unmapped").expectOk().body();
        assertThat(list).hasSize(1);
        assertThat(list.get(0).path("code").asString()).isEqualTo("2002");
        assertThat(list.get(0).path("punchCount").asInt()).isEqualTo(2);

        var assigned = api.post(s.c().adminToken, "/api/v1/timeclock/unmapped/2002/assign", Map.of("employeeId", other.id())).expectOk();
        assertThat(assigned.body().path("applied").asInt()).isEqualTo(2);
        var rows = attendanceRepository.findByEmployeeIdAndDate(other.id(), MON);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCheckIn()).isEqualTo(MON.atTime(7, 55));
        assertThat(rows.get(0).getCheckOut()).isEqualTo(MON.atTime(17, 3));
        assertThat(api.get(s.c().adminToken, "/api/v1/timeclock/unmapped").expectOk().body()).isEmpty();
    }

    @Test
    @DisplayName("Kỳ đã khoá: lượt bị từ chối period_locked; mở khoá rồi xử lý lại thì ghi vào công")
    void periodLocked_thenReprocess() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        api.post(s.c().adminToken, "/api/v1/attendance-periods/2026/11/lock", null).expectOk();
        clock.set(MON.atTime(8, 30));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 58)));
        var content = punches(s.c());
        assertThat(statuses(content)).containsExactly("REJECTED");
        assertThat(content.get(0).path("reason").asString()).isEqualTo("error.timeclock.period_locked");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();

        api.post(s.c().adminToken, "/api/v1/attendance-periods/2026/11/unlock", Map.of("reason", "test")).expectOk();
        var result = api.post(s.c().adminToken, "/api/v1/timeclock/punches/reprocess",
            Map.of("from", "2026-11-01", "to", "2026-11-30")).expectOk();
        assertThat(result.body().path("applied").asInt()).isEqualTo(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
    }

    @Test
    @DisplayName("Dòng công đã duyệt: lượt quẹt bị từ chối already_approved, dòng công không đổi")
    void approvedRow_rejected() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        String token = s.c().tokenOf(s.emp());
        clock.set(MON.atTime(7, 58));
        api.post(token, "/api/v1/attendances/self/check-in", Map.of()).expectOk();
        Attendance a = attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).get(0);
        a.setApproved(true);
        attendanceRepository.save(a);

        clock.set(MON.atTime(17, 10));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(17, 5)));
        var content = punches(s.c());
        assertThat(content.get(0).path("reason").asString()).isEqualTo("error.timeclock.already_approved");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).get(0).getCheckOut()).isNull();
    }

    @Test
    @DisplayName("Ngày không có ca: từ chối no_shift; ngoài khung chấm vào: outside_window; chấm đủ rồi quẹt thêm: already_punched")
    void noTarget_reasons() {
        var s = setup();
        clock.set(MON.atTime(17, 10));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(9, 0)));
        assertThat(punches(s.c()).get(0).path("reason").asString()).isEqualTo("error.timeclock.no_shift");

        var e2 = s.c().emp(7);
        api.put(s.c().adminToken, "/api/v1/employees/" + e2.id(), Map.of("timeclockCode", "1002")).expectOk();
        s.c().assign(e2, "HC", MON);
        clock.set(MON.atTime(23, 30));
        push(s.serial(), "ATTLOG", line("1002", MON.atTime(20, 0)));   // 3 giờ sau khung chấm ra của ca 08–17
        var late = punches(s.c());
        assertThat(late.findValuesAsString("reason")).contains("error.timeclock.outside_window");

        var e3 = s.c().emp(8);
        api.put(s.c().adminToken, "/api/v1/employees/" + e3.id(), Map.of("timeclockCode", "1003")).expectOk();
        s.c().assign(e3, "HC", MON);
        clock.set(MON.atTime(17, 40));
        push(s.serial(), "ATTLOG", line("1003", MON.atTime(8, 0)), line("1003", MON.atTime(17, 0)), line("1003", MON.atTime(17, 20)));
        assertThat(punches(s.c()).findValuesAsString("reason")).contains("error.timeclock.already_punched");
    }

    @Test
    @DisplayName("Trước ngày bắt đầu nhận của máy: before_accept_from; giờ ở tương lai: time_in_future")
    void acceptFrom_andFuture() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        var created = api.post(s.c().adminToken, "/api/v1/timeclock/devices",
            Map.of("serialNo", "LATE" + System.nanoTime(), "name", "Máy mới", "acceptFrom", "2026-12-01")).expectOk();
        clock.set(MON.atTime(8, 30));
        push(created.text("serialNo"), "ATTLOG", line("1001", MON.atTime(7, 58)));
        assertThat(punches(s.c()).get(0).path("reason").asString()).isEqualTo("error.timeclock.before_accept_from");

        push(s.serial(), "ATTLOG", line("1001", MON.atTime(15, 0)));   // máy chủ mới 08:30
        assertThat(punches(s.c()).findValuesAsString("reason")).contains("error.timeclock.time_in_future");
    }

    @Test
    @DisplayName("Xử lý lại không vượt ngày nhận của máy: lượt cũ vẫn bị từ chối; hạ ngày nhận rồi xử lý lại thì mới ghi vào công")
    void reprocess_respectsAcceptFrom() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        var created = api.post(s.c().adminToken, "/api/v1/timeclock/devices",
            Map.of("serialNo", "OLD" + System.nanoTime(), "name", "Máy mới", "acceptFrom", "2026-12-01")).expectOk();
        clock.set(MON.atTime(8, 30));
        push(created.text("serialNo"), "ATTLOG", line("1001", MON.atTime(7, 58)));
        assertThat(punches(s.c()).get(0).path("reason").asString()).isEqualTo("error.timeclock.before_accept_from");

        var again = api.post(s.c().adminToken, "/api/v1/timeclock/punches/reprocess",
            Map.of("from", "2026-11-01", "to", "2026-11-30")).expectOk();
        assertThat(again.body().path("applied").asInt()).isEqualTo(0);
        assertThat(again.body().path("rejected").asInt()).isEqualTo(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).isEmpty();

        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + created.id(),
            Map.of("name", "Máy mới", "acceptFrom", "2026-01-01")).expectOk();
        var lowered = api.post(s.c().adminToken, "/api/v1/timeclock/punches/reprocess",
            Map.of("from", "2026-11-01", "to", "2026-11-30")).expectOk();
        assertThat(lowered.body().path("applied").asInt()).isEqualTo(1);
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);
    }

    @Test
    @DisplayName("Chấm vào bằng app rồi máy quẹt sát sau (< 2 phút) là quẹt lặp, không đóng dòng công; lượt 17:05 mới là chấm ra")
    void appCheckIn_thenDeviceSwipe_isDuplicate() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(7, 58));
        api.post(s.c().tokenOf(s.emp()), "/api/v1/attendances/self/check-in", Map.of()).expectOk();

        clock.set(MON.atTime(8, 0));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 59)));
        assertThat(statuses(punches(s.c()))).containsExactly("DUPLICATE");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).get(0).getCheckOut()).isNull();

        clock.set(MON.atTime(17, 10));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(17, 5)));
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON).get(0).getCheckOut()).isEqualTo(MON.atTime(17, 5));
        assertThat(statuses(punches(s.c()))).containsExactlyInAnyOrder("DUPLICATE", "APPLIED");
    }

    @Test
    @DisplayName("Dòng sai định dạng bị bỏ, các dòng đúng trong cùng lô vẫn được nhận; thân quá lớn bị từ chối")
    void malformedLines_andOversize() throws Exception {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(8, 30));
        String reply = push(s.serial(), "ATTLOG", "rác không phải dòng ATTLOG", line("1001", MON.atTime(7, 58)), "1001\t2026-13-45 99:00:00\t0");
        assertThat(reply).isEqualTo("OK: 1");
        assertThat(attendanceRepository.findByEmployeeIdAndDate(s.emp().id(), MON)).hasSize(1);

        int status = mvc.perform(post("/iclock/cdata?SN=" + s.serial() + "&table=ATTLOG")
                .contentType(MediaType.TEXT_PLAIN).content("x".repeat(1_048_576 + 10)))
            .andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(413);
    }

    @Test
    @DisplayName("Bắt tay: máy đã khai báo nhận tuỳ chọn; máy lạ chỉ nhận OK")
    void handshake() throws Exception {
        var s = setup();
        String known = mvc.perform(get("/iclock/cdata?SN=" + s.serial() + "&options=all&pushver=2.4.1"))
            .andReturn().getResponse().getContentAsString();
        assertThat(known).startsWith("GET OPTION FROM: " + s.serial()).contains("TimeZone=7").contains("Realtime=1");
        String unknown = mvc.perform(get("/iclock/cdata?SN=NOPE1234&options=all"))
            .andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo("OK");
        var device = api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body().get(0);
        assertThat(device.path("lastSeenAt").isNull()).isFalse();
    }

    @Test
    @DisplayName("Quản lý máy: trùng serial 409, serial sai 400, máy đã có lượt quẹt không xoá được, máy chưa dùng xoá được")
    void deviceManagement() {
        var s = setup();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", s.serial(), "name", "Trùng")).status()).isEqualTo(409);
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", "a b", "name", "Sai")).status()).isEqualTo(400);

        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(8, 30));
        push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 58)));
        long used = api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body().get(0).path("id").asLong();
        var del = api.delete(s.c().adminToken, "/api/v1/timeclock/devices/" + used);
        assertThat(del.status()).isEqualTo(409);
        assertThat(del.raw()).contains("error.timeclock.device_in_use");

        long fresh = api.post(s.c().adminToken, "/api/v1/timeclock/devices", Map.of("serialNo", "FRESH" + System.nanoTime(), "name", "Chưa dùng")).expectOk().id();
        assertThat(api.delete(s.c().adminToken, "/api/v1/timeclock/devices/" + fresh).status()).isEqualTo(204);
    }

    @Test
    @DisplayName("Máy bị tắt hoặc công ty tắt tính năng TIMECLOCK: dữ liệu bị bỏ qua; API quản lý 403")
    void disabled_deviceAndFeature() {
        var s = setup();
        s.c().assign(s.emp(), "HC", MON);
        clock.set(MON.atTime(8, 30));
        long id = api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body().get(0).path("id").asLong();
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + id, Map.of("name", "Máy cổng", "active", false)).expectOk();
        assertThat(push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 58)))).isEqualTo("OK");
        assertThat(punches(s.c())).isEmpty();

        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + id, Map.of("name", "Máy cổng", "active", true)).expectOk();
        Company company = companyRepository.findById(s.c().id).orElseThrow();
        company.setDisabledFeatures("TIMECLOCK");
        companyRepository.save(company);
        assertThat(push(s.serial(), "ATTLOG", line("1001", MON.atTime(7, 58)))).isEqualTo("OK");
        var r = api.get(s.c().adminToken, "/api/v1/timeclock/devices");
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.raw()).contains("error.company.feature_disabled");
        company.setDisabledFeatures(null);
        companyRepository.save(company);
        assertThat(punches(s.c())).isEmpty();
    }

    @Test
    @DisplayName("Quyền: nhân viên thường không xem được máy / lượt quẹt; mã trên máy không được trùng giữa hai nhân viên")
    void permissions_andUniqueCode() {
        var s = setup();
        String staff = s.c().tokenOf(s.c().emp(5));
        assertThat(api.get(staff, "/api/v1/timeclock/devices").status()).isEqualTo(403);
        assertThat(api.get(staff, "/api/v1/timeclock/punches").status()).isEqualTo(403);
        assertThat(api.post(staff, "/api/v1/timeclock/punches/reprocess", Map.of("from", "2026-11-01", "to", "2026-11-02")).status()).isEqualTo(403);

        var dup = api.put(s.c().adminToken, "/api/v1/employees/" + s.c().emp(7).id(), Map.of("timeclockCode", "1001"));
        assertThat(dup.status()).isEqualTo(409);
        assertThat(dup.raw()).contains("error.timeclock.code_duplicate|1001");
        assertThat(api.put(s.c().adminToken, "/api/v1/employees/" + s.c().emp(7).id(), Map.of("timeclockCode", "bad code!")).status()).isEqualTo(400);
        // chuỗi rỗng = xoá mã; mã đã xoá dùng lại được cho người khác
        api.put(s.c().adminToken, "/api/v1/employees/" + s.emp().id(), Map.of("timeclockCode", "")).expectOk();
        api.put(s.c().adminToken, "/api/v1/employees/" + s.c().emp(7).id(), Map.of("timeclockCode", "1001")).expectOk();
    }
}
