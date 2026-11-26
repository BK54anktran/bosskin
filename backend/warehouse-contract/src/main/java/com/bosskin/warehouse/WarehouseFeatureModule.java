package com.bosskin.warehouse;

import com.bosskin.core.CompanyFeatures.Feature;
import com.bosskin.core.FeatureModule;
import com.bosskin.core.FeatureRoutes;

import java.util.List;

/**
 * Module Kho: công ty chỉ dùng được khi system admin bật module "WAREHOUSE" (mặc định TẮT).
 * Lớp này CHỈ KHAI BÁO (tính năng, đường dẫn API, quyền, loại Excel); nó nằm ở artifact {@code bosskin-warehouse-contract} mà cả backend nhân sự
 * và backend Kho nạp. Nghiệp vụ nằm ở {@code backend/warehouse} (thiết kế: docs/thiet-ke/warehouse.md).
 */
public class WarehouseFeatureModule implements FeatureModule {

    /** Hàng hoá (sản phẩm / vật tư), mã phụ, định mức BOM. */
    public static final String WH_ITEMS = "WH_ITEMS";
    /** Kho, loại kho, phiếu (nhập / xuất / chuyển / tồn), mẫu phiếu, tồn, thẻ kho, mức dùng thực tế. */
    public static final String WH_STOCK = "WH_STOCK";

    public static final String PERM_VIEW = "WAREHOUSE_VIEW";
    public static final String PERM_EDIT = "WAREHOUSE_EDIT";
    public static final String PERM_POST = "WAREHOUSE_POST";
    public static final String PERM_MANAGE = "WAREHOUSE_MANAGE";
    public static final String PERM_COST_VIEW = "WAREHOUSE_COST_VIEW";
    public static final String PERM_ALL_WAREHOUSES = "WAREHOUSE_ALL_WAREHOUSES";

    private static final List<Feature> FEATURES = List.of(
        new Feature(WH_ITEMS, "WAREHOUSE", null, List.of()),
        new Feature(WH_STOCK, "WAREHOUSE", null, List.of(WH_ITEMS)));

    private static final List<FeatureRoutes.Route> ROUTES = List.of(
        FeatureRoutes.any("/api/v1/warehouse/items/**", WH_ITEMS),
        FeatureRoutes.any("/api/v1/warehouse/**", WH_STOCK));

    @Override public String id() { return "WAREHOUSE"; }

    @Override public boolean defaultEnabled() { return false; }

    @Override public int order() { return 200; }

    @Override public List<Feature> features() { return FEATURES; }

    @Override public List<FeatureRoutes.Route> routes() { return ROUTES; }

    /** Mặc định từ chối: công ty chưa bật module Kho thì không gọi được API Kho và không có quyền Kho, kể cả khi chưa khai báo tính năng nào. */
    @Override public List<String> apiPrefixes() { return List.of("/api/v1/warehouse/**"); }

    /** Chuỗi riêng của Kho nằm ở jar này (messages-warehouse_vi/en.properties), không sửa bộ chuỗi chung của lõi / nhân sự. */
    @Override public List<String> messageBundles() { return List.of("messages-warehouse"); }

    /** Mỗi nhóm việc có bộ chuỗi Excel riêng để làm song song không đụng nhau: danh mục (hàng, kho), phiếu, mẫu phiếu. */
    @Override public List<String> excelBundles() { return List.of("excel-warehouse", "excel-warehouse-voucher", "excel-warehouse-template"); }

    /** Xem trước nhập Excel: mã mà sheet khác trong CÙNG file sẽ tạo (mẫu phiếu, hàng) không bị báo "không có" sai. */
    @Override
    public java.util.Map<String, String[]> excelPendingRefs() {
        return java.util.Map.of(
            "error.warehouse.template_not_found|", new String[]{"excel.sheet.wh_template.list", "excel.col.whTemplate.code"},
            "error.warehouse.item_not_found|", new String[]{"excel.sheet.wh_item.list", "excel.col.whItem.code"},
            "error.warehouse.template_item_invalid|", new String[]{"excel.sheet.wh_item.list", "excel.col.whItem.code"});
    }

    @Override public List<String> permissionPrefixes() { return List.of("WAREHOUSE_"); }

    /** Quyền thuộc riêng tính năng Phiếu / tồn (tắt WH_STOCK thì bị bỏ); xem hàng và quản lý danh mục theo module. */
    @Override
    public String featureOfPermission(String code) {
        return switch (code) {
            case PERM_EDIT, PERM_POST, PERM_COST_VIEW, PERM_ALL_WAREHOUSES -> WH_STOCK;
            default -> null;
        };
    }

    @Override
    public List<ExcelType> excelTypes() {
        return List.of(
            new ExcelType("wh_item", PERM_VIEW, PERM_MANAGE, WH_ITEMS),
            new ExcelType("wh_bom", PERM_VIEW, PERM_MANAGE, WH_ITEMS),
            new ExcelType("wh_item_code", PERM_VIEW, PERM_MANAGE, WH_ITEMS),
            new ExcelType("wh_warehouse", PERM_VIEW, PERM_MANAGE, WH_STOCK),
            new ExcelType("wh_template", PERM_VIEW, PERM_MANAGE, WH_STOCK),
            new ExcelType("wh_template_item", PERM_VIEW, PERM_MANAGE, WH_STOCK),
            new ExcelType("wh_voucher_line", PERM_VIEW, PERM_EDIT, WH_STOCK));
    }
}
