package com.bosskin.service.notify;

import com.bosskin.service.company.RetentionService;

/**
 * Danh sách chủ đề thông báo quản trị. Thêm chủ đề mới = thêm một hằng ở đây và gọi {@link NotifyService#publish(NotifyMessage)};
 * công ty / người vận hành chọn kênh bằng {@code NOTIFY_ROUTES_<CHỦ_ĐỀ>} (vd {@code NOTIFY_ROUTES_TRIAL_REQUEST=discord,email}).
 */
public final class NotifyTopics {
    private NotifyTopics() {}

    /** Có người điền form dùng thử ở trang giới thiệu. */
    public static final String TRIAL_REQUEST = "trial-request";

    /** Công ty dùng thử chạm mốc nhắc 20 / 10 / 3 / 1 ngày (báo cho đội để theo dõi, chốt bán). */
    public static final String TRIAL_EXPIRING = "trial-expiring";

    /** Đã xoá dữ liệu công ty / yêu cầu dùng thử theo thời hạn lưu (RetentionService). */
    public static final String RETENTION = "retention";

    /** Lỗi 500 chưa xử lý ở API (kênh "Lỗi hệ thống"). */
    public static final String SYSTEM_ERROR = "system-error";

    /** Việc nền (@Scheduled) ném lỗi ra ngoài (kênh "Lỗi hệ thống"). */
    public static final String JOB_FAILED = "job-failed";

    /** Sức khoẻ hệ thống (DB, ổ đĩa…) đổi trạng thái (kênh "Lỗi vận hành"). */
    public static final String OPS_HEALTH = "ops-health";

    /** Máy chấm công mất kết nối / kết nối lại (kênh "Lỗi vận hành"). */
    public static final String TIMECLOCK_OFFLINE = "timeclock-offline";

    /** Đề nghị thanh toán đến hạn / quá hạn và gói sắp hết kỳ (BillingReminderService; webhook riêng NOTIFY_DISCORD_WEBHOOK_BILLING_DUE). */
    public static final String BILLING_DUE = "billing-due";
}
