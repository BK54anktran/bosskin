package com.bosskin.core;

/**
 * Điểm mở rộng: một module báo "phòng ban này đang được dùng" (để lõi chặn xoá).
 * Lõi tự kiểm phòng con, chức vụ và số người đang ở phòng; module khác (vd. lịch sử công tác) cài thêm.
 * Phòng ban xoá mềm nên dòng cũ còn trỏ tới phòng đã xoá sẽ không đọc được nữa — phải chặn từ lúc xoá.
 */
public interface DepartmentUsage {
    boolean inUse(Long departmentId);
}
