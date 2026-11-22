package com.bosskin.service.ops;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import com.bosskin.service.storage.S3Service;

/**
 * Chuyển file log đã xoay vòng (không còn được ghi) lên S3 và <b>không xoá</b> bản trên máy.
 * Khoá {@code system-logs/<môi trường>/<tên file>} nằm ngoài các thư mục đọc công khai của bucket
 * ({@code company-*}{@code /avatars|images}), nên chỉ người có khoá truy cập bucket mới đọc được.
 * Gửi lỗi thì lần chạy sau thử lại; không làm hỏng việc khác.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LogArchiveService {

    private final LogTailService logTailService;
    private final S3Service s3Service;

    @Value("${logging.file.name:}")
    private String activeFile;
    @Value("${app.alerts.env-label:dev}")
    private String env;
    /**
     * Chạy nhiều bản API: mỗi bản có thư mục log riêng, tên tệp xoay vòng giống nhau → phải thêm mã bản vào khoá S3
     * (không thì chỉ log của bản lên trước được lưu). Trống = một bản, giữ khoá cũ {@code system-logs/<env>/<tệp>}.
     */
    @Value("${app.instance-id:}")
    private String instanceId;

    @Scheduled(initialDelay = 120_000, fixedDelay = 30 * 60_000)
    public void archive() {
        try {
            if (!s3Service.configured() || activeFile == null || activeFile.isBlank()) return;
            String active = Path.of(activeFile).getFileName().toString();
            for (String name : logTailService.files()) {
                if (name.equals(active)) continue; // file đang ghi: chỉ lưu sau khi xoay vòng
                String key = "system-logs/" + env + "/" + (instanceId == null || instanceId.isBlank() ? "" : instanceId.trim().replaceAll("[^A-Za-z0-9._-]", "_") + "/") + name;
                if (s3Service.exists(key)) continue;
                Path p = logTailService.resolve(name);
                if (p == null) continue;
                s3Service.putFile(key, p, name.endsWith(".gz") ? "application/gzip" : "text/plain");
                log.info("Đã lưu log {} lên S3", name);
            }
        } catch (Exception e) {
            log.warn("Lưu log lên S3 lỗi ({}), sẽ thử lại", e.getClass().getSimpleName());
        }
    }
}
