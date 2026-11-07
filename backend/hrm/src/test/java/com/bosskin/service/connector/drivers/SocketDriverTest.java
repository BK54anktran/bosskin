package com.bosskin.service.connector.drivers;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phần thuần của driver TCP / UDP thô: escape, hex, ký tự kết thúc, ký tự điều khiển. */
class SocketDriverTest {

    @Test
    @DisplayName("escape: \\r \\n \\t \\\\ \\xHH thành ký tự thật; escape sai bị từ chối")
    void unescape() {
        assertThat(SocketDriver.unescape("GET\\r\\n")).isEqualTo("GET\r\n");
        assertThat(SocketDriver.unescape("a\\tb\\\\c\\x41")).isEqualTo("a\tb\\cA");
        assertThat(SocketDriver.unescape("không đổi")).isEqualTo("không đổi");
        for (String bad : new String[]{"abc\\", "\\q", "\\x4", "\\xZZ"}) {
            assertThatThrownBy(() -> SocketDriver.unescape(bad)).as(bad).hasMessageContaining("config_invalid|escape");
        }
    }

    @Test
    @DisplayName("hex: bỏ khoảng trắng, số lẻ / ký tự lạ / rỗng bị từ chối")
    void hex() {
        assertThat(SocketDriver.hexBytes("50 49 4e 47 0d0A")).containsExactly(0x50, 0x49, 0x4e, 0x47, 0x0d, 0x0a);
        for (String bad : new String[]{"", "ABC", "ZZ", "12 3"}) {
            assertThatThrownBy(() -> SocketDriver.hexBytes(bad)).as(bad).hasMessageContaining("config_invalid|request");
        }
    }

    @Test
    @DisplayName("ký tự kết thúc phản hồi và ký tự điều khiển (chống chèn lệnh qua mật khẩu / tên đăng nhập)")
    void helpers() {
        assertThat(SocketDriver.endsWith("abc\r\n".getBytes(StandardCharsets.UTF_8), "\r\n".getBytes(StandardCharsets.UTF_8))).isTrue();
        assertThat(SocketDriver.endsWith("abc".getBytes(StandardCharsets.UTF_8), "\r\n".getBytes(StandardCharsets.UTF_8))).isFalse();
        assertThat(SocketDriver.endsWith("a".getBytes(StandardCharsets.UTF_8), "abc".getBytes(StandardCharsets.UTF_8))).isFalse();
        assertThat(SocketDriver.hasControl("pass\nDELETE ALL")).isTrue();
        assertThat(SocketDriver.hasControl("pass\0")).isTrue();
        assertThat(SocketDriver.hasControl("mật khẩu 123")).isFalse();
    }
}
