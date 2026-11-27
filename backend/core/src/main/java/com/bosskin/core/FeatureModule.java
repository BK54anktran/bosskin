package com.bosskin.core;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * Điểm mở rộng: MỘT module (nhân sự, bán hàng, kho, kế toán…) tự khai báo tính năng bật / tắt theo công ty, bảng đường dẫn API → tính năng
 * và quy tắc mã quyền → tính năng của chính nó. Lõi ({@link CompanyFeatures}, {@link FeatureRoutes}) chỉ gộp các module tìm thấy.
 *
 * <p>Đăng ký bằng {@code META-INF/services/com.bosskin.core.FeatureModule} (ServiceLoader, không phải bean Spring, vì danh mục được dùng ở
 * chỗ tĩnh như entity {@code User} / {@code Company}). Thêm module mới = thêm một lớp implement interface này + một dòng đăng ký,
 * KHÔNG sửa lõi. Mã tính năng phải duy nhất giữa các module và thứ tự trong {@link #features()} là thứ tự hiển thị;
 * tính năng mà {@code requires} trỏ tới phải đứng trước nó (cùng module hoặc module có {@link #order()} nhỏ hơn).
 */
public interface FeatureModule {

    /** Mã module (công tắc cấp module ở màn system admin): "HRM", "SALES", "WAREHOUSE"... Duy nhất, chữ hoa. */
    String id();

    /** Công ty chưa chọn gì (enabled_modules NULL, công ty mới) có module này bật không. Chỉ HRM mặc định bật. */
    default boolean defaultEnabled() { return false; }

    /** Thứ tự gộp giữa các module (nhỏ trước). */
    default int order() { return 100; }

    /** Tính năng TẮT sẵn khi lập công ty mới (system admin phải bật cho từng công ty). Công ty đã có trước đó do migration tự tắt. */
    default List<String> defaultOffFeatures() { return List.of(); }

    /** Tính năng của module, theo thứ tự hiển thị. */
    List<CompanyFeatures.Feature> features();

    /** Đường dẫn API → tính năng; mục cụ thể đứng trước mục chung. Tạo bằng {@link FeatureRoutes#any}. */
    default List<FeatureRoutes.Route> routes() { return List.of(); }

    /**
     * Đường dẫn API (mẫu Ant, ví dụ {@code /api/v1/warehouse/**}) mà RIÊNG module này sở hữu. Công ty đã tắt module → 403
     * {@code error.company.module_disabled} cho mọi đường dẫn khớp, KỂ CẢ khi chưa khai báo tính năng / {@link #routes()} nào
     * (mặc định từ chối, không phụ thuộc việc khai báo đủ). Module mới nên luôn khai báo tiền tố của mình; tiền tố không được giao nhau giữa các module.
     */
    default List<String> apiPrefixes() { return List.of(); }

    /** Tiền tố mã quyền riêng của module (ví dụ {@code WAREHOUSE_}); công ty tắt module thì người dùng mất mọi quyền có tiền tố này. */
    default List<String> permissionPrefixes() { return List.of(); }

    /**
     * Tên bộ chuỗi riêng của module (ResourceBundle, ví dụ {@code messages-warehouse} → {@code messages-warehouse_vi.properties} trong jar module),
     * nạp THÊM sau bộ chung {@code messages}. Mỗi module dùng tên riêng — hai jar cùng tên bộ chuỗi thì chỉ một bên được đọc.
     * Khoá của module nên có tiền tố riêng (vd. {@code warehouse.*}) để không đè khoá của lõi / nhân sự.
     */
    default List<String> messageBundles() { return List.of(); }

    /** Tên bộ chuỗi tiêu đề cột / ví dụ Excel riêng của module (như {@link #messageBundles()}, nạp thêm sau {@code excel}). */
    default List<String> excelBundles() { return List.of(); }

    /**
     * Loại dữ liệu Excel / gói AI của module (xem {@code ExcelEntityDescriptor.type()}): quyền xem để xuất, quyền để nhập, tính năng
     * công ty và công tắc riêng của công ty (nếu có). Loại chưa khai báo = không ai xuất / nhập được (đóng mặc định).
     */
    default List<ExcelType> excelTypes() { return List.of(); }

    /**
     * Quy tắc cho loại dữ liệu Excel ĐỘNG (loại sinh theo công ty lúc chạy, vd. mỗi bảng dữ liệu tuỳ biến là một loại
     * {@code custom_table:<mã>}): {@link ExcelType#type()} là TIỀN TỐ của mã loại. Danh sách loại cụ thể do bean
     * {@code DynamicExcelTypes} của module cung cấp; ở đây chỉ khai quyền / tính năng dùng chung cho mọi loại mang tiền tố đó.
     */
    default List<ExcelType> excelTypePrefixRules() { return List.of(); }

    /**
     * Tham chiếu mã mà sheet trước CÙNG FILE nhập có thể tạo (xem trước Excel không báo lỗi cho mã đó): tiền tố mã lỗi →
     * {sheet tạo mã, cột mã} (khoá chuỗi {@code excel.sheet.*} / {@code excel.col.*}). Khoá bắt đầu bằng {@code ~} chỉ để khai báo
     * sheet cần quét mã (không khớp mã lỗi nào).
     */
    default java.util.Map<String, String[]> excelPendingRefs() { return java.util.Map.of(); }

    /**
     * @param type          mã loại dữ liệu (khớp {@code ExcelEntityDescriptor.type()})
     * @param exportPerm    quyền xem để xuất; null = không xuất được
     * @param importPerm    quyền để nhập; null = không nhập được
     * @param feature       tính năng công ty mà loại thuộc về (tắt thì ẩn / chặn); null = chức năng lõi, luôn có
     * @param switchFeature tính năng có công tắc riêng của công ty ({@code User.isSwitchOff}); null = không có công tắc
     */
    record ExcelType(String type, String exportPerm, String importPerm, String feature, String switchFeature) {
        public ExcelType(String type, String exportPerm, String importPerm, String feature) {
            this(type, exportPerm, importPerm, feature, null);
        }
    }

    /**
     * Tính năng của module mà khung Excel chung (/api/v1/excel/**) phụ thuộc — tắt thì module này không còn dùng được Excel. null = không cần tính năng nào.
     * Công ty dùng được Excel khi CÓ ÍT NHẤT MỘT module đang bật khai báo {@link #excelTypes()} mà cổng của nó (nếu có) còn bật
     * (ví dụ công ty chỉ dùng Kho không bị mất Excel khi tắt tính năng Excel của nhân sự).
     */
    default String excelGateFeature() { return null; }

    /** Quyền cấp sẵn cho vai trò mặc định "Nhân viên" của công ty mới (người dùng thường tự dùng; không cấp quyền quản lý). */
    default Set<String> defaultEmployeePermissions() { return Set.of(); }

    /** Trong số {@link #defaultEmployeePermissions()}, các quyền {@code *_VIEW} chỉ cấp phạm vi "chỉ mình tôi" cho vai trò mặc định. */
    default Set<String> defaultSelfOnlyViewPermissions() { return Set.of(); }


    /** Mã loại thông báo có công tắc bật / tắt theo người dùng (khớp {@code type} của {@code PushService.notifyUser}), theo thứ tự hiển thị. */
    default List<String> notificationCategories() { return List.of(); }

    /** Mã quyền do tính năng nào của module sở hữu riêng; null = module này không biết mã đó. */
    default String featureOfPermission(String permissionCode) { return null; }

    /** Quy tắc bật / tắt riêng của module (ngoài "cần"): ném {@code ResponseStatusException} 400 nếu tập tính năng BẬT không hợp lệ. */
    default void validateEnabled(Set<String> enabledFeatures) {}

    /** Tương thích gói cũ (V24): danh sách gói BẬT gửi lên → tập tính năng TẮT thuộc module này. */
    default Set<String> disabledFromLegacyModules(Collection<String> enabledModules) { return Set.of(); }

    /** Tương thích gói cũ (V24): gói cũ đang bật của module này (theo tập tính năng tắt). */
    default List<String> legacyModulesOf(Set<String> disabledFeatures) { return List.of(); }
}
