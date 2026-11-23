package com.bosskin.warehouse;

import com.bosskin.core.CompanyFeatures.Feature;
import com.bosskin.core.FeatureModule;

import java.util.List;

/**
 * Module Kho: công ty chỉ dùng được khi system admin bật module "WAREHOUSE" (mặc định TẮT).
 * Bản khung chưa có tính năng / đường dẫn / quyền riêng (đăng nhập và màn đầu tiên dùng API đăng nhập chung);
 * tính năng, đường dẫn /api/v1/warehouse/** và quyền WAREHOUSE_* thêm vào đây khi làm nghiệp vụ (thiết kế: docs/thiet-ke/warehouse.md).
 */
public class WarehouseFeatureModule implements FeatureModule {

    @Override public String id() { return "WAREHOUSE"; }

    @Override public boolean defaultEnabled() { return false; }

    @Override public int order() { return 200; }

    @Override public List<Feature> features() { return List.of(); }

    /** Mặc định từ chối: công ty chưa bật module Kho thì không gọi được API Kho và không có quyền Kho, kể cả khi chưa khai báo tính năng nào. */
    @Override public List<String> apiPrefixes() { return List.of("/api/v1/warehouse/**"); }

    /** Chuỗi riêng của Kho nằm ở jar này (messages-warehouse_vi/en.properties), không sửa bộ chuỗi chung của lõi / nhân sự. */
    @Override public List<String> messageBundles() { return List.of("messages-warehouse"); }

    @Override public List<String> permissionPrefixes() { return List.of("WAREHOUSE_"); }
}
