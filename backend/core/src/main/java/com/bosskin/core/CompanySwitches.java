package com.bosskin.core;

import java.util.Set;

/**
 * Điểm mở rộng "công tắc riêng của công ty": ngoài tính năng do system admin bật / tắt, mỗi module có thể có công tắc công ty tự
 * bật / tắt (do module khai báo). Module cài đặt bean này trả các công tắc
 * đang TẮT (theo mã tính năng); lõi chỉ nạp vào người dùng đang đăng nhập để chặn / ẩn đúng chỗ.
 */
public interface CompanySwitches {

    /** Mã tính năng có công tắc công ty đang tắt. */
    Set<String> inactiveOf(Long companyId);
}
