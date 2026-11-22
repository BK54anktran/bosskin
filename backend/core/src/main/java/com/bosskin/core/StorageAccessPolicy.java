package com.bosskin.core;

import com.bosskin.entity.account.User;

/**
 * Điểm mở rộng: ai được xem / tải tệp của từng LOẠI trong màn Quản lý file. Module sở hữu loại tệp cài bean này
 * (theo quyền xem + phạm vi của chính nghiệp vụ đó), để màn quản lý file KHÔNG trở thành đường vòng qua quyền của từng màn.
 */
public interface StorageAccessPolicy {

    enum Access { NONE, OWN, ALL }

    /** @return mức truy cập của người dùng tới loại này; {@code null} nếu loại này không thuộc module cài bean (để bean khác / mặc định quyết). */
    Access accessTo(User user, String category);

    /** Có được XOÁ tệp này không. {@code null} = loại này không thuộc module cài bean. Mặc định: không thuộc module nào. */
    default Boolean canDelete(User user, com.bosskin.entity.storage.StorageFile file) { return null; }

    /** Gọi trong CÙNG giao dịch, trước khi tệp bị xoá khỏi kho: dọn tham chiếu tới tệp ở bảng của module (đánh dấu xoá bản ghi trỏ tới tệp…). */
    default void beforeDelete(User user, com.bosskin.entity.storage.StorageFile file) { }
}
