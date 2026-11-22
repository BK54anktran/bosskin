package com.bosskin.service.storage;

import com.bosskin.audit.AuditService;
import com.bosskin.entity.storage.StorageFolder;
import com.bosskin.entity.account.User;
import com.bosskin.repository.storage.StorageFolderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Khu vực "File của công ty" trong màn Quản lý file: thư mục do người dùng tự tạo (lồng nhiều cấp, đổi tên, xoá khi trống) và tải tệp lên.
 * Các thư mục theo loại tệp là cố định, không thao tác được ở đây. Cần quyền quản lý cài đặt công ty. Tệp tải lên là loại {@code FOLDER}
 * (vào sổ tệp như mọi tệp khác nên tính vào dung lượng, tải / xoá / tìm bằng cùng {@link StorageFileService}).
 */
@Service
@RequiredArgsConstructor
public class StorageFolderService {

    public record FolderNode(Long id, Long parentId, String name, long files, long bytes) {}
    public record Uploaded(String fileName) {}
    public record UploadResult(List<Uploaded> uploaded, List<StorageFileService.Skipped> skipped) {}

    static final int MAX_DEPTH = 5, MAX_FOLDERS = 500, MAX_NAME = 100, MAX_UPLOAD_FILES = 20;
    static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    static final Set<String> ALLOWED_TYPES = Set.of(
        "application/pdf", "image/jpeg", "image/png", "image/webp",
        "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    static final Set<String> ALLOWED_EXT = Set.of(".pdf", ".jpg", ".jpeg", ".png", ".webp", ".doc", ".docx", ".xls", ".xlsx");

    private final StorageFolderRepository repo;
    private final DocumentStorageService storage;
    private final AuditService audit;

    /** Quyền riêng của khu vực "File của công ty": STORAGE_VIEW (xem / tải), STORAGE_UPLOAD (tạo thư mục, tải lên), STORAGE_MANAGE (đổi tên, xoá). */
    public static final String VIEW = "STORAGE_VIEW", UPLOAD = "STORAGE_UPLOAD", MANAGE = "STORAGE_MANAGE";

    private static void require(User user, String permission) {
        if (!user.can(permission)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
    }

    @Transactional(readOnly = true)
    public List<FolderNode> list(User user) {
        require(user, VIEW);
        Map<Long, StorageFolderRepository.Count> counts = new HashMap<>();
        repo.counts(user.getCompanyId()).forEach(c -> counts.put(c.getFolderId(), c));
        List<FolderNode> out = new ArrayList<>();
        for (StorageFolder f : repo.findByCompanyIdOrderByNameAsc(user.getCompanyId())) {
            var c = counts.get(f.getId());
            out.add(new FolderNode(f.getId(), f.getParentId(), f.getName(), c == null ? 0 : c.getFiles(), c == null ? 0 : c.getBytes()));
        }
        return out;
    }

    private StorageFolder get(User user, Long id) {
        return repo.findByIdAndCompanyId(id, user.getCompanyId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.storage.folder_not_found"));
    }

    private static String cleanName(String raw) {
        String n = raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
        if (n.isEmpty() || n.length() > MAX_NAME || n.equals(".") || n.equals("..") || n.matches(".*[/\\\\\\p{Cntrl}].*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.folder_name_invalid");
        }
        return n;
    }

    private int depthOf(User user, Long folderId) {
        int d = 0;
        Long cur = folderId;
        while (cur != null && d < MAX_DEPTH + 2) {
            d++;
            cur = repo.findByIdAndCompanyId(cur, user.getCompanyId()).map(StorageFolder::getParentId).orElse(null);
        }
        return d;
    }

    private void requireNameFree(User user, Long parentId, String name, Long exceptId) {
        for (StorageFolder f : repo.findByCompanyIdOrderByNameAsc(user.getCompanyId())) {
            if (Objects.equals(f.getParentId(), parentId) && !f.getId().equals(exceptId) && f.getName().equalsIgnoreCase(name)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "error.storage.folder_exists");
            }
        }
    }

    @Transactional
    public FolderNode create(User user, String name, Long parentId) {
        require(user, UPLOAD);
        String n = cleanName(name);
        if (parentId != null) {
            get(user, parentId);
            if (depthOf(user, parentId) >= MAX_DEPTH) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.folder_too_deep|" + MAX_DEPTH);
        }
        if (repo.countByCompanyId(user.getCompanyId()) >= MAX_FOLDERS) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.folder_limit|" + MAX_FOLDERS);
        requireNameFree(user, parentId, n, null);
        StorageFolder f = repo.save(StorageFolder.builder().companyId(user.getCompanyId()).parentId(parentId).name(n)
            .createdBy(user.getId()).createdAt(LocalDateTime.now()).build());
        audit.log("STORAGE_FOLDER_CREATE").entity("StorageFolder", f.getId()).summary(n).save();
        return new FolderNode(f.getId(), f.getParentId(), f.getName(), 0, 0);
    }

    @Transactional
    public FolderNode rename(User user, Long id, String name) {
        require(user, MANAGE);
        StorageFolder f = get(user, id);
        String n = cleanName(name);
        requireNameFree(user, f.getParentId(), n, f.getId());
        String old = f.getName();
        f.setName(n);
        repo.save(f);
        audit.log("STORAGE_FOLDER_RENAME").entity("StorageFolder", f.getId()).summary(old + " → " + n).save();
        return new FolderNode(f.getId(), f.getParentId(), f.getName(), 0, 0);
    }

    /** Chỉ xoá thư mục TRỐNG (không còn tệp, không còn thư mục con); muốn xoá thì xoá tệp trước. */
    @Transactional
    public void delete(User user, Long id) {
        require(user, MANAGE);
        StorageFolder f = get(user, id);
        if (repo.existsByParentId(f.getId()) || repo.liveFiles(f.getId()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "error.storage.folder_not_empty");
        }
        repo.detachDeletedFiles(f.getId());
        repo.delete(f);
        audit.log("STORAGE_FOLDER_DELETE").entity("StorageFolder", f.getId()).summary(f.getName()).save();
    }

    /** Tải một hoặc nhiều tệp vào thư mục; tệp không hợp lệ bị bỏ qua và báo lại. */
    public UploadResult upload(User user, Long folderId, List<MultipartFile> files) {
        require(user, UPLOAD);
        get(user, folderId);
        if (files == null || files.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.no_files");
        if (files.size() > MAX_UPLOAD_FILES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.too_many_files|" + MAX_UPLOAD_FILES);
        List<Uploaded> ok = new ArrayList<>();
        List<StorageFileService.Skipped> skipped = new ArrayList<>();
        for (MultipartFile file : files) {
            String name = safeName(file.getOriginalFilename());
            try {
                String reason = reject(file, name);
                if (reason != null) { skipped.add(new StorageFileService.Skipped(null, reason + "|" + name)); continue; }
                storage.store(user.getCompanyId(), file.getBytes(), name, file.getContentType(), StorageRegistry.FOLDER, user.getId(), folderId);
                audit.log("STORAGE_FILE_UPLOAD").entity("StorageFolder", folderId).summary(name).save();
                ok.add(new Uploaded(name));
            } catch (IOException | RuntimeException e) {
                skipped.add(new StorageFileService.Skipped(null, "error.s3.upload_failed|" + name));
            }
        }
        return new UploadResult(ok, skipped);
    }

    private static String reject(MultipartFile file, String name) {
        if (file.isEmpty()) return "error.storage.file_empty";
        if (file.getSize() > MAX_FILE_BYTES) return "error.storage.file_too_large";
        String type = file.getContentType();
        String lower = name.toLowerCase();
        if (type == null || !ALLOWED_TYPES.contains(type) || ALLOWED_EXT.stream().noneMatch(lower::endsWith)) return "error.s3.invalid_type";
        return null;
    }

    private static String safeName(String raw) {
        String n = raw == null || raw.isBlank() ? "file" : raw.replaceAll("[\\\\/\\r\\n]", "_");
        return n.length() > 255 ? n.substring(n.length() - 255) : n;
    }
}
