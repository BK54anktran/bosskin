package com.bosskin.aipack;

import com.bosskin.entity.account.User;

import java.util.Locale;
import java.util.Set;

/**
 * Một phần của gói cho AI (xem docs/thiet-ke/goi-ai.md). Mỗi phần tự quyết định có mặt hay không (tính năng + quyền của người xuất)
 * và ghi nội dung Markdown của mình; phần ứng với dữ liệu nhập lại được khai báo loại Excel nhận về ({@link #importTypes()}).
 * Thêm phần mới = một {@code @Component} implement interface này, không sửa chỗ khác.
 */
public interface AiPackSection {

    /** Mã phần (không đổi): tên loại Excel với phần sinh từ descriptor. */
    String key();

    /** Thứ tự trong gói (nhỏ trước). */
    int order();

    /** Có đưa vào gói cho người này không (tính năng công ty bật + quyền). */
    boolean available(User user);

    /** Tên hiển thị cho người dùng. */
    String title(Locale locale);

    /** Loại Excel mà JSON trả về được phép chứa cho phần này (rỗng = chỉ là ngữ cảnh). */
    default Set<String> importTypes() { return Set.of(); }

    /** Ghi nội dung Markdown của phần vào {@code ctx.md()}. */
    void write(Ctx ctx);

    /** includeMoney = false → bỏ cột tiền; includePersonal = true → kèm dữ liệu thật của nhân viên / chấm công / lương / phân ca / số dư phép. */
    record Ctx(User user, Locale locale, StringBuilder md, boolean includeMoney, boolean includePersonal) {}
}
