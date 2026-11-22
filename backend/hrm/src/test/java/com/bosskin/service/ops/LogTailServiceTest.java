package com.bosskin.service.ops;

import org.junit.jupiter.api.Test;
import java.util.List;
import com.bosskin.service.ops.LogTailService;
import com.bosskin.service.employee.ProfileService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogTailServiceTest {

    private static final String LOG = """
        2026-10-30T09:51:47.000+07:00  INFO [aaa] c.b.X : ok
        2026-10-30T09:51:48.000+07:00 ERROR [b1dacc] c.b.Y : Lỗi không xử lý
        java.lang.NullPointerException
        \tat com.bosskin.service.employee.ProfileService.getMyProfile(ProfileService.java:42)
        2026-10-30T09:51:49.000+07:00  INFO [ccc] c.b.X : next
        """;

    @Test
    void groupsStackTraceWithItsEntryAndFiltersByText() {
        List<String> r = LogTailService.select(LOG, "b1dacc", 10);
        assertEquals(1, r.size());
        assertTrue(r.get(0).contains("NullPointerException") && r.get(0).contains("ProfileService.java:42"));
        assertTrue(!r.get(0).contains("next"));
    }

    @Test
    void returnsLastEntriesWhenNoQuery() {
        List<String> r = LogTailService.select(LOG, null, 2);
        assertEquals(2, r.size());
        assertTrue(r.get(1).contains("next"));
    }
}
