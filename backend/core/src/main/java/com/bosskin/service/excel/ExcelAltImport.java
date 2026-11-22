package com.bosskin.service.excel;

import com.bosskin.entity.account.User;
import com.bosskin.util.UniversalImportDiff;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Điểm mở rộng của đường nhập Excel chung: một định dạng khác .xlsx (hiện là JSON của gói AI) đi qua CÙNG cổng
 * {@code /excel/preview-import} + {@code /excel/import}. Lõi không biết định dạng cụ thể; module cài là bean.
 */
public interface ExcelAltImport {

    /** Nội dung tải lên có phải định dạng này không (nhìn vài byte đầu, không phân tích). */
    boolean accepts(byte[] bytes);

    /** Kiểm tính năng / quyền riêng của định dạng; ném {@code ResponseStatusException} nếu không được dùng. */
    void require(User user);

    Map<String, List<UniversalImportDiff>> previewDiffs(User user, String text, String formulaEffectiveDate, Locale locale);

    ResponseEntity<byte[]> applyImport(User user, String text, String formulaEffectiveDate, Locale locale);
}
