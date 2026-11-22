package com.bosskin.service.storage;
import com.bosskin.service.excel.ExcelHistoryAccess;


import com.bosskin.audit.AuditService;
import com.bosskin.core.StorageAccessPolicy;
import com.bosskin.core.StorageAccessPolicy.Access;
import com.bosskin.dto.storage.StorageLinkDTO;
import com.bosskin.entity.storage.StorageFile;
import com.bosskin.entity.account.User;
import com.bosskin.repository.storage.StorageFileRepository;
import com.bosskin.repository.account.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

/**
 * Quản lý file của công ty: cây thư mục (loại → tháng), tìm kiếm, link tải. Mỗi loại tệp có quyền riêng ({@link StorageAccessPolicy});
 * không có người nhận loại đó thì mặc định: lịch sử Excel chỉ tệp của chính mình, ảnh / tệp tải lên / loại khác cần quyền quản lý cài đặt công ty.
 */
@Service
@RequiredArgsConstructor
public class StorageFileService {

    public record Month(String month, long files, long bytes) {}
    public record Folder(String category, long files, long bytes, List<Month> months) {}
    public record Item(Long id, String fileName, String category, long sizeBytes, String createdAt, String createdBy, boolean deletable, boolean renamable) {}
    public record Skipped(Long id, String reason) {}
    public record DeleteResult(int deleted, List<Skipped> skipped) {}
    public record ZipFile(String fileName, byte[] bytes) {}

    static final int MAX_IDS = 200, MAX_ZIP_FILES = 100;
    static final long MAX_ZIP_BYTES = 50L * 1024 * 1024;
    public record ItemPage(List<Item> items, long total) {}

    private final StorageFileRepository repo;
    private final UserRepository userRepo;
    private final DocumentStorageService storage;
    private final AuditService audit;
    private final List<StorageAccessPolicy> policies;
    private final com.bosskin.repository.excel.ExcelHistoryRepository excelRepo;
    private final org.springframework.transaction.PlatformTransactionManager txm;
    private final ExcelHistoryAccess excelAccess;
    private final S3Service s3;

    Access accessTo(User user, String category) {
        for (StorageAccessPolicy p : policies) {
            Access a = p.accessTo(user, category);
            if (a != null) return a;
        }
        if (StorageRegistry.EXCEL_HISTORY.equals(category)) return Access.OWN;   // chỉ làm mặc định; tệp lịch sử Excel xét từng tệp ở visibleExcelIds / canView
        if (StorageRegistry.FOLDER.equals(category)) return user.can(StorageFolderService.VIEW) ? Access.ALL : Access.NONE;
        return user.can("COMPANY_SETTING_MANAGE") ? Access.ALL : Access.NONE;
    }

    private record Scope(List<String> open, List<String> own, List<Long> ids) {}

    private Scope scopeOf(User user) {
        List<String> open = new ArrayList<>(), own = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (String c : repo.categories(user.getCompanyId())) {
            if (StorageRegistry.EXCEL_HISTORY.equals(c)) { ids.addAll(visibleExcelIds(user)); continue; }
            switch (accessTo(user, c)) { case ALL -> open.add(c); case OWN -> own.add(c); default -> { } }
        }
        if (open.isEmpty()) open.add("-");   // IN () rỗng không hợp lệ
        if (own.isEmpty()) own.add("-");
        if (ids.isEmpty()) ids.add(-1L);
        return new Scope(open, own, ids);
    }

    /** Tệp lịch sử Excel người dùng được xem: tệp của chính mình + tệp người khác khi đủ quyền theo CÙNG quy tắc với màn Xuất / Nhập Excel ({@link ExcelHistoryAccess}). */
    private List<Long> visibleExcelIds(User user) {
        Map<String, com.bosskin.entity.excel.ExcelHistory> byKey = new HashMap<>();
        for (var h : excelRepo.withFile(user.getCompanyId(), org.springframework.data.domain.PageRequest.of(0, 5000))) {
            try { byKey.put(s3.keyFromUrl(h.getFileUrl()), h); } catch (RuntimeException ignored) { }
        }
        List<Long> out = new ArrayList<>();
        for (StorageFile f : repo.findByCompanyIdAndCategoryAndDeletedAtIsNull(user.getCompanyId(), StorageRegistry.EXCEL_HISTORY)) {
            var h = byKey.get(f.getStorageKey());
            if ((f.getCreatedBy() != null && f.getCreatedBy().equals(user.getId())) || (h != null && excelAccess.canDownload(user, h))) out.add(f.getId());
        }
        return out;
    }

    private static long uid(User u) { return u.getId() == null ? -1L : u.getId(); }

    @Transactional(readOnly = true)
    public List<Folder> tree(User user) {
        Scope sc = scopeOf(user);
        Map<String, List<Month>> months = new LinkedHashMap<>();
        for (var r : repo.tree(user.getCompanyId(), sc.open(), sc.own(), uid(user), sc.ids())) {
            if (StorageRegistry.FOLDER.equals(r.getCategory())) continue;   // khu vực "File của công ty" có cây thư mục riêng
            months.computeIfAbsent(r.getCategory(), k -> new ArrayList<>()).add(new Month(r.getMonth(), r.getFiles(), r.getBytes()));
        }
        List<Folder> out = new ArrayList<>();
        months.forEach((cat, list) -> {
            list.sort(Comparator.comparing(Month::month).reversed());
            out.add(new Folder(cat, list.stream().mapToLong(Month::files).sum(), list.stream().mapToLong(Month::bytes).sum(), list));
        });
        out.sort(Comparator.comparing(Folder::category));
        return out;
    }

    @Transactional(readOnly = true)
    public ItemPage list(User user, String category, Long folderId, String month, String keyword, String sort, String dir, int page, int size) {
        Scope sc = scopeOf(user);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        Page<StorageFile> p = repo.search(user.getCompanyId(), sc.open(), sc.own(), uid(user), sc.ids(),
            blank(category), folderId, blank(month), kw, PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)), sortOf(sort, dir)));
        Set<Long> ids = new HashSet<>();
        p.forEach(f -> { if (f.getCreatedBy() != null) ids.add(f.getCreatedBy()); });
        Map<Long, String> names = new HashMap<>();
        if (!ids.isEmpty()) userRepo.findAllById(ids).forEach(u -> names.put(u.getId(), u.getEmail()));
        List<Item> items = p.getContent().stream().map(f -> new Item(f.getId(), displayName(f), f.getCategory(), f.getSizeBytes(),
            f.getCreatedAt() == null ? null : f.getCreatedAt().toString(), f.getCreatedBy() == null ? null : names.get(f.getCreatedBy()), canDelete(user, f), canRename(user, f))).toList();
        return new ItemPage(items, p.getTotalElements());
    }

    private boolean canView(User user, StorageFile f) {
        if (StorageRegistry.EXCEL_HISTORY.equals(f.getCategory())) {
            if (f.getCreatedBy() != null && f.getCreatedBy().equals(user.getId())) return true;
            return excelRepo.findFirstByCompanyIdAndFileUrlEndingWith(f.getCompanyId(), f.getStorageKey())
                .map(h -> excelAccess.canDownload(user, h)).orElse(false);
        }
        Access a = accessTo(user, f.getCategory());
        return a == Access.ALL || (a == Access.OWN && f.getCreatedBy() != null && f.getCreatedBy().equals(user.getId()));
    }

    /** Xoá được không: module sở hữu loại quyết (tài liệu: cần quyền sửa); mặc định lịch sử Excel của chính mình, loại "khác" cần quyền cài đặt công ty, ảnh / tệp tải lên KHÔNG (đang được dữ liệu tham chiếu bằng địa chỉ). */
    boolean canDelete(User user, StorageFile f) {
        if (!canView(user, f)) return false;
        for (StorageAccessPolicy p : policies) {
            Boolean d = p.canDelete(user, f);
            if (d != null) return d;
        }
        return switch (f.getCategory()) {
            // xem được tệp người khác nhưng chỉ xoá tệp của chính mình; tệp KHÔNG xác định được người tạo (quét kho thêm vào sổ) do quản trị công ty xoá
            case StorageRegistry.EXCEL_HISTORY -> f.getCreatedBy() == null ? user.can("COMPANY_SETTING_MANAGE") : f.getCreatedBy().equals(user.getId());
            case StorageRegistry.FOLDER -> user.can(StorageFolderService.MANAGE);
            case StorageRegistry.OTHER -> user.can("COMPANY_SETTING_MANAGE");
            default -> false;
        };
    }

    /** Sắp xếp danh sách: chỉ nhận khoá trong danh sách cho phép (name | date | size), hướng asc | desc; luôn kèm id để thứ tự ổn định. */
    static org.springframework.data.domain.Sort sortOf(String sort, String dir) {
        String prop = switch (sort == null ? "" : sort) {
            case "name" -> "fileName";
            case "size" -> "sizeBytes";
            default -> "createdAt";
        };
        org.springframework.data.domain.Sort.Direction d = "asc".equalsIgnoreCase(dir)
            ? org.springframework.data.domain.Sort.Direction.ASC : org.springframework.data.domain.Sort.Direction.DESC;
        return org.springframework.data.domain.Sort.by(d, prop).and(org.springframework.data.domain.Sort.by(d, "id"));
    }

    /** Đổi tên được không: chỉ tệp trong "File của công ty" (tệp của module khác gắn với bản ghi nghiệp vụ nên không đổi tên ở đây), cần quyền STORAGE_MANAGE. */
    boolean canRename(User user, StorageFile f) {
        return StorageRegistry.FOLDER.equals(f.getCategory()) && canView(user, f) && user.can(StorageFolderService.MANAGE);
    }

    /** Đổi tên hiển thị của tệp (khoá trong kho giữ nguyên); phải giữ nguyên đuôi tệp. */
    @org.springframework.transaction.annotation.Transactional
    public Item rename(User user, Long id, String nameIn) {
        StorageFile f = requireFile(user, id);
        if (!canRename(user, f)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.storage.cannot_rename");
        String n = nameIn == null ? "" : nameIn.trim().replaceAll("\\s+", " ");
        if (n.isEmpty() || n.length() > 255 || n.equals(".") || n.equals("..") || n.matches(".*[/\\\\\\p{Cntrl}].*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.file_name_invalid");
        }
        String old = displayName(f);
        if (!extOf(n).equalsIgnoreCase(extOf(old))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.rename_ext");
        f.setFileName(n);
        repo.save(f);
        audit.log("STORAGE_FILE_RENAME").entity("StorageFile", f.getId()).summary(old + " → " + n).save();
        return new Item(f.getId(), n, f.getCategory(), f.getSizeBytes(), f.getCreatedAt() == null ? null : f.getCreatedAt().toString(), null, canDelete(user, f), true);
    }

    private static String extOf(String name) {
        int i = name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i);
    }

    private StorageFile requireFile(User user, Long id) {
        return repo.findById(id).filter(x -> x.getDeletedAt() == null && x.getCompanyId().equals(user.getCompanyId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "error.storage.file_not_found"));
    }

    /** Link tải ký tạm cho một tệp; kiểm quyền theo loại của tệp, ghi nhật ký. */
    public StorageLinkDTO link(User user, Long id) {
        StorageFile f = requireFile(user, id);
        if (!canView(user, f)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        audit.log("STORAGE_FILE_DOWNLOAD").entity("StorageFile", f.getId()).summary(displayName(f)).save();
        String type = f.getContentType() == null ? "application/octet-stream" : f.getContentType();
        return storage.link(f.getStorageKey(), displayName(f), type);
    }

    private List<Long> checkIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.no_files");
        if (ids.size() > MAX_IDS) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.too_many_files|" + MAX_IDS);
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }

    /** Gói nhiều tệp thành một zip (giới hạn số tệp và tổng dung lượng — tính từ kích thước đã lưu trong sổ, trước khi đọc kho). Tệp không được xem → 403 cả lượt. */
    public ZipFile zip(User user, List<Long> idsIn) {
        List<Long> ids = checkIds(idsIn);
        if (ids.size() > MAX_ZIP_FILES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.zip_too_many|" + MAX_ZIP_FILES);
        List<StorageFile> files = new ArrayList<>();
        long total = 0;
        for (Long id : ids) {
            StorageFile f = requireFile(user, id);
            if (!canView(user, f)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
            files.add(f);
            total += f.getSizeBytes();
        }
        if (total > MAX_ZIP_BYTES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "error.storage.zip_too_large|" + (MAX_ZIP_BYTES / 1024 / 1024));
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        Set<String> used = new HashSet<>();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(out, java.nio.charset.StandardCharsets.UTF_8)) {
            for (StorageFile f : files) {
                String name = displayName(f).replaceAll("[\\\\/:*?\"<>|]", "_");
                String entry = name;
                for (int n = 2; !used.add(entry); n++) {
                    int dot = name.lastIndexOf('.');
                    entry = dot > 0 ? name.substring(0, dot) + " (" + n + ")" + name.substring(dot) : name + " (" + n + ")";
                }
                zip.putNextEntry(new java.util.zip.ZipEntry(entry));
                zip.write(storage.read(f.getStorageKey()));
                zip.closeEntry();
                audit.log("STORAGE_FILE_DOWNLOAD").entity("StorageFile", f.getId()).summary(displayName(f)).save();
            }
        } catch (java.io.IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "error.storage.zip_failed");
        }
        return new ZipFile("files.zip", out.toByteArray());
    }

    /**
     * Xoá nhiều tệp: tệp không được phép bị bỏ qua và báo lại (không làm hỏng cả lượt). Mỗi tệp một giao dịch: module dọn tham chiếu
     * ({@link StorageAccessPolicy#beforeDelete}) → xoá khỏi kho → đánh dấu sổ → nhật ký. Xoá hẳn, không hoàn tác.
     */
    public DeleteResult delete(User user, List<Long> idsIn) {
        List<Long> ids = checkIds(idsIn);
        int deleted = 0;
        List<Skipped> skipped = new ArrayList<>();
        for (Long id : ids) {
            try {
                deleteOne(user, id);
                deleted++;
            } catch (ResponseStatusException e) {
                skipped.add(new Skipped(id, e.getReason()));
            }
        }
        return new DeleteResult(deleted, skipped);
    }

    private void deleteOne(User user, Long id) {
        new org.springframework.transaction.support.TransactionTemplate(txm).executeWithoutResult(st -> {
            StorageFile f = requireFile(user, id);
            if (!canDelete(user, f)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.storage.cannot_delete");
            for (StorageAccessPolicy p : policies) p.beforeDelete(user, f);
            if (StorageRegistry.EXCEL_HISTORY.equals(f.getCategory())) excelRepo.clearFile(f.getCompanyId(), f.getStorageKey());
            storage.delete(f.getStorageKey());
            f.setDeletedAt(java.time.LocalDateTime.now());
            repo.save(f);
            audit.log("STORAGE_FILE_DELETE").entity("StorageFile", f.getId()).summary(displayName(f))
                .detail(AuditService.map("category", f.getCategory(), "bytes", f.getSizeBytes())).save();
        });
    }

    private static String displayName(StorageFile f) {
        if (f.getFileName() != null && !f.getFileName().isBlank()) return f.getFileName();
        String k = f.getStorageKey();
        return k.substring(k.lastIndexOf('/') + 1);
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s; }
}
