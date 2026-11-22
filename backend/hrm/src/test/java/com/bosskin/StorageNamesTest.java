package com.bosskin;

import com.bosskin.service.storage.StorageNames;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Quy ước tên tệp hệ thống tự sinh (thuần, không cần Docker). */
class StorageNamesTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 19, 17, 30, 45);

    @Test
    void punchPhoto() {
        assertEquals("punch_TEST00007_20261119-173045_in.jpg", StorageNames.build("punch", "TEST00007", AT, "in", "jpg"));
    }

    @Test
    void avatarWithoutDetail() {
        assertEquals("avatar_12_20261119-173045.png", StorageNames.build("avatar", "12", AT, null, "png"));
    }

    @Test
    void unsafeCharactersRemoved() {
        assertEquals("punch_NV7_20261119-173045.jpg", StorageNames.build("Punch", "NV 7/../é", AT, "", "JPG"));
        assertEquals("file_na_20261119-173045.bin", StorageNames.build(null, null, AT, null, "x.exe.php.sh.zip!"));
    }

    @Test
    void extOf() {
        assertEquals("png", StorageNames.extOf("Ảnh đẹp.PNG", "jpg"));
        assertEquals("jpg", StorageNames.extOf("noext", "jpg"));
        assertEquals("jpg", StorageNames.extOf(null, "jpg"));
    }
}
