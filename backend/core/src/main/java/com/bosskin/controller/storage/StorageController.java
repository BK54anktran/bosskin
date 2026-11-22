package com.bosskin.controller.storage;

import com.bosskin.entity.company.Company;
import com.bosskin.entity.account.User;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.storage.StorageFileRepository;
import com.bosskin.service.storage.StorageScanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import com.bosskin.service.storage.StorageFileService;
import com.bosskin.service.storage.StorageFolderService;

/** Dung lượng lưu trữ: system admin xem mọi công ty và chạy quét đối chiếu; công ty (tính năng FILE_STORAGE) dùng màn Quản lý file (cây thư mục, tìm, tải, xoá). */
@RestController
@RequiredArgsConstructor
public class StorageController {

    public record CategoryUsage(String category, long files, long bytes) {}
    public record CompanyUsage(Long companyId, String code, String name, long files, long bytes, List<CategoryUsage> categories) {}
    public record Summary(long files, long bytes, List<CompanyUsage> companies, StorageScanService.Result scan) {}

    private final StorageFileRepository repo;
    private final CompanyRepository companyRepo;
    private final StorageScanService scanService;
    private final com.bosskin.service.storage.StorageFileService fileService;
    private final com.bosskin.service.storage.StorageFolderService folderService;

    @GetMapping("/admin/storage/summary")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public Summary adminSummary() {
        Map<Long, List<StorageFileRepository.Usage>> byCompany = new LinkedHashMap<>();
        for (var u : repo.usageAll()) byCompany.computeIfAbsent(u.getCompanyId(), k -> new ArrayList<>()).add(u);
        Map<Long, Company> companies = new HashMap<>();
        companyRepo.findAllById(byCompany.keySet()).forEach(c -> companies.put(c.getId(), c));
        List<CompanyUsage> list = new ArrayList<>();
        long files = 0, bytes = 0;
        for (var e : byCompany.entrySet()) {
            Company c = companies.get(e.getKey());
            CompanyUsage cu = usage(e.getKey(), c == null ? null : c.getCode(), c == null ? null : c.getName(), e.getValue());
            list.add(cu);
            files += cu.files();
            bytes += cu.bytes();
        }
        list.sort(Comparator.comparingLong(CompanyUsage::bytes).reversed());
        return new Summary(files, bytes, list, scanService.status());
    }

    /** Bắt đầu quét đối chiếu kho ↔ sổ tệp (chạy nền); trả trạng thái hiện tại. */
    @PostMapping("/admin/storage/scan")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public StorageScanService.Result adminScan() { return scanService.start(); }

    @GetMapping("/admin/storage/scan")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public StorageScanService.Result adminScanStatus() { return scanService.status(); }

    /** Cây thư mục (loại → tháng) của các tệp người dùng được xem; quyền theo từng loại ({@code StorageAccessPolicy}). */
    @GetMapping("/api/v1/storage/tree")
    public List<com.bosskin.service.storage.StorageFileService.Folder> tree(@AuthenticationPrincipal User user) {
        return fileService.tree(user);
    }

    @GetMapping("/api/v1/storage/files")
    public com.bosskin.service.storage.StorageFileService.ItemPage files(@AuthenticationPrincipal User user,
            @RequestParam(required = false) String category, @RequestParam(required = false) Long folderId,
            @RequestParam(required = false) String month,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) String sort, @RequestParam(required = false) String dir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fileService.list(user, category, folderId, month, keyword, sort, dir, page, size);
    }

    public record IdsRequest(List<Long> ids) {}
    public record FolderRequest(String name, Long parentId) {}

    /** Thư mục người dùng tự tạo ("File của công ty"), phẳng — FE dựng cây theo {@code parentId}. Cần quyền quản lý cài đặt công ty. */
    @GetMapping("/api/v1/storage/folders")
    public List<com.bosskin.service.storage.StorageFolderService.FolderNode> folders(@AuthenticationPrincipal User user) {
        return folderService.list(user);
    }

    @PostMapping("/api/v1/storage/folders")
    public com.bosskin.service.storage.StorageFolderService.FolderNode createFolder(@AuthenticationPrincipal User user, @RequestBody FolderRequest req) {
        return folderService.create(user, req.name(), req.parentId());
    }

    @PatchMapping("/api/v1/storage/folders/{id}")
    public com.bosskin.service.storage.StorageFolderService.FolderNode renameFolder(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody FolderRequest req) {
        return folderService.rename(user, id, req.name());
    }

    /** Chỉ xoá được thư mục trống. */
    @DeleteMapping("/api/v1/storage/folders/{id}")
    public void deleteFolder(@AuthenticationPrincipal User user, @PathVariable Long id) {
        folderService.delete(user, id);
    }

    /** Tải một hoặc nhiều tệp (field {@code files}) vào thư mục; tệp sai loại / quá lớn bị bỏ qua và báo lại. */
    @PostMapping(value = "/api/v1/storage/folders/{id}/upload", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public com.bosskin.service.storage.StorageFolderService.UploadResult upload(@AuthenticationPrincipal User user, @PathVariable Long id,
            @RequestParam("files") List<org.springframework.web.multipart.MultipartFile> files) {
        return folderService.upload(user, id, files);
    }

    /** Tải nhiều tệp: gói thành một zip. */
    @PostMapping("/api/v1/storage/files/zip")
    public org.springframework.http.ResponseEntity<byte[]> zip(@AuthenticationPrincipal User user, @RequestBody IdsRequest req) {
        var z = fileService.zip(user, req.ids());
        return org.springframework.http.ResponseEntity.ok()
            .contentType(org.springframework.http.MediaType.parseMediaType("application/zip"))
            .cacheControl(org.springframework.http.CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff")
            .header("Content-Disposition", "attachment; filename=\"" + z.fileName() + "\"")
            .body(z.bytes());
    }

    /** Xoá nhiều tệp (xoá hẳn khỏi kho); tệp không được phép xoá bị bỏ qua và báo lại. */
    @PostMapping("/api/v1/storage/files/delete")
    public com.bosskin.service.storage.StorageFileService.DeleteResult deleteFiles(@AuthenticationPrincipal User user, @RequestBody IdsRequest req) {
        return fileService.delete(user, req.ids());
    }

    public record RenameRequest(String name) {}

    /** Đổi tên tệp trong "File của công ty" (giữ nguyên đuôi tệp). */
    @PatchMapping("/api/v1/storage/files/{id}")
    public com.bosskin.service.storage.StorageFileService.Item renameFile(@AuthenticationPrincipal User user, @PathVariable Long id, @RequestBody RenameRequest req) {
        return fileService.rename(user, id, req.name());
    }

    /** Link tải ký tạm (5 phút) cho một tệp; kiểm quyền theo loại của tệp và ghi nhật ký. */
    @GetMapping("/api/v1/storage/files/{id}/link")
    public com.bosskin.dto.storage.StorageLinkDTO link(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return fileService.link(user, id);
    }

    private static CompanyUsage usage(Long id, String code, String name, List<StorageFileRepository.Usage> rows) {
        List<CategoryUsage> cats = rows.stream().map(u -> new CategoryUsage(u.getCategory(), u.getFiles(), u.getBytes()))
            .sorted(Comparator.comparingLong(CategoryUsage::bytes).reversed()).toList();
        return new CompanyUsage(id, code, name, cats.stream().mapToLong(CategoryUsage::files).sum(), cats.stream().mapToLong(CategoryUsage::bytes).sum(), cats);
    }
}
