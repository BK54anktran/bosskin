package com.bosskin.service.descriptor;

import com.bosskin.util.ExcelEntityDescriptor;
import com.bosskin.util.ImportCommand;
import com.bosskin.util.SheetImportResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Khung dùng chung cho danh mục nhỏ (mẫu xoay ca, loại tài liệu, quy tắc cộng phép, khung giờ…): vòng nhập từng dòng — bỏ dòng không lệnh,
 * kiểm tính năng bật, DELETE, xem trước không ghi, "không đổi" khi giống bản đang có. Lớp con chỉ khai báo cột, cách tìm bản đang có và cách
 * ghi (qua service của danh mục để dùng chung kiểm tra); không viết lại vòng nhập cho từng loại.
 */
public abstract class CatalogDescriptor<R, E> implements ExcelEntityDescriptor<R> {

    /** Khoá tìm bản đang có (chuẩn hoá chữ hoa / thường như {@link #existing}). */
    protected abstract String keyOf(R row);

    /** Bản đang có của công ty, theo khoá chuẩn hoá giống {@link #keyOf}. */
    protected abstract Map<String, E> existing(Long companyId);

    /** Tính năng của loại này còn bật cho công ty không (tắt thì mọi dòng báo error.company.feature_disabled). */
    protected abstract boolean enabled(Long companyId);

    /** Mã lỗi khi thiếu trường bắt buộc, null = đủ. */
    protected abstract String missingField(R row);

    /**
     * Kiểm tra + (khi !dryRun) ghi. Trả null nếu tạo mới, "" nếu không đổi gì, còn lại là chuỗi mô tả thay đổi.
     * Ném ResponseStatusException với mã lỗi khi sai.
     */
    protected abstract String upsert(Long companyId, R row, E existing, boolean dryRun);

    protected abstract void remove(Long companyId, E existing);

    /** Kiểm tra được phép xoá — chạy cả khi xem trước (lớp con ném lỗi để chặn). */
    protected void checkRemove(Long companyId, E existing) {}

    private static final ThreadLocal<Long> CURRENT_USER = new ThreadLocal<>();

    /** Người đang nhập (cho lớp con cần gọi service theo quyền của người dùng); chỉ có trong lúc {@link #importRows} chạy. */
    protected static Long currentUserId() { return CURRENT_USER.get(); }

    @Override
    @Transactional
    public List<SheetImportResult.RowResult> importRows(Long companyId, Long userId,
                                                        List<RowWithCommand<R>> rows, boolean dryRun) {
        CURRENT_USER.set(userId);
        try {
            return importRowsInternal(companyId, rows, dryRun);
        } finally {
            CURRENT_USER.remove();
        }
    }

    private List<SheetImportResult.RowResult> importRowsInternal(Long companyId, List<RowWithCommand<R>> rows, boolean dryRun) {
        boolean enabled = enabled(companyId);
        Map<String, E> existing = existing(companyId);
        List<SheetImportResult.RowResult> results = new ArrayList<>();
        for (RowWithCommand<R> rw : rows) {
            int n = rw.rowNum();
            try {
                if (rw.command() == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                R d = rw.data();
                String missing = missingField(d);
                if (missing != null) { results.add(SheetImportResult.RowResult.error(n, missing)); continue; }
                if (!enabled) { results.add(SheetImportResult.RowResult.error(n, "error.company.feature_disabled")); continue; }
                E entity = existing.get(keyOf(d));
                if (rw.command() == ImportCommand.DELETE) {
                    if (entity == null) { results.add(SheetImportResult.RowResult.skip(n)); continue; }
                    checkRemove(companyId, entity);
                    if (!dryRun) remove(companyId, entity);
                    results.add(SheetImportResult.RowResult.ok(n));
                    continue;
                }
                String diff = upsert(companyId, d, entity, dryRun);
                if (diff == null) results.add(SheetImportResult.RowResult.ok(n));
                else if (diff.isEmpty()) results.add(SheetImportResult.RowResult.of(n, "OK", "preview.noChange"));
                else results.add(SheetImportResult.RowResult.of(n, "OK", diff));
            } catch (Exception e) {
                results.add(SheetImportResult.RowResult.error(n, e.getMessage()));
            }
        }
        return results;
    }
}
