package com.bosskin.core;

import java.util.List;
import java.util.Map;

/**
 * Điểm mở rộng: module nào có dữ liệu mẫu cho công ty mới cài interface này (là một bean Spring).
 * {@code DemoDataService} gọi {@link #seed} ngoài giao dịch tạo công ty; mỗi phần (section) tự mở giao dịch riêng
 * và đánh dấu từng dòng GỐC mình tạo bằng {@link DemoSeedContext#mark}. Dòng con tạo gián tiếp không cần đánh dấu:
 * khi xoá, đồ thị khoá ngoại đi từ dòng gốc kiểu {@link DemoSeedContext#OWNER} tới mọi dòng tham chiếu nó.
 */
public interface DemoDataProvider {
    String module();

    void seed(DemoSeedContext ctx);

    /**
     * Tham chiếu KHÔNG có khoá ngoại: với các dòng gốc {@code OWNER} đã đánh dấu ({@code ownerIds}: bảng → danh sách id),
     * trả về thêm "bảng → điều kiện SQL" cho những dòng cũng phải xoá theo (vd. tài khoản trỏ tới nhân viên bằng cột số).
     */
    /** Dòng danh mục này còn được dữ liệu khác dùng qua cột số KHÔNG có khoá ngoại không (vd. phạm vi phòng ban của vai trò)? Có thì giữ lại khi xoá mẫu. */
    default boolean inUse(String table, long id) { return false; }

    default Map<String, String> extraRoots(Map<String, List<Long>> ownerIds) { return Map.of(); }
}
