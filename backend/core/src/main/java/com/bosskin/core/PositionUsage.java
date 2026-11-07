package com.bosskin.core;

/**
 * Điểm mở rộng: một module báo "chức vụ này đang được dùng" (để lõi chặn xoá).
 * Lõi tự kiểm số nhân viên đang giữ chức vụ; module khác (vd. lịch sử công tác) cài thêm.
 */
public interface PositionUsage {
    boolean inUse(Long positionId);
}
