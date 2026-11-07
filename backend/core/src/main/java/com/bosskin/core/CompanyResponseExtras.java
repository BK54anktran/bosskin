package com.bosskin.core;

import java.util.Map;

/** Điểm mở rộng: module bổ sung trường vào phản hồi công ty ({@code CompanyResponse}) mà lõi không biết (JSON phẳng, tên khoá giữ nguyên). */
public interface CompanyResponseExtras {

    Map<String, Object> extrasOf(Long companyId);
}
