package com.bosskin.core;

import com.bosskin.entity.account.User;

import java.util.Collection;
import java.util.Map;

/**
 * Điểm mở rộng "tài khoản ↔ người": lõi chỉ biết tài khoản trỏ tới một người bằng cột tham chiếu người của tài khoản (một số), còn "người đó là ai"
 * (tên, ảnh, mã, phòng ban) do module cài đặt trả lời — hiện là nhân sự ({@code hrm}). Lõi không đọc bảng của module.
 */
public interface AccountDirectory {

    /**
     * Thông tin hiển thị của người gắn với tài khoản.
     *
     * @param id             id người (= cột tham chiếu người của tài khoản)
     * @param code           mã người (mã nhân viên)
     * @param departmentId   phòng ban hiện tại; null nếu chưa có
     * @param departmentName tên phòng ban; null nếu chưa có
     */
    record Person(Long id, String code, String fullName, String avatar, Long departmentId, String departmentName) {}

    /** Người gắn với tài khoản; null nếu tài khoản không gắn người (vd. admin công ty, system admin đăng nhập thay). */
    Person personOf(User user);

    /** Như {@link #personOf} cho cả danh sách tài khoản trong MỘT truy vấn. Khoá = id tài khoản; tài khoản không gắn người thì không có mục. */
    Map<Long, Person> personsOf(Collection<User> users);

    /** Người theo id trong công ty (để gắn tài khoản mới); null nếu không có hoặc thuộc công ty khác. */
    Person findPerson(Long personId, Long companyId);

    /** Phòng ban của người gắn với tài khoản {@code userId} (phân giải phạm vi "phòng của tôi"); null nếu không có. */
    Long departmentIdOfUser(Long userId);

    /** Tên hiển thị (họ tên người gắn) theo id tài khoản, một truy vấn; tài khoản không gắn người thì không có mục. */
    Map<Long, String> displayNamesOf(Collection<Long> userIds);
}
