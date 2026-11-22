package com.bosskin.controller.storage;

import com.bosskin.entity.account.User;
import com.bosskin.service.storage.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import com.bosskin.service.storage.StorageNames;
import com.bosskin.service.storage.StorageRegistry;

@RestController
@RequestMapping("/api/v1/upload")
@RequiredArgsConstructor
public class UploadController {

    private final S3Service s3Service;
    private final com.bosskin.service.storage.StorageRegistry registry;

    /** Upload ảnh (avatar, hình đính kèm). Folder mặc định: "images" */
    @PostMapping("/image")
    public ResponseEntity<Map<String, String>> uploadImage(
            @AuthenticationPrincipal User user,
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "images") String folder) {
        String url = s3Service.uploadImage(file, companyFolder(user, folder));
        register(user, url, file, "avatars".equals(folder == null ? "" : folder.trim().toLowerCase())
            ? com.bosskin.service.storage.StorageRegistry.AVATAR : com.bosskin.service.storage.StorageRegistry.UPLOAD);
        return ResponseEntity.ok(Map.of("url", url));
    }

    /** Upload tài liệu PDF/Word/Excel. Folder mặc định: "documents" */
    @PostMapping("/document")
    public ResponseEntity<Map<String, String>> uploadDocument(
            @AuthenticationPrincipal User user,
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "documents") String folder) {
        String url = s3Service.uploadDocument(file, companyFolder(user, folder));
        register(user, url, file, com.bosskin.service.storage.StorageRegistry.UPLOAD);
        return ResponseEntity.ok(Map.of("url", url));
    }

    /** Ghi sổ tệp lưu trữ (kích thước) cho tệp vừa tải lên; lỗi ghi sổ không làm hỏng việc tải lên. */
    private void register(User user, String url, MultipartFile file, String category) {
        try {
            registry.record(user.getCompanyId(), s3Service.keyFromUrl(url), category,
                file.getSize(), displayName(user, file, category), file.getContentType(), user.getId());
        } catch (RuntimeException ignored) { }
    }

    /** Ảnh đại diện đặt tên theo quy ước {@link com.bosskin.service.storage.StorageNames}; tệp tải lên khác giữ tên gốc. */
    private static String displayName(User user, MultipartFile file, String category) {
        if (!com.bosskin.service.storage.StorageRegistry.AVATAR.equals(category)) return file.getOriginalFilename();
        return com.bosskin.service.storage.StorageNames.build("avatar", user.getId() == null ? "admin" : String.valueOf(user.getId()),
            com.bosskin.core.CompanyZone.now(), null, com.bosskin.service.storage.StorageNames.extOf(file.getOriginalFilename(), "jpg"));
    }

    /**
     * S12: file luôn nằm dưới thư mục riêng của công ty; tên thư mục client gửi
     * chỉ được chứa chữ thường, số, '-', '_' (chặn "../" hoặc ghi vào thư mục công ty khác).
     */
    private static String companyFolder(User user, String folder) {
        if (user == null || user.getCompany() == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNAUTHORIZED, "error.permission.denied");
        }
        String safe = folder == null ? "" : folder.trim().toLowerCase();
        if (!safe.matches("[a-z0-9_-]{1,40}")) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "error.upload.invalid_folder");
        }
        return "company-" + user.getCompany().getId() + "/" + safe;
    }
}
