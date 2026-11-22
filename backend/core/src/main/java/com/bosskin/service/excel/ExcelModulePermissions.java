package com.bosskin.service.excel;

import com.bosskin.core.CompanyFeatures;
import com.bosskin.core.FeatureModule.ExcelType;
import com.bosskin.entity.account.User;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Universal Excel (S8): ngoài quyền chung EXCEL_EXPORT / EXCEL_IMPORT, mỗi loại dữ liệu cần đúng quyền của module chứa nó.
 * Trước đây ai có EXCEL_EXPORT là xuất được cả bảng lương.
 *
 * <p>Bảng loại dữ liệu → quyền / tính năng / công tắc do TỪNG module khai báo ({@code FeatureModule.excelTypes()}), lõi chỉ gộp
 * ({@link CompanyFeatures#excelTypes()}). Loại chưa khai báo coi như không ai được xuất / nhập (đóng mặc định).
 */
public final class ExcelModulePermissions {

    private ExcelModulePermissions() {}

    private static ExcelType rule(String type) {
        return type == null ? null : CompanyFeatures.excelTypes().get(type);
    }

    /** Mã quyền xem của loại dữ liệu khi xuất (null nếu loại không xuất được). */
    public static String exportPermission(String type) {
        ExcelType r = rule(type);
        return r == null ? null : r.exportPerm();
    }

    public static boolean canExport(User user, String type) {
        ExcelType r = rule(type);
        return r != null && r.exportPerm() != null && user.hasPermission(r.exportPerm()) && enabled(user, type);
    }

    public static boolean canImport(User user, String type) {
        ExcelType r = rule(type);
        return r != null && r.importPerm() != null && user.hasPermission(r.importPerm()) && enabled(user, type);
    }

    /** Tính năng của công ty (core/CompanyFeatures) mà loại dữ liệu thuộc về; null = chức năng lõi, luôn có. */
    public static String featureOf(String type) {
        ExcelType r = rule(type);
        return r == null ? null : r.feature();
    }

    /**
     * Loại dữ liệu đang dùng được ở công ty của người này: tính năng (system admin bật) còn bật VÀ, với tính năng có công tắc riêng
     * của công ty (KPI, sản phẩm, quy trình, khung giờ, địa điểm, đăng ký lịch), công tắc đó cũng bật. Tắt thì không hiện, không xuất, không nhập.
     */
    public static boolean enabled(User user, String type) {
        ExcelType r = rule(type);
        if (r == null) return true;
        if (r.feature() != null && user.isFeatureDisabled(r.feature())) return false;
        // Cổng Excel của module sở hữu loại này (nhân sự: DATA_EXCEL): tắt thì mọi loại của module đó đóng, kể cả khi công ty còn module khác dùng Excel
        String gate = CompanyFeatures.excelGateOf(type);
        if (gate != null && user.isFeatureDisabled(gate)) return false;
        return r.switchFeature() == null || !user.isSwitchOff(r.switchFeature());
    }

    public static Set<String> exportableTypes(User user) {
        return CompanyFeatures.excelTypes().keySet().stream().filter(t -> canExport(user, t)).collect(Collectors.toSet());
    }

    public static Set<String> importableTypes(User user) {
        return CompanyFeatures.excelTypes().keySet().stream().filter(t -> canImport(user, t)).collect(Collectors.toSet());
    }
}
