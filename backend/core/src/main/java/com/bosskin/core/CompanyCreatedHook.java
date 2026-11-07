package com.bosskin.core;

import java.util.Locale;

/**
 * Điểm mở rộng: module nào cần dữ liệu mặc định cho công ty mới thì cài interface này (là một bean Spring).
 * {@code CompanyService.create} gọi mọi hook TRONG cùng giao dịch tạo công ty, nên lỗi ở hook sẽ huỷ cả việc tạo công ty.
 * Ví dụ: nhân sự cấp 6 loại tài liệu mặc định.
 */
public interface CompanyCreatedHook {
    void onCompanyCreated(Long companyId, Locale seedLocale);
}
