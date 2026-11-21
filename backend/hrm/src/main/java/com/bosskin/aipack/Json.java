package com.bosskin.aipack;

import com.bosskin.util.AppJson;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

/** Ghi JSON một dòng cho gói (giữ chữ có dấu, không thoát Unicode). */
final class Json {
    static final ObjectMapper MAPPER = AppJson.MAPPER;

    /** Đọc JSON do AI / người dùng dán: bỏ qua phần thừa phía sau khối ngoài cùng (Jackson 3 mặc định báo lỗi). */
    static final ObjectMapper LENIENT = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();

    private Json() {}

    static String write(Object o) {
        try {
            return MAPPER.writeValueAsString(o);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }

    static String pretty(Object o) {
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(o);
        } catch (JacksonException e) {
            throw new IllegalStateException(e);
        }
    }
}
