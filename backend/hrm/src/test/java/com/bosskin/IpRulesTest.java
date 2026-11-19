package com.bosskin;

import com.bosskin.core.IpRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Danh sách IP được phép của chấm công (thuần, không cần Docker). */
class IpRulesTest {

    @Test
    void exactAndCidrIpv4() {
        String list = "203.0.113.10\n198.51.100.0/24";
        assertTrue(IpRules.matches("203.0.113.10", list));
        assertFalse(IpRules.matches("203.0.113.11", list));
        assertTrue(IpRules.matches("198.51.100.77", list));
        assertFalse(IpRules.matches("198.51.101.1", list));
    }

    @Test
    void cidrNotOnByteBoundary() {
        assertTrue(IpRules.matches("10.0.0.5", "10.0.0.0/29"));
        assertFalse(IpRules.matches("10.0.0.9", "10.0.0.0/29"));
        assertTrue(IpRules.matches("1.2.3.4", "0.0.0.0/0"));
    }

    @Test
    void ipv6AndMapped() {
        assertTrue(IpRules.matches("2001:db8::1", "2001:db8::/32"));
        assertFalse(IpRules.matches("2001:db9::1", "2001:db8::/32"));
        assertTrue(IpRules.matches("::ffff:203.0.113.10", "203.0.113.10"));
    }

    @Test
    void normalizeSplitsDedupesAndRejectsBad() {
        assertEquals("203.0.113.10\n198.51.100.0/24", IpRules.normalize("203.0.113.10, 198.51.100.0/24;203.0.113.10"));
        assertNull(IpRules.normalize("   "));
        assertNull(IpRules.normalize(null));
        assertEquals("error.ip.invalid|999.1.1.1", assertThrows(IllegalArgumentException.class, () -> IpRules.normalize("999.1.1.1")).getMessage());
        assertEquals("error.ip.invalid|10.0.0.0/33", assertThrows(IllegalArgumentException.class, () -> IpRules.normalize("10.0.0.0/33")).getMessage());
        assertEquals("error.ip.invalid|example.com", assertThrows(IllegalArgumentException.class, () -> IpRules.normalize("example.com")).getMessage());
    }

    @Test
    void tooManyEntries() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 51; i++) sb.append("10.0.0.").append(i).append('\n');
        assertEquals("error.ip.too_many|50", assertThrows(IllegalArgumentException.class, () -> IpRules.normalize(sb.toString())).getMessage());
    }

    @Test
    void unreadableClientIpNeverMatches() {
        assertFalse(IpRules.matches(null, "10.0.0.1"));
        assertFalse(IpRules.matches("unknown", "10.0.0.1"));
        assertFalse(IpRules.matches("10.0.0.1", ""));
        assertFalse(IpRules.isAddress("example.com"));
        assertTrue(IpRules.isAddress("10.0.0.1"));
    }
}
