package com.bosskin.util;

import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mapper JSON dùng chung cho mã nghiệp vụ ngoài tầng HTTP (cột JSON, driver máy chấm công, gói AI, dữ liệu mẫu…).
 * Cấu hình giống mapper của Spring ({@code spring.jackson.*} trong application.yml): DTO của dự án có cả constructor rỗng
 * lẫn constructor đủ tham số (Lombok) và đọc dữ liệu bằng setter, nên tắt dò tên tham số để Jackson dùng constructor rỗng + setter.
 */
public final class AppJson {

    public static final JsonMapper MAPPER = JsonMapper.builder()
        .disable(MapperFeature.DETECT_PARAMETER_NAMES)
        .build();

    private AppJson() {}
}
