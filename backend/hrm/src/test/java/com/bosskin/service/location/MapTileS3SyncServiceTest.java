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
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Đưa ô bản đồ đang có trên đĩa lên S3 rồi dọn phần thừa: chạy thử không đụng gì; chỉ xoá bản cục bộ khi S3 đã có đúng ô đó. */
class MapTileS3SyncServiceTest {

    @TempDir Path dir;
    S3Service s3 = Mockito.mock(S3Service.class);
    MapTileService tiles;
    MapTileS3SyncService sync;
    List<int[]> valid = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        tiles = new MapTileService(s3);
        ReflectionTestUtils.setField(tiles, "upstreamUrl", "http://127.0.0.1:1/{z}/{x}/{y}.png");
        ReflectionTestUtils.setField(tiles, "userAgent", "test");
        ReflectionTestUtils.setField(tiles, "cacheDirPath", dir.toString());
        ReflectionTestUtils.setField(tiles, "maxCacheMb", 10L);
        ReflectionTestUtils.setField(tiles, "refreshAfterDays", 30L);
        ReflectionTestUtils.setField(tiles, "minZoom", 5);
        ReflectionTestUtils.setField(tiles, "maxZoom", 18);
        ReflectionTestUtils.setField(tiles, "minLat", 6.0);
        ReflectionTestUtils.setField(tiles, "maxLat", 23.6);
        ReflectionTestUtils.setField(tiles, "minLon", 102.0);
        ReflectionTestUtils.setField(tiles, "maxLon", 118.0);
        ReflectionTestUtils.setField(tiles, "s3Enabled", true);
        ReflectionTestUtils.invokeMethod(tiles, "init");
        when(s3.configured()).thenReturn(true);
        sync = new MapTileS3SyncService(tiles, s3);
        for (int a = 0; a < 32 && valid.size() < 4; a++) for (int b = 0; b < 32 && valid.size() < 4; b++)
            if (tiles.inRange(5, a, b)) valid.add(new int[]{5, a, b});
    }

    static byte[] png(int extra) {
        byte[] d = new byte[40 + extra];
        byte[] magic = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
        System.arraycopy(magic, 0, d, 0, 8);
        return d;
    }

    Path put(int[] t, byte[] data) throws Exception {
        Path f = dir.resolve(t[0] + "/" + t[1] + "/" + t[2] + ".png");
        Files.createDirectories(f.getParent());
        Files.write(f, data);
        return f;
    }

    String key(int[] t) { return "map-tiles/" + t[0] + "/" + t[1] + "/" + t[2] + ".png"; }

    @Test
    @DisplayName("Chạy thử: chỉ đếm, không ghi S3, không xoá tệp nào (kể cả khi deleteLocal)")
    void dryRunTouchesNothing() throws Exception {
        byte[] a = png(1), b = png(2);
        Path fNew = put(valid.get(0), a);
        Path fOnS3 = put(valid.get(1), b);
        Path fBad = put(valid.get(2), new byte[]{1, 2, 3});
        Path fStale = put(valid.get(3), png(3));
        Files.setLastModifiedTime(fStale, FileTime.from(Instant.now().minusSeconds(40L * 86400)));
        Path unknown = dir.resolve("readme.txt");
        Files.writeString(unknown, "x");
        Path tmp = dir.resolve("5/tile123.tmp");
        Files.write(tmp, new byte[]{1});
        Files.setLastModifiedTime(tmp, FileTime.from(Instant.now().minusSeconds(7200)));
        when(s3.contentLengthOf(key(valid.get(1)))).thenReturn((long) b.length);

        var r = sync.runBlocking(true, true);

        assertThat(r.scanned()).isEqualTo(4);
        assertThat(r.alreadyOnS3()).isEqualTo(1);
        assertThat(r.uploaded()).as("sẽ đưa lên").isEqualTo(1);
        assertThat(r.invalid()).isEqualTo(1);
        assertThat(r.staleSkipped()).isEqualTo(1);
        assertThat(r.deletedTmp()).isEqualTo(1);
        verify(s3, never()).putPublicObject(any(), any(), any(), any());
        assertThat(fNew).exists(); assertThat(fOnS3).exists(); assertThat(fBad).exists();
        assertThat(fStale).exists(); assertThat(unknown).exists(); assertThat(tmp).exists();
    }

    @Test
    @DisplayName("Áp dụng không xoá cục bộ: ô thiếu được đưa lên đúng khoá; ô đã có không ghi lại; ô hỏng / quá hạn không đưa lên; mọi tệp ô vẫn còn")
    void applyUploadsOnly() throws Exception {
        byte[] a = png(1), b = png(2);
        put(valid.get(0), a);
        put(valid.get(1), b);
        put(valid.get(2), new byte[]{1, 2, 3});
        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn(null, (long) a.length);   // chưa có → sau khi ghi có đủ
        when(s3.contentLengthOf(key(valid.get(1)))).thenReturn((long) b.length);

        var r = sync.runBlocking(false, false);

        verify(s3, times(1)).putPublicObject(eq(key(valid.get(0))), eq(a), eq("image/png"), any());
        verify(s3, never()).putPublicObject(eq(key(valid.get(1))), any(), any(), any());
        assertThat(r.uploaded()).isEqualTo(1);
        assertThat(r.alreadyOnS3()).isEqualTo(1);
        assertThat(r.invalid()).isEqualTo(1);
        assertThat(r.deletedLocal()).isZero();
        assertThat(dir.resolve("5/" + valid.get(0)[1] + "/" + valid.get(0)[2] + ".png")).exists();
        assertThat(dir.resolve("5/" + valid.get(2)[1] + "/" + valid.get(2)[2] + ".png")).as("ô hỏng chỉ xoá khi deleteLocal").exists();
    }

    @Test
    @DisplayName("Áp dụng + deleteLocal: xoá bản cục bộ của ô đã có đúng trên S3, ô hỏng, ô quá hạn, tệp tạm cũ; giữ tệp lạ; dọn thư mục rỗng")
    void applyDeletesVerifiedAndJunk() throws Exception {
        byte[] a = png(1), b = png(2);
        Path fNew = put(valid.get(0), a);
        Path fOnS3 = put(valid.get(1), b);
        Path fBad = put(valid.get(2), new byte[]{1, 2, 3});
        Path fStale = put(valid.get(3), png(3));
        Files.setLastModifiedTime(fStale, FileTime.from(Instant.now().minusSeconds(40L * 86400)));
        Path unknown = dir.resolve("readme.txt");
        Files.writeString(unknown, "x");
        Path tmp = dir.resolve("5/tile999.tmp");
        Files.write(tmp, new byte[]{1});
        Files.setLastModifiedTime(tmp, FileTime.from(Instant.now().minusSeconds(7200)));
        Path freshTmp = dir.resolve("5/tile000.tmp");
        Files.write(freshTmp, new byte[]{1});   // mới: có thể đang được ghi dở → giữ
        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn(null, (long) a.length);
        when(s3.contentLengthOf(key(valid.get(1)))).thenReturn((long) b.length);

        var r = sync.runBlocking(false, true);

        assertThat(fNew).doesNotExist();
        assertThat(fOnS3).doesNotExist();
        assertThat(fBad).doesNotExist();
        assertThat(fStale).doesNotExist();
        assertThat(tmp).doesNotExist();
        assertThat(freshTmp).exists();
        assertThat(unknown).exists();
        assertThat(r.deletedLocal()).isEqualTo(4);
        assertThat(r.deletedTmp()).isEqualTo(1);
        assertThat(r.errors()).isZero();
    }

    @Test
    @DisplayName("Ghi S3 lỗi hoặc S3 không khớp sau khi ghi → TUYỆT ĐỐI giữ bản cục bộ, tính là lỗi")
    void failureKeepsLocal() throws Exception {
        byte[] a = png(1), b = png(2);
        Path f1 = put(valid.get(0), a);
        Path f2 = put(valid.get(1), b);
        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn((Long) null);
        Mockito.doThrow(new RuntimeException("S3 down")).when(s3).putPublicObject(eq(key(valid.get(0))), any(), any(), any());
        when(s3.contentLengthOf(key(valid.get(1)))).thenReturn(null, (long) b.length + 5);   // ghi xong nhưng dung lượng lệch

        var r = sync.runBlocking(false, true);

        assertThat(f1).exists();
        assertThat(f2).exists();
        assertThat(r.errors()).isEqualTo(2);
        assertThat(r.deletedLocal()).isZero();
        assertThat(r.uploaded()).isZero();
    }

    @Test
    @DisplayName("Kế hoạch khi khởi động: dry chỉ chạy thử; upload = chạy thử + đưa lên, không xoá; upload-delete = thêm bước xoá")
    void startupPlanModes() throws Exception {
        byte[] a = png(1);
        Path f = put(valid.get(0), a);
        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn((Long) null);

        assertThat(sync.runPlan("dry")).hasSize(1);
        verify(s3, never()).putPublicObject(any(), any(), any(), any());
        assertThat(f).exists();

        // chạy thử (chưa có) → đưa lên (chưa có) → đối chiếu sau khi ghi (đã có đủ)
        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn(null, null, (long) a.length);
        var up = sync.runPlan("upload");
        assertThat(up).hasSize(2);
        verify(s3, times(1)).putPublicObject(eq(key(valid.get(0))), eq(a), eq("image/png"), any());
        assertThat(f).as("upload không xoá").exists();

        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn((long) a.length);
        var del = sync.runPlan("upload-delete");
        assertThat(del).hasSize(3);
        assertThat(f).as("upload-delete xoá sau khi đối chiếu").doesNotExist();
    }

    @Test
    @DisplayName("upload-delete mà bước đưa lên còn lỗi → KHÔNG chạy bước xoá, giữ nguyên bản cục bộ")
    void startupPlanSkipsDeleteOnErrors() throws Exception {
        Path f = put(valid.get(0), png(1));
        when(s3.contentLengthOf(key(valid.get(0)))).thenReturn((Long) null);
        Mockito.doThrow(new RuntimeException("S3 down")).when(s3).putPublicObject(any(), any(), any(), any());

        var res = sync.runPlan("upload-delete");

        assertThat(res).as("chạy thử + đưa lên, không có bước xoá").hasSize(2);
        assertThat(res.get(1).errors()).isEqualTo(1);
        assertThat(f).exists();
    }
}
