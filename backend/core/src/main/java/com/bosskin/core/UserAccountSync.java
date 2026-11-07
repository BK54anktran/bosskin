package com.bosskin.core;

import com.bosskin.dto.UserDTO;

/**
 * Điểm mở rộng: tạo tài khoản đăng nhập cho nhân viên còn thiếu (nút "Đồng bộ từ nhân viên" ở màn Người dùng).
 * Do module quản lý nhân viên cài đặt; không có module nào cài thì tính năng này không dùng được.
 */
public interface UserAccountSync {
    UserDTO.SyncEmployeesResponse syncMissingUserAccounts(Long companyId, String initialPassword);
}
