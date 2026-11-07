package com.bosskin.warehouse;

import com.bosskin.core.CompanyFeatures.Feature;
import com.bosskin.core.FeatureModule;

import java.util.List;

/**
 * Module Kho: công ty chỉ dùng được khi system admin bật module "WAREHOUSE" (mặc định TẮT).
 * Bản khung chưa có tính năng / đường dẫn / quyền riêng (đăng nhập và màn đầu tiên dùng API đăng nhập chung);
 * tính năng, đường dẫn /api/v1/warehouse/** và quyền WAREHOUSE_* thêm vào đây khi làm nghiệp vụ (thiết kế: docs/thiet-ke/kho.md).
 */
public class WarehouseFeatureModule implements FeatureModule {

    @Override public String id() { return "WAREHOUSE"; }

    @Override public boolean defaultEnabled() { return false; }

    @Override public int order() { return 200; }

    @Override public List<Feature> features() { return List.of(); }
}
