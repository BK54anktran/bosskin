package com.bosskin.service.storage;

import com.bosskin.config.S3Properties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class S3Service {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif"
    );
    private static final Set<String> ALLOWED_DOC_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final S3Client s3Client;
    private final S3Properties props;

    /**
     * Upload ảnh (avatar, hình đính kèm). Trả về public URL.
     */
    public String uploadImage(MultipartFile file, String folder) {
        validateFile(file, ALLOWED_IMAGE_TYPES);
        return upload(file, folder);
    }

    /**
     * Upload file tài liệu (PDF, Word, Excel). Trả về public URL.
     */
    public String uploadDocument(MultipartFile file, String folder) {
        validateFile(file, ALLOWED_DOC_TYPES);
        return upload(file, folder);
    }

    /**
     * Upload raw bytes (không validate type/size). Dùng cho file Excel nội bộ.
     * Trả về public URL.
     */
    public String uploadRaw(byte[] bytes, String folder, String filename, String contentType) {
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf('.')) : "";
        String key = folder + "/" + UUID.randomUUID() + ext;
        PutObjectRequest req = PutObjectRequest.builder()
                .bucket(props.getBucket())
                .key(key)
                .contentType(contentType)
                .contentLength((long) bytes.length)
                .build();
        s3Client.putObject(req, RequestBody.fromBytes(bytes));
        return buildPublicUrl(key);
    }

    /**
     * Tải bytes của object từ S3 theo key. Dùng để stream file về client qua backend.
     */
    public byte[] downloadAsBytes(String key) {
        GetObjectRequest req = GetObjectRequest.builder()
                .bucket(props.getBucket())
                .key(key)
                .build();
        return s3Client.getObject(req, ResponseTransformer.toBytes()).asByteArray();
    }

    /** Đưa nguyên một file cục bộ lên S3 theo key (dùng lưu trữ log; không trả URL công khai). */
    public void putFile(String key, java.nio.file.Path file, String contentType) {
        s3Client.putObject(PutObjectRequest.builder()
                .bucket(props.getBucket())
                .key(key)
                .contentType(contentType)
                .build(), RequestBody.fromFile(file));
    }

    /**
     * Ghi một object đọc công khai theo key (bucket phải cho đọc công khai đúng thư mục này), kèm Cache-Control.
     * Dùng cho dữ liệu công khai, không chứa thông tin khách (vd. ô bản đồ).
     */
    public void putPublicObject(String key, byte[] bytes, String contentType, String cacheControl) {
        requirePublicKey(key);
        s3Client.putObject(PutObjectRequest.builder()
                .bucket(props.getBucket())
                .key(key)
                .contentType(contentType)
                .cacheControl(cacheControl)
                .contentLength((long) bytes.length)
                .build(), RequestBody.fromBytes(bytes));
    }

    /**
     * Các thư mục MÀ BUCKET CHO ĐỌC CÔNG KHAI (chính sách bucket chỉ mở đúng các thư mục này, xem infra/aws/bosskin.yaml).
     * Chỉ được ghi đối tượng "công khai" vào đây — thêm thư mục công khai mới là thêm vào danh sách này VÀ chính sách bucket, không đâu khác.
     * Tuyệt đối không đặt trùng / nằm trong thư mục riêng tư (company-*, documents, excel-history…).
     */
    public static final java.util.Set<String> PUBLIC_PREFIXES = java.util.Set.of("map-tiles/");

    private static void requirePublicKey(String key) {
        boolean ok = key != null && !key.contains("..") && !key.contains("//") && !key.startsWith("/")
            && PUBLIC_PREFIXES.stream().anyMatch(key::startsWith)
            && key.matches("[A-Za-z0-9._/-]+");
        if (!ok) throw new IllegalArgumentException("Khoá không nằm trong thư mục công khai cho phép: " + key);
    }

    /** Địa chỉ công khai của một key (hoặc tiền tố) trên bucket, không có dấu / ở cuối. */
    public String publicUrl(String key) {
        return buildPublicUrl(key);
    }

    /** Dung lượng (byte) của object trên S3; null nếu chưa có. Dùng đối chiếu sau khi ghi. */
    public Long contentLengthOf(String key) {
        try {
            return s3Client.headObject(software.amazon.awssdk.services.s3.model.HeadObjectRequest.builder()
                    .bucket(props.getBucket()).key(key).build()).contentLength();
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
            return null;
        } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
            if (e.statusCode() == 404) return null;
            throw e;
        }
    }

    /** Object đã có trên S3 chưa. */
    public boolean exists(String key) {
        try {
            s3Client.headObject(software.amazon.awssdk.services.s3.model.HeadObjectRequest.builder()
                    .bucket(props.getBucket()).key(key).build());
            return true;
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException e) {
            return false;
        } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
            if (e.statusCode() == 404) return false;
            throw e;
        }
    }

    public boolean configured() {
        return props.getBucket() != null && !props.getBucket().isBlank();
    }

    /**
     * Trích key từ public URL.
     * AWS:   https://bucket.s3.region.amazonaws.com/key  → key
     * MinIO: http://endpoint/bucket/key                  → key
     */
    public String keyFromUrl(String url) {
        String endpoint = props.getEndpoint();
        if (endpoint != null && !endpoint.isBlank()) {
            // MinIO: http://endpoint/bucket/key
            String prefix = endpoint.stripTrailing() + "/" + props.getBucket() + "/";
            if (url.startsWith(prefix)) return url.substring(prefix.length());
        } else {
            // AWS S3: https://bucket.s3.region.amazonaws.com/key
            // Lấy phần path sau domain (bỏ leading slash)
            try {
                java.net.URI uri = java.net.URI.create(url);
                String path = uri.getPath();
                if (path != null && path.startsWith("/")) return path.substring(1);
            } catch (IllegalArgumentException ignored) {}
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.invalid_url");
    }

    /**
     * Xóa object theo key (phần path sau bucket, vd: "avatars/abc.jpg").
     */
    public void delete(String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(props.getBucket())
                .key(key)
                .build());
    }

    // ── private ──────────────────────────────────────────────────────────

    private String upload(MultipartFile file, String folder) {
        String ext = getExtension(file.getOriginalFilename());
        String key = folder + "/" + UUID.randomUUID() + ext;

        try {
            PutObjectRequest req = PutObjectRequest.builder()
                    .bucket(props.getBucket())
                    .key(key)
                    .contentType(file.getContentType())
                    .contentLength(file.getSize())
                    .build();

            s3Client.putObject(req, RequestBody.fromBytes(file.getBytes()));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "error.s3.upload_failed");
        }

        return buildPublicUrl(key);
    }

    private String buildPublicUrl(String key) {
        String endpoint = props.getEndpoint();
        if (endpoint != null && !endpoint.isBlank()) {
            // MinIO hoặc custom endpoint
            return endpoint.stripTrailing() + "/" + props.getBucket() + "/" + key;
        }
        // AWS S3 standard URL
        return "https://" + props.getBucket() + ".s3." + props.getRegion() + ".amazonaws.com/" + key;
    }

    private void validateFile(MultipartFile file, Set<String> allowedTypes) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.file_empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.file_too_large");
        }
        if (!allowedTypes.contains(file.getContentType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.s3.invalid_type");
        }
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.'));
    }
}
