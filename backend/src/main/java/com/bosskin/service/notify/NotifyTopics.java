package com.bosskin.service.notify;

/**
 * Danh sách chủ đề thông báo quản trị. Thêm chủ đề mới = thêm một hằng ở đây và gọi {@link NotifyService#publish(NotifyMessage)};
 * công ty / người vận hành chọn kênh bằng {@code NOTIFY_ROUTES_<CHỦ_ĐỀ>} (vd {@code NOTIFY_ROUTES_TRIAL_REQUEST=discord,email}).
 */
public final class NotifyTopics {
    private NotifyTopics() {}

    /** Có người điền form dùng thử ở trang giới thiệu. */
    public static final String TRIAL_REQUEST = "trial-request";
}
