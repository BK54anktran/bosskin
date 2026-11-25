package com.bosskin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Backend riêng của module Kho (WAREHOUSE): jar chạy được gồm lõi + Kho, KHÔNG có nhân sự (thiết kế: docs/thiet-ke/warehouse.md mục 6c).
 * Dùng chung database và tài khoản / công ty / phân quyền với các backend khác; chỉ chạy migration {@code wh_*} của riêng mình.
 */
@SpringBootApplication
@EnableJpaAuditing
@EnableScheduling
public class WarehouseApplication {
    public static void main(String[] args) {
        // Giờ nghiệp vụ theo Việt Nam, không phụ thuộc múi giờ máy chủ (như BosskinApplication)
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        SpringApplication.run(WarehouseApplication.class, args);
    }
}
