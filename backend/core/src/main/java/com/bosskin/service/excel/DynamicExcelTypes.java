package com.bosskin.service.excel;

import com.bosskin.entity.account.User;
import com.bosskin.util.ExcelEntityDescriptor;

import java.util.List;

/**
 * Điểm mở rộng: loại dữ liệu Excel ĐỘNG theo công ty (vd. mỗi bảng dữ liệu tuỳ biến là một loại), do module cài đặt thành bean.
 * Khung Excel chung ({@link UniversalExcelService}) gộp danh sách này với các descriptor tĩnh; quyền / tính năng của loại động lấy từ
 * {@code FeatureModule.excelTypePrefixRules()}. Mã loại phải mang tiền tố đã khai báo ở đó.
 */
public interface DynamicExcelTypes {

    /** Các descriptor của công ty (dựng lúc gọi, không phải bean; mỗi lần gọi có thể khác nhau). */
    List<ExcelEntityDescriptor<?>> descriptors(Long companyId);

    /** Người này có được dùng loại động này không (quyền theo từng đối tượng, vd. vai trò được vào bảng); quyền chung đã kiểm riêng. */
    default boolean accessible(User user, String type) { return true; }
}
