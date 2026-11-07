package com.bosskin.service.connector.drivers.zk;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ZkProtocolTest {

    @Test
    void timeRoundTrip() {
        LocalDateTime t = LocalDateTime.of(2026, 10, 27, 7, 55, 3);
        assertEquals(t, ZkProtocol.decodeTime(ZkProtocol.encodeTime(t)));
        assertNull(ZkProtocol.decodeTime(((26L * 12 + 1) * 31 + 30) * 86400L), "31/02");
    }

    @Test
    void checksumKnownValues() {
        // CMD_CONNECT đầu phiên (session 0, reply 65534): 0x03E8 + 0xFFFE = 0x103E6 → trừ 0xFFFF = 0x03E7 → bù một = 0xFC17 (tính tay)
        byte[] h = {0xE8 - 256, 0x03, 0, 0, 0, 0, (byte) 0xFE, (byte) 0xFF};
        assertEquals(0xFC17, ZkProtocol.checksum(h));
    }

    @Test
    void commKeyDeterministic() {
        assertArrayEquals(ZkProtocol.commKey(0, 0, 50), ZkProtocol.commKey(0, 0, 50));
        assertEquals(4, ZkProtocol.commKey(123456, 7, 50).length);
    }

    @Test
    void replyWraps() {
        assertEquals(0, ZkProtocol.nextReply(65534));
        assertEquals(5, ZkProtocol.nextReply(4));
    }
}
