package com.bosskin.it.timeclock;

import com.bosskin.support.Fixture;
import com.bosskin.support.IntegrationTest;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** Driver TCP / UDP thô hỏi – đáp: máy giả là server TCP / UDP thật ở loopback; đi qua API → ConnectorRuntime → ghép công. */
class TimeclockSocketTest extends IntegrationTest {

    private static final LocalDate MON = LocalDate.of(2026, 11, 2);
    private static final String CSV = "1001,2026-11-02 07:58:03\n1001,2026-11-02 17:05:00\n";
    private static final Map<String, Object> CSV_MAPPING = Map.of("format", "CSV", "delimiter", ",", "hasHeader", false, "codeField", "1", "timeField", "2",
        "timeFormat", "yyyy-MM-dd HH:mm:ss");

    @org.springframework.beans.factory.annotation.Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final List<Thread> threads = new ArrayList<>();
    private ServerSocket tcp;
    private DatagramSocket udp;
    private volatile String tcpReply = CSV;
    private volatile boolean tcpSilent;

    @AfterEach
    void stop() throws IOException {
        if (tcp != null) tcp.close();
        if (udp != null) udp.close();
        threads.forEach(Thread::interrupt);
    }

    private int startTcp() throws IOException {
        tcp = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            while (!tcp.isClosed()) {
                try (Socket s = tcp.accept()) {
                    InputStream in = s.getInputStream();
                    StringBuilder line = new StringBuilder();
                    int ch;
                    while ((ch = in.read()) >= 0 && ch != '\n') line.append((char) ch);
                    requests.add(line.toString());
                    if (tcpSilent) { Thread.sleep(6000); continue; }
                    OutputStream out = s.getOutputStream();
                    out.write(tcpReply.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                } catch (IOException | InterruptedException e) {
                    if (tcp.isClosed()) return;
                }
            }
        });
        t.setDaemon(true);
        t.start();
        threads.add(t);
        return tcp.getLocalPort();
    }

    private int startUdp(String reply) throws IOException {
        udp = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            byte[] buf = new byte[2048];
            while (!udp.isClosed()) {
                try {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    udp.receive(p);
                    requests.add(new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8));
                    byte[] r = reply.getBytes(StandardCharsets.UTF_8);
                    udp.send(new DatagramPacket(r, r.length, p.getAddress(), p.getPort()));
                } catch (IOException e) {
                    if (udp.isClosed()) return;
                }
            }
        });
        t.setDaemon(true);
        t.start();
        threads.add(t);
        return udp.getLocalPort();
    }

    private record Setup(Fixture.TestCompany c, long deviceId, Fixture.Emp emp) {}

    private Setup create(Map<String, Object> driverConfig, Map<String, Object> mapping, Map<String, Object> secrets) {
        var c = fixture.standardCompany();
        var e = c.emp(6);
        api.put(c.adminToken, "/api/v1/employees/" + e.id(), Map.of("timeclockCode", "1001")).expectOk();
        c.assign(e, "HC", MON);
        clock.set(MON.atTime(17, 10));
        var body = new java.util.LinkedHashMap<String, Object>(Map.of("vendor", "SOCKET", "name", "Máy socket", "acceptFrom", "2026-01-01",
            "driverConfig", driverConfig, "mapping", mapping));
        if (secrets != null) body.put("secrets", secrets);
        long id = api.post(c.adminToken, "/api/v1/timeclock/devices", body).expectOk().id();
        return new Setup(c, id, e);
    }

    private JsonNode poll(Setup s) {
        return api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).expectOk().body();
    }

    @Test
    @DisplayName("TCP: gửi lệnh có biến {from} {to} {username} {password}, đọc phản hồi tới khi máy đóng kết nối, ghép công; mật khẩu mã hoá, không trả ra")
    void tcpRoundTrip() throws Exception {
        int port = startTcp();
        var s = create(Map.of("host", "127.0.0.1", "port", port, "protocol", "TCP", "request", "LOG {username} {password} {from} {to}\\n", "username", "dev",
            "timeoutSeconds", 5, "placeholderFormat", "yyyyMMddHHmmss"), CSV_MAPPING, Map.of("password", "s3cr3t-pw"));
        JsonNode r = poll(s);
        assertThat(r.path("applied").asInt()).as(r.toString()).isEqualTo(2);
        assertThat(requests).hasSize(1);
        assertThat(requests.get(0)).matches("LOG dev s3cr3t-pw \\d{14} \\d{14}");
        JsonNode d = null;
        for (JsonNode x : api.get(s.c().adminToken, "/api/v1/timeclock/devices").expectOk().body()) if (x.get("id").asLong() == s.deviceId()) d = x;
        assertThat(d.path("secretsSet").toString()).isEqualTo("[\"password\"]");
        assertThat(d.toString()).doesNotContain("s3cr3t-pw");
        assertThat(jdbc.queryForObject("SELECT driver_json FROM timeclock_devices WHERE id = ?", String.class, s.deviceId())).doesNotContain("s3cr3t-pw");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId())).isEqualTo(2);
        assertThat(poll(s).path("applied").asInt()).as("gọi lại: lượt cũ không áp lại").isZero();
    }

    @Test
    @DisplayName("TCP có ký tự kết thúc: dừng đọc khi gặp readUntil dù máy giữ kết nối; phản hồi XML đọc bằng mapping XML")
    void tcpReadUntilAndXml() throws Exception {
        int port = startTcp();
        tcpReply = "<Events><Event pin=\"1001\"><Time>2026-11-02 07:58:03</Time></Event><Event pin=\"1001\"><Time>2026-11-02 17:05:00</Time></Event></Events>\r\n";
        var s = create(Map.of("host", "127.0.0.1", "port", port, "request", "EVENTS\\n", "readUntil", "\\r\\n", "timeoutSeconds", 5),
            Map.of("format", "XML", "recordsPath", "Events.Event", "codeField", "@pin", "timeField", "Time", "timeFormat", "yyyy-MM-dd HH:mm:ss"), null);
        assertThat(poll(s).path("applied").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("UDP: một gói hỏi, một gói đáp (JSON); gói đáp chỉ nhận từ đúng máy; thử kết nối không ghi lượt quẹt")
    void udpRoundTrip() throws Exception {
        int port = startUdp("{\"events\":[{\"who\":\"1001\",\"at\":\"2026-11-02T07:58:03\"},{\"who\":\"1001\",\"at\":\"2026-11-02T17:05:00\"}]}");
        var cfg = Map.<String, Object>of("host", "127.0.0.1", "port", port, "protocol", "UDP", "request", "PING", "timeoutSeconds", 5);
        Map<String, Object> mapping = Map.of("format", "JSON", "recordsPath", "events", "codeField", "who", "timeField", "at", "timeFormat", "ISO");
        var s = create(cfg, mapping, null);
        String url = "/api/v1/timeclock/devices/test-connection";
        JsonNode t = api.post(s.c().adminToken, url, Map.of("vendor", "SOCKET", "deviceId", s.deviceId(), "driverConfig", cfg, "mapping", mapping)).expectOk().body();
        assertThat(t.path("ok").asBoolean()).as(t.toString()).isTrue();
        assertThat(t.path("total").asInt()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM timeclock_punches WHERE device_id = ?", Integer.class, s.deviceId())).as("thử không ghi").isZero();
        assertThat(poll(s).path("applied").asInt()).isEqualTo(2);
        assertThat(requests).contains("PING");
    }

    @Test
    @DisplayName("Lỗi: máy không trả lời → timeout; phản hồi rỗng; phản hồi quá lớn; địa chỉ chặn; cấu hình sai (cổng thư, giao thức, escape, hex, ký tự điều khiển) bị từ chối")
    void failuresAndValidation() throws Exception {
        int port = startTcp();
        var base = Map.<String, Object>of("host", "127.0.0.1", "port", port, "request", "X\\n", "timeoutSeconds", 3);
        var s = create(base, CSV_MAPPING, null);

        tcpSilent = true;
        long t0 = System.nanoTime();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|timeout");
        assertThat((System.nanoTime() - t0) / 1e9).isLessThan(5.5);
        tcpSilent = false;
        tcpReply = "";
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|empty");
        tcpReply = "x".repeat(200_000);
        api.put(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId(), Map.of("name", "Máy socket", "driverConfig",
            Map.of("host", "127.0.0.1", "port", port, "request", "X\\n", "maxBytes", 64, "timeoutSeconds", 3))).expectOk();
        assertThat(api.post(s.c().adminToken, "/api/v1/timeclock/devices/" + s.deviceId() + "/poll", Map.of()).raw()).contains("pull_failed|too_large");

        String url = "/api/v1/timeclock/devices/test-connection";
        var meta = api.post(s.c().adminToken, url, Map.of("vendor", "SOCKET", "driverConfig", Map.of("host", "169.254.169.254", "port", 80, "request", "X"), "mapping", CSV_MAPPING)).expectOk().body();
        assertThat(meta.path("error").asString()).isEqualTo("blocked_address");

        String create = "/api/v1/timeclock/devices";
        for (var bad : List.<Map<String, Object>>of(
            Map.of("host", "127.0.0.1", "port", 25, "request", "X"), Map.of("host", "127.0.0.1", "port", 3306, "request", "X"), Map.of("host", "127.0.0.1", "port", 6379, "request", "X"),
            Map.of("host", "127.0.0.1", "port", 4370, "request", "X"), Map.of("host", "127.0.0.1", "port", 0, "request", "X"),
            Map.of("host", "127.0.0.1", "port", 9000, "request", "X", "protocol", "SCTP"), Map.of("host", "127.0.0.1", "port", 9000, "request", "\\q"),
            Map.of("host", "127.0.0.1", "port", 9000, "request", "ABC", "requestFormat", "HEX"), Map.of("host", "127.0.0.1", "port", 9000),
            Map.of("host", "127.0.0.1", "port", 9000, "request", "X", "maxBytes", 5_000_000), Map.of("host", "a b", "port", 9000, "request", "X"))) {
            assertThat(api.post(s.c().adminToken, create, Map.of("vendor", "SOCKET", "name", "Sai", "driverConfig", bad, "mapping", CSV_MAPPING)).status()).as(bad.toString()).isEqualTo(400);
        }
        // mật khẩu có ký tự xuống dòng: không chèn được lệnh thứ hai
        assertThat(api.post(s.c().adminToken, create, Map.of("vendor", "SOCKET", "name", "Sai", "driverConfig", Map.of("host", "127.0.0.1", "port", 9000, "request", "L {password}"),
            "mapping", CSV_MAPPING, "secrets", Map.of("password", "a\nDELETE"))).raw()).contains("config_invalid|password");
        assertThat(api.post(s.c().tokenOf(s.emp()), url, Map.of("vendor", "SOCKET", "driverConfig", base, "mapping", CSV_MAPPING)).status()).isEqualTo(403);
    }
}
