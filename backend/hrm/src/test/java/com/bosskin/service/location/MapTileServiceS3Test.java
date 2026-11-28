package com.bosskin.service.location;

import com.bosskin.service.storage.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ô bản đồ lưu thêm lên S3 (cùng bucket kho tài liệu, thư mục map-tiles): địa chỉ gốc cho app + ghi nền một lần. */
class MapTileServiceS3Test {

    @TempDir Path dir;
    S3Service s3 = Mockito.mock(S3Service.class);
    MapTileService svc;
    int z = 5, x, y;

    @BeforeEach
    void setUp() throws Exception {
        svc = new MapTileService(s3);
        ReflectionTestUtils.setField(svc, "upstreamUrl", "http://127.0.0.1:1/{z}/{x}/{y}.png");
        ReflectionTestUtils.setField(svc, "userAgent", "test");
        ReflectionTestUtils.setField(svc, "cacheDirPath", dir.toString());
        ReflectionTestUtils.setField(svc, "maxCacheMb", 10L);
        ReflectionTestUtils.setField(svc, "refreshAfterDays", 30L);
        ReflectionTestUtils.setField(svc, "minZoom", 5);
        ReflectionTestUtils.setField(svc, "maxZoom", 18);
        ReflectionTestUtils.setField(svc, "minLat", 6.0);
        ReflectionTestUtils.setField(svc, "maxLat", 23.6);
        ReflectionTestUtils.setField(svc, "minLon", 102.0);
        ReflectionTestUtils.setField(svc, "maxLon", 118.0);
        ReflectionTestUtils.setField(svc, "rateLimitPerMinute", 600);
        ReflectionTestUtils.setField(svc, "maxConcurrentUpstream", 4);
        ReflectionTestUtils.setField(svc, "s3Enabled", true);
        ReflectionTestUtils.setField(svc, "s3Prefix", "map-tiles");
        ReflectionTestUtils.setField(svc, "publicBaseUrl", "");
        ReflectionTestUtils.invokeMethod(svc, "init");
        outer:
        for (int a = 0; a < 32; a++) for (int b = 0; b < 32; b++) if (svc.inRange(z, a, b)) { x = a; y = b; break outer; }
    }

    @Test
    @DisplayName("Địa chỉ gốc: S3 chưa cấu hình hoặc tắt → null; cấu hình → suy ra từ bucket; có địa chỉ riêng (CDN) thì dùng, bỏ dấu / cuối")
    void s3BaseUrl() {
        when(s3.configured()).thenReturn(false);
        assertThat(svc.s3BaseUrl()).isNull();

        when(s3.configured()).thenReturn(true);
        when(s3.publicUrl("map-tiles")).thenReturn("https://b.s3.ap-southeast-1.amazonaws.com/map-tiles");
        assertThat(svc.s3BaseUrl()).isEqualTo("https://b.s3.ap-southeast-1.amazonaws.com/map-tiles");

        ReflectionTestUtils.setField(svc, "publicBaseUrl", "https://cdn.example.com/map-tiles/");
        assertThat(svc.s3BaseUrl()).isEqualTo("https://cdn.example.com/map-tiles");

        ReflectionTestUtils.setField(svc, "s3Enabled", false);
        assertThat(svc.s3BaseUrl()).isNull();
    }

    @Test
    @DisplayName("Ô có sẵn trong cache đĩa → trả ngay và ghi lên S3 đúng một lần (khoá map-tiles/z/x/y.png, image/png, cache 30 ngày)")
    void cachedTile_publishedOnce() throws Exception {
        when(s3.configured()).thenReturn(true);
        Path f = dir.resolve(z + "/" + x + "/" + y + ".png");
        Files.createDirectories(f.getParent());
        byte[] png = {1, 2, 3, 4};
        Files.write(f, png);

        var r1 = svc.getTile(z, x, y, "u:1");
        var r2 = svc.getTile(z, x, y, "u:1");

        assertThat(r1.status()).isEqualTo(MapTileService.Status.OK);
        assertThat(r1.body()).isEqualTo(png);
        assertThat(r2.status()).isEqualTo(MapTileService.Status.OK);
        String key = "map-tiles/" + z + "/" + x + "/" + y + ".png";
        verify(s3, timeout(2000).times(1)).putPublicObject(eq(key), eq(png), eq("image/png"), eq("public, max-age=2592000"));
    }

    @Test
    @DisplayName("S3 tắt thì không ghi; ghi S3 lỗi vẫn trả ô cho người dùng và lần sau thử lại")
    void disabledOrFailing() throws Exception {
        Path f = dir.resolve(z + "/" + x + "/" + y + ".png");
        Files.createDirectories(f.getParent());
        Files.write(f, new byte[]{9});

        when(s3.configured()).thenReturn(true);
        ReflectionTestUtils.setField(svc, "s3Enabled", false);
        assertThat(svc.getTile(z, x, y, "u:2").status()).isEqualTo(MapTileService.Status.OK);
        verify(s3, never()).putPublicObject(any(), any(), any(), any());

        ReflectionTestUtils.setField(svc, "s3Enabled", true);
        Mockito.doThrow(new RuntimeException("S3 down")).when(s3).putPublicObject(any(), any(), any(), any());
        assertThat(svc.getTile(z, x, y, "u:2").status()).isEqualTo(MapTileService.Status.OK);
        verify(s3, timeout(2000).times(1)).putPublicObject(any(), any(), any(), any());
        Thread.sleep(200);
        assertThat(svc.getTile(z, x, y, "u:2").status()).isEqualTo(MapTileService.Status.OK);
        verify(s3, timeout(2000).times(2)).putPublicObject(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Ô đã ghi quá 10 phút mà vẫn được xin qua API (S3 mất ô) → ghi lại")
    void republishesAfterWindow() throws Exception {
        when(s3.configured()).thenReturn(true);
        Path f = dir.resolve(z + "/" + x + "/" + y + ".png");
        Files.createDirectories(f.getParent());
        Files.write(f, new byte[]{7});

        svc.getTile(z, x, y, "u:3");
        verify(s3, timeout(2000).times(1)).putPublicObject(any(), any(), any(), any());
        java.util.Map<String, Long> published = (java.util.Map<String, Long>) ReflectionTestUtils.getField(svc, "publishedKeys");
        published.replaceAll((k, v) -> System.currentTimeMillis() - 11 * 60_000L);

        svc.getTile(z, x, y, "u:3");
        verify(s3, timeout(2000).times(2)).putPublicObject(any(), any(), any(), any());
    }
}
