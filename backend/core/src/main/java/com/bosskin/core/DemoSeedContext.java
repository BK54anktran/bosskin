package com.bosskin.core;

import java.time.LocalDate;
import java.util.Locale;

/** Ngữ cảnh một lượt sinh dữ liệu mẫu cho một công ty. */
public interface DemoSeedContext {
    /** Dòng gốc "của mẫu": mọi thứ treo dưới nó đều bị xoá khi xoá mẫu. */
    String OWNER = "OWNER";
    /** Danh mục dùng chung (phòng ban, ca…): khách có thể đã dùng tiếp nên chỉ xoá khi chưa ai tham chiếu và chưa bị sửa. */
    String CATALOG = "CATALOG";

    long companyId();
    /** Tài khoản quản trị của công ty (đầy đủ quyền, phạm vi cả công ty) dùng làm người thực hiện. */
    long adminUserId();
    Locale locale();
    /** Hôm nay theo múi giờ của công ty. */
    LocalDate today();
    /** Ghi dấu một dòng do bộ sinh tạo (gọi trong cùng giao dịch với việc tạo dòng). */
    void mark(String table, Long id, String kind);
    /** Bỏ qua một phần và báo lại lý do (tính năng đang tắt, mã đã có…). */
    void skip(String section, String reason);
    /** Cộng số dòng đã tạo, hiện ở kết quả. */
    void count(String what, int n);
    /** Mã công ty (tiền tố mã nhân viên). */
    String companyCode();
}
