package com.bosskin.service.location;

import com.bosskin.service.storage.S3Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Việc chạy MỘT LẦN (system admin): đưa các ô bản đồ đang có trên đĩa API lên S3 (thư mục map-tiles/) rồi dọn phần thừa.
 *
 * <p>An toàn theo thiết kế:
 * <ul>
 *   <li>Mặc định chạy thử ({@code dryRun}): chỉ đếm, không ghi, không xoá.</li>
 *   <li>Chỉ đụng tệp đúng dạng {@code <z>/<x>/<y>.png} trong thư mục cache; tệp lạ giữ nguyên. Khoá S3 dựng từ ba số z/x/y, không từ tên tệp.</li>
 *   <li>Chỉ xoá bản cục bộ ({@code deleteLocal}) SAU KHI đã đối chiếu S3 có đúng ô đó với đúng dung lượng.</li>
 *   <li>Ô hỏng (không phải PNG, ngoài vùng phục vụ) không bao giờ đưa lên S3; ô quá hạn làm mới không đưa lên (sẽ tải lại mới khi có người xem).
 *       Cả hai chỉ bị xoá khi {@code deleteLocal}. Tệp tạm {@code tile*.tmp} cũ hơn 1 giờ (sót do ghi dở) bị xoá khi áp dụng thật.</li>
 *   <li>Không đụng gì ngoài cache ô bản đồ: không có dữ liệu khách, không có tài liệu.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MapTileS3SyncService {

    private static final Pattern TILE = Pattern.compile("(\\d{1,2})/(\\d{1,7})/(\\d{1,7})\\.png");
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};

    private final MapTileService tiles;
    private final S3Service s3;

    /**
     * Chạy một lần lúc khởi động, bật bằng biến môi trường (không cần tài khoản system admin): {@code MAP_TILE_S3_SYNC_ON_START}.
     * Trống = tắt. {@code dry}: chỉ đếm, ghi vào log. {@code upload}: chạy thử rồi đưa các ô còn thiếu lên S3 (không xoá gì).
     * {@code upload-delete}: như upload, rồi CHỈ KHI đưa lên không có lỗi nào mới xoá bản cục bộ đã có đúng trên S3 + ô hỏng / quá hạn + tệp tạm cũ.
     * Kết quả nằm trong log ("Đồng bộ ô bản đồ lên S3 ..."). Chạy xong nên bỏ biến để khỏi chạy lại mỗi lần khởi động (chạy lặp vẫn an toàn).
     */
    @org.springframework.beans.factory.annotation.Value("${app.map-tiles.s3-sync-on-start:}")
    private String syncOnStart;

    /** Kết quả / tiến độ. Chạy thử: {@code uploaded} = số ô SẼ đưa lên, {@code deletedLocal} / {@code freedBytes} = sẽ xoá. */
    public record Result(String state, boolean dryRun, boolean deleteLocal, long scanned, long alreadyOnS3, long uploaded,
                         long staleSkipped, long invalid, long deletedLocal, long deletedTmp, long freedBytes, long errors,
                         String startedAt, String finishedAt, String message) {}

    private volatile Result current = new Result("IDLE", true, false, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null);
    private volatile boolean running;

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    void onReady() {
        String mode = syncOnStart == null ? "" : syncOnStart.strip().toLowerCase();
        if (mode.isEmpty()) return;
        if (!List.of("dry", "upload", "upload-delete").contains(mode)) {
            log.warn("MAP_TILE_S3_SYNC_ON_START không hợp lệ ({}): dùng dry | upload | upload-delete — bỏ qua", mode);
            return;
        }
        if (!tiles.s3Usable()) {
            log.warn("MAP_TILE_S3_SYNC_ON_START={} nhưng S3 chưa cấu hình / đã tắt — bỏ qua", mode);
            return;
        }
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(60_000);   // để API khởi động xong và nhận request trước
                runPlan(mode);
            } catch (Exception e) {
                log.warn("Đồng bộ ô bản đồ lên S3 (khi khởi động, {}) lỗi: {}", mode, e.getMessage());
            }
        }, "map-tile-s3-sync-startup");
        t.setDaemon(true);
        t.start();
    }

    /** Thực hiện kế hoạch theo chế độ; trả các kết quả đã chạy theo thứ tự (test kiểm). Xoá chỉ khi bước đưa lên không lỗi. */
    List<Result> runPlan(String mode) throws IOException {
        List<Result> done = new ArrayList<>();
        done.add(runBlocking(true, "upload-delete".equals(mode)));
        if ("dry".equals(mode)) return done;
        Result up = runBlocking(false, false);
        done.add(up);
        if ("upload-delete".equals(mode)) {
            if (up.errors() == 0) {
                done.add(runBlocking(false, true));
            } else {
                log.warn("Bỏ qua bước xoá: đưa lên S3 còn {} lỗi — giữ nguyên bản cục bộ", up.errors());
            }
        }
        return done;
    }

    public Result status() { return current; }

    /** Bắt đầu chạy nền; đang chạy thì trả trạng thái hiện tại. */
    public synchronized Result start(boolean dryRun, boolean deleteLocal) {
        if (running) return current;
        if (!tiles.s3Usable()) {
            current = new Result("FAILED", dryRun, deleteLocal, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, "S3 chưa cấu hình hoặc đã tắt (MAP_TILE_S3_ENABLED)");
            return current;
        }
        running = true;
        current = new Result("RUNNING", dryRun, deleteLocal, 0, 0, 0, 0, 0, 0, 0, 0, 0, Instant.now().toString(), null, null);
        Thread t = new Thread(() -> {
            try {
                current = runBlocking(dryRun, deleteLocal);
            } catch (Exception e) {
                log.warn("Đồng bộ ô bản đồ lên S3 lỗi: {}", e.getMessage());
                Result c = current;
                current = new Result("FAILED", dryRun, deleteLocal, c.scanned(), c.alreadyOnS3(), c.uploaded(), c.staleSkipped(), c.invalid(),
                    c.deletedLocal(), c.deletedTmp(), c.freedBytes(), c.errors(), c.startedAt(), Instant.now().toString(), e.getMessage());
            } finally {
                running = false;
            }
        }, "map-tile-s3-sync");
        t.setDaemon(true);
        t.start();
        return current;
    }

    /** Chạy đồng bộ (test gọi trực tiếp). */
    Result runBlocking(boolean dryRun, boolean deleteLocal) throws IOException {
        String started = Instant.now().toString();
        Path root = tiles.cacheDirectory();
        long scanned = 0, onS3 = 0, uploaded = 0, stale = 0, invalid = 0, delLocal = 0, delTmp = 0, freed = 0, errors = 0;
        List<Path> files;
        try (Stream<Path> s = Files.walk(root)) {
            files = s.filter(Files::isRegularFile).toList();
        }
        long tmpCutoff = System.currentTimeMillis() - 3_600_000L;
        for (Path p : files) {
            String name = p.getFileName().toString();
            long size = sizeOf(p);
            if (name.startsWith("tile") && name.endsWith(".tmp")) {
                if (lastModified(p) < tmpCutoff) {
                    if (dryRun || deleteQuietly(p)) { delTmp++; freed += size; }
                }
                continue;
            }
            Matcher m = TILE.matcher(root.relativize(p).toString().replace('\\', '/'));
            if (!m.matches()) continue;   // tệp lạ: giữ nguyên
            scanned++;
            int z = Integer.parseInt(m.group(1)), x = Integer.parseInt(m.group(2)), y = Integer.parseInt(m.group(3));
            byte[] data;
            try {
                data = Files.readAllBytes(p);
            } catch (IOException e) { errors++; continue; }

            boolean removable;          // bản cục bộ này có thể xoá khi deleteLocal
            if (!tiles.inRange(z, x, y) || !isPng(data)) {
                invalid++;
                removable = true;
            } else if (tiles.staleFile(p)) {
                stale++;
                removable = true;
            } else {
                String key = "map-tiles/" + z + "/" + x + "/" + y + ".png";
                try {
                    Long remote = s3.contentLengthOf(key);
                    if (remote != null && remote == data.length) {
                        onS3++;
                    } else if (dryRun) {
                        uploaded++;
                    } else {
                        s3.putPublicObject(key, data, "image/png", "public, max-age=" + java.util.concurrent.TimeUnit.DAYS.toSeconds(30));
                        Long after = s3.contentLengthOf(key);
                        if (after == null || after != data.length) throw new IOException("S3 không khớp sau khi ghi: " + key);
                        uploaded++;
                    }
                    removable = true;   // đã (hoặc sẽ) có đúng trên S3
                } catch (Exception e) {
                    errors++;
                    removable = false;  // ghi / đối chiếu lỗi → TUYỆT ĐỐI giữ bản cục bộ
                    log.warn("Ô {}/{}/{}: {}", z, x, y, e.getMessage());
                }
            }
            if (deleteLocal && removable && (dryRun || deleteQuietly(p))) {
                delLocal++;
                freed += size;
                if (!dryRun) tiles.localFileRemoved(size);
            }
            current = new Result("RUNNING", dryRun, deleteLocal, scanned, onS3, uploaded, stale, invalid, delLocal, delTmp, freed, errors, started, null, null);
        }
        if (!dryRun && (deleteLocal || delTmp > 0)) removeEmptyDirs(root);
        log.info("Đồng bộ ô bản đồ lên S3 ({}): quét {}, đã có {}, đưa lên {}, quá hạn {}, hỏng {}, xoá cục bộ {}, xoá tệp tạm {}, lỗi {}",
            dryRun ? "chạy thử" : "áp dụng", scanned, onS3, uploaded, stale, invalid, delLocal, delTmp, errors);
        return new Result("DONE", dryRun, deleteLocal, scanned, onS3, uploaded, stale, invalid, delLocal, delTmp, freed, errors, started,
            Instant.now().toString(), null);
    }

    private static boolean isPng(byte[] d) {
        if (d.length < PNG_MAGIC.length + 12) return false;
        for (int i = 0; i < PNG_MAGIC.length; i++) if (d[i] != PNG_MAGIC[i]) return false;
        return true;
    }

    private static boolean deleteQuietly(Path p) {
        try { return Files.deleteIfExists(p) || true; } catch (IOException e) { return false; }
    }

    private static long sizeOf(Path p) {
        try { return Files.size(p); } catch (IOException e) { return 0; }
    }

    private static long lastModified(Path p) {
        try { return Files.getLastModifiedTime(p).toMillis(); } catch (IOException e) { return Long.MAX_VALUE; }
    }

    private static void removeEmptyDirs(Path root) {
        try (Stream<Path> s = Files.walk(root)) {
            List<Path> dirs = new ArrayList<>(s.filter(Files::isDirectory).filter(d -> !d.equals(root)).toList());
            dirs.sort(Comparator.comparingInt((Path d) -> d.getNameCount()).reversed());
            for (Path d : dirs) {
                try (Stream<Path> c = Files.list(d)) {
                    if (c.findAny().isEmpty()) Files.deleteIfExists(d);
                }
            }
        } catch (IOException ignored) { }
    }
}
