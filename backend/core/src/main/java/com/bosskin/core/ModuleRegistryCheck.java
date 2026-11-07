package com.bosskin.core;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Kiểm bảng đăng ký của các {@link FeatureModule} ngay lúc khởi động: module khai báo trùng tiền tố đường dẫn / quyền hoặc trùng mã loại Excel
 * thì API không lên (lỗi sớm), thay vì sai im lặng hoặc lỗi 500 ở request đầu tiên.
 */
@Component
public class ModuleRegistryCheck {

    @PostConstruct
    void check() {
        CompanyFeatures.checkModuleRegistry();
    }
}
