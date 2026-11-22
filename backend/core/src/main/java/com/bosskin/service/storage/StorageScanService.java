package com.bosskin.service.storage;

import com.bosskin.core.StorageCategoryResolver;
import com.bosskin.entity.storage.StorageFile;
import com.bosskin.repository.company.CompanyRepository;
import com.bosskin.repository.excel.ExcelHistoryRepository;
import com.bosskin.repository.storage.StorageFileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quét kho lưu trữ đối chiếu với sổ tệp ({@code storage_files}): thêm tệp có từ trước khi có sổ (kèm kích thước lấy từ kho),
 * sửa kích thước lệch, đánh dấu tệp đã mất khỏi kho. Không xoá, không sửa tệp nào trong kho. Bộ nhớ đệm phiếu in ({@code documents/<số>/print/}) bỏ qua.
 * Chạy nền, một lượt tại một thời điểm.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StorageScanService {

    private static final Pattern COMPANY_KEY = Pattern.compile("^(?:documents/|company-)(\\d+)/.*");
    private static final int BATCH = 500;

    public record Result(boolean running, LocalDateTime startedAt, LocalDateTime finishedAt, int added, int updated, int markedMissing,
                         int skipped, String error) {}

    private final DocumentStorageService storage;
    private final S3Service s3;
    private final StorageFileRepository repo;
    private final ExcelHistoryRepository excelRepo;
    private final CompanyRepository companyRepo;
    private final List<StorageCategoryResolver> resolvers;
    private final PlatformTransactionManager txm;

    private final AtomicBoolean running = new AtomicBoolean();
    private volatile Result last = new Result(false, null, null, 0, 0, 0, 0, null);

    public Result status() { return last; }

    /** Bắt đầu quét ở luồng riêng; đang quét thì trả trạng thái hiện tại, không chạy chồng. */
    public Result start() {
        if (!running.compareAndSet(false, true)) return last;
        last = new Result(true, LocalDateTime.now(), null, 0, 0, 0, 0, null);
        Thread t = new Thread(this::runSafely, "storage-scan");
        t.setDaemon(true);
        t.start();
        return last;
    }

    private void runSafely() {
        LocalDateTime started = last.startedAt();
        try {
            int[] c = scan();
            last = new Result(false, started, LocalDateTime.now(), c[0], c[1], c[2], c[3], null);
        } catch (Exception e) {
            log.warn("Quét kho lưu trữ lỗi: {}", e.getClass().getSimpleName());
            last = new Result(false, started, LocalDateTime.now(), 0, 0, 0, 0, e.getClass().getSimpleName());
        } finally {
            running.set(false);
        }
    }

    /** @return [thêm, sửa kích thước, đánh dấu mất, bỏ qua] */
    int[] scan() {
        int[] c = new int[4];
        Map<String, Long> excelCompany = new HashMap<>();
        if (storage.mode() == DocumentStorageService.Mode.S3 && s3.configured()) {
            for (var r : excelRepo.fileRefs()) {
                try { excelCompany.put(s3.keyFromUrl(r.getFileUrl()), r.getCompanyId()); } catch (RuntimeException ignored) { }
            }
        }
        Set<Long> knownCompanies = new HashSet<>();
        Set<Long> unknownCompanies = new HashSet<>();
        List<String> prefixes = storage.mode() == DocumentStorageService.Mode.S3
            ? List.of("documents/", "excel-history/", "company-") : List.of("documents/");
        for (String prefix : prefixes) {
            List<DocumentStorageService.Entry> entries = storage.list(prefix).stream()
                .filter(e -> !e.key().contains("/print/")).toList();
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < entries.size(); i += BATCH) {
                List<DocumentStorageService.Entry> batch = entries.subList(i, Math.min(entries.size(), i + BATCH));
                batch.forEach(e -> seen.add(e.key()));
                new TransactionTemplate(txm).executeWithoutResult(st -> applyBatch(prefix, batch, excelCompany, knownCompanies, unknownCompanies, c));
            }
            // tệp có trong sổ nhưng không còn trong kho
            new TransactionTemplate(txm).executeWithoutResult(st -> {
                LocalDateTime now = LocalDateTime.now();
                for (StorageFile f : repo.liveUnder(prefix)) {
                    if (f.getStorageKey().contains("/print/") || seen.contains(f.getStorageKey())) continue;
                    f.setDeletedAt(now);
                    repo.save(f);
                    c[2]++;
                }
            });
        }
        return c;
    }

    private void applyBatch(String prefix, List<DocumentStorageService.Entry> batch, Map<String, Long> excelCompany,
                            Set<Long> known, Set<Long> unknown, int[] c) {
        Map<String, StorageFile> have = new HashMap<>();
        repo.findByStorageKeyIn(batch.stream().map(DocumentStorageService.Entry::key).toList()).forEach(f -> have.put(f.getStorageKey(), f));
        List<String> fresh = batch.stream().map(DocumentStorageService.Entry::key).filter(k -> !have.containsKey(k)).toList();
        Map<String, String> cats = new HashMap<>();
        if (!fresh.isEmpty()) {
            for (StorageCategoryResolver r : resolvers) {
                try { r.categorize(fresh).forEach(cats::putIfAbsent); } catch (RuntimeException e) { log.warn("Phân loại tệp lỗi: {}", e.getClass().getSimpleName()); }
            }
        }
        LocalDateTime now = LocalDateTime.now();
        for (var e : batch) {
            StorageFile f = have.get(e.key());
            if (f != null) {
                boolean changed = false;
                if (f.getSizeBytes() != e.size()) { f.setSizeBytes(e.size()); changed = true; c[1]++; }
                if (f.getDeletedAt() != null) { f.setDeletedAt(null); changed = true; }
                if (StorageRegistry.EXCEL_HISTORY.equals(f.getCategory()) && (f.getCreatedBy() == null || isBlank(f.getFileName()))
                    && fillFromExcelHistory(f)) changed = true;
                if (isAvatarKey(e.key()) && (StorageRegistry.UPLOAD.equals(f.getCategory()) || StorageRegistry.OTHER.equals(f.getCategory()))) {
                    f.setCategory(StorageRegistry.AVATAR);   // avatar ghi sổ trước khi có loại riêng
                    changed = true;
                }
                if (changed) repo.save(f);
                continue;
            }
            Long companyId = excelCompany.get(e.key());
            if (companyId == null) {
                Matcher m = COMPANY_KEY.matcher(e.key());
                if (m.matches()) companyId = Long.valueOf(m.group(1));
            }
            if (companyId == null || (!known.contains(companyId) && (unknown.contains(companyId) || !exists(companyId, known, unknown)))) { c[3]++; continue; }
            String cat = cats.getOrDefault(e.key(), prefix.startsWith("excel-history") ? StorageRegistry.EXCEL_HISTORY
                : isAvatarKey(e.key()) ? StorageRegistry.AVATAR
                : prefix.startsWith("company-") ? StorageRegistry.UPLOAD : StorageRegistry.OTHER);
            StorageFile nf = StorageFile.builder().companyId(companyId).storageKey(e.key()).category(cat).sizeBytes(e.size()).createdAt(now).build();
            if (StorageRegistry.EXCEL_HISTORY.equals(cat)) fillFromExcelHistory(nf);
            repo.save(nf);
            c[0]++;
        }
    }

    /**
     * Tệp lịch sử Excel được quét thêm vào sổ chưa có tên hiển thị / người tạo: lấy từ dòng lịch sử Excel trỏ tới đúng khoá tệp.
     * Chỉ điền chỗ còn trống; trả true nếu có đổi.
     */
    private boolean fillFromExcelHistory(StorageFile f) {
        var h = excelRepo.findFirstByCompanyIdAndFileUrlEndingWith(f.getCompanyId(), f.getStorageKey()).orElse(null);
        if (h == null) return false;
        boolean changed = false;
        if (isBlank(f.getFileName()) && !isBlank(h.getFilename())) { f.setFileName(h.getFilename()); changed = true; }
        if (f.getCreatedBy() == null && h.getUserId() != null) { f.setCreatedBy(h.getUserId()); changed = true; }
        return changed;
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }

    /** Khoá tệp ảnh đại diện: {@code company-<id>/avatars/…} (thư mục do {@code UploadController} đặt). */
    static boolean isAvatarKey(String key) {
        return key != null && key.startsWith("company-") && key.contains("/avatars/");
    }

    private boolean exists(Long companyId, Set<Long> known, Set<Long> unknown) {
        if (companyRepo.existsById(companyId)) { known.add(companyId); return true; }
        unknown.add(companyId);
        return false;
    }
}
