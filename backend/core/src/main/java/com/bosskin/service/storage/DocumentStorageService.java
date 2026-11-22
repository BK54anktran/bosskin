package com.bosskin.service.storage;

import com.bosskin.config.S3Properties;
import com.bosskin.dto.storage.StorageLinkDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Bước N — kho file tài liệu nhân sự, luôn riêng tư (không có URL công khai).
 * <ul>
 *   <li>{@code S3}: object không public, link = presigned GET hết hạn sau {@code app.documents.link-ttl-seconds}.</li>
 *   <li>{@code LOCAL} (dev / test, hoặc khi chưa cấu hình bucket): file trong {@code app.documents.local-dir},
 *       link = {@code /api/v1/public/document-files?t=} kèm token ký HMAC có hạn.</li>
 * </ul>
 * {@code app.documents.storage} = s3 | local; để trống thì có bucket → S3, không → LOCAL.
 */
@Slf4j
@Service
public class DocumentStorageService {

    public static final String LOCAL_PATH = "/api/v1/public/document-files";

    public enum Mode { S3, LOCAL }

    public record StoredFile(byte[] bytes, String fileName, String contentType) {}

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final S3Properties s3Props;
    private final Clock clock;
    private final Mode mode;
    private final Path localDir;
    private final Duration ttl;
    private final byte[] secret;

    public DocumentStorageService(S3Client s3Client, S3Presigner presigner, S3Properties s3Props, Clock clock,
                                  @Value("${app.documents.storage:}") String storage,
                                  @Value("${app.documents.local-dir:${java.io.tmpdir}/bosskin-documents}") String localDir,
                                  @Value("${app.documents.link-ttl-seconds:300}") long ttlSeconds,
                                  @Value("${app.jwt.secret:}") String jwtSecret) {
        this.s3Client = s3Client;
        this.presigner = presigner;
        this.s3Props = s3Props;
        this.clock = clock;
        boolean hasBucket = s3Props.getBucket() != null && !s3Props.getBucket().isBlank();
        this.mode = "local".equalsIgnoreCase(storage) ? Mode.LOCAL
            : "s3".equalsIgnoreCase(storage) ? Mode.S3
            : hasBucket ? Mode.S3 : Mode.LOCAL;
        this.localDir = Path.of(localDir);
        this.ttl = Duration.ofSeconds(ttlSeconds);
        this.secret = ("documents:" + jwtSecret).getBytes(StandardCharsets.UTF_8);
        log.info("Kho tài liệu nhân sự: {}{}", mode, mode == Mode.LOCAL ? " (" + this.localDir + ")" : "");
    }

    public Mode mode() { return mode; }

    /**
     * Xoá HẾT tệp của một công ty (RetentionService): tệp của các module (tài liệu, tệp đính kèm…) ở {@code documents/<id>/} (kho đang dùng) và
     * ảnh / tệp tải lên ở {@code company-<id>/} (chỉ có trên S3). Trả số tệp đã xoá; lỗi từng tệp chỉ ghi log (dữ liệu DB đã xoá rồi).
     */
    public int deleteCompanyFiles(Long companyId) {
        int n = 0;
        if (companyId == null || companyId <= 0) return 0;
        if (mode == Mode.S3) {
            n += deleteS3Prefix("documents/" + companyId + "/");
        } else {
            n += deleteLocalDir(localDir.resolve("documents/" + companyId));
        }
        if (s3Props.getBucket() != null && !s3Props.getBucket().isBlank()) {
            n += deleteS3Prefix("company-" + companyId + "/");
        }
        return n;
    }

    private int deleteS3Prefix(String prefix) {
        int deleted = 0;
        try {
            String token = null;
            do {
                var resp = s3Client.listObjectsV2(software.amazon.awssdk.services.s3.model.ListObjectsV2Request.builder()
                    .bucket(s3Props.getBucket()).prefix(prefix).continuationToken(token).build());
                var objs = resp.contents();
                if (!objs.isEmpty()) {
                    var ids = objs.stream().map(o -> software.amazon.awssdk.services.s3.model.ObjectIdentifier.builder().key(o.key()).build()).toList();
                    s3Client.deleteObjects(software.amazon.awssdk.services.s3.model.DeleteObjectsRequest.builder().bucket(s3Props.getBucket())
                        .delete(software.amazon.awssdk.services.s3.model.Delete.builder().objects(ids).build()).build());
                    deleted += ids.size();
                }
                token = Boolean.TRUE.equals(resp.isTruncated()) ? resp.nextContinuationToken() : null;
            } while (token != null);
        } catch (RuntimeException e) {
            log.warn("Xoá tệp kho S3 tiền tố {} lỗi: {}", prefix, e.getClass().getSimpleName());
        }
        return deleted;
    }

    private int deleteLocalDir(Path dir) {
        if (!Files.isDirectory(dir)) return 0;
        int[] n = {0};
        try (var walk = Files.walk(dir)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try { if (Files.deleteIfExists(p) && !Files.isDirectory(p)) n[0]++; } catch (IOException e) { log.warn("Không xoá được {}", p.getFileName()); }
            });
        } catch (IOException e) {
            log.warn("Xoá thư mục tài liệu local lỗi: {}", e.getClass().getSimpleName());
        }
        return n[0];
    }

    private StorageRegistry registry;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setRegistry(StorageRegistry registry) { this.registry = registry; }

    /** Lưu file và ghi sổ tệp (kích thước, loại, người tạo) để thống kê dung lượng. {@code category}: xem {@link StorageRegistry}. */
    public String store(Long companyId, byte[] bytes, String fileName, String contentType, String category, Long createdBy) {
        return store(companyId, bytes, fileName, contentType, category, createdBy, null);
    }

    /** Như trên, kèm thư mục người dùng tự tạo chứa tệp. */
    public String store(Long companyId, byte[] bytes, String fileName, String contentType, String category, Long createdBy, Long folderId) {
        String key = store(companyId, bytes, fileName, contentType);
        if (registry != null) registry.record(companyId, key, category, bytes.length, fileName, contentType, createdBy, folderId);
        return key;
    }

    /** Đọc nội dung một tệp trong kho (dùng gói nhiều tệp thành zip). */
    public byte[] read(String key) {
        if (key == null || key.contains("..") || key.contains("\\")) throw new IllegalArgumentException("invalid storage key");
        try {
            if (mode == Mode.S3) {
                return s3Client.getObjectAsBytes(software.amazon.awssdk.services.s3.model.GetObjectRequest.builder()
                    .bucket(s3Props.getBucket()).key(key).build()).asByteArray();
            }
            return Files.readAllBytes(localDir.resolve(key));
        } catch (IOException | RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.storage.file_not_found");
        }
    }

    /** Xoá HẲN một tệp khỏi kho (không hoàn tác; S3 có bật phiên bản thì còn bản cũ theo vòng đời của bucket). Không có tệp = coi như đã xoá. */
    public void delete(String key) {
        if (key == null || key.contains("..") || key.contains("\\")) throw new IllegalArgumentException("invalid storage key");
        try {
            if (mode == Mode.S3) {
                s3Client.deleteObject(software.amazon.awssdk.services.s3.model.DeleteObjectRequest.builder()
                    .bucket(s3Props.getBucket()).key(key).build());
            } else {
                Files.deleteIfExists(localDir.resolve(key));
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.storage.delete_failed");
        }
    }

    /** Một tệp trong kho (để quét đối chiếu sổ tệp). */
    public record Entry(String key, long size) {}

    /** Liệt kê tệp dưới tiền tố (S3: ListObjectsV2 theo trang; LOCAL: duyệt thư mục). Không đọc nội dung. */
    public java.util.List<Entry> list(String prefix) {
        java.util.List<Entry> out = new java.util.ArrayList<>();
        if (mode == Mode.S3) {
            String token = null;
            do {
                var req = software.amazon.awssdk.services.s3.model.ListObjectsV2Request.builder()
                    .bucket(s3Props.getBucket()).prefix(prefix).continuationToken(token).build();
                var res = s3Client.listObjectsV2(req);
                for (var o : res.contents()) {
                    if (!o.key().endsWith("/")) out.add(new Entry(o.key(), o.size() == null ? 0 : o.size()));
                }
                token = Boolean.TRUE.equals(res.isTruncated()) ? res.nextContinuationToken() : null;
            } while (token != null);
        } else {
            Path root = localDir.resolve(prefix);
            if (Files.isDirectory(root)) {
                try (var walk = Files.walk(root)) {
                    walk.filter(Files::isRegularFile).forEach(f -> {
                        try { out.add(new Entry(localDir.relativize(f).toString().replace('\\', '/'), Files.size(f))); }
                        catch (IOException ignored) { }
                    });
                } catch (IOException e) {
                    log.warn("Liệt kê kho local lỗi: {}", e.getClass().getSimpleName());
                }
            }
        }
        return out;
    }

    /** Lưu file, trả khoá (không ghi sổ tệp — dùng bản có {@code category} khi tệp thuộc một công ty). */
    public String store(Long companyId, byte[] bytes, String fileName, String contentType) {
        String ext = fileName != null && fileName.contains(".") ? fileName.substring(fileName.lastIndexOf('.')).toLowerCase() : "";
        if (!ext.matches("\\.[a-z0-9]{1,8}")) ext = "";
        String key = "documents/" + companyId + "/" + UUID.randomUUID() + ext;
        if (mode == Mode.S3) {
            s3Client.putObject(PutObjectRequest.builder().bucket(s3Props.getBucket()).key(key)
                .contentType(contentType).contentLength((long) bytes.length).build(), RequestBody.fromBytes(bytes));
        } else {
            try {
                Path p = localDir.resolve(key);
                Files.createDirectories(p.getParent());
                Files.write(p, bytes);
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.s3.upload_failed");
            }
        }
        return key;
    }

    /** Khoá có tồn tại trong kho không (S3: HEAD; LOCAL: tệp). Lỗi mạng / quyền coi như không có — người gọi sẽ ghi lại. */
    public boolean exists(String key) {
        checkKey(key);
        if (mode == Mode.S3) {
            try {
                s3Client.headObject(software.amazon.awssdk.services.s3.model.HeadObjectRequest.builder().bucket(s3Props.getBucket()).key(key).build());
                return true;
            } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
                return false;
            } catch (RuntimeException e) {
                log.warn("HEAD {} lỗi: {}", key, e.getClass().getSimpleName());
                return false;
            }
        }
        return Files.isRegularFile(localDir.resolve(key));
    }

    /** Lưu file theo KHOÁ CHO TRƯỚC (bộ nhớ đệm phiếu in dùng khoá theo mã băm nội dung); khoá phải nằm dưới {@code documents/}. */
    public void storeAt(String key, byte[] bytes, String contentType) {
        checkKey(key);
        if (mode == Mode.S3) {
            s3Client.putObject(PutObjectRequest.builder().bucket(s3Props.getBucket()).key(key)
                .contentType(contentType).contentLength((long) bytes.length).build(), RequestBody.fromBytes(bytes));
        } else {
            try {
                Path p = localDir.resolve(key);
                Files.createDirectories(p.getParent());
                Files.write(p, bytes);
            } catch (IOException e) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.s3.upload_failed");
            }
        }
    }

    /**
     * Dọn bộ nhớ đệm phiếu in: xoá tệp dưới {@code documents/<số>/print/} chưa đổi quá {@code maxAge} (khoá theo mã băm nên tệp cũ chỉ là bản đã bị thay).
     * Chỉ đụng thư mục {@code print/}, không bao giờ động tới tệp của các module khác. Trả số tệp đã xoá.
     */
    public int purgePrintCache(Duration maxAge) {
        Instant cutoff = clock.instant().minus(maxAge);
        int deleted = 0;
        if (mode == Mode.S3) {
            try {
                String token = null;
                do {
                    var resp = s3Client.listObjectsV2(software.amazon.awssdk.services.s3.model.ListObjectsV2Request.builder()
                        .bucket(s3Props.getBucket()).prefix("documents/").continuationToken(token).build());
                    var old = resp.contents().stream()
                        .filter(o -> o.key().matches("documents/\\d+/print/.+") && o.lastModified() != null && o.lastModified().isBefore(cutoff))
                        .map(o -> software.amazon.awssdk.services.s3.model.ObjectIdentifier.builder().key(o.key()).build()).toList();
                    if (!old.isEmpty()) {
                        s3Client.deleteObjects(software.amazon.awssdk.services.s3.model.DeleteObjectsRequest.builder().bucket(s3Props.getBucket())
                            .delete(software.amazon.awssdk.services.s3.model.Delete.builder().objects(old).build()).build());
                        deleted += old.size();
                    }
                    token = Boolean.TRUE.equals(resp.isTruncated()) ? resp.nextContinuationToken() : null;
                } while (token != null);
            } catch (RuntimeException e) {
                log.warn("Dọn bộ nhớ đệm phiếu in (S3) lỗi: {}", e.getClass().getSimpleName());
            }
            return deleted;
        }
        Path root = localDir.resolve("documents");
        if (!Files.isDirectory(root)) return 0;
        try (var walk = Files.walk(root)) {
            for (Path p : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                String rel = root.relativize(p).toString().replace('\\', '/');
                if (!rel.matches("\\d+/print/.+")) continue;
                try {
                    if (Files.getLastModifiedTime(p).toInstant().isBefore(cutoff) && Files.deleteIfExists(p)) deleted++;
                } catch (IOException e) {
                    log.warn("Không xoá được tệp đệm {}", p.getFileName());
                }
            }
        } catch (IOException e) {
            log.warn("Dọn bộ nhớ đệm phiếu in (local) lỗi: {}", e.getClass().getSimpleName());
        }
        return deleted;
    }

    private static void checkKey(String key) {
        if (key == null || !key.startsWith("documents/") || key.contains("..") || key.contains("\\"))
            throw new IllegalArgumentException("invalid storage key");
    }

    /** Ảnh JPEG / PNG / WebP / GIF mở thẳng trong thẻ trình duyệt (không tải về); SVG và loại khác luôn tải về. */
    public static boolean showInline(String contentType) {
        if (contentType == null) return false;
        String t = contentType.toLowerCase();
        return t.equals("image/jpeg") || t.equals("image/png") || t.equals("image/webp") || t.equals("image/gif");
    }

    /** Link ký tạm để xem / tải. */
    public StorageLinkDTO link(String key, String fileName, String contentType) {
        Instant expires = clock.instant().plus(ttl);
        if (mode == Mode.S3) {
            GetObjectRequest get = GetObjectRequest.builder().bucket(s3Props.getBucket()).key(key)
                .responseContentType(contentType)
                .responseContentDisposition((showInline(contentType) ? "inline" : "attachment") + "; filename*=UTF-8''" + encode(fileName))
                .build();
            String url = presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(ttl).getObjectRequest(get).build()).url().toString();
            return new StorageLinkDTO(url, expires, fileName);
        }
        String payload = key + "\n" + expires.getEpochSecond() + "\n" + fileName + "\n" + contentType;
        String token = b64(payload.getBytes(StandardCharsets.UTF_8)) + "." + b64(hmac(payload));
        return new StorageLinkDTO(LOCAL_PATH + "?t=" + token, expires, fileName);
    }

    /** Đọc file theo token của link LOCAL; sai chữ ký → 403, quá hạn → 410. */
    public StoredFile readLocal(String token) {
        if (mode != Mode.LOCAL || token == null || !token.contains(".")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.document.link_invalid");
        }
        int dot = token.indexOf('.');
        byte[] payloadBytes;
        byte[] sig;
        try {
            payloadBytes = Base64.getUrlDecoder().decode(token.substring(0, dot));
            sig = Base64.getUrlDecoder().decode(token.substring(dot + 1));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.document.link_invalid");
        }
        String payload = new String(payloadBytes, StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(hmac(payload), sig)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.document.link_invalid");
        }
        String[] parts = payload.split("\n", 4);
        if (parts.length != 4) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.document.link_invalid");
        if (clock.instant().getEpochSecond() > Long.parseLong(parts[1])) {
            throw new ResponseStatusException(HttpStatus.GONE, "error.document.link_expired");
        }
        try {
            return new StoredFile(Files.readAllBytes(localDir.resolve(parts[0])), parts[2], parts[3]);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "error.document.not_found");
        }
    }

    private byte[] hmac(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String encode(String s) {
        return URLEncoder.encode(s == null ? "file" : s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
