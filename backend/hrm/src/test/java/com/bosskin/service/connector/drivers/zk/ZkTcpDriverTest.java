package com.bosskin.service.connector.drivers.zk;

import com.bosskin.util.AppJson;
import com.bosskin.entity.timeclock.TimeclockDevice;
import com.bosskin.service.connector.ConnectorException;
import com.bosskin.service.connector.NetGuard;
import com.bosskin.service.connector.TimeclockDriver.*;
import com.bosskin.service.connector.drivers.zk.FakeZkServer.Fault;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Driver ZK TCP với máy giả cục bộ (không cần Docker / Spring). */
class ZkTcpDriverTest {

    static final ObjectMapper OM = AppJson.MAPPER;
    static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 27, 12, 0, 0);

    FakeZkServer zk;
    ZkTcpDriver driver;

    @BeforeEach
    void setUp() throws Exception {
        zk = new FakeZkServer();
        NetGuard guard = new NetGuard();
        ReflectionTestUtils.setField(guard, "allowPrivate", true);
        driver = new ZkTcpDriver(guard);
        zk.records.add(new FakeZkServer.Rec("1001", NOW.minusHours(3)));
        zk.records.add(new FakeZkServer.Rec("1002", NOW.minusHours(2)));
        zk.records.add(new FakeZkServer.Rec("1001", NOW.minusHours(1)));
        zk.records.add(new FakeZkServer.Rec("1003", NOW.minusDays(5))); // ngoài cửa sổ
    }

    @AfterEach
    void tearDown() { zk.close(); }

    JsonNode cfg(int timeoutSeconds) {
        return OM.createObjectNode().put("host", "127.0.0.1").put("port", zk.port()).put("timeoutSeconds", timeoutSeconds);
    }

    SyncContext ctx(String commKey, int max, int timeoutSeconds) {
        TimeclockDevice d = new TimeclockDevice();
        d.setId(9L);
        return new SyncContext(d, cfg(timeoutSeconds), new Secrets(commKey == null ? Map.of() : Map.of("commKey", commKey)), null,
            ZoneId.of("Asia/Ho_Chi_Minh"), NOW.minusDays(1), NOW, max, System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds + 2));
    }

    @Test
    void readsBufferedAndFiltersByCursor() {
        SyncResult r = driver.poll(ctx(null, 100, 5));
        assertEquals(3, r.punches().size());
        assertFalse(r.truncated());
        assertEquals(0, r.invalid());
        assertEquals("1001", r.punches().get(0).code());
        assertTrue(r.punches().get(0).at().isBefore(r.punches().get(2).at()));
        assertEquals("ZK_TCP", r.punches().get(0).sourceType());
        assertEquals(0, zk.destructive.get(), "driver chỉ được gửi lệnh đọc");
    }

    @Test
    void readsPlainWhenBufferedUnsupported() {
        zk.buffered = false;
        assertEquals(3, driver.poll(ctx(null, 100, 5)).punches().size());
    }

    @Test
    void recordSizes8And16() {
        for (int size : new int[]{8, 16}) {
            zk.recordSize = size;
            assertEquals(3, driver.poll(ctx(null, 100, 5)).punches().size(), "size " + size);
        }
    }

    @Test
    void repeatedSyncGivesSameStableRefs() {
        var a = driver.poll(ctx(null, 100, 5)).punches();
        var b = driver.poll(ctx(null, 100, 5)).punches();
        assertEquals(a.stream().map(i -> i.sourceRef()).toList(), b.stream().map(i -> i.sourceRef()).toList());
        assertEquals(3, a.stream().map(i -> i.sourceRef()).distinct().count());
    }

    @Test
    void truncatesAtMaxRecordsKeepingOldestFirst() {
        SyncResult r = driver.poll(ctx(null, 2, 5));
        assertEquals(2, r.punches().size());
        assertTrue(r.truncated());
        assertEquals(NOW.minusHours(3), r.punches().get(0).at());
    }

    @Test
    void passwordRequiredAndCorrect() {
        zk.password = 123456L;
        assertEquals("auth", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 5))).code());
        assertEquals("auth", assertThrows(ConnectorException.class, () -> driver.poll(ctx("654321", 100, 5))).code());
        assertEquals("auth", assertThrows(ConnectorException.class, () -> driver.poll(ctx("abc", 100, 5))).code());
        assertEquals(3, driver.poll(ctx("123456", 100, 5)).punches().size());
    }

    @Test
    void timeoutWhenDeviceSilent() {
        zk.fault = Fault.HANG_ON_CONNECT;
        long t0 = System.nanoTime();
        assertEquals("timeout", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 1))).code());
        assertTrue(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - t0) < 6);
    }

    @Test
    void badMagicIsProtocolError() {
        zk.fault = Fault.BAD_MAGIC;
        assertEquals("protocol", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 5))).code());
    }

    @Test
    void oversizeFrameRejectedWithoutAllocating() {
        zk.fault = Fault.OVERSIZE_FRAME;
        assertEquals("protocol", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 5))).code());
    }

    @Test
    void errorResponseToAttlog() {
        zk.fault = Fault.ATTLOG_ERROR;
        zk.buffered = false;
        assertEquals("device_error", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 5))).code());
    }

    @Test
    void connectionDroppedMidStream() {
        zk.fault = Fault.DROP_MID_STREAM;
        zk.buffered = false;
        String code = assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 5))).code();
        assertTrue(code.equals("connect") || code.equals("protocol"), code);
    }

    @Test
    void unsupportedRecordSizeIsProtocolError() {
        zk.recordSize = 24;
        assertEquals("protocol", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 5))).code());
    }

    @Test
    void invalidTimestampsCountedNotIngested() {
        zk.fault = Fault.GARBAGE_TIME;
        SyncResult r = driver.poll(ctx(null, 100, 5));
        assertEquals(0, r.punches().size());
        assertEquals(4, r.invalid());
    }

    @Test
    void emptyDeviceIsOk() {
        zk.records.clear();
        assertTrue(driver.poll(ctx(null, 100, 5)).punches().isEmpty());
    }

    @Test
    void connectRefusedAndBlockedAddress() {
        int port = zk.port();
        zk.close();
        assertEquals("connect", assertThrows(ConnectorException.class, () -> driver.poll(ctx(null, 100, 2))).code());
        NetGuard strict = new NetGuard();
        ReflectionTestUtils.setField(strict, "allowPrivate", false);
        ZkTcpDriver d2 = new ZkTcpDriver(strict);
        assertEquals("blocked_address", assertThrows(ConnectorException.class, () -> d2.poll(ctx(null, 100, 2))).code());
        assertTrue(port > 0);
    }

    @Test
    void testPreviewReturnsNewestWithoutIngest() {
        TestResult t = driver.test(new TestContext(cfg(5), new Secrets(Map.of()), null, ZoneId.of("UTC"), 2, System.nanoTime() + TimeUnit.SECONDS.toNanos(8)));
        assertTrue(t.ok());
        assertEquals(2, t.rows().size());
        assertEquals(4, t.total());
        TestResult bad = driver.test(new TestContext(OM.createObjectNode().put("host", "127.0.0.1").put("port", 1), new Secrets(Map.of()), null, ZoneId.of("UTC"), 2, System.nanoTime() + TimeUnit.SECONDS.toNanos(3)));
        assertFalse(bad.ok());
        assertEquals("connect", bad.error());
    }

    @Test
    void normalizeValidates() {
        assertEquals(4370, driver.normalize(OM.createObjectNode().put("host", "10.0.0.5"), Map.of()).get("port").asInt());
        for (JsonNode bad : new JsonNode[]{
            OM.createObjectNode(), OM.createObjectNode().put("host", "a b"), OM.createObjectNode().put("host", "h").put("port", 0),
            OM.createObjectNode().put("host", "h").put("intervalSeconds", 5), OM.createObjectNode().put("host", "u@h"),
            OM.createObjectNode().put("host", "h").put("timeoutSeconds", 100)}) {
            ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> driver.normalize(bad, Map.of()));
            assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        }
        assertThrows(ResponseStatusException.class, () -> driver.normalize(OM.createObjectNode().put("host", "h"), Map.of("commKey", "12ab")));
    }
}
