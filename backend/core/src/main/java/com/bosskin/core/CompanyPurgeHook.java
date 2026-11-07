package com.bosskin.core;

import java.util.List;

/**
 * Điểm mở rộng khi xoá dữ liệu công ty hết hạn ({@code CompanyPurgeService}): dòng công ty ở lại (chỉ còn mã / đuôi email) nên module có
 * cột riêng trên dòng đó cần ẩn danh nốt. Trả các câu {@code UPDATE} (chạy cùng giao dịch xoá; không cần xoá dòng ở bảng riêng của module —
 * lõi tự xoá mọi bảng có {@code company_id}).
 */
public interface CompanyPurgeHook {
    List<String> anonymizeSql(long companyId);
}
