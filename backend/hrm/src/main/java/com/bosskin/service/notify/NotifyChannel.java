package com.bosskin.service.notify;

/**
 * Một kênh đưa thông báo tới quản trị viên (email, Discord, sau này Telegram, Zalo, Slack…). Cài đặt là {@code @Component};
 * {@link NotifyService} tự nhận mọi kênh và chọn theo {@link #id()}. Thêm kênh = viết một lớp mới, không sửa nơi gọi.
 */
public interface NotifyChannel {
    /** Mã kênh, chữ thường, dùng trong cấu hình định tuyến (vd {@code email}, {@code discord}). */
    String id();

    /** Kênh đã được cấu hình đủ để gửi chưa (chưa cấu hình thì bị bỏ qua, không phải lỗi). */
    boolean available();

    /** Kênh đã sẵn sàng cho CHỦ ĐỀ này chưa (vd Discord có thể dùng webhook riêng theo chủ đề). Mặc định như {@link #available()}. */
    default boolean available(String topic) { return available(); }

    /** Gửi một thông báo. Ném lỗi nếu thất bại; {@link NotifyService} bắt, ghi log và không để ảnh hưởng nơi gọi hay kênh khác. */
    void send(NotifyMessage message) throws Exception;
}
