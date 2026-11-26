package com.bosskin.service.descriptor;

import com.bosskin.util.ExcelI18n;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Giá trị liệt kê trong file Excel Kho theo tên nghiệp vụ (Nhập kho, Đã ghi sổ, Thành phẩm…) thay cho mã kỹ thuật (RECEIPT, POSTED, PRODUCT…).
 * Xuất theo ngôn ngữ người dùng ({@code excel.enum.<nhóm>.<mã>}); nhập nhận cả mã cũ lẫn tên ở mọi ngôn ngữ, nên file xuất từ bản trước vẫn nhập lại được.
 */
@Component
@RequiredArgsConstructor
public class WhExcelEnums {

    public static final String DOC_TYPE = "whDocType", DOC_STATUS = "whDocStatus", ITEM_KIND = "whItemKind", CODE_TYPE = "whCodeType";

    private final ExcelI18n i18n;

    /** Tên hiển thị của mã trong ngôn ngữ của request; mã không có bản dịch giữ nguyên. */
    public String label(String group, String code) {
        if (code == null || code.isBlank()) return "";
        String key = "excel.enum." + group + "." + code.trim();
        String v = i18n.resolve(key, LocaleContextHolder.getLocale());
        return key.equals(v) ? code : v;
    }

    /** Mã chuẩn từ ô nhập (mã hoặc tên ở bất kỳ ngôn ngữ nào, không phân biệt hoa thường); không nhận ra thì trả nguyên văn đã cắt khoảng trắng. */
    public String code(String group, String raw, String... codes) {
        String t = raw == null ? "" : raw.trim();
        if (t.isEmpty()) return "";
        for (String c : codes) {
            if (c.equalsIgnoreCase(t)) return c;
            for (String v : i18n.allValues("excel.enum." + group + "." + c)) {
                if (v.toLowerCase(Locale.ROOT).equals(t.toLowerCase(Locale.ROOT))) return c;
            }
        }
        return t;
    }
}
